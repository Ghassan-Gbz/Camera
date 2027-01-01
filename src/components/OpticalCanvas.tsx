import { useEffect, useRef, useState } from 'react';
import { CameraLensId } from '../utils/protocol';

interface OpticalCanvasProps {
  lens: CameraLensId;
  zoom: number;
  exposure: number;
  torchOn: boolean;
  isStreaming: boolean;
  width: number;
  height: number;
  fps: number;
  label?: string;
  onFocusTap?: (xPct: number, yPct: number) => void;
  onFrameDataUrl?: (dataUrl: string) => void;
  useRealCamera?: boolean;
  remoteDataUrl?: string | null;
}

/**
 * Renders either the live approved hardware camera (<video>) or a crisp procedural
 * optical viewfinder canvas fallback when no physical camera is available.
 * Also supports publishing compressed frames for cross-tab BroadcastChannel viewing.
 */
export function OpticalCanvas({
  lens,
  zoom,
  exposure,
  torchOn,
  isStreaming,
  width,
  height,
  fps,
  label = 'Camera Preview',
  onFocusTap,
  onFrameDataUrl,
  useRealCamera = false,
  remoteDataUrl = null,
}: OpticalCanvasProps) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const [hasRealFeed, setHasRealFeed] = useState(false);
  const [focusReticle, setFocusReticle] = useState<{ x: number; y: number } | null>(null);

  const propsRef = useRef({ lens, zoom, exposure, torchOn, isStreaming, width, height, fps, onFrameDataUrl });
  propsRef.current = { lens, zoom, exposure, torchOn, isStreaming, width, height, fps, onFrameDataUrl };

  useEffect(() => {
    if (!useRealCamera || remoteDataUrl !== null) {
      setHasRealFeed(false);
      return;
    }
    let activeStream: MediaStream | null = null;
    let cancelled = false;

    const startCamera = async () => {
      if (!navigator.mediaDevices?.getUserMedia) {
        setHasRealFeed(false);
        return;
      }
      try {
        activeStream = await navigator.mediaDevices.getUserMedia({
          video: {
            facingMode: lens === 'front' ? 'user' : 'environment',
            width: { ideal: width },
            height: { ideal: height },
          },
          audio: false,
        });
        if (cancelled) {
          activeStream.getTracks().forEach((t) => t.stop());
          return;
        }
        if (videoRef.current) {
          videoRef.current.srcObject = activeStream;
          await videoRef.current.play().catch(() => undefined);
          setHasRealFeed(true);
        }
      } catch {
        setHasRealFeed(false);
      }
    };

    startCamera();
    return () => {
      cancelled = true;
      if (activeStream) activeStream.getTracks().forEach((t) => t.stop());
    };
  }, [useRealCamera, lens, width, height, remoteDataUrl]);

  // Procedural optical fallback canvas loop + BroadcastChannel frame sampling
  useEffect(() => {
    if (remoteDataUrl !== null) return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let rafId = 0;
    let lastSend = 0;
    let frameIndex = 0;

    const render = (now: number) => {
      const p = propsRef.current;
      frameIndex++;
      const cw = canvas.width;
      const ch = canvas.height;

      if (hasRealFeed && videoRef.current && videoRef.current.readyState >= 2) {
        ctx.save();
        const scale = p.zoom;
        const brightness = 1 + p.exposure * 0.14;
        ctx.filter = `brightness(${brightness.toFixed(2)})`;
        const dw = cw * scale;
        const dh = ch * scale;
        const dx = (cw - dw) / 2;
        const dy = (ch - dh) / 2;
        if (p.lens === 'front') {
          ctx.translate(cw, 0);
          ctx.scale(-1, 1);
        }
        ctx.drawImage(videoRef.current, dx, dy, dw, dh);
        ctx.restore();
      } else {
        // Architectural dark studio viewfinder simulation
        const t = now * 0.0007;
        const isFront = p.lens === 'front';
        const baseLum = Math.max(0.7, Math.min(1.45, 1 + p.exposure * 0.15 + (p.torchOn ? 0.18 : 0)));

        const bg = ctx.createRadialGradient(
          cw * (0.5 + Math.sin(t) * 0.08),
          ch * (0.45 + Math.cos(t * 0.8) * 0.06),
          cw * 0.05,
          cw * 0.5,
          ch * 0.5,
          cw * 0.65 * (1 / Math.max(1, p.zoom * 0.55))
        );
        if (isFront) {
          bg.addColorStop(0, `rgba(96, 125, 210, ${(0.34 * baseLum).toFixed(2)})`);
          bg.addColorStop(0.55, `rgba(34, 30, 56, ${(0.95).toFixed(2)})`);
          bg.addColorStop(1, '#08090f');
        } else {
          bg.addColorStop(0, `rgba(59, 130, 246, ${(0.30 * baseLum).toFixed(2)})`);
          bg.addColorStop(0.45, `rgba(22, 31, 52, 0.96)`);
          bg.addColorStop(1, '#07080d');
        }
        ctx.fillStyle = bg;
        ctx.fillRect(0, 0, cw, ch);

        // Scaled architectural grid lines reflecting optical zoom
        ctx.save();
        ctx.translate(cw / 2, ch / 2);
        ctx.scale(p.zoom, p.zoom);
        ctx.strokeStyle = 'rgba(148, 163, 184, 0.12)';
        ctx.lineWidth = 1 / p.zoom;
        const step = 48;
        for (let x = -cw; x <= cw; x += step) {
          ctx.beginPath();
          ctx.moveTo(x, -ch);
          ctx.lineTo(x, ch);
          ctx.stroke();
        }
        for (let y = -ch; y <= ch; y += step) {
          ctx.beginPath();
          ctx.moveTo(-cw, y);
          ctx.lineTo(cw, y);
          ctx.stroke();
        }

        // Optical reference geometry (subtle moving horizon & focus rings)
        ctx.strokeStyle = p.torchOn ? 'rgba(253, 224, 71, 0.45)' : 'rgba(96, 165, 250, 0.35)';
        ctx.lineWidth = 1.4 / p.zoom;
        ctx.beginPath();
        ctx.arc(Math.sin(t * 1.1) * 26, Math.cos(t * 0.9) * 16, 46, 0, Math.PI * 2);
        ctx.stroke();

        ctx.strokeStyle = 'rgba(139, 92, 246, 0.35)';
        ctx.beginPath();
        ctx.arc(Math.sin(t * 1.1) * 26, Math.cos(t * 0.9) * 16, 22, 0, Math.PI * 2);
        ctx.stroke();
        ctx.restore();

        // Corner framing brackets
        ctx.strokeStyle = 'rgba(226, 232, 240, 0.42)';
        ctx.lineWidth = 2;
        const m = 22;
        const len = 20;
        const corners = [
          [m, m, 1, 1],
          [cw - m, m, -1, 1],
          [m, ch - m, 1, -1],
          [cw - m, ch - m, -1, -1],
        ];
        for (const [x, y, sx, sy] of corners) {
          ctx.beginPath();
          ctx.moveTo(x, y + sy * len);
          ctx.lineTo(x, y);
          ctx.lineTo(x + sx * len, y);
          ctx.stroke();
        }

        // Clean technical overlay inside optical feed
        ctx.fillStyle = 'rgba(226, 232, 240, 0.78)';
        ctx.font = '500 12px "JetBrains Mono", monospace';
        const stamp = new Date().toLocaleTimeString([], { hour12: false });
        ctx.fillText(
          `${isFront ? 'FRONT LENS' : 'REAR LENS'} · ${p.width}×${p.height} · ${p.zoom.toFixed(1)}x`,
          28,
          ch - 26
        );
        ctx.fillText(`${stamp} · F#${String(frameIndex % 1000).padStart(3, '0')}`, cw - 155, ch - 26);

        if (p.torchOn) {
          const glow = ctx.createRadialGradient(cw * 0.85, ch * 0.14, 4, cw * 0.85, ch * 0.14, 140);
          glow.addColorStop(0, 'rgba(255, 250, 210, 0.28)');
          glow.addColorStop(1, 'rgba(255, 250, 210, 0)');
          ctx.fillStyle = glow;
          ctx.fillRect(0, 0, cw, ch);
        }
      }

      if (p.isStreaming && p.onFrameDataUrl && now - lastSend > 180) {
        lastSend = now;
        try {
          p.onFrameDataUrl(canvas.toDataURL('image/jpeg', 0.55));
        } catch {
          // canvas tainted or unavailable
        }
      }

      rafId = requestAnimationFrame(render);
    };

    rafId = requestAnimationFrame(render);
    return () => cancelAnimationFrame(rafId);
  }, [hasRealFeed, remoteDataUrl]);

  const handleTap = (e: React.MouseEvent<HTMLDivElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const x = ((e.clientX - rect.left) / rect.width) * 100;
    const y = ((e.clientY - rect.top) / rect.height) * 100;
    setFocusReticle({ x, y });
    onFocusTap?.(x, y);
    window.setTimeout(() => setFocusReticle(null), 900);
  };

  return (
    <div
      onClick={handleTap}
      className="relative w-full aspect-video rounded-2xl overflow-hidden bg-black border border-slate-300 dark:border-white/10 select-none cursor-crosshair"
      data-testid="optical-preview"
    >
      <video ref={videoRef} muted playsInline className="hidden" />
      {remoteDataUrl ? (
        <img
          src={remoteDataUrl}
          alt={label}
          className="w-full h-full object-cover"
        />
      ) : (
        <canvas
          ref={canvasRef}
          width={640}
          height={360}
          aria-label={label}
          className="w-full h-full object-cover"
        />
      )}

      {isStreaming && (
        <div className="absolute top-3 left-1/2 -translate-x-1/2 inline-flex items-center gap-2 px-3 py-1 rounded-md bg-red-600/95 text-white text-[11px] font-semibold tracking-wide shadow-sm">
          <span className="w-2 h-2 rounded-full bg-white animate-pulse" aria-hidden="true" />
          <span>CAMERA ACTIVE</span>
        </div>
      )}

      {hasRealFeed && (
        <div className="absolute top-3 right-3 px-2.5 py-1 rounded-md bg-black/65 text-slate-100 text-[11px] font-medium">
          Live Hardware Camera
        </div>
      )}

      {focusReticle && (
        <div
          aria-hidden="true"
          className="pointer-events-none absolute w-12 h-12 -ml-6 -mt-6 rounded-lg border border-blue-400 transition-transform duration-150"
          style={{ left: `${focusReticle.x}%`, top: `${focusReticle.y}%` }}
        />
      )}
    </div>
  );
}
