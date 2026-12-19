import { useEffect, useMemo, useState } from 'react';
import {
  Check,
  Copy,
  Download,
  FileCode2,
  FolderOpen,
  Search,
  ShieldCheck,
  Terminal,
} from 'lucide-react';
import {
  FEATURE_MATRIX,
  MIRA_THEMES_PREVIEW,
  StatusKey,
  TARGET_DEVICE_SPECS,
} from './data/projectMeta';

interface FileEntry {
  path: string;
  size: number;
  category: string;
}

interface FilesResponse {
  projectName: string;
  packageId: string;
  fileCount: number;
  totalBytes: number;
  files: FileEntry[];
}

type ViewTab = 'overview' | 'explorer' | 'matrix' | 'guides';
type Lang = 'ar' | 'en';

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  return `${(kb / 1024).toFixed(2)} MB`;
}

export default function App() {
  const [lang, setLang] = useState<Lang>('ar');
  const [tab, setTab] = useState<ViewTab>('overview');
  const [manifest, setManifest] = useState<FilesResponse | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<string>('all');
  const [selectedPath, setSelectedPath] = useState<string>(
    'app/src/main/java/com/mokhalad/miratvlauncher/overlay/MiraAccessibilityService.kt'
  );
  const [fileContent, setFileContent] = useState<string>('');
  const [loadingFile, setLoadingFile] = useState(false);
  const [copied, setCopied] = useState(false);
  const [guideFile, setGuideFile] = useState<'README.md' | 'INSTALL_GUIDE.md' | 'ADB_GUIDE.md' | 'FEATURE_STATUS.md'>('INSTALL_GUIDE.md');
  const [guideContent, setGuideContent] = useState<string>('');

  const isAr = lang === 'ar';

  useEffect(() => {
    document.documentElement.lang = lang;
    document.documentElement.dir = isAr ? 'rtl' : 'ltr';
  }, [lang, isAr]);

  useEffect(() => {
    fetch('/api/files')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json() as Promise<FilesResponse>;
      })
      .then((data) => setManifest(data))
      .catch((err) => setLoadError(err instanceof Error ? err.message : 'Error loading project files'));
  }, []);

  useEffect(() => {
    if (!selectedPath) return;
    setLoadingFile(true);
    fetch(`/api/file?path=${encodeURIComponent(selectedPath)}`)
      .then((res) => res.json())
      .then((data: { content?: string }) => setFileContent(data.content ?? ''))
      .catch(() => setFileContent(''))
      .finally(() => setLoadingFile(false));
  }, [selectedPath]);

  useEffect(() => {
    fetch(`/api/file?path=${encodeURIComponent(guideFile)}`)
      .then((res) => res.json())
      .then((data: { content?: string }) => setGuideContent(data.content ?? ''))
      .catch(() => setGuideContent(''));
  }, [guideFile]);

  const filteredFiles = useMemo(() => {
    const q = search.trim().toLowerCase();
    return (manifest?.files ?? []).filter((f) => {
      const catOk = categoryFilter === 'all' || f.category === categoryFilter;
      const qOk = !q || f.path.toLowerCase().includes(q);
      return catOk && qOk;
    });
  }, [manifest, search, categoryFilter]);

  const statusCounts = useMemo(() => {
    const counts = { device_test: 0, restricted: 0, not_built: 0 };
    for (const row of FEATURE_MATRIX) counts[row.status] += 1;
    return counts;
  }, []);

  const handleCopy = () => {
    navigator.clipboard.writeText(fileContent).then(() => {
      setCopied(true);
      setTimeout(() => setCopied(false), 1600);
    });
  };

  const statusLabel = (status: StatusKey) => {
    if (status === 'device_test') {
      return {
        text: isAr ? 'منفذة وتحتاج إلى اختبار على الجهاز' : 'Implemented — Needs Device Test',
        className: 'text-emerald-400',
      };
    }
    if (status === 'restricted') {
      return {
        text: isAr ? 'مقيدة بالنظام' : 'System Restricted',
        className: 'text-amber-400',
      };
    }
    return {
      text: isAr ? 'غير منفذة في هذه البيئة' : 'Not Built Here',
      className: 'text-rose-400',
    };
  };

  return (
    <div className="min-h-screen bg-[#060C16] text-slate-100">
      {/* Clean 3-Zone Top Bar */}
      <header className="sticky top-0 z-20 border-b border-slate-800/80 bg-[#060C16]/95 backdrop-blur-sm">
        <div className="mx-auto flex max-w-[1380px] items-center justify-between gap-8 px-6 py-4">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setTab('overview');
            }}
            className="whitespace-nowrap shrink-0 text-lg font-bold tracking-tight text-sky-400"
          >
            MIRA TV
          </a>

          <nav className="hidden md:flex items-center gap-7 text-sm font-medium text-slate-300">
            {(
              [
                ['overview', isAr ? 'نظرة عامة' : 'Overview'],
                ['explorer', isAr ? 'مستكشف الكود' : 'Code Explorer'],
                ['matrix', isAr ? 'حالة الخصائص' : 'Feature Matrix'],
                ['guides', isAr ? 'التثبيت وADB' : 'Guides'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setTab(key)}
                className={`whitespace-nowrap shrink-0 cursor-pointer pb-0.5 transition-colors ${
                  tab === key
                    ? 'text-white border-b border-sky-400'
                    : 'text-slate-400 hover:text-slate-100'
                }`}
              >
                {label}
              </button>
            ))}
          </nav>

          <a
            href="/api/download-project"
            download="MIRA-TV-Launcher-Android-Project.zip"
            className="inline-flex items-center gap-2 whitespace-nowrap shrink-0 rounded-lg bg-sky-500 px-4 py-2 text-xs font-semibold text-slate-950 transition-colors hover:bg-sky-400"
          >
            <Download className="h-3.5 w-3.5" />
            <span>{isAr ? 'تحميل مشروع Android Studio' : 'Download Android Project'}</span>
          </a>
        </div>
      </header>

      <main className="mx-auto max-w-[1380px] px-6 py-10">
        {/* Mobile Tab Switcher & Language Switch */}
        <div className="mb-8 flex flex-wrap items-center justify-between gap-4 border-b border-slate-800/70 pb-5">
          <div className="flex flex-wrap items-center gap-2 text-xs text-slate-400">
            <span>by MOKHALAD</span>
            <span aria-hidden="true">·</span>
            <span className="font-mono text-slate-300">com.mokhalad.miratvlauncher</span>
            <span aria-hidden="true">·</span>
            <span>Kotlin / Jetpack Compose for TV</span>
            {manifest && (
              <>
                <span aria-hidden="true">·</span>
                <span className="font-mono tabular-nums">
                  {manifest.fileCount} {isAr ? 'ملفاً' : 'files'} ({formatBytes(manifest.totalBytes)})
                </span>
              </>
            )}
          </div>

          <div className="flex items-center gap-1 rounded-lg bg-[#0D1829] p-1 border border-slate-800">
            <button
              type="button"
              onClick={() => setLang('ar')}
              className={`whitespace-nowrap shrink-0 cursor-pointer rounded-md px-3 py-1 text-xs font-semibold transition-colors ${
                isAr ? 'bg-sky-500/20 text-sky-300' : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              العربية
            </button>
            <button
              type="button"
              onClick={() => setLang('en')}
              className={`whitespace-nowrap shrink-0 cursor-pointer rounded-md px-3 py-1 text-xs font-semibold transition-colors ${
                !isAr ? 'bg-sky-500/20 text-sky-300' : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              English
            </button>
          </div>
        </div>

        {/* Mobile Primary Tabs */}
        <div className="mb-6 flex md:hidden items-center gap-1 overflow-x-auto rounded-lg bg-[#0D1829] p-1 border border-slate-800">
          {(
            [
              ['overview', isAr ? 'نظرة عامة' : 'Overview'],
              ['explorer', isAr ? 'الكود' : 'Code'],
              ['matrix', isAr ? 'الخصائص' : 'Matrix'],
              ['guides', isAr ? 'الأدلة' : 'Guides'],
            ] as const
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`whitespace-nowrap shrink-0 cursor-pointer rounded-md px-3 py-1.5 text-xs font-semibold ${
                tab === key ? 'bg-sky-500 text-slate-950' : 'text-slate-300'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        {/* Transparency Statement */}
        <section className="mb-10 rounded-xl border border-slate-800 bg-[#0D1829] px-5 py-4 text-sm leading-relaxed text-slate-300">
          <div className="flex items-start gap-3">
            <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-sky-400" />
            <p>
              {isAr
                ? 'تنويه هندسي: هذه الواجهة ليست بديلاً ويب عن تطبيق Android TV، بل هي مستكشف ومصدّر حقيقي لمشروع Android Studio الأصلي (Kotlin + Jetpack Compose for TV + AccessibilityService + Gradle 8.9) الموجود في مجلد android-project/. نظراً لعدم توفر JDK أو Android SDK داخل هذه البيئة السحابية، يمكنك تحميل المشروع كاملاً بصيغة ZIP وبناء ملف APK مباشرة عبر Android Studio أو عبر ملف GitHub Actions المرفق.'
                : 'Engineering note: This web interface is NOT a web substitute for the native Android TV app. It is a live source-code explorer and ZIP exporter for the real Android Studio project (Kotlin + Jetpack Compose for TV + AccessibilityService + Gradle 8.9) stored in android-project/. Because JDK/Android SDK are unavailable in this container, download the ZIP bundle to compile APKs in Android Studio or via the included GitHub Actions workflow.'}
            </p>
          </div>
        </section>

        {loadError && (
          <div className="mb-8 rounded-lg border border-rose-900 bg-rose-950/40 px-4 py-3 text-sm text-rose-300">
            {loadError}
          </div>
        )}

        {/* TAB 1: OVERVIEW */}
        {tab === 'overview' && (
          <div className="space-y-12">
            <section className="grid gap-10 lg:grid-cols-12 items-start">
              <div className="lg:col-span-7 space-y-5">
                <h1
                  className="text-3xl sm:text-4xl font-bold leading-tight text-white"
                  style={{ textWrap: 'balance' }}
                >
                  {isAr
                    ? 'مشروع MIRA TV Launcher الأصلي لتلفاز Xiaomi Google TV'
                    : 'Native MIRA TV Launcher Android Studio Project'}
                </h1>
                <p className="max-w-[68ch] text-base leading-relaxed text-slate-300">
                  {isAr
                    ? 'تم بناء مشروع Android TV متكامل بلغة Kotlin وJetpack Compose for TV مع خدمة AccessibilityService للوحة التحكم الجانبية العائمة وتخصيص أزرار الريموت الملونة الأربعة، ومُحسّن لذاكرة ومساحة تخزين جهاز MiTV_MZTU0 (Android 14) دون Root ودون تعطيل لانشر Google TV الأصلي.'
                    : 'A complete native Android TV project engineered in Kotlin and Jetpack Compose for TV, featuring a privacy-first AccessibilityService floating sidebar overlay, Xiaomi 4-color remote remapping with raw key diagnostics, and low-RAM optimizations for MiTV_MZTU0 (Android 14) without root or disabling stock Google TV.'}
                </p>
                <div className="flex flex-wrap items-center gap-3 pt-2">
                  <button
                    type="button"
                    onClick={() => setTab('explorer')}
                    className="inline-flex items-center gap-2 whitespace-nowrap cursor-pointer rounded-lg border border-slate-700 bg-[#0D1829] px-5 py-2.5 text-sm font-semibold text-white transition-colors hover:border-sky-400 hover:bg-[#14243D]"
                  >
                    <FileCode2 className="h-4 w-4 text-sky-400" />
                    <span>{isAr ? 'استعراض ملفات Kotlin' : 'Browse Kotlin Source'}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setTab('guides')}
                    className="inline-flex items-center gap-2 whitespace-nowrap cursor-pointer rounded-lg px-4 py-2.5 text-sm font-medium text-slate-300 transition-colors hover:text-white"
                  >
                    <Terminal className="h-4 w-4" />
                    <span>{isAr ? 'دليل التثبيت وأوامر ADB' : 'Install & ADB Guides'}</span>
                  </button>
                </div>
              </div>

              <div className="lg:col-span-5 rounded-xl border border-slate-800 bg-[#0D1829] divide-y divide-slate-800/80">
                {TARGET_DEVICE_SPECS.map((spec) => (
                  <div
                    key={spec.labelEn}
                    className="flex items-center justify-between gap-4 px-5 py-3.5 text-sm"
                  >
                    <span className="text-slate-400">{isAr ? spec.labelAr : spec.labelEn}</span>
                    <span className="font-mono text-xs sm:text-sm font-medium text-slate-100 text-end">
                      {spec.value}
                    </span>
                  </div>
                ))}
              </div>
            </section>

            {/* Quick Summary Strip */}
            <section className="grid gap-6 sm:grid-cols-3 border-y border-slate-800/80 py-7">
              <div>
                <div className="font-mono text-2xl font-bold tabular-nums text-emerald-400">
                  {statusCounts.device_test}
                </div>
                <div className="mt-1 text-sm text-slate-300">
                  {isAr ? 'ميزة منفذة وجاهزة لاختبار الجهاز' : 'Features implemented for device test'}
                </div>
              </div>
              <div>
                <div className="font-mono text-2xl font-bold tabular-nums text-amber-400">
                  {statusCounts.restricted}
                </div>
                <div className="mt-1 text-sm text-slate-300">
                  {isAr ? 'خصائص مقيدة بالنظام مع بدائل رسمية' : 'System-restricted with official shortcuts'}
                </div>
              </div>
              <div>
                <div className="font-mono text-2xl font-bold tabular-nums text-sky-400">
                  {manifest?.fileCount ?? '—'}
                </div>
                <div className="mt-1 text-sm text-slate-300">
                  {isAr ? 'ملفات فعلية داخل مشروع Android Studio' : 'Real files inside android-project/'}
                </div>
              </div>
            </section>

            {/* 12 MIRA Themes Palette Preview */}
            <section className="space-y-5">
              <div>
                <h2 className="text-xl font-semibold text-white">
                  {isAr ? 'هوية MIRA: الثيمات الـ12 المدمجة' : 'MIRA Identity: 12 Built-in Themes'}
                </h2>
                <p className="mt-1 text-sm text-slate-400">
                  {isAr
                    ? 'Ocean Blue هو الثيم الافتراضي، مع دعم أوضاع Dark وLight وSystem في MiraThemes.kt.'
                    : 'Ocean Blue is the default theme with full Dark, Light, and System modes in MiraThemes.kt.'}
                </p>
              </div>
              <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
                {MIRA_THEMES_PREVIEW.map((t) => (
                  <div
                    key={t.id}
                    className="rounded-lg border border-slate-800 bg-[#0D1829] p-3"
                  >
                    <div
                      className="mb-2.5 h-8 w-full rounded-md border border-white/10"
                      style={{
                        background: `linear-gradient(135deg, ${t.bg} 45%, ${t.color} 100%)`,
                      }}
                    />
                    <div className="text-xs font-semibold text-slate-100 truncate">
                      {isAr ? t.nameAr : t.nameEn}
                    </div>
                    <div className="font-mono text-[11px] text-slate-400">{t.color}</div>
                  </div>
                ))}
              </div>
            </section>
          </div>
        )}

        {/* TAB 2: LIVE CODE EXPLORER */}
        {tab === 'explorer' && (
          <section className="grid gap-5 lg:grid-cols-12 items-start">
            <aside className="lg:col-span-4 rounded-xl border border-slate-800 bg-[#0D1829] overflow-hidden">
              <div className="border-b border-slate-800 p-4 space-y-3">
                <div className="relative">
                  <Search className="pointer-events-none absolute top-2.5 start-3 h-4 w-4 text-slate-500" />
                  <input
                    type="text"
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                    placeholder={isAr ? 'ابحث في مسارات الملفات…' : 'Filter file paths…'}
                    className="w-full rounded-lg border border-slate-700 bg-[#060C16] py-2 ps-9 pe-3 text-xs text-slate-100 placeholder:text-slate-500 focus:border-sky-400 focus:outline-none"
                  />
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {(['all', 'kotlin', 'xml', 'gradle', 'test', 'docs', 'ci'] as const).map((cat) => (
                    <button
                      key={cat}
                      type="button"
                      onClick={() => setCategoryFilter(cat)}
                      className={`whitespace-nowrap cursor-pointer rounded-md px-2.5 py-1 text-[11px] font-medium transition-colors ${
                        categoryFilter === cat
                          ? 'bg-sky-500/20 text-sky-300'
                          : 'bg-[#060C16] text-slate-400 hover:text-slate-200'
                      }`}
                    >
                      {cat}
                    </button>
                  ))}
                </div>
              </div>

              <div className="max-h-[600px] overflow-y-auto divide-y divide-slate-800/60">
                {filteredFiles.map((file) => {
                  const active = file.path === selectedPath;
                  return (
                    <button
                      key={file.path}
                      type="button"
                      onClick={() => setSelectedPath(file.path)}
                      className={`flex w-full cursor-pointer items-center justify-between gap-2 px-4 py-2.5 text-start transition-colors ${
                        active ? 'bg-sky-500/15 text-sky-300' : 'text-slate-300 hover:bg-[#14243D]'
                      }`}
                    >
                      <span className="flex min-w-0 items-center gap-2">
                        <FolderOpen className="h-3.5 w-3.5 shrink-0 opacity-60" />
                        <span className="truncate font-mono text-[11px]" dir="ltr">
                          {file.path}
                        </span>
                      </span>
                      <span className="shrink-0 font-mono text-[11px] tabular-nums text-slate-500">
                        {formatBytes(file.size)}
                      </span>
                    </button>
                  );
                })}
                {filteredFiles.length === 0 && (
                  <div className="px-4 py-8 text-center text-xs text-slate-500">
                    {isAr ? 'لا توجد ملفات مطابقة.' : 'No matching files found.'}
                  </div>
                )}
              </div>
            </aside>

            <div className="lg:col-span-8 rounded-xl border border-slate-800 bg-[#0D1829] overflow-hidden">
              <div className="flex items-center justify-between gap-4 border-b border-slate-800 px-4 py-3">
                <span className="truncate font-mono text-xs text-sky-300" dir="ltr">
                  android-project/{selectedPath}
                </span>
                <button
                  type="button"
                  onClick={handleCopy}
                  className="inline-flex items-center gap-1.5 whitespace-nowrap shrink-0 cursor-pointer rounded-md border border-slate-700 bg-[#060C16] px-3 py-1.5 text-xs font-medium text-slate-200 hover:border-sky-400"
                >
                  {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
                  <span>{copied ? (isAr ? 'تم النسخ' : 'Copied') : isAr ? 'نسخ' : 'Copy'}</span>
                </button>
              </div>
              <pre
                dir="ltr"
                className="max-h-[600px] overflow-auto bg-[#060C16] p-4 font-mono text-xs leading-6 text-slate-200"
              >
                <code>{loadingFile ? 'Loading file…' : fileContent}</code>
              </pre>
            </div>
          </section>
        )}

        {/* TAB 3: FEATURE MATRIX */}
        {tab === 'matrix' && (
          <section className="rounded-xl border border-slate-800 bg-[#0D1829] overflow-hidden">
            <div className="border-b border-slate-800 px-6 py-4">
              <h2 className="text-lg font-semibold text-white">
                {isAr ? 'الجدول الشفاف لحالة الخصائص' : 'Transparent Feature Implementation Matrix'}
              </h2>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="border-b border-slate-800 text-xs text-slate-400">
                    <th className="px-6 py-3 text-start font-medium">{isAr ? 'الخاصية' : 'Feature'}</th>
                    <th className="px-6 py-3 text-start font-medium whitespace-nowrap">{isAr ? 'الحالة' : 'Status'}</th>
                    <th className="px-6 py-3 text-start font-medium">{isAr ? 'التفاصيل والبديل العملي' : 'Details & Practical Fallback'}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/70">
                  {FEATURE_MATRIX.map((row) => {
                    const s = statusLabel(row.status);
                    return (
                      <tr key={row.moduleEn} className="hover:bg-[#14243D]/50">
                        <td className="px-6 py-3.5 font-medium text-slate-100">
                          {isAr ? row.moduleAr : row.moduleEn}
                        </td>
                        <td className={`px-6 py-3.5 whitespace-nowrap font-medium ${s.className}`}>
                          {s.text}
                        </td>
                        <td className="px-6 py-3.5 text-slate-300 leading-relaxed">
                          {isAr ? row.detailAr : row.detailEn}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </section>
        )}

        {/* TAB 4: GUIDES */}
        {tab === 'guides' && (
          <section className="space-y-5">
            <div className="flex flex-wrap items-center gap-2 rounded-lg bg-[#0D1829] p-1 border border-slate-800 w-fit">
              {(
                [
                  ['INSTALL_GUIDE.md', isAr ? 'دليل التثبيت' : 'Install Guide'],
                  ['ADB_GUIDE.md', isAr ? 'دليل ADB' : 'ADB Guide'],
                  ['README.md', 'README.md'],
                  ['FEATURE_STATUS.md', isAr ? 'جدول الحالة' : 'Status Doc'],
                ] as const
              ).map(([file, label]) => (
                <button
                  key={file}
                  type="button"
                  onClick={() => setGuideFile(file)}
                  className={`whitespace-nowrap shrink-0 cursor-pointer rounded-md px-3.5 py-1.5 text-xs font-semibold transition-colors ${
                    guideFile === file
                      ? 'bg-sky-500 text-slate-950'
                      : 'text-slate-300 hover:text-white'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="rounded-xl border border-slate-800 bg-[#0D1829] overflow-hidden">
              <div className="border-b border-slate-800 px-5 py-3 font-mono text-xs text-sky-300" dir="ltr">
                android-project/{guideFile}
              </div>
              <pre
                dir={guideFile === 'README.md' ? 'ltr' : 'auto'}
                className="overflow-x-auto bg-[#060C16] p-6 font-mono text-xs sm:text-sm leading-7 text-slate-200 whitespace-pre-wrap"
              >
                {guideContent}
              </pre>
            </div>
          </section>
        )}
      </main>

      <footer className="mt-16 border-t border-slate-800/70">
        <div className="mx-auto flex max-w-[1380px] flex-wrap items-center justify-between gap-4 px-6 py-6 text-xs text-slate-500">
          <span>MIRA TV Launcher · by MOKHALAD · com.mokhalad.miratvlauncher</span>
          <span>
            {isAr
              ? 'مصمم للعمل دون Root ودون تعطيل نظام Google TV الأصلي.'
              : 'Engineered for non-root operation without disabling stock Google TV.'}
          </span>
        </div>
      </footer>
    </div>
  );
}
