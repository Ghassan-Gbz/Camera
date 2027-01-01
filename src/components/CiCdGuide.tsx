import { Download, ExternalLink, ShieldAlert } from 'lucide-react';

interface CiCdGuideProps {
  onDownloadZip: () => void;
  onInspectWorkflow: () => void;
}

const STEPS = [
  {
    title: '01. Download and extract the project ZIP',
    body: 'Tap Download ZIP above. On Android, open Files by Google or ZArchiver and extract the GBZ-Spy-Camera folder.',
  },
  {
    title: '02. Create a GitHub repository on your phone',
    body: 'Open github.com in your browser (or the GitHub mobile app), sign in, tap + → New repository, and name it gbz-spy-camera.',
  },
  {
    title: '03. Upload the extracted files to repository root',
    body: 'Ensure .github/workflows/build-apk.yml, app/, gradle/, build.gradle.kts, settings.gradle.kts, and gradle.properties sit directly at the top level.',
  },
  {
    title: '04. Run Build GBZ Spy Camera APK',
    body: 'Open the Actions tab, select Build GBZ Spy Camera APK, and tap Run workflow. GitHub installs JDK 17, Android SDK 35, and Gradle 8.9 automatically.',
  },
  {
    title: '05. Download and install the APK on both phones',
    body: 'When the workflow completes (typically 3–6 minutes), download the GBZ-Spy-Camera-debug-apk artifact, unzip it, and install the APK on both Android phones.',
  },
];

const SECRETS = [
  { name: 'ANDROID_KEYSTORE_BASE64', desc: 'Base64-encoded contents of your release .jks keystore' },
  { name: 'ANDROID_KEYSTORE_PASSWORD', desc: 'Password protecting your release keystore file' },
  { name: 'KEY_ALIAS', desc: 'Alias of your signing key inside the keystore' },
  { name: 'KEY_PASSWORD', desc: 'Password protecting your signing key alias' },
];

export function CiCdGuide({ onDownloadZip, onInspectWorkflow }: CiCdGuideProps) {
  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-8 lg:py-10 space-y-8">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-semibold tracking-tight text-slate-950 dark:text-white">
            GitHub Actions APK Guide
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            Mobile-friendly instructions to compile the native Android APK for free with zero local tooling.
          </p>
        </div>
        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={onInspectWorkflow}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-semibold border border-slate-300 dark:border-white/15 text-slate-800 dark:text-slate-100 hover:bg-slate-100 dark:hover:bg-white/5 cursor-pointer"
          >
            <ExternalLink className="w-3.5 h-3.5" aria-hidden="true" />
            <span>View YAML</span>
          </button>
          <button
            type="button"
            onClick={onDownloadZip}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl text-xs font-semibold bg-blue-600 hover:bg-blue-500 text-white cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" aria-hidden="true" />
            <span>Download ZIP</span>
          </button>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] divide-y divide-slate-100 dark:divide-white/5">
        {STEPS.map((step) => (
          <div key={step.title} className="p-5 sm:p-6 space-y-1.5">
            <h2 className="font-display text-lg font-semibold text-slate-900 dark:text-white">
              {step.title}
            </h2>
            <p className="text-sm leading-relaxed text-slate-600 dark:text-slate-400">{step.body}</p>
          </div>
        ))}
      </div>

      <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-6 space-y-4">
        <div className="flex items-start gap-3">
          <ShieldAlert className="w-5 h-5 text-violet-500 shrink-0 mt-0.5" aria-hidden="true" />
          <div>
            <h2 className="font-display text-lg font-semibold text-slate-950 dark:text-white">
              Optional Signed Release APK Secrets
            </h2>
            <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
              Without secrets, the workflow builds a ready-to-install Debug APK automatically. To produce
              a signed, R8-shrunk Release APK, add these four GitHub Repository Secrets — never commit
              keystores or passwords into the repository.
            </p>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm border-t border-slate-200 dark:border-white/10">
            <thead>
              <tr className="text-xs text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-white/10">
                <th className="py-2.5 pr-4 font-medium">Secret Name</th>
                <th className="py-2.5 font-medium">Purpose</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-white/5">
              {SECRETS.map((s) => (
                <tr key={s.name}>
                  <td className="py-2.5 pr-4 font-mono text-xs text-slate-900 dark:text-slate-100 whitespace-nowrap">
                    {s.name}
                  </td>
                  <td className="py-2.5 text-slate-600 dark:text-slate-400">{s.desc}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        <div className="pt-2 text-xs text-slate-500 dark:text-slate-400">
          APK output paths: <span className="font-mono">app/build/outputs/apk/debug/app-debug.apk</span> and{' '}
          <span className="font-mono">app/build/outputs/apk/release/app-release.apk</span>.
        </div>
      </div>
    </div>
  );
}
