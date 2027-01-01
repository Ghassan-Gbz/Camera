import { ArrowRight, Download, Lock, Radio, Smartphone, Video } from 'lucide-react';
import { formatBytes } from '../utils/protocol';

interface OverviewSectionProps {
  fileCount: number;
  zipBytes: number;
  onOpenLab: () => void;
  onOpenFiles: () => void;
  onDownloadZip: () => void;
}

const APP_ICON_URL = '/src/assets/images/gbz_app_icon_1798826452558.jpg';
const HERO_DEVICES_URL = '/src/assets/images/gbz_hero_devices_1798826454538.jpg';

export function OverviewSection({
  fileCount,
  zipBytes,
  onOpenLab,
  onOpenFiles,
  onDownloadZip,
}: OverviewSectionProps) {
  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-10 lg:py-14 space-y-12">
      {/* Balanced 2-Column Hero Split */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-10 items-stretch">
        <div className="lg:col-span-6 flex flex-col justify-between gap-8">
          <div className="space-y-5">
            <div className="flex items-center gap-3">
              <img
                src={APP_ICON_URL}
                alt="GBZ Spy Camera aperture emblem"
                referrerPolicy="no-referrer"
                className="w-11 h-11 rounded-xl object-cover border border-slate-200 dark:border-white/10 shrink-0"
              />
              <div className="text-xs text-slate-600 dark:text-slate-400">
                <span>com.gbz.spycamera</span>
                <span aria-hidden="true" className="mx-2">·</span>
                <span>Kotlin &amp; Jetpack Compose</span>
                <span aria-hidden="true" className="mx-2">·</span>
                <span>Free &amp; Local-First</span>
              </div>
            </div>

            <h1 className="font-display text-4xl sm:text-5xl font-semibold tracking-tight leading-[1.08] text-slate-950 dark:text-white">
              Two-phone remote camera monitoring, encrypted locally.
            </h1>

            <p className="text-base leading-relaxed text-slate-600 dark:text-slate-300 max-w-xl">
              Built as a complete native Android project using CameraX, hardware-accelerated H.264
              MediaCodec, Wi-Fi Direct, mDNS hotspot discovery, and BLE pairing assistance. No cloud
              servers, no subscriptions, and no hidden surveillance.
            </p>

            <div className="flex flex-wrap items-center gap-3 pt-1">
              <button
                type="button"
                onClick={onOpenLab}
                className="inline-flex items-center gap-2 px-5 py-3 rounded-xl text-sm font-semibold bg-blue-600 hover:bg-blue-500 text-white transition-colors cursor-pointer"
              >
                <span>Open Live Lab</span>
                <ArrowRight className="w-4 h-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                onClick={onDownloadZip}
                className="inline-flex items-center gap-2 px-5 py-3 rounded-xl text-sm font-semibold border border-slate-300 dark:border-white/15 text-slate-900 dark:text-white hover:bg-slate-100 dark:hover:bg-white/5 transition-colors cursor-pointer"
              >
                <Download className="w-4 h-4" aria-hidden="true" />
                <span>Download Android ZIP</span>
              </button>
            </div>
          </div>

          <div className="pt-4 border-t border-slate-200 dark:border-white/10 text-xs text-slate-500 dark:text-slate-400 flex flex-wrap items-center gap-x-3 gap-y-1">
            <span>Developed by Ghassan Bin Zia</span>
            <span aria-hidden="true">·</span>
            <span className="tabular-nums">{fileCount > 0 ? `${fileCount} source files` : 'Complete Android project'}</span>
            <span aria-hidden="true">·</span>
            <span className="tabular-nums">{zipBytes > 0 ? `${formatBytes(zipBytes)} ZIP` : 'GitHub Actions CI/CD'}</span>
          </div>
        </div>

        <div className="lg:col-span-6 relative rounded-2xl overflow-hidden border border-slate-200 dark:border-white/10 bg-[#0d1017] min-h-[280px]">
          <img
            src={HERO_DEVICES_URL}
            alt="Two matte-black Android smartphones arranged for wireless local camera pairing"
            referrerPolicy="no-referrer"
            className="w-full h-full object-cover"
          />
          <div
            aria-hidden="true"
            className="absolute inset-0 bg-gradient-to-t from-black/75 via-black/15 to-transparent"
          />
          <div className="absolute bottom-5 left-5 right-5 flex items-end justify-between gap-4 text-white">
            <div>
              <p className="text-xs text-slate-300">Direct Peer Architecture</p>
              <p className="font-display text-lg font-medium leading-snug">
                Wi-Fi Direct · Local Wi-Fi · BLE Assist
              </p>
            </div>
            <button
              type="button"
              onClick={onOpenFiles}
              className="text-xs font-medium text-blue-300 hover:text-blue-200 underline underline-offset-4 whitespace-nowrap shrink-0 cursor-pointer"
            >
              Inspect source
            </button>
          </div>
        </div>
      </section>

      {/* Full-Width 4-Column Specification Strip */}
      <section
        aria-label="Architecture summary"
        className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 border-y border-slate-200 dark:border-white/10 divide-y sm:divide-y-0 sm:divide-x divide-slate-200 dark:divide-white/10"
      >
        <div className="py-5 sm:pr-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Primary Transport</p>
          <p className="mt-1 font-display text-xl font-semibold text-slate-900 dark:text-white">
            Wi-Fi Direct
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">Fallback to mDNS LAN &amp; BLE</p>
        </div>
        <div className="py-5 sm:px-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Video Codec</p>
          <p className="mt-1 font-display text-xl font-semibold text-slate-900 dark:text-white tabular-nums">
            H.264 1080p
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">480p / 720p / 1080p adaptive</p>
        </div>
        <div className="py-5 sm:px-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Transport Security</p>
          <p className="mt-1 font-display text-xl font-semibold text-slate-900 dark:text-white tabular-nums">
            AES-256-GCM
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">6-digit code + 256-bit token</p>
        </div>
        <div className="py-5 sm:pl-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">APK Build Pipeline</p>
          <p className="mt-1 font-display text-xl font-semibold text-slate-900 dark:text-white">
            GitHub Actions
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">Debug &amp; secret-signed release</p>
        </div>
      </section>

      {/* Core System Capabilities */}
      <section className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
          <h2 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-slate-950 dark:text-white">
            System Modules
          </h2>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Transparent by design — explicit camera consent on every session.
          </p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          <article className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-3">
            <Video className="w-5 h-5 text-blue-500" aria-hidden="true" />
            <h3 className="font-display text-lg font-semibold text-slate-900 dark:text-white">
              Mode A — Camera Device
            </h3>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-400">
              CameraX lifecycle capture with front/rear switching, flash torch, zoom, tap-to-focus,
              exposure slider, and a mandatory Android foreground notification with an immediate Stop action.
            </p>
          </article>

          <article className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-3">
            <Smartphone className="w-5 h-5 text-violet-500" aria-hidden="true" />
            <h3 className="font-display text-lg font-semibold text-slate-900 dark:text-white">
              Mode B — Viewer Device
            </h3>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-400">
              Hardware-decoded SurfaceView playback with fullscreen landscape viewing, remote camera
              switching when allowed, live FPS and RTT latency tracking, and one-tap disconnect.
            </p>
          </article>

          <article className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-3">
            <Lock className="w-5 h-5 text-blue-400" aria-hidden="true" />
            <h3 className="font-display text-lg font-semibold text-slate-900 dark:text-white">
              Verified Local Pairing
            </h3>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-400">
              QR code payloads and CSPRNG 6-digit pairing codes authenticate local TCP packets
              without exposing any stream to the public internet or requiring cloud accounts.
            </p>
          </article>
        </div>

        {/* Honest Environment Note */}
        <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-slate-50 dark:bg-[#12131a]/60 px-6 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-start gap-3">
            <Radio className="w-4 h-4 text-slate-500 dark:text-slate-400 mt-0.5 shrink-0" aria-hidden="true" />
            <p className="text-sm text-slate-600 dark:text-slate-300">
              APK compilation requires Java 17 and the Android SDK, which runs automatically on GitHub
              Actions when you upload the downloaded ZIP. Use the Live Lab to test pairing, adaptive
              bitrate, controls, and two-tab local camera streaming right in this browser.
            </p>
          </div>
          <button
            type="button"
            onClick={onOpenLab}
            className="text-sm font-medium text-blue-600 dark:text-blue-400 hover:underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            Launch Live Lab
          </button>
        </div>
      </section>
    </div>
  );
}
