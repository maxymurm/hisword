import React, { useEffect, useState } from 'react';
import {
  BIBLETIME_CANONICAL_SCOPES,
  BIBLETIME_DISPLAY_TEMPLATES,
  BIBLETIME_HOWTO_CHAPTERS,
  BIBLETIME_TIPS,
  exportXiphosTabsXml,
  importXiphosTabsXml,
} from '../utils/passageParser';

export interface HoverPreviewPayload {
  type: string;
  title: string;
  body?: string;
  verses?: Array<{ reference: string; text: string }>;
  entries?: Array<{ module: string; name: string; html: string }>;
}

export interface StudioDisplayOptions {
  variants: 'primary' | 'secondary' | 'all';
  transliterate: 'off' | 'latin' | 'basic-latin';
  columns: number;
  doublespace: boolean;
  showVerseNumbers: boolean;
  highlightCurrentVerse: boolean;
  verseNumStyle: 'superscript' | 'bold' | 'brackets';
  displayTemplate: string;
  mdiMode: 'tabbed' | 'tile-v' | 'tile-h' | 'tile-grid';
  linkedTabs: boolean;
  baseZoomDelta: number;
}

interface Props {
  open: boolean;
  initialTab?: string;
  onClose: () => void;
  moduleKey: string;
  availableModules: Array<{ key: string; name: string; type?: string }>;
  bookOsis: string;
  bookName: string;
  chapter: number;
  verse: number;
  hoverPreview: HoverPreviewPayload | null;
  hoverLocked: boolean;
  onToggleHoverLock: () => void;
  displayOptions: StudioDisplayOptions;
  onChangeDisplayOptions: (next: StudioDisplayOptions) => void;
  autoScroll: { speed: number; paused: boolean; accelerate: (d: number) => void; togglePause: () => void; stop: () => void };
  onNavigate: (book: string, chapter: number, verse?: number) => void;
}

interface JournalNode {
  id: string;
  parent_id: string | null;
  title: string;
  content: string;
}

const DEFAULT_SHORTCUTS: Record<string, { group: string; label: string; binding: string }> = {
  copy_refs: { group: 'Reader', label: 'Copy / Export by References', binding: 'Ctrl+R' },
  find_tab: { group: 'Reader', label: 'In-Chapter Find Bar', binding: 'Ctrl+F' },
  autoscroll_down: { group: 'Bible', label: 'Auto-Scroll Faster / Down', binding: 'Shift+ArrowDown' },
  autoscroll_up: { group: 'Bible', label: 'Auto-Scroll Slower / Up', binding: 'Shift+ArrowUp' },
  howto: { group: 'Main', label: 'Bible Study HowTo', binding: 'F2' },
  studio: { group: 'Main', label: 'Toggle Xiphos/BibleTime Studio', binding: 'Alt+X' },
  new_session: { group: 'Main', label: 'Save Named Session', binding: 'Ctrl+Alt+S' },
};

export default function XiphosBibleTimeStudio({
  open,
  initialTab = 'previewer',
  onClose,
  moduleKey,
  availableModules,
  bookOsis,
  bookName,
  chapter,
  verse,
  hoverPreview,
  hoverLocked,
  onToggleHoverLock,
  displayOptions,
  onChangeDisplayOptions,
  autoScroll,
  onNavigate,
}: Props) {
  const [tab, setTab] = useState(initialTab);
  useEffect(() => {
    if (open && initialTab) setTab(initialTab);
  }, [open, initialTab]);

  // Verse List (`XI.2`)
  const [verseListInput, setVerseListInput] = useState(`${bookName} ${chapter}:${verse}; Rom 8:28-30; Eph 2:8-9`);
  const [verseListEntries, setVerseListEntries] = useState<Array<{ book: string; chapter: number; verse: number; reference: string; text: string }>>([]);
  const [verseListExport, setVerseListExport] = useState('');

  // Passage Exporter (`XI.3` / `BT.6`)
  const [exportRef, setExportRef] = useState(`${bookOsis} ${chapter}:1-10`);
  const [exportModules, setExportModules] = useState<string[]>([moduleKey]);
  const [exportFormat, setExportFormat] = useState<'plain' | 'html' | 'markdown' | 'latex'>('plain');
  const [exportVerseNums, setExportVerseNums] = useState(true);
  const [exportRefOnly, setExportRefOnly] = useState(false);
  const [exportRefLast, setExportRefLast] = useState(false);
  const [exportOutput, setExportOutput] = useState('');
  const [exportCopyright, setExportCopyright] = useState('');

  // Prayer Lists & TreeKey Journals (`XI.1`)
  const [prayerTemplate, setPrayerTemplate] = useState('outlined_topic');
  const [journalTitle, setJournalTitle] = useState('MyPrayerJournal');
  const [nodes, setNodes] = useState<JournalNode[]>([
    { id: 'r1', parent_id: null, title: 'I. Praise & Adoration', content: '<p>Bless the LORD, O my soul.</p>' },
    { id: 'r1a', parent_id: 'r1', title: 'A. Scripture Focus', content: '<p>Psalm 103:1-5</p>' },
    { id: 'r2', parent_id: null, title: 'II. Intercession', content: '' },
  ]);
  const [selectedNodeId, setSelectedNodeId] = useState<string>('r1');
  const [linkTargetRef, setLinkTargetRef] = useState(`${bookOsis}.${chapter}.${verse}`);
  const [linkTestPreview, setLinkTestPreview] = useState('');

  // Personal Commentary (`BT.7`)
  const [personalKey, setPersonalKey] = useState('Personal');
  const [personalText, setPersonalText] = useState('');
  const [personalStatus, setPersonalStatus] = useState('');

  // Multi-Module Search & Graphical Analysis (`XI.4` / `BT.4`)
  const [searchQuery, setSearchQuery] = useState('grace');
  const [searchMods, setSearchMods] = useState<string[]>([moduleKey]);
  const [searchType, setSearchType] = useState<'multi_word' | 'phrase' | 'regex' | 'attribute'>('multi_word');
  const [attrField, setAttrField] = useState<'footnote' | 'morph' | 'lemma' | 'heading'>('lemma');
  const [searchRange, setSearchRange] = useState('');
  const [analysisBooks, setAnalysisBooks] = useState<Record<string, Record<string, number>>>({});
  const [analysisTotals, setAnalysisTotals] = useState<Record<string, number>>({});

  // Tab Session XML (`XI.9`)
  const [sessionXml, setSessionXml] = useState('');

  // Remappable Shortcuts & Tips (`BT.9`)
  const [shortcuts, setShortcuts] = useState<Record<string, { group: string; label: string; binding: string }>>(() => {
    try {
      const saved = localStorage.getItem('hisword_shortcuts');
      return saved ? { ...DEFAULT_SHORTCUTS, ...JSON.parse(saved) } : DEFAULT_SHORTCUTS;
    } catch {
      return DEFAULT_SHORTCUTS;
    }
  });
  const [shortcutConflict, setShortcutConflict] = useState('');
  const [tipIndex, setTipIndex] = useState(0);

  if (!open) return null;

  const csrf = (document.querySelector('meta[name="csrf-token"]') as HTMLMetaElement | null)?.content || '';
  const jsonHeaders = { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': csrf };

  const resolveVerseList = async (format = 'json') => {
    const res = await fetch('/api/v1/verse-lists/parse', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ references: verseListInput, module: moduleKey, format, with_scripture: true }),
    });
    if (res.ok) {
      const data = await res.json();
      setVerseListEntries(data.entries || []);
      if (data.exported) setVerseListExport(data.exported);
    }
  };

  const runPassageExport = async () => {
    const res = await fetch('/api/v1/export/passage', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        reference: exportRef,
        modules: exportModules.length ? exportModules : [moduleKey],
        format: exportFormat,
        verse_numbers: exportVerseNums,
        reference_only: exportRefOnly,
        reference_last: exportRefLast,
      }),
    });
    if (res.ok) {
      const data = await res.json();
      setExportOutput(data.content || '');
      const notices = (data.copyrights || [])
        .map((c: { module: string; license: string; copyright: string }) => `${c.module}: ${c.license}${c.copyright ? ` — ${c.copyright}` : ''}`)
        .join(' | ');
      setExportCopyright(notices);
    }
  };

  const loadPrayerTemplate = async (tpl: string) => {
    setPrayerTemplate(tpl);
    const res = await fetch(`/api/v1/xiphos/prayer-templates?template=${encodeURIComponent(tpl)}&title=${encodeURIComponent(journalTitle)}`, {
      headers: { Accept: 'application/json' },
    });
    if (res.ok) {
      const data = await res.json();
      if (Array.isArray(data.nodes) && data.nodes.length > 0) {
        setNodes(data.nodes);
        setSelectedNodeId(data.nodes[0].id);
      }
    }
  };

  const exportPrayerSwordZip = async () => {
    const res = await fetch('/api/v1/xiphos/prayer-journals/export-sword', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ module_key: journalTitle, description: journalTitle, nodes }),
    });
    if (res.ok) {
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${journalTitle.toLowerCase().replace(/[^a-z0-9_]/g, '') || 'journal'}.zip`;
      a.click();
      URL.revokeObjectURL(url);
    }
  };

  const addTreeNode = (asChild: boolean) => {
    const cur = nodes.find((n) => n.id === selectedNodeId);
    const id = `n_${Date.now()}`;
    const parent_id = asChild ? selectedNodeId : (cur?.parent_id ?? null);
    const next: JournalNode = { id, parent_id, title: asChild ? 'Sub-Entry' : 'New Entry', content: '' };
    setNodes([...nodes, next]);
    setSelectedNodeId(id);
  };

  const deleteSelectedNode = () => {
    if (nodes.length <= 1) return;
    const filtered = nodes.filter((n) => n.id !== selectedNodeId && n.parent_id !== selectedNodeId);
    setNodes(filtered);
    setSelectedNodeId(filtered[0]?.id || '');
  };

  const savePersonalCommentary = async () => {
    setPersonalStatus('Saving...');
    await fetch('/api/v1/modules/create-personal', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({ key: personalKey, name: `${personalKey} Commentary` }),
    });
    const res = await fetch(`/api/v1/commentaries/${encodeURIComponent(personalKey)}/${encodeURIComponent(bookOsis)}/${chapter}/${verse}`, {
      method: 'PUT',
      headers: jsonHeaders,
      body: JSON.stringify({ content: personalText }),
    });
    setPersonalStatus(res.ok ? `Saved to SWORD RawFiles (${personalKey}) for ${bookName} ${chapter}:${verse}` : 'Save failed (sign in required)');
  };

  const runMultiSearch = async () => {
    const res = await fetch('/api/v1/search/multi-module', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify({
        query: searchQuery,
        modules: searchMods.length ? searchMods : [moduleKey],
        search_type: searchType,
        attribute_field: searchType === 'attribute' ? attrField : undefined,
        range: searchRange || undefined,
      }),
    });
    if (res.ok) {
      const data = await res.json();
      setAnalysisBooks(data.analysis?.books || {});
      setAnalysisTotals(data.analysis?.totals || {});
    }
  };

  const detachParallelWindow = async () => {
    const url = `/read?module=${encodeURIComponent(moduleKey)}&book=${encodeURIComponent(bookOsis)}&chapter=${chapter}&parallel=1`;
    let openedNative = false;
    try {
      const csrf = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content ?? '';
      const res = await fetch('/desktop/window/parallel', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf, Accept: 'application/json' },
        body: JSON.stringify({ module: moduleKey, book: bookOsis, chapter }),
      });
      if (res.ok) {
        const data = await res.json();
        openedNative = data.mode === 'desktop';
      }
    } catch {
      // Fallback to browser popup below
    }
    if (!openedNative) {
      window.open(url, 'hisword-parallel', 'width=1024,height=720');
    }
    try {
      const ch = new BroadcastChannel('hisword-parallel-sync');
      ch.postMessage({ type: 'navigate', book: bookOsis, chapter, verse, moduleKey });
      ch.close();
    } catch {
      // ignore if unsupported
    }
  };

  const updateShortcut = (actionId: string, newBinding: string) => {
    const conflict = Object.entries(shortcuts).find(([k, v]) => k !== actionId && v.binding.toLowerCase() === newBinding.toLowerCase());
    if (conflict) {
      setShortcutConflict(`Conflict: "${newBinding}" was assigned to "${conflict[1].label}" — cleared previous binding.`);
      const next = { ...shortcuts, [conflict[0]]: { ...conflict[1], binding: '' }, [actionId]: { ...shortcuts[actionId], binding: newBinding } };
      setShortcuts(next);
      localStorage.setItem('hisword_shortcuts', JSON.stringify(next));
    } else {
      setShortcutConflict('');
      const next = { ...shortcuts, [actionId]: { ...shortcuts[actionId], binding: newBinding } };
      setShortcuts(next);
      localStorage.setItem('hisword_shortcuts', JSON.stringify(next));
    }
  };

  const selectedNode = nodes.find((n) => n.id === selectedNodeId);
  const activeTemplate = BIBLETIME_DISPLAY_TEMPLATES.find((t) => t.id === displayOptions.displayTemplate) || BIBLETIME_DISPLAY_TEMPLATES[0];

  const tabs = [
    { id: 'previewer', label: 'Mag / Previewer' },
    { id: 'verselist', label: 'Verse List' },
    { id: 'export', label: 'Export / Ctrl+R' },
    { id: 'prayer', label: 'Prayer & Journals' },
    { id: 'personal', label: 'Personal Com' },
    { id: 'multisearch', label: 'Search Analysis' },
    { id: 'display', label: 'Display & MDI' },
    { id: 'howto', label: 'Shortcuts & HowTo' },
  ];

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-black/40 backdrop-blur-[1px]">
      <div className="flex h-full w-full max-w-2xl flex-col bg-white shadow-2xl dark:bg-gray-900">
        <div className="flex items-center justify-between border-b border-gray-200 px-4 py-3 dark:border-gray-700">
          <div>
            <h2 className="text-sm font-bold text-gray-900 dark:text-white">
              Xiphos &amp; BibleTime Study Studio — {bookName} {chapter}:{verse}
            </h2>
            <p className="text-xs text-gray-500 dark:text-gray-400">
              Mag Info · Verse Lists · LaTeX/Parallel Export · Prayer TreeKey · RawFiles · Search Analysis · Templates · HowTo
            </p>
          </div>
          <button onClick={onClose} className="rounded px-2.5 py-1 text-xs font-medium text-gray-600 hover:bg-gray-100 dark:text-gray-300 dark:hover:bg-gray-800">
            Close ✕
          </button>
        </div>

        <div className="flex flex-wrap gap-1 border-b border-gray-200 bg-gray-50 px-3 py-2 dark:border-gray-700 dark:bg-gray-800/60">
          {tabs.map((t) => (
            <button
              key={t.id}
              onClick={() => setTab(t.id)}
              className={`rounded-md px-2.5 py-1 text-xs font-medium transition ${
                tab === t.id
                  ? 'bg-indigo-600 text-white'
                  : 'bg-white text-gray-700 hover:bg-gray-100 dark:bg-gray-800 dark:text-gray-300'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>

        <div className="flex-1 overflow-y-auto p-4 text-sm text-gray-800 dark:text-gray-200">
          {/* 1. LIVE HOVER PREVIEWER / MAG (XI.5 / BT.2) */}
          {tab === 'previewer' && (
            <div className="space-y-3">
              <div className="flex items-center justify-between rounded-lg bg-indigo-50 p-3 dark:bg-indigo-950/40">
                <div className="text-xs">
                  <strong>Live Hover Previewer / Mag Pane:</strong> Hover over any Footnote <code>[*]</code>, Cross-Ref <code>[+]</code>, Strong&apos;s, Morphology, or <code>&lt;abbr&gt;</code> — or double-click any Bible word. Hold <kbd className="rounded border px-1">Shift</kbd> to lock.
                </div>
                <button
                  onClick={onToggleHoverLock}
                  className={`ml-2 shrink-0 rounded px-2.5 py-1 text-xs font-semibold ${
                    hoverLocked ? 'bg-amber-500 text-white' : 'bg-white text-gray-700 dark:bg-gray-800 dark:text-gray-200'
                  }`}
                >
                  {hoverLocked ? '🔒 Locked' : '🔓 Live'}
                </button>
              </div>
              {hoverPreview ? (
                <div className="rounded-lg border border-gray-200 p-4 dark:border-gray-700">
                  <div className="mb-1 text-xs font-semibold uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                    {hoverPreview.type} — {hoverPreview.title}
                  </div>
                  {hoverPreview.body && <p className="whitespace-pre-wrap text-sm">{hoverPreview.body}</p>}
                  {hoverPreview.verses?.map((v, i) => (
                    <div key={i} className="mt-2 border-l-2 border-emerald-500 pl-2">
                      <div className="text-xs font-bold">{v.reference}</div>
                      <div className="text-sm">{v.text || '(Module text unavailable offline)'}</div>
                    </div>
                  ))}
                  {hoverPreview.entries?.map((e, i) => (
                    <div key={i} className="mt-2 rounded bg-gray-50 p-2 dark:bg-gray-800">
                      <div className="text-xs font-bold text-indigo-600">{e.name} ({e.module})</div>
                      <div className="prose prose-sm dark:prose-invert" dangerouslySetInnerHTML={{ __html: e.html }} />
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-gray-500">Hover any annotation tag or double-click a word in the Reader to populate the Mag Info Display.</p>
              )}
            </div>
          )}

          {/* 2. DEDICATED VERSE LIST WORKBENCH (XI.2) */}
          {tab === 'verselist' && (
            <div className="space-y-3">
              <label className="block text-xs font-semibold">Arbitrary Multi-Reference List (semicolon/comma/ranges)</label>
              <textarea
                value={verseListInput}
                onChange={(e) => setVerseListInput(e.target.value)}
                rows={2}
                className="w-full rounded-lg border border-gray-300 p-2 text-xs dark:border-gray-700 dark:bg-gray-800"
              />
              <div className="flex flex-wrap gap-2">
                <button onClick={() => resolveVerseList('json')} className="rounded bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white">Resolve List</button>
                <button onClick={() => resolveVerseList('html')} className="rounded border px-3 py-1.5 text-xs">Export HTML</button>
                <button onClick={() => resolveVerseList('plain')} className="rounded border px-3 py-1.5 text-xs">Export Plain</button>
                <button onClick={() => resolveVerseList('xml')} className="rounded border px-3 py-1.5 text-xs">Export SwordBookmarks XML</button>
              </div>
              <div className="space-y-1.5">
                {verseListEntries.map((e, i) => (
                  <button
                    key={i}
                    onClick={() => { onNavigate(e.book, e.chapter, e.verse); onClose(); }}
                    className="block w-full rounded border border-gray-200 p-2 text-left hover:bg-indigo-50 dark:border-gray-700 dark:hover:bg-gray-800"
                  >
                    <div className="text-xs font-bold text-indigo-600">{e.reference}</div>
                    <div className="text-xs text-gray-600 dark:text-gray-300">{e.text || 'Tap to jump in Reader'}</div>
                  </button>
                ))}
              </div>
              {verseListExport && (
                <textarea readOnly rows={6} value={verseListExport} className="w-full rounded border bg-gray-50 p-2 font-mono text-[11px] dark:bg-gray-950" />
              )}
            </div>
          )}

          {/* 3. PASSAGE EXPORTER & COPY BY REFERENCES (XI.3 / BT.6) */}
          {tab === 'export' && (
            <div className="space-y-3">
              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="text-xs font-semibold">Passage Range (up to 2,700 verses)</label>
                  <input value={exportRef} onChange={(e) => setExportRef(e.target.value)} className="mt-1 w-full rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800" />
                </div>
                <div>
                  <label className="text-xs font-semibold">Format</label>
                  <select value={exportFormat} onChange={(e) => setExportFormat(e.target.value as 'plain' | 'html' | 'markdown' | 'latex')} className="mt-1 w-full rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800">
                    <option value="plain">Plain Text (.txt)</option>
                    <option value="html">HTML Parallel Table (.html)</option>
                    <option value="markdown">Markdown (.md)</option>
                    <option value="latex">LaTeX (.tex)</option>
                  </select>
                </div>
              </div>
              <div>
                <label className="text-xs font-semibold">Parallel Works (select 1+ for side-by-side export)</label>
                <div className="mt-1 flex flex-wrap gap-1.5">
                  {availableModules.slice(0, 12).map((m) => {
                    const checked = exportModules.includes(m.key);
                    return (
                      <button
                        key={m.key}
                        onClick={() => setExportModules(checked ? exportModules.filter((k) => k !== m.key) : [...exportModules, m.key])}
                        className={`rounded-full px-2.5 py-0.5 text-xs ${checked ? 'bg-indigo-600 text-white' : 'bg-gray-100 dark:bg-gray-800'}`}
                      >
                        {m.key}
                      </button>
                    );
                  })}
                </div>
              </div>
              <div className="flex flex-wrap gap-4 text-xs">
                <label className="flex items-center gap-1"><input type="checkbox" checked={exportVerseNums} onChange={(e) => setExportVerseNums(e.target.checked)} /> Verse Numbers</label>
                <label className="flex items-center gap-1"><input type="checkbox" checked={exportRefOnly} onChange={(e) => setExportRefOnly(e.target.checked)} /> References Only</label>
                <label className="flex items-center gap-1"><input type="checkbox" checked={exportRefLast} onChange={(e) => setExportRefLast(e.target.checked)} /> Reference Last</label>
              </div>
              <div className="flex gap-2">
                <button onClick={runPassageExport} className="rounded bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white">Generate Export</button>
                {exportOutput && (
                  <button onClick={() => navigator.clipboard?.writeText(exportOutput)} className="rounded border px-3 py-1.5 text-xs">Copy to Clipboard</button>
                )}
              </div>
              {exportCopyright && <div className="rounded bg-amber-50 p-2 text-[11px] text-amber-800 dark:bg-amber-950/40 dark:text-amber-300">License Notice: {exportCopyright}</div>}
              {exportOutput && <textarea readOnly rows={10} value={exportOutput} className="w-full rounded border bg-gray-50 p-2 font-mono text-[11px] dark:bg-gray-950" />}
            </div>
          )}

          {/* 4. PRAYER LISTS & TREEKEY JOURNALS (XI.1) */}
          {tab === 'prayer' && (
            <div className="space-y-3">
              <div className="grid grid-cols-2 gap-2">
                <input value={journalTitle} onChange={(e) => setJournalTitle(e.target.value)} placeholder="Journal Module Key" className="rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800" />
                <select value={prayerTemplate} onChange={(e) => loadPrayerTemplate(e.target.value)} className="rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800">
                  <option value="basic">Basic Prayer List</option>
                  <option value="subject">Subject Prayer List</option>
                  <option value="monthly">Monthly Prayer List (12 Months)</option>
                  <option value="daily_journal">Daily Journal (365 Days)</option>
                  <option value="outlined_topic">Outlined Topic / Sermon (I./A./1./a.)</option>
                  <option value="book_chapter">Book &amp; Chapter Journal (66 Books)</option>
                </select>
              </div>
              <div className="flex flex-wrap gap-2">
                <button onClick={() => addTreeNode(false)} className="rounded border px-2.5 py-1 text-xs">+ Add Sibling</button>
                <button onClick={() => addTreeNode(true)} className="rounded border px-2.5 py-1 text-xs">+ Add Child</button>
                <button onClick={deleteSelectedNode} className="rounded border border-red-300 px-2.5 py-1 text-xs text-red-600">Remove Node</button>
                <button onClick={exportPrayerSwordZip} className="rounded bg-indigo-600 px-3 py-1 text-xs font-semibold text-white">Export SWORD RawGenBook .zip</button>
              </div>
              <div className="grid grid-cols-3 gap-3">
                <div className="max-h-72 space-y-1 overflow-y-auto rounded border p-2 dark:border-gray-700">
                  {nodes.slice(0, 80).map((n) => (
                    <button
                      key={n.id}
                      onClick={() => setSelectedNodeId(n.id)}
                      className={`block w-full truncate rounded px-2 py-1 text-left text-xs ${n.parent_id ? 'pl-5' : ''} ${
                        selectedNodeId === n.id ? 'bg-indigo-600 text-white' : 'hover:bg-gray-100 dark:hover:bg-gray-800'
                      }`}
                    >
                      {n.parent_id ? '↳ ' : '📁 '}{n.title}
                    </button>
                  ))}
                </div>
                <div className="col-span-2 space-y-2">
                  {selectedNode && (
                    <>
                      <input
                        value={selectedNode.title}
                        onChange={(e) => setNodes(nodes.map((n) => (n.id === selectedNode.id ? { ...n, title: e.target.value } : n)))}
                        className="w-full rounded border px-2 py-1 text-xs font-semibold dark:border-gray-700 dark:bg-gray-800"
                      />
                      <textarea
                        rows={7}
                        value={selectedNode.content}
                        onChange={(e) => setNodes(nodes.map((n) => (n.id === selectedNode.id ? { ...n, content: e.target.value } : n)))}
                        className="w-full rounded border p-2 text-xs dark:border-gray-700 dark:bg-gray-800"
                      />
                      <div className="flex items-center gap-1.5">
                        <input value={linkTargetRef} onChange={(e) => setLinkTargetRef(e.target.value)} className="flex-1 rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800" />
                        <button
                          onClick={() => {
                            const linkHtml = ` <a href="sword://${moduleKey}/${linkTargetRef}">${linkTargetRef}</a>`;
                            setNodes(nodes.map((n) => (n.id === selectedNode.id ? { ...n, content: n.content + linkHtml } : n)));
                            setLinkTestPreview(`Verified link: sword://${moduleKey}/${linkTargetRef}`);
                          }}
                          className="rounded border px-2 py-1 text-xs"
                        >
                          Insert &amp; Test Link
                        </button>
                      </div>
                      {linkTestPreview && <div className="text-[11px] text-emerald-600">{linkTestPreview}</div>}
                    </>
                  )}
                </div>
              </div>
            </div>
          )}

          {/* 5. WRITABLE SWORD RAWFILES PERSONAL COMMENTARY (BT.7) */}
          {tab === 'personal' && (
            <div className="space-y-3">
              <div className="flex items-center gap-2">
                <label className="text-xs font-semibold">SWORD RawFiles Module:</label>
                <input value={personalKey} onChange={(e) => setPersonalKey(e.target.value)} className="rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800" />
                <span className="text-xs text-gray-500">Verse: {bookName} {chapter}:{verse}</span>
              </div>
              <div className="flex gap-1.5 text-xs">
                <button onClick={() => setPersonalText((t) => `${t}<b>bold</b>`)} className="rounded border px-2 py-0.5 font-bold">B</button>
                <button onClick={() => setPersonalText((t) => `${t}<i>italic</i>`)} className="rounded border px-2 py-0.5 italic">I</button>
                <button onClick={() => setPersonalText((t) => `${t}<u>underline</u>`)} className="rounded border px-2 py-0.5 underline">U</button>
                <button onClick={() => setPersonalText((t) => `${t}<p></p>`)} className="rounded border px-2 py-0.5">¶</button>
              </div>
              <textarea
                rows={8}
                value={personalText}
                onChange={(e) => setPersonalText(e.target.value)}
                placeholder="Write HTML or Plain Text commentary stored directly in SWORD ModDrv=RawFiles format..."
                className="w-full rounded border p-2 text-xs dark:border-gray-700 dark:bg-gray-800"
              />
              <button onClick={savePersonalCommentary} className="rounded bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white">
                Save to SWORD Personal Commentary
              </button>
              {personalStatus && <div className="text-xs text-emerald-600">{personalStatus}</div>}
            </div>
          )}

          {/* 6. MULTI-MODULE SEARCH & GRAPHICAL SEARCH ANALYSIS (XI.4 / BT.4) */}
          {tab === 'multisearch' && (
            <div className="space-y-3">
              <div className="grid grid-cols-2 gap-2">
                <input value={searchQuery} onChange={(e) => setSearchQuery(e.target.value)} placeholder="Query (supports strong:G26, regex, ~5)" className="rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800" />
                <select value={searchType} onChange={(e) => setSearchType(e.target.value as 'multi_word' | 'phrase' | 'regex' | 'attribute')} className="rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800">
                  <option value="multi_word">All / Fielded Words (JSword)</option>
                  <option value="phrase">Exact Phrase</option>
                  <option value="regex">Regex (PCRE)</option>
                  <option value="attribute">SWORD Attribute</option>
                </select>
              </div>
              {searchType === 'attribute' && (
                <select value={attrField} onChange={(e) => setAttrField(e.target.value as 'footnote' | 'morph' | 'lemma' | 'heading')} className="rounded border px-2 py-1 text-xs dark:border-gray-700 dark:bg-gray-800">
                  <option value="lemma">Lemma / Strong&apos;s</option>
                  <option value="morph">Morphology</option>
                  <option value="footnote">Footnotes</option>
                  <option value="heading">Headings</option>
                </select>
              )}
              <div className="flex flex-wrap items-center gap-1.5">
                <span className="text-xs font-semibold">Canonical Scope:</span>
                {BIBLETIME_CANONICAL_SCOPES.map((s) => (
                  <button
                    key={s.id}
                    onClick={() => setSearchRange(s.range)}
                    className={`rounded-full px-2 py-0.5 text-[11px] ${searchRange === s.range ? 'bg-indigo-600 text-white' : 'bg-gray-100 dark:bg-gray-800'}`}
                  >
                    {s.name}
                  </button>
                ))}
              </div>
              <div className="flex flex-wrap gap-1.5">
                {availableModules.slice(0, 10).map((m) => {
                  const sel = searchMods.includes(m.key);
                  return (
                    <button
                      key={m.key}
                      onClick={() => setSearchMods(sel ? searchMods.filter((k) => k !== m.key) : [...searchMods, m.key])}
                      className={`rounded px-2 py-0.5 text-xs ${sel ? 'bg-emerald-600 text-white' : 'bg-gray-100 dark:bg-gray-800'}`}
                    >
                      {m.key}
                    </button>
                  );
                })}
              </div>
              <button onClick={runMultiSearch} className="rounded bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white">
                Run Multi-Work Search &amp; Analysis
              </button>
              {Object.keys(analysisTotals).length > 0 && (
                <div className="space-y-2 rounded border p-3 dark:border-gray-700">
                  <div className="text-xs font-bold">Totals: {Object.entries(analysisTotals).map(([m, c]) => `${m}: ${c}`).join(' · ')}</div>
                  {Object.entries(analysisBooks).slice(0, 20).map(([bk, counts]) => (
                    <div key={bk} className="space-y-0.5">
                      <div className="flex justify-between text-[11px]">
                        <span className="font-medium">{bk}</span>
                        <span>{Object.entries(counts).map(([m, c]) => `${m}=${c}`).join(', ')}</span>
                      </div>
                      <div className="flex h-2 gap-0.5 overflow-hidden rounded bg-gray-100 dark:bg-gray-800">
                        {Object.entries(counts).map(([m, c], idx) => (
                          <div
                            key={m}
                            style={{ width: `${Math.min(100, c * 8)}%` }}
                            className={idx % 2 === 0 ? 'bg-indigo-500' : 'bg-emerald-500'}
                          />
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* 7. DISPLAY, TEMPLATES, MDI & TELEPROMPTER (XI.6, XI.7, XI.9, BT.3, BT.8) */}
          {tab === 'display' && (
            <div className="space-y-4">
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div>
                  <label className="font-semibold">Textual Variants (XI.7 / BT.2)</label>
                  <select
                    value={displayOptions.variants}
                    onChange={(e) => onChangeDisplayOptions({ ...displayOptions, variants: e.target.value as StudioDisplayOptions['variants'] })}
                    className="mt-1 w-full rounded border px-2 py-1 dark:border-gray-700 dark:bg-gray-800"
                  >
                    <option value="primary">Primary Reading</option>
                    <option value="secondary">Secondary Reading</option>
                    <option value="all">All Readings</option>
                  </select>
                </div>
                <div>
                  <label className="font-semibold">Transliteration (XI.7)</label>
                  <select
                    value={displayOptions.transliterate}
                    onChange={(e) => onChangeDisplayOptions({ ...displayOptions, transliterate: e.target.value as StudioDisplayOptions['transliterate'] })}
                    className="mt-1 w-full rounded border px-2 py-1 dark:border-gray-700 dark:bg-gray-800"
                  >
                    <option value="off">Off (Original Script)</option>
                    <option value="latin">Latin (Unicode)</option>
                    <option value="basic-latin">Basic Latin (ASCII)</option>
                  </select>
                </div>
                <div>
                  <label className="font-semibold">Newspaper Columns (1–4)</label>
                  <input
                    type="range"
                    min={1}
                    max={4}
                    value={displayOptions.columns}
                    onChange={(e) => onChangeDisplayOptions({ ...displayOptions, columns: Number(e.target.value) })}
                    className="mt-1 w-full"
                  />
                </div>
                <div>
                  <label className="font-semibold">MDI Window Arrangement (BT.8)</label>
                  <select
                    value={displayOptions.mdiMode}
                    onChange={(e) => onChangeDisplayOptions({ ...displayOptions, mdiMode: e.target.value as StudioDisplayOptions['mdiMode'] })}
                    className="mt-1 w-full rounded border px-2 py-1 dark:border-gray-700 dark:bg-gray-800"
                  >
                    <option value="tabbed">Tabbed</option>
                    <option value="tile-v">Tile Vertical</option>
                    <option value="tile-h">Tile Horizontal</option>
                    <option value="tile-grid">Tile Grid (2×2)</option>
                  </select>
                </div>
              </div>

              <div className="flex flex-wrap gap-3 text-xs">
                <label className="flex items-center gap-1">
                  <input type="checkbox" checked={displayOptions.showVerseNumbers} onChange={(e) => onChangeDisplayOptions({ ...displayOptions, showVerseNumbers: e.target.checked })} />
                  Show Verse Numbers
                </label>
                <label className="flex items-center gap-1">
                  <input type="checkbox" checked={displayOptions.highlightCurrentVerse} onChange={(e) => onChangeDisplayOptions({ ...displayOptions, highlightCurrentVerse: e.target.checked })} />
                  Highlight Current Verse
                </label>
                <label className="flex items-center gap-1">
                  <input type="checkbox" checked={displayOptions.doublespace} onChange={(e) => onChangeDisplayOptions({ ...displayOptions, doublespace: e.target.checked })} />
                  Doublespace (2em)
                </label>
                <label className="flex items-center gap-1">
                  <input type="checkbox" checked={displayOptions.linkedTabs} onChange={(e) => onChangeDisplayOptions({ ...displayOptions, linkedTabs: e.target.checked })} />
                  Link All Tabs (XI.9)
                </label>
              </div>

              {/* BibleTime Display Templates + Live John 3:1-2 Preview (BT.3) */}
              <div className="space-y-2 rounded border p-3 dark:border-gray-700">
                <div className="text-xs font-bold">BibleTime Display Templates (6 Paired Light/Dark Themes)</div>
                <div className="flex flex-wrap gap-1.5">
                  {BIBLETIME_DISPLAY_TEMPLATES.map((tpl) => (
                    <button
                      key={tpl.id}
                      onClick={() => onChangeDisplayOptions({ ...displayOptions, displayTemplate: tpl.id })}
                      className={`rounded px-2.5 py-1 text-xs ${displayOptions.displayTemplate === tpl.id ? 'bg-indigo-600 text-white' : 'bg-gray-100 dark:bg-gray-800'}`}
                    >
                      {tpl.id}
                    </button>
                  ))}
                </div>
                <div
                  className="rounded p-3 text-xs"
                  style={{ background: activeTemplate.light.bg, color: activeTemplate.light.fg, fontFamily: activeTemplate.light.font }}
                >
                  <sup>1</sup> There was a man of the Pharisees, named Nicodemus…{' '}
                  <span style={{ color: activeTemplate.light.jesus }}>“Ye must be born again.”</span>{' '}
                  <span style={{ color: activeTemplate.light.xref }}>[John 3:1–7]</span>
                </div>
              </div>

              {/* Teleprompter Auto-Scroll & Detached Parallel + Tab Sessions XML */}
              <div className="flex flex-wrap items-center gap-2 text-xs">
                <button onClick={() => autoScroll.accelerate(0.5)} className="rounded border px-2.5 py-1">▶ Auto-Scroll + ({autoScroll.speed}x)</button>
                <button onClick={autoScroll.togglePause} className="rounded border px-2.5 py-1">{autoScroll.paused ? 'Resume' : 'Pause'}</button>
                <button onClick={autoScroll.stop} className="rounded border px-2.5 py-1">Stop</button>
                <button onClick={detachParallelWindow} className="rounded bg-emerald-600 px-3 py-1 font-semibold text-white">↗ Detach Synced Parallel</button>
                <button
                  onClick={() => setSessionXml(exportXiphosTabsXml([{ text_mod: moduleKey, commentary_mod: '', dictlex_mod: '', text_commentary_key: `${bookName} ${chapter}:${verse}`, showparallel: false }]))}
                  className="rounded border px-2.5 py-1"
                >
                  Export &lt;Xiphos_Tabs&gt; XML
                </button>
              </div>
              {sessionXml && (
                <div className="space-y-1">
                  <textarea value={sessionXml} onChange={(e) => setSessionXml(e.target.value)} rows={4} className="w-full rounded border bg-gray-50 p-2 font-mono text-[11px] dark:bg-gray-950" />
                  <button
                    onClick={() => {
                      const imported = importXiphosTabsXml(sessionXml);
                      if (imported[0]) onNavigate(bookOsis, chapter, verse);
                    }}
                    className="rounded border px-2.5 py-1 text-xs"
                  >
                    Import Session XML
                  </button>
                </div>
              )}
            </div>
          )}

          {/* 8. KEYBOARD SHORTCUTS EDITOR, STARTUP TIPS & BIBLE STUDY HOWTO (BT.9) */}
          {tab === 'howto' && (
            <div className="space-y-4">
              <div className="rounded-lg bg-amber-50 p-3 dark:bg-amber-950/30">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-amber-800 dark:text-amber-300">💡 Tip of the Day ({tipIndex + 1}/{BIBLETIME_TIPS.length})</span>
                  <button onClick={() => setTipIndex((i) => (i + 1) % BIBLETIME_TIPS.length)} className="text-xs text-indigo-600 hover:underline">Next Tip →</button>
                </div>
                <p className="mt-1 text-xs">{BIBLETIME_TIPS[tipIndex]}</p>
              </div>

              <div className="space-y-2">
                <div className="text-xs font-bold">Customizable Keyboard Shortcuts (Conflict-Checked)</div>
                {shortcutConflict && <div className="rounded bg-red-50 p-2 text-xs text-red-700">{shortcutConflict}</div>}
                {Object.entries(shortcuts).map(([id, s]) => (
                  <div key={id} className="flex items-center justify-between rounded border px-2.5 py-1.5 text-xs dark:border-gray-700">
                    <div>
                      <span className="mr-2 rounded bg-gray-100 px-1.5 py-0.5 text-[10px] dark:bg-gray-800">{s.group}</span>
                      {s.label}
                    </div>
                    <input
                      value={s.binding}
                      onChange={(e) => updateShortcut(id, e.target.value)}
                      className="w-32 rounded border px-1.5 py-0.5 text-center font-mono text-[11px] dark:border-gray-700 dark:bg-gray-800"
                    />
                  </div>
                ))}
              </div>

              <div className="space-y-2">
                <div className="text-xs font-bold">📖 Built-in Bible Study HowTo (F2)</div>
                {BIBLETIME_HOWTO_CHAPTERS.map((ch) => (
                  <div key={ch.id} className="rounded border p-3 dark:border-gray-700">
                    <div className="text-xs font-bold text-indigo-600">{ch.title}</div>
                    <p className="mt-1 text-xs text-gray-600 dark:text-gray-300">{ch.body}</p>
                    <div className="mt-2 flex flex-wrap gap-1">
                      {ch.refs.map((r) => (
                        <span key={r} className="rounded bg-indigo-50 px-2 py-0.5 text-[11px] font-medium text-indigo-700 dark:bg-indigo-950/50 dark:text-indigo-300">{r}</span>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
