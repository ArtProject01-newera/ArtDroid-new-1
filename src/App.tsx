import { useEffect, useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderTree, Search } from 'lucide-react';

interface RepoFile {
  path: string;
  size: number;
  ext: string;
}

interface TreeResponse {
  root: string;
  packageName: string;
  minSdk: number;
  compileSdk: number;
  version: string;
  fileCount: number;
  files: RepoFile[];
}

interface FileContentResponse {
  path: string;
  binary: boolean;
  size: number;
  content: string;
}

type CategoryFilter = 'all' | 'java' | 'xml' | 'build';

export default function App() {
  const [tree, setTree] = useState<TreeResponse | null>(null);
  const [selectedPath, setSelectedPath] = useState<string>('README.md');
  const [fileData, setFileData] = useState<FileContentResponse | null>(null);
  const [search, setSearch] = useState<string>('');
  const [filter, setFilter] = useState<CategoryFilter>('all');
  const [loadingTree, setLoadingTree] = useState<boolean>(true);
  const [loadingFile, setLoadingFile] = useState<boolean>(false);
  const [copied, setCopied] = useState<boolean>(false);
  const [error, setError] = useState<string>('');

  useEffect(() => {
    fetch('/api/tree')
      .then((res) => {
        if (!res.ok) throw new Error('Failed to load repository tree');
        return res.json();
      })
      .then((data: TreeResponse) => {
        setTree(data);
        setLoadingTree(false);
      })
      .catch((err: Error) => {
        setError(err.message);
        setLoadingTree(false);
      });
  }, []);

  useEffect(() => {
    if (!selectedPath) return;
    setLoadingFile(true);
    fetch('/api/file?path=' + encodeURIComponent(selectedPath))
      .then((res) => {
        if (!res.ok) throw new Error('Failed to load file');
        return res.json();
      })
      .then((data: FileContentResponse) => {
        setFileData(data);
        setLoadingFile(false);
      })
      .catch(() => {
        setLoadingFile(false);
      });
  }, [selectedPath]);

  const filteredFiles = useMemo(() => {
    if (!tree) return [];
    const q = search.trim().toLowerCase();
    return tree.files.filter((f) => {
      if (filter === 'java' && f.ext !== '.java') return false;
      if (filter === 'xml' && f.ext !== '.xml') return false;
      if (
        filter === 'build' &&
        !(
          f.ext === '.gradle' ||
          f.ext === '.yml' ||
          f.ext === '.properties' ||
          f.path.endsWith('gradlew') ||
          f.path.endsWith('gradlew.bat')
        )
      ) {
        return false;
      }
      if (q && !f.path.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [tree, search, filter]);

  const counts = useMemo(() => {
    if (!tree) return { java: 0, xml: 0, total: 0 };
    let java = 0;
    let xml = 0;
    for (const f of tree.files) {
      if (f.ext === '.java') java++;
      else if (f.ext === '.xml') xml++;
    }
    return { java, xml, total: tree.fileCount };
  }, [tree]);

  const handleCopy = async () => {
    if (!fileData || fileData.binary) return;
    try {
      await navigator.clipboard.writeText(fileData.content);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // Clipboard fallback ignored
    }
  };

  const lines = useMemo(() => {
    if (!fileData) return [];
    return fileData.content.split('\n');
  }, [fileData]);

  return (
    <div className="min-h-screen flex flex-col bg-slate-50 text-slate-900">
      <header className="h-14 border-b border-slate-200 bg-white px-6 flex items-center justify-between gap-8 shrink-0">
        <span className="text-base font-bold tracking-tight text-slate-900 whitespace-nowrap shrink-0">
          ArtDroid Launcher
        </span>

        <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-600">
          <button
            type="button"
            onClick={() => setSelectedPath('README.md')}
            className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Documentation
          </button>
          <button
            type="button"
            onClick={() => setSelectedPath('.github/workflows/android-build.yml')}
            className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            GitHub Actions
          </button>
          <button
            type="button"
            onClick={() => setSelectedPath('app/src/main/AndroidManifest.xml')}
            className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Manifest
          </button>
          <button
            type="button"
            onClick={() => setSelectedPath('app/src/main/java/com/alfadesk/artdroid/DesktopActivity.java')}
            className="hover:text-slate-900 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Desktop Core
          </button>
        </nav>

        <a
          href="/api/download-zip"
          className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors whitespace-nowrap shrink-0"
        >
          <Download className="w-3.5 h-3.5" />
          Download ZIP
        </a>
      </header>

      <div className="border-b border-slate-200 bg-white px-6 py-3 flex flex-wrap items-center justify-between gap-4 text-xs text-slate-600">
        <div className="flex flex-wrap items-center gap-3">
          <span className="font-semibold text-slate-900">com.alfadesk.artdroid</span>
          <span aria-hidden="true">·</span>
          <span>Native Android Java</span>
          <span aria-hidden="true">·</span>
          <span className="font-mono tabular-nums">API 21–35</span>
          <span aria-hidden="true">·</span>
          <span>AGP 8.7.3 / Gradle 8.9</span>
          <span aria-hidden="true">·</span>
          <span>AlfaDesk Team (ArtProject)</span>
        </div>

        <div className="flex items-center gap-6 font-mono tabular-nums">
          <span>{counts.total} files</span>
          <span>{counts.java} Java</span>
          <span>{counts.xml} XML</span>
        </div>
      </div>

      <div className="flex-1 flex min-h-0 max-w-full">
        <aside className="w-72 border-r border-slate-200 bg-white flex flex-col shrink-0">
          <div className="p-3 border-b border-slate-200 space-y-2.5">
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Filter repository files…"
                className="w-full pl-8 pr-3 py-1.5 text-xs bg-slate-50 border border-slate-200 rounded-md focus:outline-none focus:border-blue-500"
              />
            </div>

            <div className="flex items-center gap-1 p-1 bg-slate-100 rounded-md">
              {(['all', 'java', 'xml', 'build'] as CategoryFilter[]).map((key) => (
                <button
                  key={key}
                  type="button"
                  onClick={() => setFilter(key)}
                  className={`flex-1 py-1 text-xs font-medium rounded transition-colors whitespace-nowrap cursor-pointer ${
                    filter === key
                      ? 'bg-white text-slate-900 shadow-xs'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {key === 'all' ? 'All' : key === 'java' ? 'Java' : key === 'xml' ? 'XML' : 'Build'}
                </button>
              ))}
            </div>
          </div>

          <div className="flex-1 overflow-y-auto py-2">
            {loadingTree ? (
              <div className="px-4 py-6 text-xs text-slate-500">Loading repository tree…</div>
            ) : error ? (
              <div className="px-4 py-6 text-xs text-red-600">{error}</div>
            ) : filteredFiles.length === 0 ? (
              <div className="px-4 py-6 text-xs text-slate-500">No files match your filter.</div>
            ) : (
              filteredFiles.map((file) => {
                const active = file.path === selectedPath;
                return (
                  <button
                    key={file.path}
                    type="button"
                    onClick={() => setSelectedPath(file.path)}
                    className={`w-full text-left px-3 py-1.5 flex items-center justify-between gap-2 text-xs transition-colors cursor-pointer ${
                      active
                        ? 'bg-blue-50 text-blue-700 font-medium'
                        : 'text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <span className="flex items-center gap-2 min-w-0">
                      <FileCode2 className="w-3.5 h-3.5 shrink-0 opacity-60" />
                      <span className="truncate">{file.path}</span>
                    </span>
                    <span className="font-mono tabular-nums text-[11px] text-slate-400 shrink-0">
                      {file.size > 1024 ? `${(file.size / 1024).toFixed(1)}k` : `${file.size}b`}
                    </span>
                  </button>
                );
              })
            )}
          </div>
        </aside>

        <main className="flex-1 flex flex-col min-w-0 bg-slate-50">
          <div className="h-11 border-b border-slate-200 bg-white px-5 flex items-center justify-between gap-4">
            <div className="flex items-center gap-2 min-w-0 text-xs text-slate-700">
              <FolderTree className="w-3.5 h-3.5 text-slate-400 shrink-0" />
              <span className="font-mono truncate">ArtDroid/{selectedPath}</span>
            </div>

            <div className="flex items-center gap-3 shrink-0">
              {fileData && (
                <span className="text-xs text-slate-500 font-mono tabular-nums">
                  {lines.length} lines · {fileData.size} bytes
                </span>
              )}
              <button
                type="button"
                onClick={handleCopy}
                disabled={!fileData || fileData.binary}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-700 bg-slate-100 hover:bg-slate-200 disabled:opacity-40 rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
            </div>
          </div>

          <div className="flex-1 overflow-auto p-5">
            <div className="bg-white border border-slate-200 rounded-lg overflow-hidden">
              {loadingFile ? (
                <div className="p-6 text-xs text-slate-500">Loading file contents…</div>
              ) : fileData ? (
                <div className="overflow-x-auto">
                  <table className="w-full border-collapse font-mono text-xs leading-5">
                    <tbody>
                      {lines.map((line, idx) => (
                        <tr key={idx} className="hover:bg-slate-50">
                          <td className="w-12 px-3 py-0.5 text-right select-none text-slate-400 border-r border-slate-100 tabular-nums align-top">
                            {idx + 1}
                          </td>
                          <td className="px-4 py-0.5 text-slate-800 whitespace-pre">{line}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <div className="p-6 text-xs text-slate-500">Select a file from the left sidebar to inspect it.</div>
              )}
            </div>
          </div>
        </main>
      </div>
    </div>
  );
}
