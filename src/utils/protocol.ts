export type AppMode = 'dashboard' | 'camera' | 'viewer' | 'pairing' | 'settings' | 'privacy' | 'about';
export type VideoProfileId = 'low' | 'standard' | 'high';
export type ConnectionMethodId = 'wifi_direct' | 'local_wifi' | 'ble_assist';
export type CameraLensId = 'rear' | 'front';
export type ConnectionQuality = 'Excellent' | 'Good' | 'Fair' | 'Poor' | 'Offline';

export interface VideoProfileSpec {
  id: VideoProfileId;
  label: string;
  width: number;
  height: number;
  defaultFps: 24 | 30;
  bitrateKbps: number;
  summary: string;
}

export interface ConnectionMethodSpec {
  id: ConnectionMethodId;
  priority: number;
  label: string;
  subtitle: string;
  fallbackNote: string;
}

export interface AppSettings {
  defaultLens: CameraLensId;
  defaultProfile: VideoProfileId;
  defaultFps: 24 | 30;
  preferredMethod: ConnectionMethodId;
  autoReconnect: boolean;
  batterySavingMode: boolean;
  lowBandwidthMode: boolean;
  allowRemoteCameraSwitch: boolean;
  vibrationEnabled: boolean;
  darkTheme: boolean;
}

export interface PairedDevice {
  id: string;
  name: string;
  hostAddress: string;
  port: number;
  transport: ConnectionMethodId;
  tokenFingerprint: string;
  lastConnectedIso: string;
}

export interface ConnectionHistoryEntry {
  id: string;
  deviceName: string;
  mode: 'Camera' | 'Viewer';
  transport: ConnectionMethodId;
  status: 'Connected' | 'Disconnected' | 'Denied' | 'Paired';
  timestampIso: string;
}

export interface PairingPayload {
  host: string;
  port: number;
  code: string;
  token: string;
  name: string;
  transport: ConnectionMethodId;
}

export interface AdaptiveStreamPlan {
  width: number;
  height: number;
  targetFps: number;
  targetBitrateKbps: number;
  qualityTier: string;
}

export const VIDEO_PROFILES: Record<VideoProfileId, VideoProfileSpec> = {
  low: {
    id: 'low',
    label: 'Low',
    width: 640,
    height: 480,
    defaultFps: 24,
    bitrateKbps: 900,
    summary: '640×480 · 24 fps · 0.9 Mbps',
  },
  standard: {
    id: 'standard',
    label: 'Standard',
    width: 1280,
    height: 720,
    defaultFps: 30,
    bitrateKbps: 2400,
    summary: '1280×720 · 30 fps · 2.4 Mbps',
  },
  high: {
    id: 'high',
    label: 'High',
    width: 1920,
    height: 1080,
    defaultFps: 30,
    bitrateKbps: 4800,
    summary: '1920×1080 · 30 fps · 4.8 Mbps',
  },
};

export const CONNECTION_METHODS: ConnectionMethodSpec[] = [
  {
    id: 'wifi_direct',
    priority: 1,
    label: 'Wi-Fi Direct',
    subtitle: 'Direct peer-to-peer link without a router or internet.',
    fallbackNote: 'If unsupported by the OEM radio, fall back to Local Wi-Fi / Hotspot.',
  },
  {
    id: 'local_wifi',
    priority: 2,
    label: 'Local Wi-Fi / Hotspot',
    subtitle: 'mDNS discovery (_gbzspy._tcp.) on a shared router or hotspot.',
    fallbackNote: 'If isolated on a guest VLAN, enter the camera IP directly or pair via QR.',
  },
  {
    id: 'ble_assist',
    priority: 3,
    label: 'BLE Assisted',
    subtitle: 'Low-power discovery and pairing metadata handshake only.',
    fallbackNote: 'Video streams always travel over Wi-Fi Direct or Local Wi-Fi, never Bluetooth.',
  },
];

export const DEFAULT_SETTINGS: AppSettings = {
  defaultLens: 'rear',
  defaultProfile: 'standard',
  defaultFps: 30,
  preferredMethod: 'wifi_direct',
  autoReconnect: true,
  batterySavingMode: false,
  lowBandwidthMode: false,
  allowRemoteCameraSwitch: true,
  vibrationEnabled: true,
  darkTheme: true,
};

export function generatePairingCode(): string {
  const arr = new Uint32Array(1);
  if (typeof globalThis.crypto !== 'undefined' && globalThis.crypto.getRandomValues) {
    globalThis.crypto.getRandomValues(arr);
  } else {
    arr[0] = Math.floor(Math.random() * 0xffffffff);
  }
  return String((arr[0] % 900000) + 100000);
}

export function generateSessionToken(): string {
  const bytes = new Uint8Array(18);
  if (typeof globalThis.crypto !== 'undefined' && globalThis.crypto.getRandomValues) {
    globalThis.crypto.getRandomValues(bytes);
  } else {
    for (let i = 0; i < bytes.length; i++) bytes[i] = Math.floor(Math.random() * 256);
  }
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

export function shortFingerprint(token: string): string {
  let hash = 2166136261;
  for (let i = 0; i < token.length; i++) {
    hash ^= token.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return (hash >>> 0).toString(16).toUpperCase().padStart(8, '0');
}

export function isValidPairingCode(code: string): boolean {
  return /^\d{6}$/.test(code.trim());
}

export function encodePairingUri(payload: PairingPayload): string {
  const params = new URLSearchParams({
    host: payload.host,
    port: String(payload.port),
    code: payload.code,
    token: payload.token,
    name: payload.name,
    transport: payload.transport,
  });
  return `gbzspy://pair?${params.toString()}`;
}

export function decodePairingUri(raw: string): PairingPayload | null {
  try {
    const url = new URL(raw.trim());
    if (url.protocol !== 'gbzspy:' || url.hostname !== 'pair') return null;
    const host = url.searchParams.get('host')?.trim() ?? '';
    const code = url.searchParams.get('code')?.trim() ?? '';
    const token = url.searchParams.get('token')?.trim() ?? '';
    const portNum = Number(url.searchParams.get('port') ?? '45880');
    const name = url.searchParams.get('name')?.trim() || 'GBZ Camera';
    const rawTransport = url.searchParams.get('transport') ?? 'wifi_direct';
    if (!host || !isValidPairingCode(code) || token.length < 16) return null;
    if (!Number.isInteger(portNum) || portNum < 1024 || portNum > 65535) return null;
    const transport: ConnectionMethodId =
      rawTransport === 'local_wifi' || rawTransport === 'ble_assist' ? rawTransport : 'wifi_direct';
    return { host, port: portNum, code, token, name, transport };
  } catch {
    return null;
  }
}

export function computeAdaptivePlan(
  profileId: VideoProfileId,
  requestedFps: 24 | 30,
  options: {
    batterySavingMode: boolean;
    lowBandwidthMode: boolean;
    measuredLatencyMs?: number;
  }
): AdaptiveStreamPlan {
  const spec = VIDEO_PROFILES[profileId];
  let width = spec.width;
  let height = spec.height;
  let targetFps: number = requestedFps;
  let targetBitrateKbps = spec.bitrateKbps;

  if (options.batterySavingMode) {
    targetFps = Math.min(targetFps, 24);
    targetBitrateKbps = Math.round(targetBitrateKbps * 0.7);
  }
  if (options.lowBandwidthMode) {
    if (profileId === 'high') {
      width = 1280;
      height = 720;
    }
    targetFps = Math.min(targetFps, 24);
    targetBitrateKbps = Math.round(targetBitrateKbps * 0.65);
  }

  const latency = options.measuredLatencyMs ?? 0;
  if (latency > 140) {
    width = 640;
    height = 480;
    targetFps = 18;
    targetBitrateKbps = Math.min(targetBitrateKbps, 750);
  } else if (latency > 90) {
    targetBitrateKbps = Math.round(targetBitrateKbps * 0.78);
    targetFps = Math.min(targetFps, 24);
  }

  targetBitrateKbps = Math.max(350, targetBitrateKbps);
  const qualityTier =
    width >= 1920 ? '1080p Adaptive' : width >= 1280 ? '720p Adaptive' : '480p Resilient';

  return { width, height, targetFps, targetBitrateKbps, qualityTier };
}

export function classifyConnectionQuality(
  connected: boolean,
  latencyMs: number,
  fps: number
): ConnectionQuality {
  if (!connected) return 'Offline';
  if (latencyMs > 0 && latencyMs <= 45 && fps >= 22) return 'Excellent';
  if (latencyMs > 0 && latencyMs <= 95 && fps >= 16) return 'Good';
  if (latencyMs > 0 && latencyMs <= 180) return 'Fair';
  return 'Poor';
}

export function resolveTransportOrder(
  preferred: ConnectionMethodId,
  availability: Record<ConnectionMethodId, boolean>
): { selected: ConnectionMethodId | null; fallbackChain: ConnectionMethodSpec[]; reason: string } {
  const ordered = [
    ...CONNECTION_METHODS.filter((m) => m.id === preferred),
    ...CONNECTION_METHODS.filter((m) => m.id !== preferred),
  ];
  const selectedSpec = ordered.find((m) => availability[m.id]);
  if (!selectedSpec) {
    return {
      selected: null,
      fallbackChain: ordered,
      reason: 'No supported local wireless radio is enabled. Enable Wi-Fi or Hotspot and retry.',
    };
  }
  const preferredSpec = CONNECTION_METHODS.find((m) => m.id === preferred)!;
  const reason =
    selectedSpec.id === preferred
      ? `Using preferred transport: ${selectedSpec.label}.`
      : `${preferredSpec.label} is unavailable. Falling back to ${selectedSpec.label}.`;
  return { selected: selectedSpec.id, fallbackChain: ordered, reason };
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}
