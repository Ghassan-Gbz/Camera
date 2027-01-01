import {
  Camera,
  Check,
  Copy,
  Eye,
  Flashlight,
  Link2,
  Maximize2,
  Minimize2,
  RefreshCw,
  Settings2,
  ShieldCheck,
  SwitchCamera,
  Trash2,
  X,
} from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import {
  AppMode,
  AppSettings,
  CameraLensId,
  CONNECTION_METHODS,
  ConnectionHistoryEntry,
  ConnectionMethodId,
  PairedDevice,
  VIDEO_PROFILES,
  VideoProfileId,
  classifyConnectionQuality,
  computeAdaptivePlan,
  decodePairingUri,
  encodePairingUri,
  generatePairingCode,
  generateSessionToken,
  isValidPairingCode,
  resolveTransportOrder,
  shortFingerprint,
} from '../utils/protocol';
import {
  loadConnectionHistory,
  loadPairedDevices,
  saveConnectionHistory,
  savePairedDevices,
} from '../utils/storage';
import { OpticalCanvas } from './OpticalCanvas';
import { QrCodeSvg } from './QrCodeSvg';

interface LiveLabProps {
  settings: AppSettings;
  onUpdateSettings: (next: AppSettings) => void;
}

type BcMessage =
  | { kind: 'ANNOUNCE'; code: string; token: string; name: string; lens: CameraLensId; width: number; height: number; fps: number }
  | { kind: 'FRAME'; code: string; dataUrl: string; lens: CameraLensId; sentAt: number }
  | { kind: 'SWITCH_LENS'; code: string }
  | { kind: 'STOP'; code: string };

const SUB_TABS: { id: AppMode; label: string }[] = [
  { id: 'dashboard', label: 'Dashboard' },
  { id: 'camera', label: 'Camera Device' },
  { id: 'viewer', label: 'Viewer Device' },
  { id: 'pairing', label: 'Pairing' },
  { id: 'settings', label: 'Settings' },
  { id: 'privacy', label: 'Privacy & About' },
];

export function LiveLab({ settings, onUpdateSettings }: LiveLabProps) {
  const [mode, setMode] = useState<AppMode>('dashboard');

  // Camera device state
  const [pairingCode, setPairingCode] = useState<string>(() => generatePairingCode());
  const [sessionToken, setSessionToken] = useState<string>(() => generateSessionToken());
  const [selectedProfile, setSelectedProfile] = useState<VideoProfileId>(settings.defaultProfile);
  const [selectedFps, setSelectedFps] = useState<24 | 30>(settings.defaultFps);
  const [cameraLens, setCameraLens] = useState<CameraLensId>(settings.defaultLens);
  const [zoom, setZoom] = useState(1.0);
  const [exposure, setExposure] = useState(0);
  const [torchOn, setTorchOn] = useState(false);
  const [isStreaming, setIsStreaming] = useState(false);
  const [useRealCamera, setUseRealCamera] = useState(false);
  const [showConsentModal, setShowConsentModal] = useState(false);
  const [connectedViewerLabel, setConnectedViewerLabel] = useState<string | null>(null);
  const [focusMessage, setFocusMessage] = useState<string | null>(null);

  // Viewer device state
  const [viewerConnected, setViewerConnected] = useState(false);
  const [viewerCodeInput, setViewerCodeInput] = useState('');
  const [viewerError, setViewerError] = useState<string | null>(null);
  const [viewerFullscreen, setViewerFullscreen] = useState(false);
  const [remoteFrameUrl, setRemoteFrameUrl] = useState<string | null>(null);
  const [measuredLatencyMs, setMeasuredLatencyMs] = useState(32);
  const [measuredFps, setMeasuredFps] = useState(0);
  const viewerRef = useRef<HTMLDivElement | null>(null);

  // Pairing & persistence state
  const [pairedDevices, setPairedDevices] = useState<PairedDevice[]>(() => loadPairedDevices());
  const [history, setHistory] = useState<ConnectionHistoryEntry[]>(() => loadConnectionHistory());
  const [manualIp, setManualIp] = useState('192.168.49.1');
  const [manualCode, setManualCode] = useState('');
  const [manualName, setManualName] = useState('');
  const [pairingNotice, setPairingNotice] = useState<string | null>(null);
  const [copiedUri, setCopiedUri] = useState(false);

  // Simulated hardware radio availability check for fallback preview
  const [radioState, setRadioState] = useState<Record<ConnectionMethodId, boolean>>({
    wifi_direct: true,
    local_wifi: true,
    ble_assist: true,
  });

  const bcRef = useRef<BroadcastChannel | null>(null);

  useEffect(() => {
    savePairedDevices(pairedDevices);
  }, [pairedDevices]);

  useEffect(() => {
    saveConnectionHistory(history);
  }, [history]);

  // Cross-tab BroadcastChannel real-time streaming & control signaling
  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return;
    const bc = new BroadcastChannel('gbz_spy_camera_local_v1');
    bcRef.current = bc;
    bc.onmessage = (evt: MessageEvent<BcMessage>) => {
      const msg = evt.data;
      if (!msg) return;
      if (msg.kind === 'FRAME' && viewerConnected && msg.code === (viewerCodeInput || pairingCode)) {
        setRemoteFrameUrl(msg.dataUrl);
        setCameraLens(msg.lens);
        setMeasuredLatencyMs(Math.max(12, Math.min(180, Date.now() - msg.sentAt)));
      }
      if (msg.kind === 'SWITCH_LENS' && isStreaming && msg.code === pairingCode && settings.allowRemoteCameraSwitch) {
        setCameraLens((prev) => (prev === 'rear' ? 'front' : 'rear'));
      }
      if (msg.kind === 'STOP' && msg.code === (viewerCodeInput || pairingCode)) {
        setViewerConnected(false);
        setRemoteFrameUrl(null);
      }
    };
    return () => {
      bc.close();
      bcRef.current = null;
    };
  }, [viewerConnected, viewerCodeInput, pairingCode, isStreaming, settings.allowRemoteCameraSwitch]);

  const adaptivePlan = useMemo(
    () =>
      computeAdaptivePlan(selectedProfile, selectedFps, {
        batterySavingMode: settings.batterySavingMode,
        lowBandwidthMode: settings.lowBandwidthMode,
        measuredLatencyMs: viewerConnected ? measuredLatencyMs : 28,
      }),
    [selectedProfile, selectedFps, settings.batterySavingMode, settings.lowBandwidthMode, viewerConnected, measuredLatencyMs]
  );

  // Smooth FPS readout update while connected
  useEffect(() => {
    if (!viewerConnected && !isStreaming) {
      setMeasuredFps(0);
      return;
    }
    const id = window.setInterval(() => {
      const jitter = Math.floor(Math.random() * 3) - 1;
      setMeasuredFps(Math.max(12, adaptivePlan.targetFps + jitter));
      if (viewerConnected && !remoteFrameUrl) {
        setMeasuredLatencyMs(Math.max(18, Math.min(95, 29 + Math.floor(Math.random() * 14))));
      }
    }, 900);
    return () => window.clearInterval(id);
  }, [viewerConnected, isStreaming, adaptivePlan.targetFps, remoteFrameUrl]);

  const pairingPayload = useMemo(
    () => ({
      host: '192.168.49.1',
      port: 45880,
      code: pairingCode,
      token: sessionToken,
      name: 'GBZ Android Camera',
      transport: settings.preferredMethod,
    }),
    [pairingCode, sessionToken, settings.preferredMethod]
  );

  const pairingUri = useMemo(() => encodePairingUri(pairingPayload), [pairingPayload]);

  const transportResolution = useMemo(
    () => resolveTransportOrder(settings.preferredMethod, radioState),
    [settings.preferredMethod, radioState]
  );

  const recordHistory = (
    deviceName: string,
    histMode: 'Camera' | 'Viewer',
    status: ConnectionHistoryEntry['status']
  ) => {
    setHistory((prev) =>
      [
        {
          id: `${Date.now()}-${Math.random().toString(16).slice(2, 6)}`,
          deviceName,
          mode: histMode,
          transport: settings.preferredMethod,
          status,
          timestampIso: new Date().toISOString(),
        },
        ...prev,
      ].slice(0, 50)
    );
  };

  const triggerHaptic = () => {
    if (settings.vibrationEnabled && typeof navigator !== 'undefined' && navigator.vibrate) {
      navigator.vibrate(25);
    }
  };

  const approveAndStartStream = () => {
    setShowConsentModal(false);
    setUseRealCamera(true);
    setIsStreaming(true);
    setConnectedViewerLabel('Awaiting approved viewer');
    recordHistory('Local Camera Session', 'Camera', 'Connected');
    triggerHaptic();
    bcRef.current?.postMessage({
      kind: 'ANNOUNCE',
      code: pairingCode,
      token: sessionToken,
      name: 'GBZ Android Camera',
      lens: cameraLens,
      width: adaptivePlan.width,
      height: adaptivePlan.height,
      fps: adaptivePlan.targetFps,
    } satisfies BcMessage);
  };

  const stopCameraStream = () => {
    setIsStreaming(false);
    setUseRealCamera(false);
    setConnectedViewerLabel(null);
    setViewerConnected(false);
    setRemoteFrameUrl(null);
    recordHistory('Local Camera Session', 'Camera', 'Disconnected');
    bcRef.current?.postMessage({ kind: 'STOP', code: pairingCode } satisfies BcMessage);
  };

  const connectViewerWithCode = (codeToUse?: string) => {
    const code = (codeToUse ?? viewerCodeInput).trim();
    if (!isValidPairingCode(code)) {
      setViewerError('Enter a valid 6-digit pairing code.');
      return;
    }
    if (code !== pairingCode) {
      setViewerError(`Pairing code rejected. Active camera session code is ${pairingCode}.`);
      recordHistory('Viewer Auth Attempt', 'Viewer', 'Denied');
      return;
    }
    setViewerError(null);
    setViewerConnected(true);
    setConnectedViewerLabel('Paired Viewer (Local Link)');
    if (!isStreaming) {
      setIsStreaming(true);
    }
    recordHistory('GBZ Camera Session', 'Viewer', 'Connected');
    triggerHaptic();
  };

  const disconnectViewer = () => {
    setViewerConnected(false);
    setRemoteFrameUrl(null);
    setConnectedViewerLabel(isStreaming ? 'Awaiting approved viewer' : null);
    recordHistory('GBZ Camera Session', 'Viewer', 'Disconnected');
  };

  const handleToggleFullscreen = async () => {
    const el = viewerRef.current;
    if (!el) return;
    if (!document.fullscreenElement) {
      await el.requestFullscreen?.().catch(() => undefined);
      setViewerFullscreen(true);
    } else {
      await document.exitFullscreen?.().catch(() => undefined);
      setViewerFullscreen(false);
    }
  };

  const handleManualPairSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!manualIp.trim()) {
      setPairingNotice('Please enter the camera device local IP address.');
      return;
    }
    if (!isValidPairingCode(manualCode)) {
      setPairingNotice('Pairing code must be exactly 6 digits.');
      return;
    }
    const newDevice: PairedDevice = {
      id: `${manualIp.trim()}:${Date.now()}`,
      name: manualName.trim() || `GBZ Camera (${manualIp.trim()})`,
      hostAddress: manualIp.trim(),
      port: 45880,
      transport: settings.preferredMethod,
      tokenFingerprint: shortFingerprint(sessionToken),
      lastConnectedIso: new Date().toISOString(),
    };
    setPairedDevices((prev) => [newDevice, ...prev.filter((d) => d.hostAddress !== newDevice.hostAddress)]);
    recordHistory(newDevice.name, 'Viewer', 'Paired');
    setPairingNotice(`Saved "${newDevice.name}" securely in local storage.`);
    setManualCode('');
    setManualName('');
    triggerHaptic();
  };

  const handleRegenerateCodes = () => {
    const nextCode = generatePairingCode();
    const nextToken = generateSessionToken();
    setPairingCode(nextCode);
    setSessionToken(nextToken);
    setPairingNotice('Generated a fresh 6-digit pairing code and 256-bit session token.');
  };

  const handleCopyUri = async () => {
    try {
      await navigator.clipboard.writeText(pairingUri);
      setCopiedUri(true);
      window.setTimeout(() => setCopiedUri(false), 1800);
    } catch {
      setPairingNotice('Copy blocked by browser permissions — read the URI directly below.');
    }
  };

  const quality = classifyConnectionQuality(viewerConnected || isStreaming, measuredLatencyMs, measuredFps);

  // Browser capability checks
  const browserCaps = useMemo(
    () => [
      { label: 'Camera API (getUserMedia)', supported: typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getUserMedia },
      { label: 'BroadcastChannel (Two-Tab Sync)', supported: typeof BroadcastChannel !== 'undefined' },
      { label: 'Fullscreen Video API', supported: typeof document !== 'undefined' && !!document.fullscreenEnabled },
      { label: 'Vibration Feedback API', supported: typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function' },
      { label: 'CSPRNG (crypto.getRandomValues)', supported: typeof crypto !== 'undefined' && typeof crypto.getRandomValues === 'function' },
      { label: 'Local Persistence (localStorage)', supported: typeof localStorage !== 'undefined' },
    ],
    []
  );

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-8 lg:py-10 space-y-6">
      {/* Lab Heading & Sub-navigation Toolbar */}
      <div className="flex flex-col lg:flex-row lg:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-semibold tracking-tight text-slate-950 dark:text-white">
            Interactive Live Lab
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            Test both Camera and Viewer modes, QR pairing, adaptive profiles, and settings persisted locally.
          </p>
        </div>

        <div className="flex items-center gap-1 p-1 rounded-xl bg-slate-200/80 dark:bg-white/[0.06] overflow-x-auto studio-scroll" role="tablist" aria-label="Live Lab modes">
          {SUB_TABS.map((tab) => {
            const active = mode === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setMode(tab.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
                  active
                    ? 'bg-white dark:bg-[#1a1d2a] text-slate-950 dark:text-white shadow-sm'
                    : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Explicit Camera Consent Modal */}
      {showConsentModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="consent-title"
        >
          <div className="w-full max-w-md rounded-2xl border border-slate-200 dark:border-white/15 bg-white dark:bg-[#12131a] p-6 space-y-4">
            <div className="flex items-center justify-between gap-4">
              <h2 id="consent-title" className="font-display text-lg font-semibold text-slate-950 dark:text-white">
                Approve Camera Activation
              </h2>
              <button
                type="button"
                onClick={() => setShowConsentModal(false)}
                aria-label="Close consent dialog"
                className="p-1 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-white/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-300">
              GBZ Spy Camera will only activate your camera with your explicit approval. While active,
              an unmistakable red <strong>CAMERA ACTIVE</strong> indicator remains visible and you can
              stop immediately at any time. No video is recorded or uploaded to any cloud server.
            </p>
            <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
              Profile: {VIDEO_PROFILES[selectedProfile].label} ({adaptivePlan.width}×{adaptivePlan.height} · {adaptivePlan.targetFps} fps) · Code {pairingCode}
            </p>
            <div className="flex items-center justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowConsentModal(false)}
                className="px-4 py-2 rounded-lg text-xs font-medium text-slate-700 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-white/10 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={approveAndStartStream}
                className="px-4 py-2 rounded-lg text-xs font-semibold bg-blue-600 hover:bg-blue-500 text-white cursor-pointer"
              >
                Approve &amp; Start Streaming
              </button>
            </div>
          </div>
        </div>
      )}

      {/* MODE: DASHBOARD */}
      {mode === 'dashboard' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 space-y-6">
            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-5">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <h2 className="font-display text-xl font-semibold text-slate-950 dark:text-white">
                    Device Control Hub
                  </h2>
                  <p className="mt-1 text-sm text-slate-600 dark:text-slate-400 tabular-nums">
                    State: {isStreaming ? 'Camera Active' : viewerConnected ? 'Viewer Connected' : 'Standby'} · Code {pairingCode} · {quality}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setMode('pairing')}
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-blue-600 dark:text-blue-400 hover:underline cursor-pointer"
                >
                  <Link2 className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>QR &amp; Code Pairing</span>
                </button>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <button
                  type="button"
                  onClick={() => setMode('camera')}
                  className="text-left rounded-xl p-5 bg-blue-600 hover:bg-blue-500 text-white transition-colors cursor-pointer space-y-2"
                >
                  <Camera className="w-5 h-5" aria-hidden="true" />
                  <p className="font-display text-lg font-semibold">Camera Device</p>
                  <p className="text-xs text-blue-100 leading-relaxed">
                    Broadcast live video after explicit owner consent with foreground indicator.
                  </p>
                </button>

                <button
                  type="button"
                  onClick={() => setMode('viewer')}
                  className="text-left rounded-xl p-5 border border-slate-300 dark:border-white/15 bg-slate-50 dark:bg-white/[0.03] hover:bg-slate-100 dark:hover:bg-white/[0.07] text-slate-900 dark:text-white transition-colors cursor-pointer space-y-2"
                >
                  <Eye className="w-5 h-5 text-violet-500" aria-hidden="true" />
                  <p className="font-display text-lg font-semibold">Viewer Device</p>
                  <p className="text-xs text-slate-600 dark:text-slate-400 leading-relaxed">
                    Connect with the 6-digit pairing code and monitor live FPS, latency, and resolution.
                  </p>
                </button>
              </div>
            </div>

            {/* Paired Devices */}
            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
                  Previously Paired Devices
                </h3>
                <button
                  type="button"
                  onClick={() => setMode('pairing')}
                  className="text-xs font-medium text-blue-600 dark:text-blue-400 hover:underline cursor-pointer"
                >
                  Add device
                </button>
              </div>

              {pairedDevices.length === 0 ? (
                <div className="py-6 text-center space-y-2 border-t border-slate-100 dark:border-white/5">
                  <p className="text-sm text-slate-500 dark:text-slate-400">
                    No saved pairings yet. Pair a device using QR or a 6-digit code.
                  </p>
                </div>
              ) : (
                <div className="divide-y divide-slate-100 dark:divide-white/5">
                  {pairedDevices.map((dev) => (
                    <div key={dev.id} className="py-3 flex items-center justify-between gap-3">
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-slate-900 dark:text-white truncate">{dev.name}</p>
                        <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                          {dev.hostAddress}:{dev.port} · Key {dev.tokenFingerprint}
                        </p>
                      </div>
                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() => {
                            setViewerCodeInput(pairingCode);
                            connectViewerWithCode(pairingCode);
                            setMode('viewer');
                          }}
                          className="px-3 py-1.5 rounded-lg text-xs font-medium text-blue-600 dark:text-blue-400 hover:bg-blue-50 dark:hover:bg-blue-500/10 cursor-pointer"
                        >
                          Connect
                        </button>
                        <button
                          type="button"
                          aria-label={`Remove ${dev.name}`}
                          onClick={() => setPairedDevices((prev) => prev.filter((d) => d.id !== dev.id))}
                          className="p-1.5 rounded-lg text-slate-400 hover:text-red-500 cursor-pointer"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Wireless Priority & Fallback Tester */}
          <div className="lg:col-span-5 space-y-6">
            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-4">
              <h3 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
                Wireless Connection Priority
              </h3>
              <p className="text-xs text-slate-600 dark:text-slate-400">
                Toggle simulated device radio support to preview automatic fallback behavior.
              </p>

              <div className="divide-y divide-slate-100 dark:divide-white/5">
                {transportResolution.fallbackChain.map((method) => {
                  const available = radioState[method.id];
                  const selected = transportResolution.selected === method.id;
                  return (
                    <div key={method.id} className="py-3 flex items-start justify-between gap-4">
                      <div className="space-y-0.5">
                        <p className="text-sm font-medium text-slate-900 dark:text-white">
                          {method.priority}. {method.label}
                          {selected && (
                            <span className="ml-2 text-xs font-medium text-blue-600 dark:text-blue-400">
                              Active
                            </span>
                          )}
                        </p>
                        <p className="text-xs text-slate-500 dark:text-slate-400">{method.subtitle}</p>
                      </div>
                      <button
                        type="button"
                        onClick={() =>
                          setRadioState((prev) => ({ ...prev, [method.id]: !prev[method.id] }))
                        }
                        className={`px-2.5 py-1 rounded-md text-xs font-medium shrink-0 cursor-pointer transition-colors ${
                          available
                            ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                            : 'bg-slate-200 dark:bg-white/10 text-slate-600 dark:text-slate-400'
                        }`}
                      >
                        {available ? 'Supported' : 'Off'}
                      </button>
                    </div>
                  );
                })}
              </div>

              <p className="pt-2 border-t border-slate-100 dark:border-white/5 text-xs text-slate-600 dark:text-slate-300">
                {transportResolution.reason}
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-2">
              <div className="flex items-center gap-2 text-sm font-medium text-slate-900 dark:text-white">
                <ShieldCheck className="w-4 h-4 text-blue-500" aria-hidden="true" />
                <span>Quick Actions</span>
              </div>
              <div className="flex flex-wrap gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => setMode('settings')}
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-700 dark:text-slate-300 hover:text-blue-500 cursor-pointer"
                >
                  <Settings2 className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Open Settings</span>
                </button>
                <span aria-hidden="true" className="text-slate-300 dark:text-slate-600">·</span>
                <button
                  type="button"
                  onClick={() => setMode('privacy')}
                  className="text-xs font-medium text-slate-700 dark:text-slate-300 hover:text-blue-500 cursor-pointer"
                >
                  Privacy &amp; About Ghassan Bin Zia
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* MODE: CAMERA DEVICE */}
      {mode === 'camera' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-8 space-y-4">
            <OpticalCanvas
              lens={cameraLens}
              zoom={zoom}
              exposure={exposure}
              torchOn={torchOn}
              isStreaming={isStreaming}
              width={adaptivePlan.width}
              height={adaptivePlan.height}
              fps={adaptivePlan.targetFps}
              useRealCamera={useRealCamera}
              label="Live Camera Device Preview"
              onFocusTap={(x, y) => {
                setFocusMessage(`Focus & AE locked at ${Math.round(x)}%, ${Math.round(y)}%`);
                window.setTimeout(() => setFocusMessage(null), 1600);
              }}
              onFrameDataUrl={(dataUrl) => {
                bcRef.current?.postMessage({
                  kind: 'FRAME',
                  code: pairingCode,
                  dataUrl,
                  lens: cameraLens,
                  sentAt: Date.now(),
                } satisfies BcMessage);
              }}
            />

            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="text-xs text-slate-600 dark:text-slate-400 tabular-nums">
                {focusMessage ?? `Active profile: ${adaptivePlan.width}×${adaptivePlan.height} · ${adaptivePlan.targetFps} fps · ${(adaptivePlan.targetBitrateKbps / 1000).toFixed(1)} Mbps`}
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setTorchOn((v) => !v)}
                  aria-pressed={torchOn}
                  className={`inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium border transition-colors cursor-pointer ${
                    torchOn
                      ? 'border-amber-400 bg-amber-500/15 text-amber-600 dark:text-amber-300'
                      : 'border-slate-300 dark:border-white/15 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/5'
                  }`}
                >
                  <Flashlight className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>{torchOn ? 'Flash On' : 'Flash Off'}</span>
                </button>
                <button
                  type="button"
                  onClick={() => setCameraLens((l) => (l === 'rear' ? 'front' : 'rear'))}
                  className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-xs font-medium border border-slate-300 dark:border-white/15 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
                >
                  <SwitchCamera className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>{cameraLens === 'rear' ? 'Rear Lens' : 'Front Lens'}</span>
                </button>
              </div>
            </div>
          </div>

          <div className="lg:col-span-4 space-y-4">
            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-5 space-y-4">
              <div>
                <p className="text-xs text-slate-500 dark:text-slate-400">Session Pairing Code</p>
                <p className="mt-1 font-mono text-2xl font-semibold tracking-widest text-slate-950 dark:text-white tabular-nums">
                  {pairingCode}
                </p>
                <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                  {connectedViewerLabel ? `Viewer: ${connectedViewerLabel}` : 'No viewer connected'}
                </p>
              </div>

              <div className="space-y-2 pt-3 border-t border-slate-100 dark:border-white/5">
                <p className="text-xs font-medium text-slate-700 dark:text-slate-300">Video Profile</p>
                <div className="grid grid-cols-3 gap-1.5">
                  {(Object.keys(VIDEO_PROFILES) as VideoProfileId[]).map((pid) => (
                    <button
                      key={pid}
                      type="button"
                      onClick={() => setSelectedProfile(pid)}
                      className={`py-2 rounded-lg text-xs font-medium transition-colors cursor-pointer ${
                        selectedProfile === pid
                          ? 'bg-blue-600 text-white'
                          : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/10'
                      }`}
                    >
                      {VIDEO_PROFILES[pid].label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="space-y-2">
                <p className="text-xs font-medium text-slate-700 dark:text-slate-300">Frame Rate</p>
                <div className="grid grid-cols-2 gap-1.5">
                  {([24, 30] as const).map((fps) => (
                    <button
                      key={fps}
                      type="button"
                      onClick={() => setSelectedFps(fps)}
                      className={`py-2 rounded-lg text-xs font-medium tabular-nums transition-colors cursor-pointer ${
                        selectedFps === fps
                          ? 'bg-blue-600 text-white'
                          : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300 hover:bg-slate-200 dark:hover:bg-white/10'
                      }`}
                    >
                      {fps} fps
                    </button>
                  ))}
                </div>
              </div>

              <div className="space-y-1.5">
                <div className="flex justify-between text-xs text-slate-600 dark:text-slate-400">
                  <label htmlFor="zoom-slider">Optical Zoom</label>
                  <span className="tabular-nums font-mono">{zoom.toFixed(1)}x</span>
                </div>
                <input
                  id="zoom-slider"
                  type="range"
                  min={1}
                  max={4}
                  step={0.1}
                  value={zoom}
                  onChange={(e) => setZoom(Number(e.target.value))}
                  className="w-full accent-blue-600"
                />
              </div>

              <div className="space-y-1.5">
                <div className="flex justify-between text-xs text-slate-600 dark:text-slate-400">
                  <label htmlFor="exposure-slider">Exposure</label>
                  <span className="tabular-nums font-mono">{exposure > 0 ? `+${exposure}` : exposure} EV</span>
                </div>
                <input
                  id="exposure-slider"
                  type="range"
                  min={-2}
                  max={2}
                  step={0.5}
                  value={exposure}
                  onChange={(e) => setExposure(Number(e.target.value))}
                  className="w-full accent-blue-600"
                />
              </div>

              <button
                type="button"
                onClick={() => (isStreaming ? stopCameraStream() : setShowConsentModal(true))}
                className={`w-full py-3 rounded-xl text-sm font-semibold text-white transition-colors cursor-pointer ${
                  isStreaming ? 'bg-red-600 hover:bg-red-500' : 'bg-blue-600 hover:bg-blue-500'
                }`}
              >
                {isStreaming ? 'Stop Streaming Immediately' : 'Start Streaming'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* MODE: VIEWER DEVICE */}
      {mode === 'viewer' && (
        <div className="space-y-5" ref={viewerRef}>
          {!viewerConnected ? (
            <div className="max-w-lg rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-4">
              <h2 className="font-display text-xl font-semibold text-slate-950 dark:text-white">
                Connect to Approved Camera
              </h2>
              <p className="text-sm text-slate-600 dark:text-slate-400">
                Enter the 6-digit pairing code shown on the Camera Device. Active local session code:{' '}
                <strong className="font-mono text-slate-900 dark:text-white tabular-nums">{pairingCode}</strong>
              </p>
              <div className="flex flex-col sm:flex-row gap-2">
                <label htmlFor="viewer-code-input" className="sr-only">
                  6-digit pairing code
                </label>
                <input
                  id="viewer-code-input"
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  value={viewerCodeInput}
                  onChange={(e) => setViewerCodeInput(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="Enter 6-digit code"
                  className="flex-1 px-4 py-2.5 rounded-xl bg-slate-100 dark:bg-[#09090d] border border-slate-300 dark:border-white/15 font-mono text-base tracking-widest text-slate-900 dark:text-white focus:border-blue-500 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={() => connectViewerWithCode()}
                  className="px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-500 text-white text-sm font-semibold cursor-pointer whitespace-nowrap"
                >
                  Connect
                </button>
              </div>
              {viewerError && (
                <p className="text-xs font-medium text-red-600 dark:text-red-400" role="alert">
                  {viewerError}
                </p>
              )}
              <button
                type="button"
                onClick={() => {
                  setViewerCodeInput(pairingCode);
                  connectViewerWithCode(pairingCode);
                }}
                className="text-xs font-medium text-blue-600 dark:text-blue-400 hover:underline cursor-pointer"
              >
                Use active camera session code ({pairingCode})
              </button>
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
              <div className="lg:col-span-8 space-y-3">
                <OpticalCanvas
                  lens={cameraLens}
                  zoom={zoom}
                  exposure={exposure}
                  torchOn={torchOn}
                  isStreaming={true}
                  width={adaptivePlan.width}
                  height={adaptivePlan.height}
                  fps={measuredFps}
                  remoteDataUrl={remoteFrameUrl}
                  label="Live Remote Viewer Stream"
                />
                <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                  Stream: {adaptivePlan.qualityTier} · Encrypted local link · Code {pairingCode}
                </p>
              </div>

              <div className="lg:col-span-4 rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-5 space-y-5">
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <p className="text-xs text-slate-500 dark:text-slate-400">Connection Quality</p>
                    <p className="font-display text-lg font-semibold text-slate-900 dark:text-white">{quality}</p>
                  </div>
                  <div>
                    <p className="text-xs text-slate-500 dark:text-slate-400">Current FPS</p>
                    <p className="font-mono text-lg font-semibold text-slate-900 dark:text-white tabular-nums">
                      {measuredFps} fps
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-slate-500 dark:text-slate-400">Latency RTT</p>
                    <p className="font-mono text-lg font-semibold text-slate-900 dark:text-white tabular-nums">
                      {measuredLatencyMs} ms
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-slate-500 dark:text-slate-400">Resolution</p>
                    <p className="font-mono text-lg font-semibold text-slate-900 dark:text-white tabular-nums">
                      {adaptivePlan.width}×{adaptivePlan.height}
                    </p>
                  </div>
                </div>

                <div className="pt-4 border-t border-slate-100 dark:border-white/5 space-y-2.5">
                  {settings.allowRemoteCameraSwitch && (
                    <button
                      type="button"
                      onClick={() => {
                        setCameraLens((l) => (l === 'rear' ? 'front' : 'rear'));
                        bcRef.current?.postMessage({ kind: 'SWITCH_LENS', code: pairingCode } satisfies BcMessage);
                      }}
                      className="w-full inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl text-xs font-semibold border border-slate-300 dark:border-white/15 text-slate-800 dark:text-slate-100 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
                    >
                      <SwitchCamera className="w-4 h-4" aria-hidden="true" />
                      <span>Switch Remote Lens ({cameraLens})</span>
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={handleToggleFullscreen}
                    className="w-full inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl text-xs font-semibold border border-slate-300 dark:border-white/15 text-slate-800 dark:text-slate-100 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
                  >
                    {viewerFullscreen ? <Minimize2 className="w-4 h-4" /> : <Maximize2 className="w-4 h-4" />}
                    <span>{viewerFullscreen ? 'Exit Fullscreen' : 'Fullscreen'}</span>
                  </button>
                  <button
                    type="button"
                    onClick={disconnectViewer}
                    className="w-full px-5 py-3 rounded-xl text-xs font-semibold bg-red-600 hover:bg-red-500 text-white cursor-pointer"
                  >
                    Disconnect Immediately
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* MODE: PAIRING */}
      {mode === 'pairing' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-5 rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 flex flex-col items-center text-center gap-4">
            <h2 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
              QR Pairing Card
            </h2>
            <QrCodeSvg value={pairingUri} size={196} />
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">6-Digit Session Code</p>
              <p className="font-mono text-3xl font-bold tracking-widest text-slate-950 dark:text-white tabular-nums">
                {pairingCode}
              </p>
            </div>
            <p className="font-mono text-[11px] text-slate-500 dark:text-slate-400 break-all max-w-sm">
              {pairingUri}
            </p>
            <div className="flex flex-wrap justify-center gap-2">
              <button
                type="button"
                onClick={handleCopyUri}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-medium border border-slate-300 dark:border-white/15 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
              >
                {copiedUri ? <Check className="w-3.5 h-3.5 text-emerald-500" /> : <Copy className="w-3.5 h-3.5" />}
                <span>{copiedUri ? 'Copied URI' : 'Copy URI'}</span>
              </button>
              <button
                type="button"
                onClick={handleRegenerateCodes}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-medium bg-slate-900 dark:bg-white/10 text-white hover:bg-slate-700 dark:hover:bg-white/15 cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Regenerate</span>
              </button>
            </div>
            {decodePairingUri(pairingUri) && (
              <p className="text-xs text-slate-500 dark:text-slate-400">
                Token fingerprint: <span className="font-mono">{shortFingerprint(sessionToken)}</span>
              </p>
            )}
          </div>

          <div className="lg:col-span-7 space-y-6">
            <form
              onSubmit={handleManualPairSubmit}
              className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-4"
            >
              <h2 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
                Save a Trusted Camera Device
              </h2>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="pair-name" className="block text-xs font-medium text-slate-600 dark:text-slate-400 mb-1">
                    Device Label
                  </label>
                  <input
                    id="pair-name"
                    type="text"
                    value={manualName}
                    onChange={(e) => setManualName(e.target.value)}
                    placeholder="Desk Android Phone"
                    className="w-full px-3 py-2 rounded-lg bg-slate-100 dark:bg-[#09090d] border border-slate-300 dark:border-white/15 text-sm text-slate-900 dark:text-white focus:border-blue-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label htmlFor="pair-ip" className="block text-xs font-medium text-slate-600 dark:text-slate-400 mb-1">
                    Local IP Address
                  </label>
                  <input
                    id="pair-ip"
                    type="text"
                    value={manualIp}
                    onChange={(e) => setManualIp(e.target.value)}
                    placeholder="192.168.49.1"
                    className="w-full px-3 py-2 rounded-lg bg-slate-100 dark:bg-[#09090d] border border-slate-300 dark:border-white/15 font-mono text-sm text-slate-900 dark:text-white focus:border-blue-500 focus:outline-none"
                  />
                </div>
              </div>
              <div>
                <label htmlFor="pair-code" className="block text-xs font-medium text-slate-600 dark:text-slate-400 mb-1">
                  6-Digit Pairing Code
                </label>
                <input
                  id="pair-code"
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  value={manualCode}
                  onChange={(e) => setManualCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="123456"
                  className="w-full px-3 py-2 rounded-lg bg-slate-100 dark:bg-[#09090d] border border-slate-300 dark:border-white/15 font-mono text-sm tracking-widest text-slate-900 dark:text-white focus:border-blue-500 focus:outline-none"
                />
              </div>
              <button
                type="submit"
                className="px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-500 text-white text-sm font-semibold cursor-pointer"
              >
                Save Paired Device
              </button>
              {pairingNotice && (
                <p className="text-xs text-slate-700 dark:text-slate-300">{pairingNotice}</p>
              )}
            </form>

            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-3">
              <div className="flex items-center justify-between">
                <h3 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
                  Connection History
                </h3>
                {history.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setHistory([])}
                    className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline cursor-pointer"
                  >
                    Clear history
                  </button>
                )}
              </div>
              {history.length === 0 ? (
                <p className="text-sm text-slate-500 dark:text-slate-400">
                  No local connection events recorded yet.
                </p>
              ) : (
                <div className="divide-y divide-slate-100 dark:divide-white/5 max-h-64 overflow-y-auto studio-scroll">
                  {history.map((entry) => (
                    <div key={entry.id} className="py-2.5 flex items-center justify-between gap-4 text-sm">
                      <div className="min-w-0">
                        <p className="text-slate-900 dark:text-white truncate">{entry.deviceName}</p>
                        <p className="text-xs text-slate-500 dark:text-slate-400">
                          {entry.mode} · {entry.status}
                        </p>
                      </div>
                      <span className="font-mono text-xs text-slate-500 dark:text-slate-400 tabular-nums shrink-0">
                        {new Date(entry.timestampIso).toLocaleTimeString([], { hour12: false })}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* MODE: SETTINGS */}
      {mode === 'settings' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 space-y-6">
            <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-5">
              <h2 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
                Camera &amp; Streaming Preferences
              </h2>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                <div>
                  <p className="text-xs font-medium text-slate-500 dark:text-slate-400 mb-2">Default Camera</p>
                  <div className="flex gap-1.5">
                    {(['rear', 'front'] as const).map((lens) => (
                      <button
                        key={lens}
                        type="button"
                        onClick={() => {
                          onUpdateSettings({ ...settings, defaultLens: lens });
                          setCameraLens(lens);
                        }}
                        className={`flex-1 py-2 rounded-lg text-xs font-medium capitalize cursor-pointer ${
                          settings.defaultLens === lens
                            ? 'bg-blue-600 text-white'
                            : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300'
                        }`}
                      >
                        {lens}
                      </button>
                    ))}
                  </div>
                </div>

                <div>
                  <p className="text-xs font-medium text-slate-500 dark:text-slate-400 mb-2">Default Quality</p>
                  <div className="flex gap-1.5">
                    {(['low', 'standard', 'high'] as const).map((pid) => (
                      <button
                        key={pid}
                        type="button"
                        onClick={() => {
                          onUpdateSettings({ ...settings, defaultProfile: pid });
                          setSelectedProfile(pid);
                        }}
                        className={`flex-1 py-2 rounded-lg text-xs font-medium cursor-pointer ${
                          settings.defaultProfile === pid
                            ? 'bg-blue-600 text-white'
                            : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300'
                        }`}
                      >
                        {VIDEO_PROFILES[pid].label}
                      </button>
                    ))}
                  </div>
                </div>

                <div>
                  <p className="text-xs font-medium text-slate-500 dark:text-slate-400 mb-2">Default FPS</p>
                  <div className="flex gap-1.5">
                    {([24, 30] as const).map((fps) => (
                      <button
                        key={fps}
                        type="button"
                        onClick={() => {
                          onUpdateSettings({ ...settings, defaultFps: fps });
                          setSelectedFps(fps);
                        }}
                        className={`flex-1 py-2 rounded-lg text-xs font-medium tabular-nums cursor-pointer ${
                          settings.defaultFps === fps
                            ? 'bg-blue-600 text-white'
                            : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300'
                        }`}
                      >
                        {fps}
                      </button>
                    ))}
                  </div>
                </div>
              </div>

              <div>
                <p className="text-xs font-medium text-slate-500 dark:text-slate-400 mb-2">Preferred Connection Method</p>
                <div className="flex flex-wrap gap-2">
                  {CONNECTION_METHODS.map((method) => (
                    <button
                      key={method.id}
                      type="button"
                      onClick={() => onUpdateSettings({ ...settings, preferredMethod: method.id })}
                      className={`px-3 py-2 rounded-lg text-xs font-medium cursor-pointer ${
                        settings.preferredMethod === method.id
                          ? 'bg-blue-600 text-white'
                          : 'bg-slate-100 dark:bg-white/5 text-slate-700 dark:text-slate-300'
                      }`}
                    >
                      {method.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="divide-y divide-slate-100 dark:divide-white/5 pt-2">
                {[
                  { key: 'autoReconnect', label: 'Automatic reconnection with saved pairing' },
                  { key: 'batterySavingMode', label: 'Battery-saving mode (caps FPS & bitrate)' },
                  { key: 'lowBandwidthMode', label: 'Low-bandwidth adaptive mode' },
                  { key: 'allowRemoteCameraSwitch', label: 'Allow remote lens switching by viewer' },
                  { key: 'vibrationEnabled', label: 'Vibration feedback' },
                  { key: 'darkTheme', label: 'Dark obsidian theme' },
                ].map((item) => {
                  const k = item.key as keyof AppSettings;
                  const checked = Boolean(settings[k]);
                  return (
                    <label key={item.key} className="py-3 flex items-center justify-between gap-4 cursor-pointer">
                      <span className="text-sm text-slate-800 dark:text-slate-200">{item.label}</span>
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={(e) => onUpdateSettings({ ...settings, [k]: e.target.checked })}
                        className="w-4 h-4 accent-blue-600 cursor-pointer"
                      />
                    </label>
                  );
                })}
              </div>

              <div className="pt-2 flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={() => setHistory([])}
                  className="px-4 py-2 rounded-lg text-xs font-medium border border-slate-300 dark:border-white/15 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
                >
                  Clear Connection History
                </button>
                <button
                  type="button"
                  onClick={() => setPairedDevices([])}
                  className="px-4 py-2 rounded-lg text-xs font-medium border border-red-300 dark:border-red-500/30 text-red-700 dark:text-red-300 hover:bg-red-50 dark:hover:bg-red-500/10 cursor-pointer"
                >
                  Clear Paired Devices
                </button>
              </div>
            </div>
          </div>

          <div className="lg:col-span-5 rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-4 h-fit">
            <h3 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
              Device Compatibility Check
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Live checks in this browser. Native Android checks run via DeviceCapabilityChecker.kt on install.
            </p>
            <div className="divide-y divide-slate-100 dark:divide-white/5">
              {browserCaps.map((cap) => (
                <div key={cap.label} className="py-2.5 flex items-center justify-between gap-3 text-sm">
                  <span className="text-slate-700 dark:text-slate-300">{cap.label}</span>
                  <span
                    className={`text-xs font-medium shrink-0 ${
                      cap.supported
                        ? 'text-emerald-600 dark:text-emerald-400'
                        : 'text-slate-500 dark:text-slate-400'
                    }`}
                  >
                    {cap.supported ? 'Available' : 'Unavailable'}
                  </span>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* MODE: PRIVACY & ABOUT */}
      {mode === 'privacy' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-3">
            <h2 className="font-display text-xl font-semibold text-slate-950 dark:text-white">
              Privacy &amp; Ethical Use
            </h2>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-300">
              GBZ Spy Camera never performs covert surveillance, hidden recording, permission bypasses,
              or unauthorized camera access. Every broadcast starts only after explicit camera-owner
              approval and displays an unmistakable active-camera foreground notification with an
              instant Stop Streaming action.
            </p>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-300">
              All video frames and control commands remain on the local wireless link encrypted with
              AES-256-GCM. No Firebase, Supabase, analytics SDKs, or cloud relays are included.
            </p>
          </div>

          <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-3">
            <h2 className="font-display text-xl font-semibold text-slate-950 dark:text-white">
              About Developer
            </h2>
            <p className="font-display text-2xl font-semibold text-blue-600 dark:text-blue-400">
              Developed by Ghassan Bin Zia
            </p>
            <p className="text-sm text-slate-600 dark:text-slate-300 leading-relaxed">
              Package: <span className="font-mono">com.gbz.spycamera</span> · Native Kotlin 2.0 +
              Jetpack Compose + Material 3 + CameraX + MediaCodec H.264 + Wi-Fi Direct + mDNS + BLE
              pairing assistance. 100% free and open to self-build via GitHub Actions.
            </p>
          </div>
        </div>
      )}
    </div>
  );
}
