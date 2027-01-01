import { Check, Copy, Download, FileCode2, Search } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { formatBytes } from '../utils/protocol';

export interface ManifestFile {
  path: string;
  name: string;
  category: string;
  language: string;
  bytes: number;
  lines: number;
  content: string;
}

export interface ProjectManifest {
  projectName: string;
  packageName: string;
  developer: string;
  zipFilename: string;
  zipBytes: number;
  fileCount: number;
  files: ManifestFile[];
}

interface ProjectExplorerProps {
  manifest: ProjectManifest | null;
  loading: boolean;
  error: string | null;
  initialSelectedPath?: string;
  onDownloadZip: () => void;
}

const CATEGORIES = ['All', 'Kotlin Core', 'Compose UI', 'Gradle', 'Manifest & Res', 'CI/CD', 'Tests', 'Docs'];

export function ProjectExplorer({
  manifest,
  loading,
  error,
  initialSelectedPath,
  onDownloadZip,
}: ProjectExplorerProps) {
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('All');
  const [selectedPath, setSelectedPath] = useState<string>(
    initialSelectedPath ?? 'app/src/main/java/com/gbz/spycamera/MainActivity.kt'
  );
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    if (initialSelectedPath) {
      setCategory('All');
      setQuery('');
      setSelectedPath(initialSelectedPath);
    }
  }, [initialSelectedPath]);

  const filtered = useMemo(() => {
    if (!manifest) return [];
    const q = query.trim().toLowerCase();
    return manifest.files.filter((file) => {
      const catOk = category === 'All' || file.category === category;
      const qOk =
        !q ||
        file.path.toLowerCase().includes(q) ||
        file.name.toLowerCase().includes(q) ||
        file.content.toLowerCase().includes(q);
      return catOk && qOk;
    });
  }, [manifest, query, category]);

  const activeFile = useMemo(() => {
    if (!manifest) return null;
    return (
      filtered.find((f) => f.path === selectedPath) ??
      manifest.files.find((f) => f.path === selectedPath) ??
      filtered[0] ??
      null
    );
  }, [manifest, filtered, selectedPath]);

  const handleCopy = async () => {
    if (!activeFile) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // clipboard denied in headless browser
    }
  };

  const handleDownloadSingle = () => {
    if (!activeFile) return;
    const blob = new Blob([activeFile.content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = activeFile.name;
    a.click();
    URL.revokeObjectURL(url);
  };

  if (loading) {
    return (
      <div className="max-w-7xl mx-auto px-4 sm:px-6 py-10">
        <div className="rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] p-8 text-sm text-slate-500 dark:text-slate-400">
          Loading Android project source manifest...
        </div>
      </div>
    );
  }

  if (error || !manifest) {
    return (
      <div className="max-w-7xl mx-auto px-4 sm:px-6 py-10">
        <div className="rounded-2xl border border-red-300 dark:border-red-500/30 bg-red-50 dark:bg-red-950/20 p-6 text-sm text-red-700 dark:text-red-300">
          {error ?? 'Project manifest unavailable.'}
        </div>
      </div>
    );
  }

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-8 lg:py-10 space-y-6">
      <div className="flex flex-col md:flex-row md:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-3xl font-semibold tracking-tight text-slate-950 dark:text-white">
            Android Project Explorer
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400 tabular-nums">
            {manifest.fileCount} files · {formatBytes(manifest.zipBytes)} ZIP · {manifest.packageName}
          </p>
        </div>
        <button
          type="button"
          onClick={onDownloadZip}
          className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl text-sm font-semibold bg-blue-600 hover:bg-blue-500 text-white transition-colors cursor-pointer shrink-0"
        >
          <Download className="w-4 h-4" aria-hidden="true" />
          <span>Download Complete ZIP</span>
        </button>
      </div>

      {/* Category Filter Tabs */}
      <div className="flex items-center gap-1.5 overflow-x-auto pb-1 studio-scroll" role="tablist" aria-label="Source file categories">
        {CATEGORIES.map((cat) => {
          const active = category === cat;
          return (
            <button
              key={cat}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setCategory(cat)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
                active
                  ? 'bg-slate-900 dark:bg-blue-600 text-white'
                  : 'bg-slate-200/70 dark:bg-white/5 text-slate-700 dark:text-slate-300 hover:bg-slate-300/70 dark:hover:bg-white/10'
              }`}
            >
              {cat}
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 rounded-2xl border border-slate-200 dark:border-white/10 bg-white dark:bg-[#12131a] overflow-hidden min-h-[600px]">
        {/* File List Sidebar */}
        <aside className="lg:col-span-4 border-b lg:border-b-0 lg:border-r border-slate-200 dark:border-white/10 flex flex-col max-h-[340px] lg:max-h-[680px]">
          <div className="p-3 border-b border-slate-200 dark:border-white/10">
            <label htmlFor="file-search" className="sr-only">
              Search Android project files
            </label>
            <div className="relative">
              <Search
                className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2"
                aria-hidden="true"
              />
              <input
                id="file-search"
                type="search"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Search file or symbol..."
                className="w-full pl-9 pr-3 py-2 text-sm rounded-lg bg-slate-100 dark:bg-[#09090d] text-slate-900 dark:text-slate-100 placeholder:text-slate-400 border border-transparent focus:border-blue-500 focus:outline-none"
              />
            </div>
          </div>

          <div className="overflow-y-auto studio-scroll divide-y divide-slate-100 dark:divide-white/5 flex-1">
            {filtered.length === 0 ? (
              <div className="p-6 text-sm text-slate-500 dark:text-slate-400">
                No files match "{query}".
              </div>
            ) : (
              filtered.map((file) => {
                const isSelected = activeFile?.path === file.path;
                return (
                  <button
                    key={file.path}
                    type="button"
                    onClick={() => setSelectedPath(file.path)}
                    className={`w-full text-left px-4 py-3 transition-colors cursor-pointer ${
                      isSelected
                        ? 'bg-blue-50 dark:bg-blue-500/12 text-blue-900 dark:text-white'
                        : 'hover:bg-slate-50 dark:hover:bg-white/[0.03] text-slate-800 dark:text-slate-200'
                    }`}
                  >
                    <div className="flex items-center gap-2">
                      <FileCode2
                        className={`w-3.5 h-3.5 shrink-0 ${
                          isSelected ? 'text-blue-500' : 'text-slate-400'
                        }`}
                        aria-hidden="true"
                      />
                      <span className="text-sm font-medium truncate">{file.name}</span>
                    </div>
                    <div className="mt-0.5 text-xs text-slate-500 dark:text-slate-400 truncate tabular-nums">
                      {file.category} · {file.lines} lines
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </aside>

        {/* Code Viewer Pane */}
        <div className="lg:col-span-8 flex flex-col min-w-0 max-h-[680px]">
          {activeFile ? (
            <>
              <div className="px-4 py-3 border-b border-slate-200 dark:border-white/10 flex flex-wrap items-center justify-between gap-3 bg-slate-50 dark:bg-[#0e1017]">
                <div className="min-w-0">
                  <p className="font-mono text-xs text-slate-800 dark:text-slate-200 truncate">
                    {activeFile.path}
                  </p>
                  <p className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                    {activeFile.language} · {activeFile.lines} lines · {formatBytes(activeFile.bytes)}
                  </p>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={handleCopy}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium border border-slate-300 dark:border-white/15 text-slate-700 dark:text-slate-200 hover:bg-slate-200/60 dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    {copied ? <Check className="w-3.5 h-3.5 text-emerald-500" /> : <Copy className="w-3.5 h-3.5" />}
                    <span>{copied ? 'Copied' : 'Copy'}</span>
                  </button>
                  <button
                    type="button"
                    onClick={handleDownloadSingle}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium border border-slate-300 dark:border-white/15 text-slate-700 dark:text-slate-200 hover:bg-slate-200/60 dark:hover:bg-white/10 transition-colors cursor-pointer"
                  >
                    <Download className="w-3.5 h-3.5" />
                    <span>Save file</span>
                  </button>
                </div>
              </div>

              <div className="flex-1 overflow-auto studio-scroll bg-[#0a0c12] text-slate-100 p-4">
                <pre className="font-mono text-xs leading-6 whitespace-pre">
                  {activeFile.content.split('\n').map((line, idx) => (
                    <div key={idx} className="flex">
                      <span className="select-none w-10 pr-4 text-right text-slate-600 tabular-nums shrink-0">
                        {idx + 1}
                      </span>
                      <span className="text-slate-100">{line || ' '}</span>
                    </div>
                  ))}
                </pre>
              </div>
            </>
          ) : (
            <div className="p-8 text-sm text-slate-500 dark:text-slate-400">
              Select a file from the left to inspect its source code.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
