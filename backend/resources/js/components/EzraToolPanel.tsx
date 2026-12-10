import { useEffect, useState } from 'react';
import { parseSwordUrl } from '@/utils/swordUrl';

export type EzraToolTab = 'tags' | 'stats' | 'word_study' | 'dictionary' | 'commentary' | 'compare' | 'note_files';

interface TagItem {
    id: string;
    name: string;
    color?: string;
    global_count?: number;
    book_count?: number;
    tag_group_ids?: string[];
    last_used_at?: string | null;
}

interface TagGroupItem {
    id: string;
    title: string;
    tag_ids: string[];
    tag_count: number;
    book_tag_count: number;
}

interface NoteFileItem {
    id: string;
    title: string;
    notes_count?: number;
}

interface EzraToolPanelProps {
    activeTab: EzraToolTab;
    onTabChange: (tab: EzraToolTab) => void;
    onClose: () => void;
    moduleKey: string;
    bookOsis: string;
    bookName: string;
    chapter: number;
    selectedVerses: number[];
    activeStrongs?: string | null;
    activeWord?: string | null;
    activeNoteFileId: string | null;
    onActiveNoteFileChange: (id: string | null) => void;
    activeTagGroupId: string | null;
    onActiveTagGroupChange: (id: string | null) => void;
    onTagsChanged?: () => void;
    onHighFrequencyTagsLoaded?: (tagIds: string[]) => void;
    onOpenTagPopup?: (tagId: string, tagName: string) => void;
}

const CSRF = () => document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';

const TABS: Array<{ id: EzraToolTab; label: string; icon: string }> = [
    { id: 'tags', label: 'Tags', icon: '🏷️' },
    { id: 'stats', label: 'Stats', icon: '📊' },
    { id: 'word_study', label: 'Word', icon: '🔤' },
    { id: 'dictionary', label: 'Dict', icon: '📖' },
    { id: 'commentary', label: 'Comm', icon: '💬' },
    { id: 'compare', label: 'Comp', icon: '⚖️' },
    { id: 'note_files', label: 'Files', icon: '📓' },
];

export default function EzraToolPanel({
    activeTab,
    onTabChange,
    onClose,
    moduleKey,
    bookOsis,
    bookName,
    chapter,
    selectedVerses,
    activeStrongs,
    activeWord,
    activeNoteFileId,
    onActiveNoteFileChange,
    activeTagGroupId,
    onActiveTagGroupChange,
    onTagsChanged,
    onHighFrequencyTagsLoaded,
    onOpenTagPopup,
}: EzraToolPanelProps) {
    const [width, setWidth] = useState<number>(() => {
        const saved = Number(localStorage.getItem('ezra_tool_panel_width') || '380');
        return Number.isFinite(saved) && saved >= 280 && saved <= 640 ? saved : 380;
    });

    // Tags & Tag Groups
    const [tags, setTags] = useState<TagItem[]>([]);
    const [tagGroups, setTagGroups] = useState<TagGroupItem[]>([]);
    const [tagFilter, setTagFilter] = useState<'all' | 'assigned' | 'unassigned' | 'recently_used'>('all');
    const [tagSearch, setTagSearch] = useState('');
    const [newTagName, setNewTagName] = useState('');
    const [newGroupTitle, setNewGroupTitle] = useState('');
    const [lastAssignedTag, setLastAssignedTag] = useState<{ id: string; name: string } | null>(() => {
        try {
            const raw = localStorage.getItem('ezra_last_assigned_tag');
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    });

    // Book Tag Statistics
    const [bookStats, setBookStats] = useState<{
        overall_tag_count: number;
        most_frequent: Array<{ tag_id: string; name: string; count: number; percentage: number }>;
        less_frequent: Array<{ tag_id: string; name: string; count: number; percentage: number }>;
    } | null>(null);

    // Word Study
    const [wordStudyQuery, setWordStudyQuery] = useState(activeStrongs || activeWord || 'G26');
    const [wordStudyHistory, setWordStudyHistory] = useState<string[]>([]);
    const [wordStudyData, setWordStudyData] = useState<any>(null);

    // Dictionary (Non-Strong's + alphabetical letter accordions)
    const [dictModules, setDictModules] = useState<Array<{ id: string; key: string; name: string }>>([]);
    const [selectedDict, setSelectedDict] = useState('');
    const [dictSearch, setDictSearch] = useState('');
    const [dictLetters, setDictLetters] = useState<Array<{ letter: string; count: number; keys: string[] }>>([]);
    const [openLetter, setOpenLetter] = useState<string | null>(null);
    const [dictEntry, setDictEntry] = useState<{ key: string; text: string } | null>(null);

    // Stacked Multi-Commentary + Footnotes
    const [multiComm, setMultiComm] = useState<{
        reference: string;
        commentaries: Array<{ module: { key: string; name: string }; entries: Array<{ verse: number; text: string }>; has_content: boolean }>;
        footnotes: Array<{ verse: number; text: string }>;
    } | null>(null);
    const [collapsedComm, setCollapsedComm] = useState<Record<string, boolean>>({});
    const [hiddenComm, setHiddenComm] = useState<Record<string, boolean>>({});
    const [showCommConfig, setShowCommConfig] = useState(false);

    // Live Multi-Verse Compare
    const [compareRows, setCompareRows] = useState<Array<{ module_key: string; module_name: string; direction: string; text: string }>>([]);
    const [compareRef, setCompareRef] = useState('');

    // Note Files
    const [noteFiles, setNoteFiles] = useState<NoteFileItem[]>([]);
    const [standardNoteCount, setStandardNoteCount] = useState(0);
    const [newNoteFileTitle, setNewNoteFileTitle] = useState('');

    const [toast, setToast] = useState<string | null>(null);
    const notify = (msg: string) => {
        setToast(msg);
        setTimeout(() => setToast(null), 2200);
    };

    const startResize = (e: React.MouseEvent) => {
        e.preventDefault();
        const startX = e.clientX;
        const startW = width;
        const onMove = (ev: MouseEvent) => {
            const next = Math.max(280, Math.min(640, startW + (startX - ev.clientX)));
            setWidth(next);
            localStorage.setItem('ezra_tool_panel_width', String(next));
        };
        const onUp = () => {
            window.removeEventListener('mousemove', onMove);
            window.removeEventListener('mouseup', onUp);
        };
        window.addEventListener('mousemove', onMove);
        window.addEventListener('mouseup', onUp);
    };

    // Load Tags & Tag Groups
    const refreshTags = async () => {
        try {
            const groupParam = activeTagGroupId ? `&tag_group_id=${encodeURIComponent(activeTagGroupId)}` : '';
            const [tRes, gRes] = await Promise.all([
                fetch(`/api/v1/labels?book_osis_id=${encodeURIComponent(bookOsis)}&filter=${tagFilter}${groupParam}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' }),
                fetch(`/api/v1/tag-groups?book_osis_id=${encodeURIComponent(bookOsis)}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' }),
            ]);
            if (tRes.ok) {
                const tj = await tRes.json();
                setTags(tj.data ?? []);
            }
            if (gRes.ok) {
                const gj = await gRes.json();
                setTagGroups(gj.data ?? []);
            }
        } catch {
            // ignore
        }
    };

    useEffect(() => {
        if (activeTab === 'tags') refreshTags();
    }, [activeTab, bookOsis, tagFilter, activeTagGroupId]);

    // Load Book Tag Statistics
    useEffect(() => {
        if (activeTab !== 'stats') return;
        const groupParam = activeTagGroupId ? `?tag_group_id=${encodeURIComponent(activeTagGroupId)}` : '';
        fetch(`/api/v1/tags/book-statistics/${encodeURIComponent(bookOsis)}${groupParam}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' })
            .then(r => (r.ok ? r.json() : null))
            .then(j => {
                if (!j?.data) return;
                setBookStats(j.data);
                onHighFrequencyTagsLoaded?.(j.data.high_frequency_tag_ids ?? []);
            })
            .catch(() => {});
    }, [activeTab, bookOsis, activeTagGroupId]);

    // Load Word Study
    const loadWordStudy = async (key: string, pushHistory = true) => {
        const clean = key.trim();
        if (!clean) return;
        if (pushHistory && wordStudyQuery && wordStudyQuery !== clean) {
            setWordStudyHistory(prev => [...prev.slice(-9), wordStudyQuery]);
        }
        setWordStudyQuery(clean);
        try {
            const res = await fetch(`/api/v1/word-study/${encodeURIComponent(clean)}?module=${encodeURIComponent(moduleKey)}`, {
                headers: { Accept: 'application/json' },
                credentials: 'same-origin',
            });
            if (res.ok) setWordStudyData(await res.json());
        } catch {
            // ignore
        }
    };

    useEffect(() => {
        if (activeStrongs || activeWord) {
            loadWordStudy(activeStrongs || activeWord || '', false);
        }
    }, [activeStrongs, activeWord]);

    useEffect(() => {
        if (activeTab === 'word_study' && !wordStudyData && wordStudyQuery) {
            loadWordStudy(wordStudyQuery, false);
        }
    }, [activeTab]);

    // Load Non-Strong's Dictionaries & Letter Accordions
    useEffect(() => {
        if (activeTab !== 'dictionary') return;
        fetch('/api/v1/dictionaries?non_strongs=1', { headers: { Accept: 'application/json' }, credentials: 'same-origin' })
            .then(r => (r.ok ? r.json() : null))
            .then(j => {
                const list = j?.data ?? [];
                setDictModules(list);
                if (!selectedDict && list.length > 0) setSelectedDict(list[0].id);
            })
            .catch(() => {});
    }, [activeTab]);

    useEffect(() => {
        if (activeTab !== 'dictionary' || !selectedDict) return;
        const qParam = dictSearch ? `?q=${encodeURIComponent(dictSearch)}` : '';
        fetch(`/api/v1/dictionaries/${encodeURIComponent(selectedDict)}/letters${qParam}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' })
            .then(r => (r.ok ? r.json() : null))
            .then(j => setDictLetters(j?.data?.letters ?? []))
            .catch(() => {});
    }, [activeTab, selectedDict, dictSearch]);

    // Load Stacked Multi-Commentary + Footnotes
    const activeVerseNum = selectedVerses.length > 0 ? Math.min(...selectedVerses) : 1;
    const activeVerseEnd = selectedVerses.length > 0 ? Math.max(...selectedVerses) : activeVerseNum;

    useEffect(() => {
        if (activeTab !== 'commentary') return;
        fetch(
            `/api/v1/commentaries/verse?book=${encodeURIComponent(bookOsis)}&chapter=${chapter}&verse=${activeVerseNum}&verse_end=${activeVerseEnd}&bible_module=${encodeURIComponent(moduleKey)}`,
            { headers: { Accept: 'application/json' }, credentials: 'same-origin' },
        )
            .then(r => (r.ok ? r.json() : null))
            .then(j => j?.data && setMultiComm(j.data))
            .catch(() => {});
    }, [activeTab, bookOsis, chapter, activeVerseNum, activeVerseEnd, moduleKey]);

    // Load Live Multi-Verse Compare
    useEffect(() => {
        if (activeTab !== 'compare') return;
        fetch(`/api/read/compare/${encodeURIComponent(bookOsis)}/${chapter}/${activeVerseNum}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' })
            .then(r => (r.ok ? r.json() : null))
            .then(j => {
                if (!j) return;
                setCompareRef(`${bookName} ${chapter}:${activeVerseNum}`);
                const list = (j.comparisons ?? j.data?.versions ?? []).map((c: any) => ({
                    module_key: c.module_key ?? c.key ?? '',
                    module_name: c.module_name ?? c.name ?? '',
                    direction: c.direction ?? 'ltr',
                    text: c.text ?? '',
                }));
                setCompareRows(list);
            })
            .catch(() => {});
    }, [activeTab, bookOsis, chapter, activeVerseNum]);

    // Load Note Files
    const refreshNoteFiles = async () => {
        try {
            const r = await fetch('/api/v1/note-files', { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
            if (r.ok) {
                const j = await r.json();
                setStandardNoteCount(j?.data?.standard_notes_count ?? 0);
                setNoteFiles(j?.data?.note_files ?? []);
            }
        } catch {
            // ignore
        }
    };

    useEffect(() => {
        if (activeTab === 'note_files') refreshNoteFiles();
    }, [activeTab]);

    // Tag Assignment handler
    const assignTagToSelected = async (tag: TagItem) => {
        const versesToTag = selectedVerses.length > 0 ? selectedVerses : [1];
        const res = await fetch('/api/v1/verse-tags/batch', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
            credentials: 'same-origin',
            body: JSON.stringify({
                tag_id: tag.id,
                verses: versesToTag.map(v => ({ book_osis_id: bookOsis, chapter_number: chapter, verse_number: v })),
            }),
        });
        if (res.ok) {
            const saved = { id: tag.id, name: tag.name };
            setLastAssignedTag(saved);
            localStorage.setItem('ezra_last_assigned_tag', JSON.stringify(saved));
            notify(`Tagged ${versesToTag.length} verse(s) with "${tag.name}"`);
            refreshTags();
            onTagsChanged?.();
        }
    };

    const createTag = async () => {
        if (!newTagName.trim()) return;
        const res = await fetch('/api/v1/labels', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
            credentials: 'same-origin',
            body: JSON.stringify({ name: newTagName.trim() }),
        });
        if (res.ok) {
            const j = await res.json();
            const createdId = j?.data?.id;
            if (createdId && activeTagGroupId) {
                await fetch(`/api/v1/tag-groups/${activeTagGroupId}/tags`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
                    credentials: 'same-origin',
                    body: JSON.stringify({ tag_ids: [createdId] }),
                });
            }
            setNewTagName('');
            refreshTags();
            notify('Tag created');
        }
    };

    const createTagGroup = async () => {
        if (!newGroupTitle.trim()) return;
        const res = await fetch('/api/v1/tag-groups', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
            credentials: 'same-origin',
            body: JSON.stringify({ title: newGroupTitle.trim() }),
        });
        if (res.ok) {
            setNewGroupTitle('');
            refreshTags();
            notify('Tag group created');
        }
    };

    const createNoteFile = async () => {
        if (!newNoteFileTitle.trim()) return;
        const res = await fetch('/api/v1/note-files', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
            credentials: 'same-origin',
            body: JSON.stringify({ title: newNoteFileTitle.trim() }),
        });
        if (res.ok) {
            setNewNoteFileTitle('');
            refreshNoteFiles();
            notify('Note file created');
        }
    };

    const handleSwordLinkClick = (e: React.MouseEvent<HTMLDivElement>) => {
        const anchor = (e.target as HTMLElement).closest('a');
        if (!anchor) return;
        const parsed = parseSwordUrl(anchor.getAttribute('href') || '');
        if (!parsed) return;
        e.preventDefault();
        if (parsed.kind === 'strongs') {
            onTabChange('word_study');
            loadWordStudy(parsed.targetKey);
        } else if (parsed.kind === 'dictionary') {
            onTabChange('dictionary');
            setDictSearch(parsed.targetKey);
        }
    };

    const filteredTags = tagSearch.trim()
        ? tags.filter(t => t.name.toLowerCase().includes(tagSearch.toLowerCase()))
        : tags;

    return (
        <aside
            style={{ width }}
            className="relative hidden lg:flex flex-none flex-col border-l border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 overflow-hidden"
        >
            {/* Drag-resize handle */}
            <div
                onMouseDown={startResize}
                title="Drag to resize Study Panel"
                className="absolute inset-y-0 left-0 w-1.5 cursor-col-resize hover:bg-indigo-400/50 transition-colors"
            />

            {/* 7-Tool Tab Bar */}
            <div className="flex items-center border-b border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-gray-950 px-1.5 py-1 gap-0.5 overflow-x-auto">
                {TABS.map(t => (
                    <button
                        key={t.id}
                        type="button"
                        onClick={() => onTabChange(t.id)}
                        className={`flex items-center gap-1 rounded-md px-2 py-1.5 text-[11px] font-medium whitespace-nowrap transition-colors ${
                            activeTab === t.id
                                ? 'bg-indigo-600 text-white shadow-sm'
                                : 'text-gray-600 dark:text-gray-400 hover:bg-gray-200 dark:hover:bg-gray-800'
                        }`}
                    >
                        <span>{t.icon}</span>
                        <span>{t.label}</span>
                    </button>
                ))}
                <button
                    type="button"
                    onClick={onClose}
                    className="ml-auto rounded px-1.5 py-1 text-xs text-gray-400 hover:text-gray-700 dark:hover:text-gray-200"
                    title="Close Study Panel"
                >
                    ✕
                </button>
            </div>

            {toast && (
                <div className="bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white">{toast}</div>
            )}

            <div className="flex-1 overflow-y-auto p-3.5 text-xs space-y-3" onClick={handleSwordLinkClick}>
                {/* 1. TAG ASSIGNMENT PANEL */}
                {activeTab === 'tags' && (
                    <>
                        <div className="flex items-center justify-between">
                            <span className="font-semibold text-gray-800 dark:text-gray-200">
                                Tag Assignment ({selectedVerses.length > 0 ? `${selectedVerses.length} selected` : `${bookName} ${chapter}`})
                            </span>
                            {lastAssignedTag && selectedVerses.length > 0 && (
                                <button
                                    type="button"
                                    onClick={() => assignTagToSelected({ id: lastAssignedTag.id, name: lastAssignedTag.name })}
                                    className="rounded bg-indigo-50 dark:bg-indigo-950/60 px-2 py-1 text-[11px] font-medium text-indigo-700 dark:text-indigo-300 hover:bg-indigo-100"
                                >
                                    + Last: {lastAssignedTag.name}
                                </button>
                            )}
                        </div>

                        {/* Tag Group Selector */}
                        <div className="flex gap-1.5">
                            <select
                                value={activeTagGroupId ?? ''}
                                onChange={e => onActiveTagGroupChange(e.target.value || null)}
                                className="flex-1 rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1.5 text-xs"
                            >
                                <option value="">All Tag Groups ({tags.length})</option>
                                {tagGroups.map(g => (
                                    <option key={g.id} value={g.id}>
                                        {g.title} ({g.book_tag_count} | {g.tag_count})
                                    </option>
                                ))}
                            </select>
                        </div>

                        {/* Filter Modes: All / Assigned / Unassigned / Recent */}
                        <div className="grid grid-cols-4 gap-1">
                            {(['all', 'assigned', 'unassigned', 'recently_used'] as const).map(mode => (
                                <button
                                    key={mode}
                                    type="button"
                                    onClick={() => setTagFilter(mode)}
                                    className={`rounded px-1.5 py-1 text-[10px] font-medium capitalize ${
                                        tagFilter === mode
                                            ? 'bg-indigo-600 text-white'
                                            : 'bg-gray-100 dark:bg-gray-800 text-gray-600 dark:text-gray-300'
                                    }`}
                                >
                                    {mode === 'recently_used' ? 'Recent' : mode}
                                </button>
                            ))}
                        </div>

                        <input
                            type="text"
                            value={tagSearch}
                            onChange={e => setTagSearch(e.target.value)}
                            placeholder="Filter tags..."
                            className="w-full rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2.5 py-1.5 text-xs"
                        />

                        <div className="space-y-1 max-h-64 overflow-y-auto">
                            {filteredTags.map(tag => (
                                <div
                                    key={tag.id}
                                    className="flex items-center justify-between rounded-md border border-gray-100 dark:border-gray-800 px-2.5 py-1.5 hover:bg-gray-50 dark:hover:bg-gray-800/70"
                                >
                                    <button
                                        type="button"
                                        onClick={() => assignTagToSelected(tag)}
                                        className="flex items-center gap-2 text-left flex-1 truncate"
                                        title="Click to assign to selected verse(s)"
                                    >
                                        <span className="h-2.5 w-2.5 rounded-full flex-none" style={{ backgroundColor: tag.color || '#6366f1' }} />
                                        <span className="truncate font-medium text-gray-800 dark:text-gray-200">{tag.name}</span>
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => onOpenTagPopup?.(tag.id, tag.name)}
                                        className="ml-2 text-[10px] tabular-nums text-gray-500 hover:text-indigo-600"
                                        title="View tagged verses"
                                    >
                                        ({tag.book_count ?? 0} | {tag.global_count ?? 0})
                                    </button>
                                </div>
                            ))}
                            {filteredTags.length === 0 && <p className="text-gray-400 text-center py-4">No tags match filter.</p>}
                        </div>

                        {/* Quick Create Tag & Tag Group */}
                        <div className="border-t border-gray-200 dark:border-gray-800 pt-2.5 space-y-2">
                            <div className="flex gap-1.5">
                                <input
                                    type="text"
                                    value={newTagName}
                                    onChange={e => setNewTagName(e.target.value)}
                                    onKeyDown={e => e.key === 'Enter' && createTag()}
                                    placeholder="New tag name (emoji ok)..."
                                    className="flex-1 rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1 text-xs"
                                />
                                <button type="button" onClick={createTag} className="rounded-md bg-indigo-600 px-2.5 py-1 text-xs font-medium text-white">
                                    + Tag
                                </button>
                            </div>
                            <div className="flex gap-1.5">
                                <input
                                    type="text"
                                    value={newGroupTitle}
                                    onChange={e => setNewGroupTitle(e.target.value)}
                                    onKeyDown={e => e.key === 'Enter' && createTagGroup()}
                                    placeholder="New tag group..."
                                    className="flex-1 rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1 text-xs"
                                />
                                <button type="button" onClick={createTagGroup} className="rounded-md bg-gray-700 px-2.5 py-1 text-xs font-medium text-white">
                                    + Group
                                </button>
                            </div>
                        </div>
                    </>
                )}

                {/* 2. BOOK TAG STATISTICS PANEL */}
                {activeTab === 'stats' && (
                    <div className="space-y-3">
                        <div className="flex items-center justify-between">
                            <h3 className="font-bold text-gray-800 dark:text-gray-200">{bookName} Tag Statistics</h3>
                            <span className="text-gray-500">{bookStats?.overall_tag_count ?? 0} total</span>
                        </div>
                        {bookStats && bookStats.overall_tag_count > 0 ? (
                            <>
                                <div>
                                    <h4 className="mb-1.5 text-[11px] font-semibold uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                                        Most Frequently Used
                                    </h4>
                                    <div className="space-y-1">
                                        {bookStats.most_frequent.map(row => (
                                            <button
                                                key={row.tag_id}
                                                type="button"
                                                onClick={() => onOpenTagPopup?.(row.tag_id, row.name)}
                                                className="flex w-full items-center justify-between rounded bg-indigo-50/70 dark:bg-indigo-950/40 px-2.5 py-1.5 text-left hover:bg-indigo-100"
                                            >
                                                <span className="font-semibold text-indigo-900 dark:text-indigo-200">{row.name}</span>
                                                <span className="tabular-nums text-indigo-700 dark:text-indigo-300">
                                                    {row.count} ({row.percentage}%)
                                                </span>
                                            </button>
                                        ))}
                                    </div>
                                </div>
                                {bookStats.less_frequent.length > 0 && (
                                    <div>
                                        <h4 className="mb-1.5 text-[11px] font-semibold uppercase tracking-wide text-gray-500">
                                            Less Frequently Used
                                        </h4>
                                        <div className="space-y-1">
                                            {bookStats.less_frequent.map(row => (
                                                <button
                                                    key={row.tag_id}
                                                    type="button"
                                                    onClick={() => onOpenTagPopup?.(row.tag_id, row.name)}
                                                    className="flex w-full items-center justify-between rounded px-2.5 py-1 text-left hover:bg-gray-100 dark:hover:bg-gray-800"
                                                >
                                                    <span className="text-gray-700 dark:text-gray-300">{row.name}</span>
                                                    <span className="tabular-nums text-gray-500">
                                                        {row.count} ({row.percentage}%)
                                                    </span>
                                                </button>
                                            ))}
                                        </div>
                                    </div>
                                )}
                            </>
                        ) : (
                            <p className="py-6 text-center text-gray-400">No tagged verses in {bookName} yet.</p>
                        )}
                    </div>
                )}

                {/* 3. DEEP WORD STUDY PANEL */}
                {activeTab === 'word_study' && (
                    <div className="space-y-3">
                        <div className="flex gap-1.5">
                            <input
                                type="text"
                                value={wordStudyQuery}
                                onChange={e => setWordStudyQuery(e.target.value)}
                                onKeyDown={e => e.key === 'Enter' && loadWordStudy(wordStudyQuery)}
                                placeholder="Strong's (G26 / H430) or word..."
                                className="flex-1 rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2.5 py-1.5 text-xs"
                            />
                            <button
                                type="button"
                                onClick={() => loadWordStudy(wordStudyQuery)}
                                className="rounded-md bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white"
                            >
                                Study
                            </button>
                        </div>

                        {wordStudyHistory.length > 0 && (
                            <div className="flex flex-wrap items-center gap-1 text-[11px]">
                                <span className="text-gray-400">History:</span>
                                {wordStudyHistory.map((h, i) => (
                                    <button
                                        key={`${h}-${i}`}
                                        type="button"
                                        onClick={() => loadWordStudy(h, false)}
                                        className="rounded bg-gray-100 dark:bg-gray-800 px-1.5 py-0.5 text-indigo-600 dark:text-indigo-400 hover:underline"
                                    >
                                        {h}
                                    </button>
                                ))}
                            </div>
                        )}

                        {wordStudyData?.definition && (
                            <div className="rounded-lg border border-gray-200 dark:border-gray-800 p-3 space-y-2">
                                <div className="flex items-baseline justify-between gap-2">
                                    <div>
                                        <span className="text-lg font-bold text-gray-900 dark:text-white mr-2">
                                            {wordStudyData.definition.original}
                                        </span>
                                        {wordStudyData.definition.transliteration && (
                                            <span className="italic text-indigo-600 dark:text-indigo-400 mr-1.5">
                                                {wordStudyData.definition.transliteration}
                                            </span>
                                        )}
                                        {wordStudyData.definition.pronunciation && (
                                            <span className="text-gray-500">({wordStudyData.definition.pronunciation})</span>
                                        )}
                                    </div>
                                    <span className="rounded bg-indigo-100 dark:bg-indigo-950 px-1.5 py-0.5 font-mono text-[10px] font-bold text-indigo-700 dark:text-indigo-300">
                                        {wordStudyData.definition.strongs}
                                    </span>
                                </div>
                                <p className="text-gray-700 dark:text-gray-300 leading-relaxed whitespace-pre-line">
                                    {wordStudyData.definition.definition}
                                </p>
                                <div className="flex flex-wrap gap-2 pt-1">
                                    <button
                                        type="button"
                                        onClick={() => {
                                            navigator.clipboard?.writeText(
                                                `${wordStudyData.definition.strongs} ${wordStudyData.definition.original}: ${wordStudyData.definition.definition}`,
                                            );
                                            notify('Word study copied');
                                        }}
                                        className="rounded border border-gray-300 dark:border-gray-700 px-2 py-1 text-[11px]"
                                    >
                                        Copy Entry
                                    </button>
                                    {wordStudyData.blb_url && (
                                        <a
                                            href={wordStudyData.blb_url}
                                            target="_blank"
                                            rel="noopener noreferrer"
                                            className="rounded border border-indigo-300 dark:border-indigo-700 px-2 py-1 text-[11px] text-indigo-600 dark:text-indigo-400 hover:underline"
                                        >
                                            Blue Letter Bible ↗
                                        </a>
                                    )}
                                </div>
                            </div>
                        )}

                        {wordStudyData?.dictionaries?.length > 1 && (
                            <div className="space-y-2">
                                <h4 className="font-semibold text-gray-600 dark:text-gray-400">
                                    All Installed Lexicons ({wordStudyData.dictionaries.length})
                                </h4>
                                {wordStudyData.dictionaries.slice(1).map((d: any) => (
                                    <div key={d.module_key} className="rounded-lg border border-gray-200 dark:border-gray-800 p-2.5">
                                        <div className="font-semibold text-indigo-700 dark:text-indigo-300 mb-1">{d.module_name}</div>
                                        <p className="text-gray-700 dark:text-gray-300">{d.definition}</p>
                                    </div>
                                ))}
                            </div>
                        )}

                        {wordStudyData?.related_words?.length > 0 && (
                            <div>
                                <h4 className="mb-1.5 font-semibold text-gray-600 dark:text-gray-400">Related Strong&apos;s</h4>
                                <div className="flex flex-wrap gap-1.5">
                                    {wordStudyData.related_words.map((rw: any) => (
                                        <button
                                            key={rw.strongs}
                                            type="button"
                                            onClick={() => loadWordStudy(rw.strongs)}
                                            className="rounded bg-indigo-50 dark:bg-indigo-950/50 px-2 py-1 font-mono text-[11px] font-semibold text-indigo-700 dark:text-indigo-300 hover:bg-indigo-100"
                                        >
                                            {rw.strongs}
                                        </button>
                                    ))}
                                </div>
                            </div>
                        )}

                        {wordStudyData?.occurrences && (
                            <div className="rounded-lg bg-gray-50 dark:bg-gray-800/60 p-2.5">
                                <div className="font-semibold text-gray-700 dark:text-gray-200">
                                    Occurrences: {wordStudyData.occurrences.total} (OT: {wordStudyData.occurrences.ot} · NT: {wordStudyData.occurrences.nt})
                                </div>
                            </div>
                        )}
                    </div>
                )}

                {/* 4. DICTIONARY PANEL (Non-Strong's + Alphabetical Letter Accordions) */}
                {activeTab === 'dictionary' && (
                    <div className="space-y-2.5">
                        <select
                            value={selectedDict}
                            onChange={e => setSelectedDict(e.target.value)}
                            className="w-full rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1.5 text-xs"
                        >
                            {dictModules.length === 0 && <option value="">No non-Strong&apos;s dictionaries installed</option>}
                            {dictModules.map(d => (
                                <option key={d.id} value={d.id}>
                                    {d.name} ({d.key})
                                </option>
                            ))}
                        </select>
                        <input
                            type="text"
                            value={dictSearch}
                            onChange={e => setDictSearch(e.target.value)}
                            placeholder="Search dictionary headwords..."
                            className="w-full rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2.5 py-1.5 text-xs"
                        />
                        {dictEntry && (
                            <div className="rounded-lg border border-indigo-200 dark:border-indigo-800 bg-indigo-50/40 dark:bg-indigo-950/30 p-3">
                                <div className="flex items-center justify-between mb-1">
                                    <strong className="text-indigo-700 dark:text-indigo-300">{dictEntry.key}</strong>
                                    <button type="button" onClick={() => setDictEntry(null)} className="text-gray-400">✕</button>
                                </div>
                                <div
                                    className="prose prose-xs dark:prose-invert max-w-none"
                                    dangerouslySetInnerHTML={{ __html: dictEntry.text }}
                                />
                            </div>
                        )}
                        <div className="space-y-1">
                            {dictLetters.map(group => (
                                <div key={group.letter} className="rounded border border-gray-200 dark:border-gray-800">
                                    <button
                                        type="button"
                                        onClick={() => setOpenLetter(openLetter === group.letter ? null : group.letter)}
                                        className="flex w-full items-center justify-between px-2.5 py-1.5 font-semibold text-gray-800 dark:text-gray-200 hover:bg-gray-50 dark:hover:bg-gray-800"
                                    >
                                        <span>{group.letter}</span>
                                        <span className="text-gray-400">{group.count}</span>
                                    </button>
                                    {openLetter === group.letter && (
                                        <div className="border-t border-gray-100 dark:border-gray-800 max-h-48 overflow-y-auto p-1.5 space-y-0.5">
                                            {group.keys.map(k => (
                                                <button
                                                    key={k}
                                                    type="button"
                                                    onClick={async () => {
                                                        const res = await fetch(
                                                            `/api/v1/dictionaries/${encodeURIComponent(selectedDict)}/entry/${encodeURIComponent(k)}`,
                                                            { headers: { Accept: 'application/json' }, credentials: 'same-origin' },
                                                        );
                                                        if (res.ok) {
                                                            const j = await res.json();
                                                            setDictEntry({ key: k, text: j?.data?.text ?? '' });
                                                        }
                                                    }}
                                                    className="block w-full truncate rounded px-2 py-1 text-left text-gray-700 dark:text-gray-300 hover:bg-indigo-50 dark:hover:bg-indigo-950/40"
                                                >
                                                    {k}
                                                </button>
                                            ))}
                                        </div>
                                    )}
                                </div>
                            ))}
                        </div>
                    </div>
                )}

                {/* 5. STACKED MULTI-COMMENTARY + VERSE FOOTNOTES */}
                {activeTab === 'commentary' && (
                    <div className="space-y-2.5">
                        <div className="flex items-center justify-between">
                            <span className="font-bold text-gray-800 dark:text-gray-200">
                                {multiComm?.reference ?? `${bookName} ${chapter}:${activeVerseNum}`}
                            </span>
                            <button
                                type="button"
                                onClick={() => setShowCommConfig(v => !v)}
                                className="rounded border border-gray-300 dark:border-gray-700 px-2 py-0.5 text-[11px]"
                            >
                                Configure
                            </button>
                        </div>

                        {showCommConfig && multiComm && (
                            <div className="rounded-lg border border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-gray-800/70 p-2 space-y-1">
                                {multiComm.commentaries.map(c => (
                                    <label key={c.module.key} className="flex items-center gap-2 cursor-pointer">
                                        <input
                                            type="checkbox"
                                            checked={!hiddenComm[c.module.key]}
                                            onChange={() =>
                                                setHiddenComm(prev => ({ ...prev, [c.module.key]: !prev[c.module.key] }))
                                            }
                                        />
                                        <span>{c.module.name}</span>
                                    </label>
                                ))}
                            </div>
                        )}

                        {multiComm?.commentaries
                            .filter(c => !hiddenComm[c.module.key])
                            .map(c => {
                                const isCollapsed = !!collapsedComm[c.module.key];
                                return (
                                    <div key={c.module.key} className="rounded-lg border border-gray-200 dark:border-gray-800 overflow-hidden">
                                        <div className="flex items-center justify-between bg-gray-50 dark:bg-gray-800 px-2.5 py-1.5">
                                            <button
                                                type="button"
                                                onClick={() =>
                                                    setCollapsedComm(prev => ({ ...prev, [c.module.key]: !prev[c.module.key] }))
                                                }
                                                className="font-semibold text-gray-800 dark:text-gray-200 text-left flex-1 truncate"
                                            >
                                                {isCollapsed ? '▸' : '▾'} {c.module.name}
                                            </button>
                                            {c.has_content && (
                                                <button
                                                    type="button"
                                                    onClick={() => {
                                                        const plain = c.entries.map(e => e.text.replace(/<[^>]+>/g, '')).join('\n');
                                                        navigator.clipboard?.writeText(`${c.module.name} — ${multiComm.reference}\n${plain}`);
                                                        notify('Commentary copied');
                                                    }}
                                                    className="text-[10px] text-indigo-600 dark:text-indigo-400 hover:underline"
                                                >
                                                    Copy
                                                </button>
                                            )}
                                        </div>
                                        {!isCollapsed && (
                                            <div className="p-2.5 space-y-2 text-gray-700 dark:text-gray-300 leading-relaxed">
                                                {c.has_content ? (
                                                    c.entries.map((e, idx) => (
                                                        <div key={idx} className="prose prose-sm dark:prose-invert max-w-none" dangerouslySetInnerHTML={{ __html: e.text }} />
                                                    ))
                                                ) : (
                                                    <p className="italic text-gray-400">No entry for this verse.</p>
                                                )}
                                            </div>
                                        )}
                                    </div>
                                );
                            })}

                        {multiComm && multiComm.footnotes.length > 0 && (
                            <div className="rounded-lg border border-amber-200 dark:border-amber-900 bg-amber-50/50 dark:bg-amber-950/20 p-2.5 space-y-1">
                                <div className="font-semibold text-amber-800 dark:text-amber-300">Verse Footnotes</div>
                                {multiComm.footnotes.map((fn, idx) => (
                                    <p key={idx} className="text-amber-900 dark:text-amber-200">
                                        <strong>v.{fn.verse}:</strong> {fn.text}
                                    </p>
                                ))}
                            </div>
                        )}
                    </div>
                )}

                {/* 6. LIVE MULTI-TRANSLATION COMPARE PANEL */}
                {activeTab === 'compare' && (
                    <div className="space-y-2">
                        <div className="font-bold text-gray-800 dark:text-gray-200">{compareRef}</div>
                        {compareRows.map(row => (
                            <div
                                key={row.module_key}
                                dir={row.direction === 'rtl' ? 'rtl' : 'ltr'}
                                className="rounded-lg border border-gray-200 dark:border-gray-800 p-2.5 space-y-1"
                            >
                                <div className="flex items-center justify-between">
                                    <span className="font-semibold text-indigo-600 dark:text-indigo-400">
                                        {row.module_key} — {row.module_name}
                                    </span>
                                    <button
                                        type="button"
                                        onClick={() => {
                                            navigator.clipboard?.writeText(`${row.text}\n— ${compareRef} (${row.module_key})`);
                                            notify(`Copied ${row.module_key}`);
                                        }}
                                        className="text-[10px] text-gray-500 hover:text-indigo-600"
                                    >
                                        Copy
                                    </button>
                                </div>
                                <p className="text-gray-800 dark:text-gray-200 leading-relaxed">{row.text}</p>
                            </div>
                        ))}
                    </div>
                )}

                {/* 7. NOTE FILES (NOTEBOOKS) PANEL */}
                {activeTab === 'note_files' && (
                    <div className="space-y-2.5">
                        <div className="font-bold text-gray-800 dark:text-gray-200">Switchable Note Files</div>
                        <button
                            type="button"
                            onClick={() => onActiveNoteFileChange(null)}
                            className={`flex w-full items-center justify-between rounded-lg border px-3 py-2 text-left ${
                                activeNoteFileId === null
                                    ? 'border-indigo-500 bg-indigo-50 dark:bg-indigo-950/40 font-semibold text-indigo-700 dark:text-indigo-300'
                                    : 'border-gray-200 dark:border-gray-800 text-gray-700 dark:text-gray-300'
                            }`}
                        >
                            <span>Standard Note File</span>
                            <span className="tabular-nums text-gray-400">{standardNoteCount}</span>
                        </button>
                        {noteFiles.map(nf => (
                            <button
                                key={nf.id}
                                type="button"
                                onClick={() => onActiveNoteFileChange(nf.id)}
                                className={`flex w-full items-center justify-between rounded-lg border px-3 py-2 text-left ${
                                    activeNoteFileId === nf.id
                                        ? 'border-indigo-500 bg-indigo-50 dark:bg-indigo-950/40 font-semibold text-indigo-700 dark:text-indigo-300'
                                        : 'border-gray-200 dark:border-gray-800 text-gray-700 dark:text-gray-300'
                                }`}
                            >
                                <span className="truncate">{nf.title}</span>
                                <span className="tabular-nums text-gray-400">{nf.notes_count ?? 0}</span>
                            </button>
                        ))}
                        <div className="flex gap-1.5 pt-2 border-t border-gray-200 dark:border-gray-800">
                            <input
                                type="text"
                                value={newNoteFileTitle}
                                onChange={e => setNewNoteFileTitle(e.target.value)}
                                onKeyDown={e => e.key === 'Enter' && createNoteFile()}
                                placeholder="New notebook (e.g. Sermon Prep)..."
                                className="flex-1 rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1.5 text-xs"
                            />
                            <button type="button" onClick={createNoteFile} className="rounded-md bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white">
                                + File
                            </button>
                        </div>
                    </div>
                )}
            </div>
        </aside>
    );
}
