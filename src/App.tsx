/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useEffect, useState } from 'react';
import { CiCdGuide } from './components/CiCdGuide';
import { LiveLab } from './components/LiveLab';
import { OverviewSection } from './components/OverviewSection';
import { ProjectExplorer, ProjectManifest } from './components/ProjectExplorer';
import { StudioTab, TopBar } from './components/TopBar';
import { AppSettings } from './utils/protocol';
import { loadSettings, saveSettings } from './utils/storage';

export default function App() {
  const [activeTab, setActiveTab] = useState<StudioTab>('overview');
  const [targetFilePath, setTargetFilePath] = useState<string | undefined>(undefined);
  const [settings, setSettings] = useState<AppSettings>(() => loadSettings());
  const [manifest, setManifest] = useState<ProjectManifest | null>(null);
  const [manifestLoading, setManifestLoading] = useState(true);
  const [manifestError, setManifestError] = useState<string | null>(null);

  useEffect(() => {
    saveSettings(settings);
    if (settings.darkTheme) {
      document.documentElement.classList.add('dark');
    } else {
      document.documentElement.classList.remove('dark');
    }
  }, [settings]);

  useEffect(() => {
    let active = true;
    fetch('/android-project-manifest.json')
      .then((res) => {
        if (!res.ok) throw new Error(`Failed to load project manifest (${res.status})`);
        return res.json() as Promise<ProjectManifest>;
      })
      .then((data) => {
        if (active) {
          setManifest(data);
          setManifestLoading(false);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setManifestError(err instanceof Error ? err.message : 'Unable to load project files');
          setManifestLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const handleDownloadZip = () => {
    const a = document.createElement('a');
    a.href = '/GBZ-Spy-Camera-Android-Project.zip';
    a.download = 'GBZ-Spy-Camera-Android-Project.zip';
    document.body.appendChild(a);
    a.click();
    a.remove();
  };

  return (
    <div className="min-h-screen flex flex-col bg-[#f4f5f8] dark:bg-[#09090d] text-slate-900 dark:text-[#eef1f7]">
      <TopBar activeTab={activeTab} onSelectTab={setActiveTab} onDownloadZip={handleDownloadZip} />

      <main className="flex-1">
        {activeTab === 'overview' && (
          <OverviewSection
            fileCount={manifest?.fileCount ?? 49}
            zipBytes={manifest?.zipBytes ?? 0}
            onOpenLab={() => setActiveTab('lab')}
            onOpenFiles={() => setActiveTab('files')}
            onDownloadZip={handleDownloadZip}
          />
        )}

        {activeTab === 'lab' && (
          <LiveLab settings={settings} onUpdateSettings={setSettings} />
        )}

        {activeTab === 'files' && (
          <ProjectExplorer
            manifest={manifest}
            loading={manifestLoading}
            error={manifestError}
            initialSelectedPath={targetFilePath}
            onDownloadZip={handleDownloadZip}
          />
        )}

        {activeTab === 'cicd' && (
          <CiCdGuide
            onDownloadZip={handleDownloadZip}
            onInspectWorkflow={() => {
              setTargetFilePath('.github/workflows/build-apk.yml');
              setActiveTab('files');
            }}
          />
        )}
      </main>

      <footer className="border-t border-slate-200/80 dark:border-white/10 py-6 mt-12">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-slate-500 dark:text-slate-400">
          <span>GBZ Spy Camera · com.gbz.spycamera · Developed by Ghassan Bin Zia</span>
          <span>100% Free · Local-First · No Cloud Dependency</span>
        </div>
      </footer>
    </div>
  );
}
