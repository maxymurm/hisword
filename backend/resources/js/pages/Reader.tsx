import { useCallback, useEffect, useRef, useState } from 'react';
import { Head, Link, router, usePage } from '@inertiajs/react';
import AppLayout from '@/layouts/AppLayout';
import AudioPlayer from '@/components/AudioPlayer';
import BishopVerseStudyDrawer, { type BishopTab } from '@/components/BishopVerseStudyDrawer';
import XiphosBibleTimeStudio, { type HoverPreviewPayload, type StudioDisplayOptions } from '@/components/XiphosBibleTimeStudio';
import { useAutoScroll } from '@/hooks/useAutoScroll';
import { parseQuickReference } from '@/utils/passageParser';
import CommentaryPanel from '@/components/CommentaryPanel';
import DictionaryPopup from '@/components/DictionaryPopup';
import EzraNavigationPane from '@/components/EzraNavigationPane';
import EzraToolPanel, { type EzraToolTab } from '@/components/EzraToolPanel';
import TabSearchBar from '@/components/TabSearchBar';
import VerseActionPopover, { type SelectedTextRange } from '@/components/VerseActionPopover';
import {
    getGuestBookmarksForChapter,
    getGuestHighlightsForChapter,
    getGuestNotesForChapter,
    getGuestVerseTopicsForChapter,
} from '@/utils/guestAnnotations';
import VerseImageModal from '@/components/VerseImageModal';
import VerseListPopup, { type VerseListItem } from '@/components/VerseListPopup';
import { useSwipe } from '@/hooks/useSwipe';
import { parseMorphCode, type MorphParse } from '@/utils/morphology';
import { copyFormattedVerses } from '@/utils/swordUrl';
import type { PageProps } from '@/types';

// ── Types ───────────────────────────────────────────────────────

interface BibleModule {
    id: string;
    key: string;
    name: string;
    language: string;
    description?: string;
}

interface BookInfo {
    id: string;
    osis_id: string;
    name: string;
    abbreviation: string;
    testament: string;
    book_order: number;
    chapter_count: number;
}

interface VerseData {
    number: number;
    text: string;
    strongs?: unknown[];
    footnotes?: unknown[];
    cross_refs?: unknown[];
}

interface HighlightData {
    id?: string;
    verse: number;
    color: string;
    text_range_start?: number | null;
    text_range_end?: number | null;
}

/**
 * Wrap plain-text character ranges [start, end) inside verse HTML with <mark> spans
 * while preserving existing HTML tags.
 */
function applyPartialHighlightsToHtml(html: string, partials: HighlightData[]): string {
    if (!partials.length) return html;
    const valid = partials
        .filter(p => typeof p.text_range_start === 'number' && typeof p.text_range_end === 'number' && p.text_range_end > p.text_range_start)
        .sort((a, b) => (a.text_range_start ?? 0) - (b.text_range_start ?? 0));
    if (!valid.length) return html;

    let result = '';
    let textIdx = 0;
    let i = 0;

    while (i < html.length) {
        if (html[i] === '<') {
            const close = html.indexOf('>', i);
            if (close === -1) {
                result += html.slice(i);
                break;
            }
            result += html.slice(i, close + 1);
            i = close + 1;
            continue;
        }
        const ch = html[i];
        const active = valid.find(p => textIdx >= (p.text_range_start ?? 0) && textIdx < (p.text_range_end ?? 0));
        if (active) {
            const cls = highlightColors[active.color] ?? highlightColors.yellow;
            result += `<mark class="${cls} rounded px-0.5 text-inherit">${ch}</mark>`;
        } else {
            result += ch;
        }
        textIdx++;
        i++;
    }
    return result;
}

interface NoteData {
    id: string;
    verse_start: number;
    verse_end?: number;
    title: string;
}

interface NavLink {
    url: string;
    label: string;
}

interface ReaderProps extends PageProps {
    moduleKey: string;
    modules: BibleModule[];
    books: BookInfo[];
    currentBook: {
        osis_id: string;
        name: string;
        abbreviation: string;
        testament: string;
        chapter_count: number;
    } | null;
    chapterNumber: number;
    totalChapters: number;
    verses: VerseData[];
    prevLink: NavLink | null;
    nextLink: NavLink | null;
    highlights: HighlightData[];
    notes: NoteData[];
    commentaryModules: BibleModule[];
    dictionaryModules: BibleModule[];
}

// ── Highlight color map ─────────────────────────────────────────

const highlightColors: Record<string, string> = {
    yellow: 'bg-yellow-200/60 dark:bg-yellow-800/40',
    green: 'bg-green-200/60 dark:bg-green-800/40',
    blue: 'bg-blue-200/60 dark:bg-blue-800/40',
    pink: 'bg-pink-200/60 dark:bg-pink-800/40',
    purple: 'bg-purple-200/60 dark:bg-purple-800/40',
    orange: 'bg-orange-200/60 dark:bg-orange-800/40',
    red: 'bg-red-200/60 dark:bg-red-800/40',
    teal: 'bg-teal-200/60 dark:bg-teal-800/40',
};

// ── Font families & diacritic helpers ───────────────────────────

const FONT_FAMILY_MAP: Record<string, string> = {
    literata: '"Literata", "Charis SIL", Georgia, serif',
    newsreader: '"Newsreader", "Charis SIL", Georgia, serif',
    charis: '"Charis SIL", Georgia, serif',
    gentium: '"Gentium Plus", Georgia, serif',
    serif: 'Georgia, Cambria, "Times New Roman", serif',
    system: '"Plus Jakarta Sans", ui-sans-serif, system-ui, -apple-system, sans-serif',
    ezra: '"Ezra SIL", "SBL Hebrew", serif',
    padauk: '"Padauk", sans-serif',
    mono: 'ui-monospace, SFMono-Regular, Menlo, monospace',
};

type PaperThemeId = 'ivory' | 'sepia' | 'sage' | 'midnight' | 'slate' | 'amoled';

const PAPER_THEMES: Array<{ id: PaperThemeId; label: string; bg: string; text: string; ring: string }> = [
    { id: 'ivory', label: 'Ivory', bg: '#FAF8F3', text: '#1C1917', ring: '#14532D' },
    { id: 'sepia', label: 'Sepia', bg: '#F5ECD7', text: '#3B2A1A', ring: '#7C4A1D' },
    { id: 'sage', label: 'Sage', bg: '#EFF5F0', text: '#1A2920', ring: '#14532D' },
    { id: 'midnight', label: 'Midnight', bg: '#111315', text: '#E8E3D9', ring: '#4ADE80' },
    { id: 'slate', label: 'Slate', bg: '#171D26', text: '#DCE4EE', ring: '#5EEAD4' },
    { id: 'amoled', label: 'AMOLED', bg: '#000000', text: '#E6E2DA', ring: '#4ADE80' },
];

const RTL_LANGS = new Set(['he', 'heb', 'hbo', 'iw', 'ar', 'ara', 'arc', 'fa', 'fas', 'ur', 'urd', 'syr', 'syc', 'yi', 'yid', 'ps', 'pus', 'sd', 'dv', 'ug']);

function applyDiacriticFilters(html: string, stripHvp: boolean, stripCantillation: boolean, stripGreekAccents: boolean): string {
    let out = html;
    if (stripCantillation) {
        out = out.replace(/[\u0591-\u05AF]/g, '');
    }
    if (stripHvp) {
        out = out.replace(/[\u05B0-\u05BC\u05BD\u05BF\u05C1\u05C2\u05C4\u05C5\u05C7]/g, '');
    }
    if (stripGreekAccents) {
        out = out.normalize('NFD').replace(/([\u0370-\u03FF])[\u0300-\u036F\u1DC0-\u1DFF]+/g, '$1').normalize('NFC');
    }
    return out;
}

function renderWordDiff(baseHtml: string, compareHtml: string): string {
    const strip = (s: string) => s.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
    const baseWords = new Set(strip(baseHtml).toLowerCase().split(/\s+/).filter(Boolean));
    if (baseWords.size === 0) return compareHtml;
    const comparePlain = strip(compareHtml);
    return comparePlain
        .split(/(\s+)/)
        .map((tok) => {
            if (!tok.trim()) return tok;
            const norm = tok.toLowerCase().replace(/^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$/gu, '');
            const escaped = tok.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
            if (norm && !baseWords.has(norm)) {
                return `<mark class="bg-amber-200/70 dark:bg-amber-700/40 rounded px-0.5 text-inherit">${escaped}</mark>`;
            }
            return escaped;
        })
        .join('');
}

// ── Font sizes ──────────────────────────────────────────────────

const fontSizes = [14, 16, 18, 20, 22, 24, 28];

// ── Main Component ──────────────────────────────────────────────

export default function Reader() {
    const props = usePage<ReaderProps>().props;
    const {
        moduleKey, modules, books, currentBook,
        chapterNumber, totalChapters, verses,
        prevLink, nextLink,
        highlights, notes,
        commentaryModules, dictionaryModules,
    } = props;

    const hasCommentary = commentaryModules.length > 0;
    const activeModuleObj = modules.find(m => m.key === moduleKey);
    const isRtlModule = RTL_LANGS.has((activeModuleObj?.language ?? '').toLowerCase().split(/[-_]/)[0]);

    // Per-module override helper (reads module_pref_{key}_{name} if enabled, else global reader_{name})
    const readPref = useCallback((name: string, fallback: string): string => {
        if (typeof window === 'undefined') return fallback;
        const perModEnabled = localStorage.getItem(`module_pref_${moduleKey}_enabled`) === 'true';
        if (perModEnabled) {
            const modVal = localStorage.getItem(`module_pref_${moduleKey}_${name}`);
            if (modVal !== null) return modVal;
        }
        return localStorage.getItem(`reader_${name}`) ?? fallback;
    }, [moduleKey]);

    const [useModuleOverride, setUseModuleOverride] = useState(() =>
        typeof window !== 'undefined' && localStorage.getItem(`module_pref_${moduleKey}_enabled`) === 'true'
    );

    // Local state
    const [paperTheme, setPaperTheme] = useState<PaperThemeId>(() => {
        if (typeof window === 'undefined') return 'ivory';
        const saved = localStorage.getItem('reader_paper_theme') as PaperThemeId | null;
        if (saved && PAPER_THEMES.some(t => t.id === saved)) return saved;
        return document.documentElement.classList.contains('dark') ? 'midnight' : 'ivory';
    });
    const [fontSize, setFontSize] = useState(() => parseInt(readPref('font_size', '19'), 10));
    const [fontFamily, setFontFamily] = useState(() => readPref('font_family', 'literata'));
    const [lineHeight, setLineHeight] = useState(() => parseFloat(readPref('line_height', '1.85')));
    const [margins, setMargins] = useState(() => parseInt(readPref('margins', '24'), 10));
    const [paragraphMode, setParagraphMode] = useState(() => readPref('paragraph_mode', 'false') === 'true');
    const [showRedLetter, setShowRedLetter] = useState(() => readPref('show_red_letter', 'true') !== 'false');
    const [showFootnotes, setShowFootnotes] = useState(() => readPref('show_footnotes', 'true') !== 'false');
    const [showXrefs, setShowXrefs] = useState(() => readPref('show_xrefs', 'true') !== 'false');
    const [showHeadings, setShowHeadings] = useState(() => readPref('show_headings', 'true') !== 'false');
    const [showGlosses, setShowGlosses] = useState(() => readPref('show_glosses', 'false') === 'true');
    const [stripHvp, setStripHvp] = useState(() => readPref('strip_hvp', 'false') === 'true');
    const [stripCantillation, setStripCantillation] = useState(() => readPref('strip_cantillation', 'false') === 'true');
    const [stripGreekAccents, setStripGreekAccents] = useState(() => readPref('strip_greek_accents', 'false') === 'true');
    const [compareShowDiff, setCompareShowDiff] = useState(true);
    const [navHistory, setNavHistory] = useState<{ stack: string[]; idx: number }>(() => {
        if (typeof window === 'undefined') return { stack: [], idx: -1 };
        try {
            const raw = sessionStorage.getItem('reader_nav_history');
            return raw ? JSON.parse(raw) : { stack: [], idx: -1 };
        } catch {
            return { stack: [], idx: -1 };
        }
    });
    const [selectedVerses, setSelectedVerses] = useState<Set<number>>(new Set());
    const [selectedTextRange, setSelectedTextRange] = useState<SelectedTextRange | null>(null);
    const [guestAnnotationTick, setGuestAnnotationTick] = useState(0);
    const [showBookSelector, setShowBookSelector] = useState(false);
    const [showModuleSelector, setShowModuleSelector] = useState(false);
    const [showCommentary, setShowCommentary] = useState(() => {
        if (typeof window !== 'undefined') {
            return localStorage.getItem('reader_show_commentary') === 'true';
        }
        return false;
    });
    // Ezra Study Studio state (Navigation Pane, 7-Tool Panel, In-Tab Find, Verse Tags & Book Intro)
    const [showNavPane, setShowNavPane] = useState(() => typeof window !== 'undefined' && localStorage.getItem('ezra_show_nav') === 'true');
    const [showSectionHeaders, setShowSectionHeaders] = useState(true);
    const [bookIntro, setBookIntro] = useState<string | null>(null);
    const [showBookIntro, setShowBookIntro] = useState(true);
    const [showEzraTools, setShowEzraTools] = useState(() => typeof window !== 'undefined' && localStorage.getItem('ezra_show_tools') === 'true');
    const [ezraToolTab, setEzraToolTab] = useState<EzraToolTab>('tags');
    const [activeNoteFileId, setActiveNoteFileId] = useState<string | null>(null);
    const [activeTagGroupId, setActiveTagGroupId] = useState<string | null>(null);
    const [taggedChapters, setTaggedChapters] = useState<number[]>([]);
    const [bookVerseTags, setBookVerseTags] = useState<Record<string, Array<{ id: string; name: string; color?: string }>>>({});
    const [highFreqTagIds, setHighFreqTagIds] = useState<string[]>([]);
    const [verseListPopup, setVerseListPopup] = useState<{ title: string; verses: VerseListItem[] } | null>(null);
    const [showTabSearch, setShowTabSearch] = useState(false);
    const [tabSearchQuery, setTabSearchQuery] = useState('');
    const [tabSearchCase, setTabSearchCase] = useState(false);
    const [tabSearchWhole, setTabSearchWhole] = useState(false);
    const [tabSearchType, setTabSearchType] = useState<'phrase' | 'multi_word'>('phrase');
    const [tabSearchIdx, setTabSearchIdx] = useState(0);

    // Xiphos & BibleTime Studio state (Mag/Previewer, Auto-Scroll, Quick-Jump, Display Templates, BroadcastChannel)
    const [xiphosStudioOpen, setXiphosStudioOpen] = useState(false);
    const [xiphosStudioTab, setXiphosStudioTab] = useState('previewer');
    const [quickJumpText, setQuickJumpText] = useState('');
    const [hoverPreview, setHoverPreview] = useState<HoverPreviewPayload | null>(null);
    const [hoverLocked, setHoverLocked] = useState(false);
    const [studioDisplay, setStudioDisplay] = useState<StudioDisplayOptions>(() => ({
        variants: 'primary',
        transliterate: 'off',
        columns: 1,
        doublespace: false,
        showVerseNumbers: true,
        highlightCurrentVerse: true,
        verseNumStyle: 'superscript',
        displayTemplate: 'Simple',
        mdiMode: 'tabbed',
        linkedTabs: false,
        baseZoomDelta: 0,
    }));
    const autoScroll = useAutoScroll(true);

    // Global hotkeys (Ctrl+R Copy by References, F2 Bible Study HowTo, Alt+X Studio) & BroadcastChannel Parallel Sync
    useEffect(() => {
        const onKeyDown = (e: KeyboardEvent) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'r' && !e.shiftKey) {
                e.preventDefault();
                setXiphosStudioTab('export');
                setXiphosStudioOpen(true);
            } else if (e.key === 'F2') {
                e.preventDefault();
                setXiphosStudioTab('howto');
                setXiphosStudioOpen(true);
            } else if (e.altKey && e.key.toLowerCase() === 'x') {
                e.preventDefault();
                setXiphosStudioOpen((o) => !o);
            }
        };
        const onMouseOver = (e: MouseEvent) => {
            if (hoverLocked || e.shiftKey) return;
            const el = e.target as HTMLElement | null;
            if (!el) return;
            if (el.classList.contains('footnote')) {
                setHoverPreview({ type: 'Footnote', title: 'Note', body: el.getAttribute('data-footnote') || el.title });
            } else if (el.classList.contains('cross-ref')) {
                setHoverPreview({ type: 'Cross-Reference', title: el.getAttribute('data-osis-refs') || 'XRef', body: el.getAttribute('data-xref') || el.title });
            } else if (el.classList.contains('strongs-link')) {
                const sn = el.getAttribute('data-strongs') || el.textContent || '';
                setHoverPreview({ type: 'Strong’s', title: sn, body: `Strong's ${sn} — tap for full multi-lexicon breakdown.` });
            } else if (el.classList.contains('abbreviation')) {
                setHoverPreview({ type: 'Abbreviation', title: el.textContent || '', body: el.getAttribute('data-expansion') || el.title });
            }
        };
        const onDblClick = () => {
            const sel = window.getSelection()?.toString().trim();
            if (!sel || sel.length < 2 || sel.includes(' ')) return;
            fetch(`/api/v1/info/resolve?type=dictionary&value=${encodeURIComponent(sel)}`, { headers: { Accept: 'application/json' } })
                .then((r) => (r.ok ? r.json() : null))
                .then((d) => {
                    if (d) {
                        setHoverPreview({ type: 'Dictionary (Double-Click)', title: sel, entries: d.entries || [], body: (!d.entries || d.entries.length === 0) ? `No dictionary entry found for "${sel}".` : undefined });
                    }
                })
                .catch(() => {});
        };
        window.addEventListener('keydown', onKeyDown);
        document.addEventListener('mouseover', onMouseOver);
        document.addEventListener('dblclick', onDblClick);

        let bc: BroadcastChannel | null = null;
        try {
            bc = new BroadcastChannel('hisword-parallel-sync');
            bc.onmessage = (ev) => {
                if (ev.data?.type === 'navigate' && ev.data.book && ev.data.chapter) {
                    router.get('/read', { module: ev.data.moduleKey || moduleKey, book: ev.data.book, chapter: ev.data.chapter }, { preserveState: true });
                }
            };
        } catch {
            // ignore
        }
        return () => {
            window.removeEventListener('keydown', onKeyDown);
            document.removeEventListener('mouseover', onMouseOver);
            document.removeEventListener('dblclick', onDblClick);
            bc?.close();
        };
    }, [hoverLocked, moduleKey]);
    // Bishop Scholarly Verse Study (Interlinear, NTVMR Witnesses/Variants, Eusebian Canons, BibleSync)
    const [bishopStudyOpen, setBishopStudyOpen] = useState(false);
    const [bishopStudyTab, setBishopStudyTab] = useState<BishopTab>('interlinear');

    const refreshBookVerseTags = useCallback(() => {
        if (!currentBook?.osis_id) return;
        const gParam = activeTagGroupId ? `?tag_group_id=${encodeURIComponent(activeTagGroupId)}` : '';
        fetch(`/api/v1/verse-tags/book/${encodeURIComponent(currentBook.osis_id)}${gParam}`, {
            headers: { Accept: 'application/json' },
            credentials: 'same-origin',
        })
            .then(r => (r.ok ? r.json() : null))
            .then(j => {
                if (!j?.data) return;
                setTaggedChapters(j.data.tagged_chapters ?? []);
                setBookVerseTags(j.data.by_verse ?? {});
            })
            .catch(() => {});
    }, [currentBook?.osis_id, activeTagGroupId]);

    useEffect(() => {
        refreshBookVerseTags();
    }, [refreshBookVerseTags]);

    // Compute in-tab search matching verse numbers
    const tabSearchMatches = (() => {
        const q = tabSearchQuery.trim();
        if (!showTabSearch || q.length < 2) return [] as number[];
        const terms = tabSearchType === 'phrase' ? [q] : q.split(/\s+/).filter(Boolean);
        const flags = tabSearchCase ? '' : 'i';
        return verses
            .filter(v => {
                const plain = v.text.replace(/<[^>]+>/g, '');
                return terms.every(t => {
                    const esc = t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
                    const re = new RegExp(tabSearchWhole ? `\\b${esc}\\b` : esc, flags);
                    return re.test(plain);
                });
            })
            .map(v => v.number);
    })();

    useEffect(() => {
        setTabSearchIdx(0);
    }, [tabSearchQuery, tabSearchCase, tabSearchWhole, tabSearchType]);

    useEffect(() => {
        if (tabSearchMatches.length > 0) {
            const targetV = tabSearchMatches[tabSearchIdx % tabSearchMatches.length];
            const el = document.getElementById(`verse-${targetV}`);
            el?.scrollIntoView({ behavior: 'smooth', block: 'center' });
        }
    }, [tabSearchIdx, tabSearchMatches.length]);

    // Ezra keyboard shortcuts: Ctrl+F (in-page find), F11 (fullscreen), Ctrl+=/-/0 (font size), Ctrl+C (formatted copy)
    useEffect(() => {
        const onKeyDown = (e: KeyboardEvent) => {
            const tag = (e.target as HTMLElement)?.tagName;
            const inInput = tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT';
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'f') {
                e.preventDefault();
                setShowTabSearch(true);
            } else if (e.key === 'F11') {
                e.preventDefault();
                toggleFullscreen();
            } else if ((e.ctrlKey || e.metaKey) && (e.key === '=' || e.key === '+')) {
                e.preventDefault();
                setFontSize(s => Math.min(32, s + 2));
            } else if ((e.ctrlKey || e.metaKey) && e.key === '-') {
                e.preventDefault();
                setFontSize(s => Math.max(12, s - 2));
            } else if ((e.ctrlKey || e.metaKey) && e.key === '0') {
                e.preventDefault();
                setFontSize(18);
            } else if (!inInput && (e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'c' && selectedVerses.size > 0 && !window.getSelection()?.toString()) {
                e.preventDefault();
                const picked = verses
                    .filter(v => selectedVerses.has(v.number))
                    .map(v => ({ number: v.number, text: v.text.replace(/<[^>]+>/g, '').trim() }));
                copyFormattedVerses({
                    verses: picked,
                    bookName: currentBook?.name ?? currentBook?.osis_id ?? '',
                    chapter: chapterNumber,
                    moduleKey,
                    referenceBeforeText: localStorage.getItem('ezra_copy_ref_before') === 'true',
                });
            }
        };
        window.addEventListener('keydown', onKeyDown);
        return () => window.removeEventListener('keydown', onKeyDown);
    }, [selectedVerses, verses, currentBook, chapterNumber, moduleKey]);

    const openTagVerseListPopup = async (tagId: string, tagName: string) => {
        try {
            const res = await fetch(
                `/api/v1/verse-lists/tags?tag_ids=${encodeURIComponent(tagId)}&module=${encodeURIComponent(moduleKey)}`,
                { headers: { Accept: 'application/json' }, credentials: 'same-origin' },
            );
            if (res.ok) {
                const j = await res.json();
                setVerseListPopup({ title: `Tag: ${tagName}`, verses: j?.data?.verses ?? [] });
            }
        } catch {
            // ignore
        }
    };
    const [dictLookup, setDictLookup] = useState<{ key: string; module: string; pos: { top: number; left: number } } | null>(null);
    const [notePopup, setNotePopup] = useState<{
        kind: 'footnote' | 'xref';
        text: string;
        refs?: string[];
        pos: { top: number; left: number };
    } | null>(null);
    const [commentaryActiveVerse, setCommentaryActiveVerse] = useState<number | null>(null);
    const [showSettings, setShowSettings] = useState(false);
    const [popoverPos, setPopoverPos] = useState<{ top: number; left: number } | null>(null);
    const [audioHighlightVerse, setAudioHighlightVerse] = useState<number | null>(null);
    const [shareImageData, setShareImageData] = useState<{ text: string; ref: string } | null>(null);
    const [compareModal, setCompareModal] = useState<{
        verse: number;
        loading: boolean;
        entries: Array<{ module_key: string; module_name: string; language: string; text: string }>;
    } | null>(null);

    const openVerseCompare = useCallback(async (verseNum: number) => {
        if (!currentBook) return;
        setCompareModal({ verse: verseNum, loading: true, entries: [] });
        setSelectedVerses(new Set());
        setPopoverPos(null);
        try {
            const resp = await fetch(`/api/read/compare/${currentBook.osis_id}/${chapterNumber}/${verseNum}`, {
                headers: { Accept: 'application/json' },
            });
            const data = await resp.json();
            setCompareModal({
                verse: verseNum,
                loading: false,
                entries: Array.isArray(data.comparisons) ? data.comparisons : [],
            });
        } catch {
            setCompareModal({ verse: verseNum, loading: false, entries: [] });
        }
    }, [currentBook, chapterNumber]);
    const [showStrongs, setShowStrongs] = useState(() => {
        if (typeof window !== 'undefined') {
            return localStorage.getItem('reader_show_strongs') !== 'false';
        }
        return true;
    });
    const [showMorph, setShowMorph] = useState(() => {
        if (typeof window !== 'undefined') {
            return localStorage.getItem('reader_show_morph') === 'true';
        }
        return false;
    });
    const [isFullscreen, setIsFullscreen] = useState(false);
    const [parallelModules, setParallelModules] = useState<string[]>([]);
    const [parallelVersesMap, setParallelVersesMap] = useState<Record<string, VerseData[]>>({});
    const [showParallelSelector, setShowParallelSelector] = useState(false);
    const [morphPopup, setMorphPopup] = useState<{ parsed: MorphParse; pos: { top: number; left: number } } | null>(null);
    const parallelModule = parallelModules[0] ?? null;
    const contentRef = useRef<HTMLDivElement>(null);

    // Swipe gestures for chapter navigation on mobile
    const swipeRef = useSwipe<HTMLDivElement>({
        onSwipeLeft: () => { if (nextLink) router.visit(nextLink.url, { preserveScroll: false }); },
        onSwipeRight: () => { if (prevLink) router.visit(prevLink.url, { preserveScroll: false }); },
        threshold: 80,
        enabled: true,
    });

    // Combine refs for the content div
    const setContentRef = useCallback((el: HTMLDivElement | null) => {
        (contentRef as React.MutableRefObject<HTMLDivElement | null>).current = el;
        (swipeRef as React.MutableRefObject<HTMLDivElement | null>).current = el;
    }, [swipeRef]);

    // Persist typography & SWORD display toggles (global or per-module override)
    const writePref = useCallback((name: string, value: string) => {
        if (typeof window === 'undefined') return;
        if (useModuleOverride) {
            localStorage.setItem(`module_pref_${moduleKey}_${name}`, value);
        } else {
            localStorage.setItem(`reader_${name}`, value);
        }
    }, [useModuleOverride, moduleKey]);

    useEffect(() => { writePref('font_size', String(fontSize)); }, [fontSize, writePref]);
    useEffect(() => { writePref('font_family', fontFamily); }, [fontFamily, writePref]);
    useEffect(() => { writePref('line_height', String(lineHeight)); }, [lineHeight, writePref]);
    useEffect(() => { writePref('margins', String(margins)); }, [margins, writePref]);
    useEffect(() => { writePref('paragraph_mode', String(paragraphMode)); }, [paragraphMode, writePref]);
    useEffect(() => { localStorage.setItem('reader_show_commentary', String(showCommentary)); }, [showCommentary]);
    useEffect(() => { writePref('show_strongs', String(showStrongs)); }, [showStrongs, writePref]);
    useEffect(() => { writePref('show_morph', String(showMorph)); }, [showMorph, writePref]);
    useEffect(() => { writePref('show_red_letter', String(showRedLetter)); }, [showRedLetter, writePref]);
    useEffect(() => { writePref('show_footnotes', String(showFootnotes)); }, [showFootnotes, writePref]);
    useEffect(() => { writePref('show_xrefs', String(showXrefs)); }, [showXrefs, writePref]);
    useEffect(() => { writePref('show_headings', String(showHeadings)); }, [showHeadings, writePref]);
    useEffect(() => { writePref('show_glosses', String(showGlosses)); }, [showGlosses, writePref]);
    useEffect(() => { writePref('strip_hvp', String(stripHvp)); }, [stripHvp, writePref]);
    useEffect(() => { writePref('strip_cantillation', String(stripCantillation)); }, [stripCantillation, writePref]);
    useEffect(() => { writePref('strip_greek_accents', String(stripGreekAccents)); }, [stripGreekAccents, writePref]);

    // Track chapter visits in session Back/Forward reading history stack
    useEffect(() => {
        if (typeof window === 'undefined' || !currentBook) return;
        const currentUrl = `/read/${moduleKey}/${currentBook.osis_id}/${chapterNumber}`;
        setNavHistory(prev => {
            if (prev.stack[prev.idx] === currentUrl) return prev;
            const nextStack = [...prev.stack.slice(0, prev.idx + 1), currentUrl].slice(-50);
            const next = { stack: nextStack, idx: nextStack.length - 1 };
            try { sessionStorage.setItem('reader_nav_history', JSON.stringify(next)); } catch {}
            return next;
        });
    }, [moduleKey, currentBook?.osis_id, chapterNumber]);

    const canGoBack = navHistory.idx > 0;
    const canGoForward = navHistory.idx >= 0 && navHistory.idx < navHistory.stack.length - 1;
    const goHistoryBack = useCallback(() => {
        if (!canGoBack) return;
        const nextIdx = navHistory.idx - 1;
        const next = { ...navHistory, idx: nextIdx };
        setNavHistory(next);
        try { sessionStorage.setItem('reader_nav_history', JSON.stringify(next)); } catch {}
        router.visit(navHistory.stack[nextIdx], { preserveScroll: false });
    }, [canGoBack, navHistory]);

    const goHistoryForward = useCallback(() => {
        if (!canGoForward) return;
        const nextIdx = navHistory.idx + 1;
        const next = { ...navHistory, idx: nextIdx };
        setNavHistory(next);
        try { sessionStorage.setItem('reader_nav_history', JSON.stringify(next)); } catch {}
        router.visit(navHistory.stack[nextIdx], { preserveScroll: false });
    }, [canGoForward, navHistory]);

    // Fullscreen change listener
    useEffect(() => {
        const handler = () => setIsFullscreen(!!document.fullscreenElement);
        document.addEventListener('fullscreenchange', handler);
        return () => document.removeEventListener('fullscreenchange', handler);
    }, []);

    const toggleFullscreen = useCallback(() => {
        if (document.fullscreenElement) {
            document.exitFullscreen();
        } else {
            document.documentElement.requestFullscreen();
        }
    }, []);

    // Fetch parallel verses for all active parallel columns (supports 2–4 columns)
    useEffect(() => {
        if (parallelModules.length === 0 || !currentBook) {
            setParallelVersesMap({});
            return;
        }
        let cancelled = false;
        Promise.all(
            parallelModules.map(async (modKey) => {
                try {
                    const r = await fetch(`/api/read/${modKey}/${currentBook.osis_id}/${chapterNumber}`);
                    const data = await r.json();
                    return [modKey, (data.verses || []) as VerseData[]] as const;
                } catch {
                    return [modKey, [] as VerseData[]] as const;
                }
            })
        ).then((entries) => {
            if (!cancelled) {
                setParallelVersesMap(Object.fromEntries(entries));
            }
        });
        return () => { cancelled = true; };
    }, [parallelModules, currentBook?.osis_id, chapterNumber]);

    // Strong's, footnote, and cross-reference click handler
    useEffect(() => {
        const handler = (e: MouseEvent) => {
            const target = e.target as HTMLElement;

            // Footnote click
            const fnEl = target.closest<HTMLElement>('sup.footnote[data-footnote]');
            if (fnEl) {
                e.preventDefault();
                e.stopPropagation();
                const rect = fnEl.getBoundingClientRect();
                setDictLookup(null);
                setNotePopup({
                    kind: 'footnote',
                    text: fnEl.dataset.footnote || fnEl.title || '',
                    pos: { top: rect.bottom + 6, left: Math.max(16, Math.min(rect.left, window.innerWidth - 340)) },
                });
                return;
            }

            // Cross-reference click
            const xrEl = target.closest<HTMLElement>('sup.cross-ref[data-xref]');
            if (xrEl) {
                e.preventDefault();
                e.stopPropagation();
                const rect = xrEl.getBoundingClientRect();
                const refs = (xrEl.dataset.osisRefs || '').split(',').map(r => r.trim()).filter(Boolean);
                setDictLookup(null);
                setNotePopup({
                    kind: 'xref',
                    text: xrEl.dataset.xref || xrEl.title || '',
                    refs,
                    pos: { top: rect.bottom + 6, left: Math.max(16, Math.min(rect.left, window.innerWidth - 340)) },
                });
                return;
            }

            // Morphology tag click (only on explicit morph superscript/code links, never hijacking plain verse words)
            const morphEl = target.closest<HTMLElement>('.morph-number, .morph-link, .morph-code, sup[data-morph]');
            if (morphEl) {
                e.preventDefault();
                e.stopPropagation();
                const code = morphEl.dataset.morph || morphEl.textContent?.trim() || '';
                if (code) {
                    const rect = morphEl.getBoundingClientRect();
                    setDictLookup(null);
                    setNotePopup(null);
                    setMorphPopup({
                        parsed: parseMorphCode(code),
                        pos: { top: rect.bottom + 6, left: Math.max(16, Math.min(rect.left, window.innerWidth - 320)) },
                    });
                    return;
                }
            }

            // Strong's click (only on explicit Strong's superscript/links so clicking scripture words selects the verse for highlighting!)
            const strongsEl = target.closest('a.strongs, .strongs-number, .strongs-link, sup[data-strongs]');
            if (!strongsEl) return;

            e.preventDefault();
            e.stopPropagation();
            setNotePopup(null);

            // Extract Strong's number from data attribute, class, href, or text
            let strongsKey = (strongsEl as HTMLElement).dataset?.strongs
                || (strongsEl as HTMLAnchorElement).href?.match(/strongs:([GH]\d+)/i)?.[1]
                || strongsEl.textContent?.trim() || '';

            // Normalize: ensure format like "H1234" or "G5678"
            strongsKey = strongsKey.replace(/^strongs:/i, '').trim();
            if (!strongsKey) return;

            // Determine which dictionary module to use
            const isHebrew = strongsKey.toUpperCase().startsWith('H');
            const hebrewMod = dictionaryModules.find(m => m.key.toLowerCase().includes('hebrew'));
            const greekMod = dictionaryModules.find(m => m.key.toLowerCase().includes('greek'));
            const dictModule = isHebrew
                ? (hebrewMod?.key || dictionaryModules[0]?.key || '')
                : (greekMod?.key || dictionaryModules[0]?.key || '');

            if (!dictModule) return;

            const rect = (strongsEl as HTMLElement).getBoundingClientRect();
            setDictLookup({
                key: strongsKey,
                module: dictModule,
                pos: { top: rect.bottom + 4, left: rect.left },
            });
        };

        const contentEl = contentRef.current;
        if (contentEl) {
            contentEl.addEventListener('click', handler);
            return () => contentEl.removeEventListener('click', handler);
        }
    }, [dictionaryModules]);

    // Scroll to top on chapter change
    useEffect(() => {
        contentRef.current?.scrollTo(0, 0);
    }, [moduleKey, currentBook?.osis_id, chapterNumber]);

    // Keyboard shortcuts
    useEffect(() => {
        const handler = (e: KeyboardEvent) => {
            if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return;
            if (e.key === 'ArrowLeft' && prevLink) {
                router.visit(prevLink.url, { preserveScroll: false });
            } else if (e.key === 'ArrowRight' && nextLink) {
                router.visit(nextLink.url, { preserveScroll: false });
            }
        };
        window.addEventListener('keydown', handler);
        return () => window.removeEventListener('keydown', handler);
    }, [prevLink, nextLink]);

    // Verse selection (supports single click, Shift-range multi-select, and drag-selected partial words!)
    const handleVerseClick = useCallback((verseNum: number, e: React.MouseEvent) => {
        // Update commentary active verse for sync scrolling
        if (showCommentary) {
            setCommentaryActiveVerse(verseNum);
        }

        const rect = (e.currentTarget as HTMLElement).getBoundingClientRect();
        const popoverTop = rect.bottom + 8;
        const popoverLeft = Math.min(rect.left, window.innerWidth - 332);

        // Detect drag-selected words inside this verse for instant 1-click partial highlight
        const sel = typeof window !== 'undefined' ? window.getSelection() : null;
        const selectedStr = sel?.toString().trim() ?? '';
        const verseObj = verses.find(v => v.number === verseNum);
        if (selectedStr.length >= 2 && verseObj) {
            const plain = verseObj.text.replace(/<[^>]+>/g, '');
            const idx = plain.indexOf(selectedStr);
            if (idx >= 0) {
                setSelectedTextRange({ verse: verseNum, start: idx, end: idx + selectedStr.length, snippet: selectedStr });
                setSelectedVerses(new Set([verseNum]));
                setPopoverPos({ top: popoverTop, left: popoverLeft });
                return;
            }
        }
        setSelectedTextRange(null);

        setSelectedVerses(prev => {
            const next = new Set(prev);
            if (e.shiftKey && prev.size > 0) {
                const anchor = Math.min(...prev);
                const [start, end] = verseNum > anchor
                    ? [anchor, verseNum]
                    : [verseNum, anchor];
                for (let i = start; i <= end; i++) next.add(i);
            } else {
                if (next.has(verseNum)) {
                    next.delete(verseNum);
                } else {
                    next.add(verseNum);
                }
            }
            if (next.size > 0) {
                setPopoverPos({ top: popoverTop, left: popoverLeft });
            } else {
                setPopoverPos(null);
            }
            return next;
        });
    }, [showCommentary, verses]);

    // Merge server annotations with local guest annotations so guests can highlight, bookmark, note & tag immediately
    const activeBookOsis = currentBook?.osis_id ?? 'Gen';
    const guestHighlights = guestAnnotationTick >= 0 ? getGuestHighlightsForChapter(activeBookOsis, chapterNumber) : [];
    const guestNotes = guestAnnotationTick >= 0 ? getGuestNotesForChapter(activeBookOsis, chapterNumber) : [];
    const guestBookmarks = guestAnnotationTick >= 0 ? getGuestBookmarksForChapter(activeBookOsis, chapterNumber) : [];
    const guestTopicsByVerse = guestAnnotationTick >= 0 ? getGuestVerseTopicsForChapter(activeBookOsis, chapterNumber) : {};

    const mergedHighlights: HighlightData[] = [...highlights, ...guestHighlights];
    const mergedNotes: NoteData[] = [
        ...notes,
        ...guestNotes.map(n => ({ id: n.id, verse_start: n.verse_start, verse_end: n.verse_end, title: n.title })),
    ];
    const guestBookmarkedVerses = new Set<number>(guestBookmarks.map(b => b.verse_start));

    // Highlight lookup (supports full-verse, partial ranges, and multiple highlights per verse)
    const highlightsByVerse = new Map<number, HighlightData[]>();
    for (const h of mergedHighlights) {
        const list = highlightsByVerse.get(h.verse) ?? [];
        list.push(h);
        highlightsByVerse.set(h.verse, list);
    }
    const highlightMap = new Map(
        mergedHighlights
            .filter(h => h.text_range_start == null && h.text_range_end == null)
            .map(h => [h.verse, h.color])
    );
    const noteMap = new Map(mergedNotes.map(n => [n.verse_start, n]));

    // Auto-advance to next chapter when audio ends
    const handleAudioChapterEnd = useCallback(() => {
        if (nextLink) router.visit(nextLink.url, { preserveScroll: false });
    }, [nextLink]);

    // Persist reading paper theme
    useEffect(() => {
        if (typeof window !== 'undefined') {
            localStorage.setItem('reader_paper_theme', paperTheme);
        }
    }, [paperTheme]);

    // Smoothly scroll currently spoken TTS verse into center of viewport
    useEffect(() => {
        if (!audioHighlightVerse) return;
        const el = document.querySelector(`[data-verse="${audioHighlightVerse}"]`);
        if (el && typeof el.scrollIntoView === 'function') {
            el.scrollIntoView({ behavior: 'smooth', block: 'center' });
        }
    }, [audioHighlightVerse]);

    const plainVersesForTts = verses.map((v) => ({
        number: v.number,
        text: v.text.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim(),
    }));

    const isDarkPaper = paperTheme === 'midnight' || paperTheme === 'slate' || paperTheme === 'amoled';

    // Navigate helper
    const navigateTo = (mod: string, book: string, ch: number) => {
        router.visit(`/read/${mod}/${book}/${ch}`, { preserveScroll: false });
        setShowBookSelector(false);
        setShowModuleSelector(false);
    };

    return (
        <>
            <Head title={currentBook ? `${currentBook.name} ${chapterNumber} – ${moduleKey}` : 'Bible Reader'} />

            <div className={`reader-canvas reader-theme-${paperTheme} ${isDarkPaper ? 'dark' : ''} flex ${isFullscreen ? 'h-screen' : 'h-[calc(100vh-3.5rem)]'} flex-col transition-colors duration-200`}>
                {/* Frosted Editorial Toolbar */}
                <div className="reader-toolbar flex-none border-b backdrop-blur-xl">
                    <div className="mx-auto max-w-5xl flex flex-wrap items-center justify-between px-3 sm:px-4 py-2 gap-1.5 sm:gap-2">
                        {/* Left: Home button + Book & Chapter selector */}
                        <div className="flex items-center gap-1.5">
                            <Link
                                href="/"
                                className="rounded-full p-1.5 opacity-70 hover:opacity-100 hover:bg-black/5 dark:hover:bg-white/10 transition-colors"
                                title="Home"
                            >
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.6} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="m2.25 12 8.954-8.955c.44-.439 1.152-.439 1.591 0L21.75 12M4.5 9.75v10.125c0 .621.504 1.125 1.125 1.125H9.75v-4.875c0-.621.504-1.125 1.125-1.125h2.25c.621 0 1.125.504 1.125 1.125V21h4.125c.621 0 1.125-.504 1.125-1.125V9.75M8.25 21h8.25" />
                                </svg>
                            </Link>

                            <button
                                onClick={() => { setShowBookSelector(!showBookSelector); setShowModuleSelector(false); setShowParallelSelector(false); }}
                                className="flex items-center gap-1.5 rounded-full px-3 py-1.5 text-sm font-serif font-semibold hover:bg-black/5 dark:hover:bg-white/10 transition-colors"
                            >
                                <span>
                                    {currentBook?.name ?? 'Select Book'} {chapterNumber}
                                </span>
                                <ChevronDown />
                            </button>

                            <button
                                role="combobox"
                                aria-expanded={showModuleSelector}
                                aria-haspopup="listbox"
                                aria-label="Select Bible module"
                                onClick={() => { setShowModuleSelector(!showModuleSelector); setShowBookSelector(false); setShowParallelSelector(false); setShowSettings(false); }}
                                className="flex items-center gap-1 rounded-full px-3 py-1 text-xs font-bold tracking-wider uppercase text-[#14532D] dark:text-emerald-300 bg-emerald-900/10 dark:bg-emerald-400/15 hover:bg-emerald-900/15 dark:hover:bg-emerald-400/25 transition-colors"
                            >
                                {moduleKey}
                                <ChevronDown />
                            </button>

                            {/* Back / Forward Reading History */}
                            <div className="hidden md:flex items-center gap-0.5 ml-1">
                                <button
                                    onClick={goHistoryBack}
                                    disabled={!canGoBack}
                                    className="rounded p-1 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 disabled:opacity-30 transition-colors"
                                    title="Back in reading history"
                                >
                                    ←
                                </button>
                                <button
                                    onClick={goHistoryForward}
                                    disabled={!canGoForward}
                                    className="rounded p-1 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 disabled:opacity-30 transition-colors"
                                    title="Forward in reading history"
                                >
                                    →
                                </button>
                            </div>
                        </div>

                        {/* Center: Chapter nav */}
                        <div className="hidden sm:flex items-center gap-1">
                            {prevLink && (
                                <Link href={prevLink.url} className="rounded p-1.5 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors" title={prevLink.label}>
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" /></svg>
                                </Link>
                            )}
                            <span className="px-2 text-xs text-gray-500 dark:text-gray-400 tabular-nums">
                                {chapterNumber} / {totalChapters}
                            </span>
                            {nextLink && (
                                <Link href={nextLink.url} className="rounded p-1.5 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors" title={nextLink.label}>
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="m8.25 4.5 7.5 7.5-7.5 7.5" /></svg>
                                </Link>
                            )}
                        </div>

                        {/* Right: Settings */}
                        <div className="flex flex-wrap items-center gap-1">
                            {/* Strong's toggle */}
                            {dictionaryModules.length > 0 && (
                                <button
                                    onClick={() => setShowStrongs(!showStrongs)}
                                    className={`rounded p-1.5 transition-colors ${showStrongs ? 'text-emerald-600 dark:text-emerald-400 bg-emerald-50 dark:bg-emerald-900/20' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                    title={showStrongs ? 'Hide Strong\'s numbers' : 'Show Strong\'s numbers'}
                                >
                                    <span className="text-xs font-bold leading-none">S#</span>
                                </button>
                            )}

                            {/* Parallel reading (supports 2–4 columns) */}
                            {modules.length > 1 && (
                                <button
                                    onClick={() => {
                                        setShowParallelSelector(!showParallelSelector);
                                        setShowBookSelector(false);
                                        setShowModuleSelector(false);
                                    }}
                                    className={`rounded p-1.5 transition-colors ${parallelModules.length > 0 ? 'text-cyan-600 dark:text-cyan-400 bg-cyan-50 dark:bg-cyan-900/20' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                    title={parallelModules.length > 0 ? `Parallel (${parallelModules.length + 1} columns)` : 'Compare translations side-by-side'}
                                >
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                        <path strokeLinecap="round" strokeLinejoin="round" d="M9 4.5v15m6-15v15m-10.875 0h15.75c.621 0 1.125-.504 1.125-1.125V5.625c0-.621-.504-1.125-1.125-1.125H4.125C3.504 4.5 3 5.004 3 5.625v12.75c0 .621.504 1.125 1.125 1.125Z" />
                                    </svg>
                                </button>
                            )}

                            <button
                                onClick={() => setFontSize(s => Math.max(14, s - 2))}
                                className="rounded p-1.5 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors"
                                title="Decrease font size"
                            >
                                <span className="text-xs font-bold">A-</span>
                            </button>
                            <button
                                onClick={() => setFontSize(s => Math.min(28, s + 2))}
                                className="rounded p-1.5 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors"
                                title="Increase font size"
                            >
                                <span className="text-sm font-bold">A+</span>
                            </button>
                            <button
                                onClick={() => setParagraphMode(!paragraphMode)}
                                className={`rounded p-1.5 transition-colors ${paragraphMode ? 'text-indigo-600 dark:text-indigo-400 bg-indigo-50 dark:bg-indigo-900/20' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                title={paragraphMode ? 'Switch to verse mode' : 'Switch to paragraph mode'}
                            >
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M3.75 6.75h16.5M3.75 12h16.5M3.75 17.25h10.5" /></svg>
                            </button>
                            {hasCommentary && (
                                <button
                                    onClick={() => setShowCommentary(!showCommentary)}
                                    className={`rounded p-1.5 transition-colors ${showCommentary ? 'text-amber-600 dark:text-amber-400 bg-amber-50 dark:bg-amber-900/20' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                    title={showCommentary ? 'Hide commentary' : 'Show commentary'}
                                >
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                        <path strokeLinecap="round" strokeLinejoin="round" d="M7.5 8.25h9m-9 3H12m-9.75 1.51c0 1.6 1.123 2.994 2.707 3.227 1.087.16 2.185.283 3.293.369V21l4.076-4.076a1.526 1.526 0 0 1 1.037-.443 48.282 48.282 0 0 0 5.68-.494c1.584-.233 2.707-1.626 2.707-3.228V6.741c0-1.602-1.123-2.995-2.707-3.228A48.394 48.394 0 0 0 12 3c-2.392 0-4.744.175-7.043.513C3.373 3.746 2.25 5.14 2.25 6.741v6.018Z" />
                                    </svg>
                                </button>
                            )}

                            {/* Ezra Left Navigation & Outline toggle */}
                            <button
                                onClick={() => {
                                    const next = !showNavPane;
                                    setShowNavPane(next);
                                    localStorage.setItem('ezra_show_nav', String(next));
                                }}
                                className={`hidden md:inline-flex rounded px-2 py-1 text-xs font-medium transition-colors ${showNavPane ? 'text-indigo-600 dark:text-indigo-400 bg-indigo-50 dark:bg-indigo-900/20' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                title="Toggle Chapter & Section Outline Pane"
                            >
                                ☰
                            </button>

                            {/* Ezra In-Tab Find Bar (Ctrl+F) */}
                            <button
                                onClick={() => setShowTabSearch(v => !v)}
                                className={`rounded px-2 py-1 text-xs font-medium transition-colors ${showTabSearch ? 'text-indigo-600 dark:text-indigo-400 bg-indigo-50 dark:bg-indigo-900/20' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                title="Find in chapter (Ctrl+F)"
                            >
                                🔍
                            </button>

                            {/* Ezra 7-Tool Study Panel toggle */}
                            <button
                                onClick={() => {
                                    const next = !showEzraTools;
                                    setShowEzraTools(next);
                                    localStorage.setItem('ezra_show_tools', String(next));
                                }}
                                className={`hidden lg:inline-flex items-center gap-1 rounded px-2 py-1 text-xs font-semibold transition-colors ${showEzraTools ? 'text-white bg-indigo-600' : 'text-gray-600 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                title="Ezra Study Panel (Tags, Stats, Word Study, Dict, Multi-Commentary, Compare, Note Files)"
                            >
                                Study
                            </button>

                            {/* Bishop Scholarly Study (Interlinear, NTVMR Witnesses/Variants, Eusebian Canons, BibleSync) */}
                            <button
                                onClick={() => {
                                    setBishopStudyTab('interlinear');
                                    setBishopStudyOpen(true);
                                }}
                                className="inline-flex items-center gap-1 rounded px-2 py-1 text-xs font-semibold text-amber-700 dark:text-amber-300 bg-amber-50 dark:bg-amber-950/30 hover:bg-amber-100 dark:hover:bg-amber-900/40 transition-colors"
                                title="Bishop Verse Study (Interlinear, NTVMR Manuscripts & Variants, Eusebian Canons, BibleSync)"
                            >
                                📜 Study+
                            </button>

                            {/* Xiphos & BibleTime Quick-Jump Parser (XI.12) & Studio Button */}
                            <form
                                onSubmit={(e) => {
                                    e.preventDefault();
                                    const parsed = parseQuickReference(quickJumpText);
                                    if (parsed) {
                                        setQuickJumpText('');
                                        router.get('/read', { module: moduleKey, book: parsed.book, chapter: parsed.chapter });
                                    }
                                }}
                                className="hidden md:inline-flex items-center"
                            >
                                <input
                                    type="text"
                                    value={quickJumpText}
                                    onChange={(e) => setQuickJumpText(e.target.value)}
                                    placeholder="Jump (e.g. jn 3.16)"
                                    className="w-32 rounded border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-0.5 text-xs"
                                    title="Free-form quick jump (e.g. jn3.16, 1co 13:4, ps 23)"
                                />
                            </form>
                            <button
                                onClick={() => {
                                    setXiphosStudioTab('previewer');
                                    setXiphosStudioOpen(true);
                                }}
                                className="inline-flex items-center gap-1 rounded px-2 py-1 text-xs font-semibold text-indigo-700 dark:text-indigo-300 bg-indigo-50 dark:bg-indigo-950/30 hover:bg-indigo-100 dark:hover:bg-indigo-900/40 transition-colors"
                                title="Xiphos & BibleTime Studio (Mag, Verse List, Ctrl+R LaTeX/Parallel Export, Prayer Journals, RawFiles, Search Analysis, Display Templates, F2 HowTo)"
                            >
                                ⚡ Studio
                            </button>

                            {/* Print Chapter button */}
                            {currentBook && (
                                <a
                                    href={`/print/${encodeURIComponent(moduleKey)}/${encodeURIComponent(currentBook.osis_id)}/${chapterNumber}`}
                                    target="_blank"
                                    rel="noopener noreferrer"
                                    className="hidden sm:inline-flex rounded px-2 py-1 text-xs text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800"
                                    title="Print Chapter"
                                >
                                    🖨️
                                </a>
                            )}

                            {/* Audio / Web Speech TTS Player trigger (mounts floating pill when opened) */}
                            {currentBook && (
                                <AudioPlayer
                                    moduleKey={moduleKey}
                                    bookOsis={currentBook.osis_id}
                                    chapter={chapterNumber}
                                    verses={plainVersesForTts}
                                    onVerseHighlight={setAudioHighlightVerse}
                                    onChapterEnd={handleAudioChapterEnd}
                                />
                            )}

                            {/* Quick SWORD Display & Font Settings button */}
                            <button
                                onClick={() => {
                                    setShowSettings(!showSettings);
                                    setShowBookSelector(false);
                                    setShowModuleSelector(false);
                                    setShowParallelSelector(false);
                                }}
                                className={`rounded-full px-2.5 py-1.5 transition-colors ${showSettings ? 'text-[#14532D] dark:text-emerald-300 bg-emerald-900/12 dark:bg-emerald-400/20' : 'opacity-75 hover:opacity-100 hover:bg-black/5 dark:hover:bg-white/10'}`}
                                title="Display, Paper Themes & SWORD Text Options"
                            >
                                <span className="text-xs font-serif font-bold">Aa</span>
                            </button>

                            {/* Fullscreen toggle */}
                            <button
                                onClick={toggleFullscreen}
                                className="rounded p-1.5 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors"
                                title={isFullscreen ? 'Exit fullscreen' : 'Fullscreen'}
                            >
                                {isFullscreen ? (
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                        <path strokeLinecap="round" strokeLinejoin="round" d="M9 9V4.5M9 9H4.5M9 9 3.75 3.75M9 15v4.5M9 15H4.5M9 15l-5.25 5.25M15 9h4.5M15 9V4.5M15 9l5.25-5.25M15 15h4.5M15 15v4.5m0-4.5 5.25 5.25" />
                                    </svg>
                                ) : (
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                        <path strokeLinecap="round" strokeLinejoin="round" d="M3.75 3.75v4.5m0-4.5h4.5m-4.5 0L9 9M3.75 20.25v-4.5m0 4.5h4.5m-4.5 0L9 15M20.25 3.75h-4.5m4.5 0v4.5m0-4.5L15 9m5.25 11.25h-4.5m4.5 0v-4.5m0 4.5L15 15" />
                                    </svg>
                                )}
                            </button>
                        </div>
                    </div>
                </div>

                {/* Dropdowns */}
                {showSettings && (
                    <div className="flex-none border-b border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 shadow-lg">
                        <div className="mx-auto max-w-5xl px-4 py-3 space-y-3">
                            <div className="flex flex-wrap items-center justify-between gap-2">
                                <span className="text-sm font-semibold text-gray-900 dark:text-white">
                                    Display & SWORD Text Options
                                </span>
                                <label className="flex items-center gap-1.5 text-xs text-gray-600 dark:text-gray-300 cursor-pointer">
                                    <input
                                        type="checkbox"
                                        checked={useModuleOverride}
                                        onChange={e => {
                                            const checked = e.target.checked;
                                            setUseModuleOverride(checked);
                                            localStorage.setItem(`module_pref_${moduleKey}_enabled`, String(checked));
                                        }}
                                        className="rounded border-gray-300 text-indigo-600"
                                    />
                                    Per-module settings for {moduleKey}
                                </label>
                            </div>
                            {/* Reading Paper Themes */}
                            <div className="flex flex-wrap items-center gap-2 pb-1">
                                <span className="text-xs font-medium text-stone-500 dark:text-stone-400 mr-1">
                                    Reading Paper:
                                </span>
                                {PAPER_THEMES.map((theme) => {
                                    const active = paperTheme === theme.id;
                                    return (
                                        <button
                                            key={theme.id}
                                            type="button"
                                            onClick={() => setPaperTheme(theme.id)}
                                            className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium border transition-all ${
                                                active
                                                    ? 'border-[#14532D] dark:border-emerald-400 ring-2 ring-[#14532D]/25 dark:ring-emerald-400/25 shadow-xs'
                                                    : 'border-stone-300/80 dark:border-stone-700 opacity-85 hover:opacity-100'
                                            }`}
                                            style={{ backgroundColor: theme.bg, color: theme.text }}
                                        >
                                            <span
                                                className="h-2.5 w-2.5 rounded-full border border-black/15"
                                                style={{ backgroundColor: theme.ring }}
                                            />
                                            {theme.label}
                                        </button>
                                    );
                                })}
                            </div>
                            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
                                <label className="flex flex-col gap-1 text-gray-600 dark:text-gray-300">
                                    Font Family
                                    <select
                                        value={fontFamily}
                                        onChange={e => setFontFamily(e.target.value)}
                                        className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2.5 py-1.5 text-xs text-gray-900 dark:text-white"
                                    >
                                        <option value="literata">Literata (Editorial Serif)</option>
                                        <option value="newsreader">Newsreader (Classic Serif)</option>
                                        <option value="charis">Charis SIL (Biblical Serif)</option>
                                        <option value="gentium">Gentium Plus (Greek Serif)</option>
                                        <option value="serif">Georgia Serif</option>
                                        <option value="system">Plus Jakarta Sans</option>
                                        <option value="ezra">Ezra SIL (Hebrew)</option>
                                        <option value="padauk">Padauk (Myanmar)</option>
                                        <option value="mono">Monospace</option>
                                    </select>
                                </label>
                                <label className="flex flex-col gap-1 text-gray-600 dark:text-gray-300">
                                    Line Height ({lineHeight.toFixed(1)}×)
                                    <input
                                        type="range"
                                        min={1.2}
                                        max={2.6}
                                        step={0.1}
                                        value={lineHeight}
                                        onChange={e => setLineHeight(parseFloat(e.target.value))}
                                        className="accent-[#14532D] dark:accent-emerald-400"
                                    />
                                </label>
                                <label className="flex flex-col gap-1 text-gray-600 dark:text-gray-300">
                                    Side Margins ({margins}px)
                                    <input
                                        type="range"
                                        min={0}
                                        max={64}
                                        step={4}
                                        value={margins}
                                        onChange={e => setMargins(parseInt(e.target.value, 10))}
                                        className="accent-[#14532D] dark:accent-emerald-400"
                                    />
                                </label>
                            </div>
                            <div className="flex flex-wrap gap-1.5 pt-1">
                                {[
                                    { label: 'Red Letter', value: showRedLetter, toggle: () => setShowRedLetter(v => !v) },
                                    { label: "Strong's", value: showStrongs, toggle: () => setShowStrongs(v => !v) },
                                    { label: 'Morphology', value: showMorph, toggle: () => setShowMorph(v => !v) },
                                    { label: 'Footnotes', value: showFootnotes, toggle: () => setShowFootnotes(v => !v) },
                                    { label: 'Cross-Refs', value: showXrefs, toggle: () => setShowXrefs(v => !v) },
                                    { label: 'Headings', value: showHeadings, toggle: () => setShowHeadings(v => !v) },
                                    { label: 'Glosses/Ruby', value: showGlosses, toggle: () => setShowGlosses(v => !v) },
                                    { label: 'Strip Hebrew Vowels', value: stripHvp, toggle: () => setStripHvp(v => !v) },
                                    { label: 'Strip Cantillation', value: stripCantillation, toggle: () => setStripCantillation(v => !v) },
                                    { label: 'Strip Greek Accents', value: stripGreekAccents, toggle: () => setStripGreekAccents(v => !v) },
                                ].map(item => (
                                    <button
                                        key={item.label}
                                        type="button"
                                        onClick={item.toggle}
                                        className={`px-2.5 py-1 rounded-full text-xs font-medium transition-colors ${
                                            item.value
                                                ? 'bg-[#14532D] text-[#FAF8F3] dark:bg-emerald-500 dark:text-stone-950'
                                                : 'bg-stone-100 dark:bg-stone-800 text-stone-600 dark:text-stone-300 hover:bg-stone-200 dark:hover:bg-stone-700'
                                        }`}
                                    >
                                        {item.label}
                                    </button>
                                ))}
                            </div>
                        </div>
                    </div>
                )}

                {showBookSelector && (
                    <BookSelector
                        books={books}
                        currentBookOsis={currentBook?.osis_id ?? ''}
                        currentChapter={chapterNumber}
                        moduleKey={moduleKey}
                        onSelect={(bookOsis, ch, verseNum) => {
                            if (verseNum && verseNum > 1) {
                                router.visit(`/read/${moduleKey}/${bookOsis}/${ch}?verse=${verseNum}`, { preserveScroll: false });
                            } else {
                                navigateTo(moduleKey, bookOsis, ch);
                            }
                        }}
                        onClose={() => setShowBookSelector(false)}
                    />
                )}
                {showModuleSelector && (
                    <ModuleSelector
                        modules={modules}
                        currentModule={moduleKey}
                        bookOsis={currentBook?.osis_id ?? 'Gen'}
                        chapter={chapterNumber}
                        onSelect={(mod) => navigateTo(mod, currentBook?.osis_id ?? 'Gen', chapterNumber)}
                        onClose={() => setShowModuleSelector(false)}
                    />
                )}
                {showParallelSelector && (
                    <div className="flex-none border-b border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 shadow-lg max-h-64 overflow-y-auto">
                        <div className="mx-auto max-w-5xl px-4 py-3">
                            <div className="flex items-center justify-between mb-3">
                                <span className="text-sm font-medium text-gray-900 dark:text-white">
                                    Parallel Translations (select up to 3 additional columns)
                                </span>
                                <div className="flex items-center gap-2">
                                    {parallelModules.length > 0 && (
                                        <button
                                            type="button"
                                            onClick={() => setParallelModules([])}
                                            className="text-xs text-red-500 hover:underline"
                                        >
                                            Clear all
                                        </button>
                                    )}
                                    <button onClick={() => setShowParallelSelector(false)} className="text-gray-400 hover:text-gray-600 dark:hover:text-gray-300">
                                        <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M6 18 18 6M6 6l12 12" /></svg>
                                    </button>
                                </div>
                            </div>
                            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-2">
                                {modules.filter(m => m.key !== moduleKey).map(mod => {
                                    const active = parallelModules.includes(mod.key);
                                    return (
                                        <button
                                            key={mod.key}
                                            onClick={() => {
                                                setParallelModules(prev =>
                                                    prev.includes(mod.key)
                                                        ? prev.filter(k => k !== mod.key)
                                                        : prev.length < 3 ? [...prev, mod.key] : prev
                                                );
                                            }}
                                            className={`flex flex-col p-3 rounded-lg text-left transition-colors ${
                                                active
                                                    ? 'bg-cyan-100 dark:bg-cyan-900/30 ring-2 ring-cyan-500'
                                                    : 'bg-gray-50 dark:bg-gray-800 hover:bg-gray-100 dark:hover:bg-gray-700'
                                            }`}
                                        >
                                            <span className="text-sm font-semibold text-gray-900 dark:text-white">{mod.key}</span>
                                            <span className="text-xs text-gray-500 dark:text-gray-400 truncate">{mod.name}</span>
                                        </button>
                                    );
                                })}
                            </div>
                        </div>
                    </div>
                )}

                {/* Ezra In-Tab Find Bar */}
                <TabSearchBar
                    open={showTabSearch}
                    query={tabSearchQuery}
                    caseSensitive={tabSearchCase}
                    wholeWord={tabSearchWhole}
                    searchType={tabSearchType}
                    currentMatch={tabSearchIdx}
                    totalMatches={tabSearchMatches.length}
                    onQueryChange={setTabSearchQuery}
                    onToggleCaseSensitive={() => setTabSearchCase(v => !v)}
                    onToggleWholeWord={() => setTabSearchWhole(v => !v)}
                    onSearchTypeChange={setTabSearchType}
                    onNext={() => setTabSearchIdx(i => (tabSearchMatches.length ? (i + 1) % tabSearchMatches.length : 0))}
                    onPrev={() => setTabSearchIdx(i => (tabSearchMatches.length ? (i - 1 + tabSearchMatches.length) % tabSearchMatches.length : 0))}
                    onClose={() => { setShowTabSearch(false); setTabSearchQuery(''); }}
                />

                {/* Content + Navigation Pane + Ezra Study Panel / Commentary split layout */}
                <div className="flex flex-1 overflow-hidden">
                    {showNavPane && currentBook && (
                        <EzraNavigationPane
                            moduleKey={moduleKey}
                            bookOsis={currentBook.osis_id}
                            bookName={currentBook.name}
                            chapterCount={currentBook.chapter_count}
                            currentChapter={chapterNumber}
                            taggedChapters={taggedChapters}
                            showSectionHeaders={showSectionHeaders}
                            onToggleSectionHeaders={() => setShowSectionHeaders(v => !v)}
                            onClose={() => { setShowNavPane(false); localStorage.setItem('ezra_show_nav', 'false'); }}
                            onBookIntroLoaded={setBookIntro}
                        />
                    )}
                    {/* Main content */}
                    <div
                        ref={setContentRef}
                        dir={isRtlModule ? 'rtl' : 'ltr'}
                        className={[
                            'flex-1 overflow-y-auto pb-16 sm:pb-0',
                            showCommentary ? 'lg:border-r lg:border-gray-200 lg:dark:border-gray-800' : '',
                            showStrongs ? '' : 'hide-strongs',
                            showMorph ? '' : 'hide-morph',
                            showRedLetter ? '' : 'hide-red-letter',
                            showFootnotes ? '' : 'hide-footnotes',
                            showXrefs ? '' : 'hide-xrefs',
                            showHeadings ? '' : 'hide-headings',
                            showGlosses ? '' : 'hide-glosses',
                        ].filter(Boolean).join(' ')}
                    >
                        <main
                            style={{ paddingLeft: `${margins + 16}px`, paddingRight: `${margins + 16}px`, fontFamily: FONT_FAMILY_MAP[fontFamily] ?? FONT_FAMILY_MAP.literata }}
                            className={`mx-auto py-10 ${parallelModules.length > 0 ? 'max-w-7xl' : 'max-w-[44rem]'}`}
                        >
                        {/* Editorial Chapter Banner */}
                        <header className="mb-10 flex flex-col items-center text-center">
                            <span className="text-[11px] font-sans font-semibold uppercase tracking-[0.26em] text-[#14532D] dark:text-emerald-400">
                                {currentBook?.name}
                            </span>
                            <h1 className="mt-1 font-serif text-5xl sm:text-6xl font-semibold tracking-tight leading-none">
                                {chapterNumber}
                            </h1>
                            <div className="mt-3.5 flex items-center gap-2.5">
                                <span className="h-[1.5px] w-8 rounded-full bg-[#B47B2B]/60" />
                                <span className="font-sans text-[11px] font-semibold uppercase tracking-[0.16em] opacity-60">
                                    {parallelModules.length > 0 ? [moduleKey, ...parallelModules].join(' · ') : moduleKey}
                                </span>
                                <span className="h-[1.5px] w-8 rounded-full bg-[#B47B2B]/60" />
                            </div>
                            <p className="mt-3 font-sans text-[11px] opacity-55">
                                Click any verse or select words to highlight, bookmark, add notes &amp; topics
                            </p>
                        </header>

                        {/* SWORD Book Introduction (Chapter 1) */}
                        {chapterNumber === 1 && showBookIntro && bookIntro && (
                            <div className="mb-6 rounded-xl border border-indigo-200 dark:border-indigo-900 bg-indigo-50/40 dark:bg-indigo-950/20 p-4 text-sm text-gray-700 dark:text-gray-300">
                                <div className="flex items-center justify-between mb-1.5">
                                    <span className="text-xs font-bold uppercase tracking-wide text-indigo-700 dark:text-indigo-300">
                                        {currentBook?.name} — Book Introduction
                                    </span>
                                    <button type="button" onClick={() => setShowBookIntro(false)} className="text-xs text-gray-400 hover:text-gray-600">
                                        Hide
                                    </button>
                                </div>
                                <div dangerouslySetInnerHTML={{ __html: bookIntro }} />
                            </div>
                        )}

                        {/* Verses */}
                        {verses.length > 0 ? (
                            <div className={paragraphMode ? '' : 'space-y-1'}>
                                {verses.map((verse) => {
                                    const verseHighlights = highlightsByVerse.get(verse.number) ?? [];
                                    const fullHl = verseHighlights.find(h => h.text_range_start == null && h.text_range_end == null);
                                    const partialHls = verseHighlights.filter(h => h.text_range_start != null && h.text_range_end != null);
                                    const hlColor = fullHl?.color;
                                    const filteredHtml = applyDiacriticFilters(verse.text, stripHvp, stripCantillation, stripGreekAccents);
                                    const renderedVerseHtml = applyPartialHighlightsToHtml(filteredHtml, partialHls);
                                    const note = noteMap.get(verse.number);
                                    const isSelected = selectedVerses.has(verse.number);
                                    const isAudioActive = audioHighlightVerse === verse.number;
                                    const totalCols = 1 + parallelModules.length;
                                    const gridColsClass =
                                        totalCols === 2 ? 'grid grid-cols-1 md:grid-cols-2 gap-4' :
                                        totalCols === 3 ? 'grid grid-cols-1 md:grid-cols-3 gap-4' :
                                        totalCols >= 4 ? 'grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4' : '';

                                    return paragraphMode ? (
                                        <span
                                            key={verse.number}
                                            data-verse={verse.number}
                                            onClick={(e) => handleVerseClick(verse.number, e)}
                                            className={`
                                                cursor-pointer transition-colors px-0.5
                                                ${isAudioActive ? 'tts-active-verse' : ''}
                                                ${isSelected ? 'bg-emerald-900/12 dark:bg-emerald-400/20 rounded' : ''}
                                                ${hlColor ? highlightColors[hlColor] ?? '' : ''}
                                            `}
                                        >
                                            <sup className="mr-1 font-sans text-[0.68em] font-bold text-[#14532D] dark:text-emerald-400 select-none">
                                                {verse.number}
                                            </sup>
                                            <span
                                                style={{ fontSize: `${fontSize}px`, lineHeight: String(lineHeight) }}
                                                dangerouslySetInnerHTML={{ __html: renderedVerseHtml }}
                                            />
                                            {note && (
                                                <span className="inline-block ml-1 text-[#B47B2B]" title={note.title}>
                                                    •
                                                </span>
                                            )}
                                            {' '}
                                        </span>
                                    ) : (
                                        <div
                                            key={verse.number}
                                            data-verse={verse.number}
                                            onClick={(e) => handleVerseClick(verse.number, e)}
                                            className={`
                                                flex gap-3.5 py-1.5 px-2.5 rounded-xl cursor-pointer transition-all duration-150
                                                ${isAudioActive ? 'tts-active-verse' : ''}
                                                ${isSelected ? 'bg-emerald-900/10 dark:bg-emerald-400/18' : 'hover:bg-black/[0.03] dark:hover:bg-white/[0.04]'}
                                                ${hlColor ? highlightColors[hlColor] ?? '' : ''}
                                            `}
                                        >
                                            <span className="flex-none w-7 pt-1.5 text-right font-sans text-[11px] font-bold text-[#14532D]/80 dark:text-emerald-400/85 select-none tabular-nums">
                                                {verse.number}
                                                {verseHighlights.length > 1 && (
                                                    <span className="ml-0.5 inline-flex gap-0.5 align-middle" title={`${verseHighlights.length} highlights`}>
                                                        {verseHighlights.slice(0, 3).map((vh, idx) => (
                                                            <span key={vh.id ?? idx} className={`inline-block h-1.5 w-1.5 rounded-full ${highlightColors[vh.color] ?? 'bg-yellow-300'}`} />
                                                        ))}
                                                    </span>
                                                )}
                                            </span>
                                            <div className="flex-1">
                                                <div className={gridColsClass}>
                                                    <span
                                                        style={{ fontSize: `${fontSize}px`, lineHeight: String(lineHeight) }}
                                                        dangerouslySetInnerHTML={{ __html: renderedVerseHtml }}
                                                    />
                                                    {parallelModules.map((pMod) => {
                                                        const pMatch = (parallelVersesMap[pMod] ?? []).find(v => v.number === verse.number);
                                                        return (
                                                            <span
                                                                key={pMod}
                                                                style={{ fontSize: `${fontSize}px`, lineHeight: String(lineHeight) }}
                                                                className="opacity-90 md:border-l md:border-current/15 md:pl-4"
                                                                dangerouslySetInnerHTML={{ __html: pMatch?.text ?? '—' }}
                                                            />
                                                        );
                                                    })}
                                                </div>
                                                {(() => {
                                                    const serverTags = (bookVerseTags[`${chapterNumber}:${verse.number}`] ?? []).map(t => t.name);
                                                    const guestTags = guestTopicsByVerse[verse.number] ?? [];
                                                    const allTopics = Array.from(new Set([...serverTags, ...guestTags]));
                                                    const hasGuestBm = guestBookmarkedVerses.has(verse.number);
                                                    if (allTopics.length === 0 && !hasGuestBm && !note) return null;
                                                    return (
                                                        <div className="mt-1 flex flex-wrap items-center gap-1.5 font-sans">
                                                            {hasGuestBm && (
                                                                <span className="inline-flex items-center gap-1 rounded-full bg-emerald-900/10 dark:bg-emerald-400/15 px-2 py-0.5 text-[10px] font-semibold text-[#14532D] dark:text-emerald-300">
                                                                    Bookmarked
                                                                </span>
                                                            )}
                                                            {note && (
                                                                <span className="inline-flex items-center gap-1 rounded-full bg-amber-600/12 dark:bg-amber-400/15 px-2 py-0.5 text-[10px] font-semibold text-[#9A631D] dark:text-amber-300" title={note.title}>
                                                                    Note: {note.title}
                                                                </span>
                                                            )}
                                                            {allTopics.map((topic) => (
                                                                <span
                                                                    key={topic}
                                                                    className="inline-flex items-center rounded-full border border-emerald-800/20 dark:border-emerald-400/25 bg-emerald-900/6 dark:bg-emerald-400/10 px-2 py-0.5 text-[10px] font-medium text-[#14532D] dark:text-emerald-300"
                                                                >
                                                                    #{topic}
                                                                </span>
                                                            ))}
                                                        </div>
                                                    );
                                                })()}
                                            </div>
                                        </div>
                                    );
                                })}
                            </div>
                        ) : (
                            <div className="flex flex-col items-center justify-center py-20 text-gray-400 dark:text-gray-500">
                                <svg className="h-12 w-12 mb-4" fill="none" viewBox="0 0 24 24" strokeWidth={1} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M12 6.042A8.967 8.967 0 0 0 6 3.75c-1.052 0-2.062.18-3 .512v14.25A8.987 8.987 0 0 1 6 18c2.305 0 4.408.867 6 2.292m0-14.25a8.966 8.966 0 0 1 6-2.292c1.052 0 2.062.18 3 .512v14.25A8.987 8.987 0 0 0 18 18a8.967 8.967 0 0 0-6 2.292m0-14.25v14.25" />
                                </svg>
                                <p className="text-lg font-medium">No content available</p>
                                <p className="text-sm mt-1">This module may not have data for the selected passage.</p>
                            </div>
                        )}

                        {/* Bottom chapter nav (editorial pill buttons) */}
                        <div className="flex items-center justify-between mt-12 pt-6 border-t border-current/10">
                            {prevLink ? (
                                <Link href={prevLink.url} className="inline-flex items-center gap-2 rounded-full border border-current/15 px-4 py-2 font-sans text-xs font-semibold text-[#14532D] dark:text-emerald-300 hover:bg-emerald-900/10 dark:hover:bg-emerald-400/15 transition-colors">
                                    <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" /></svg>
                                    {prevLink.label}
                                </Link>
                            ) : <div />}
                            {nextLink ? (
                                <Link href={nextLink.url} className="inline-flex items-center gap-2 rounded-full border border-current/15 px-4 py-2 font-sans text-xs font-semibold text-[#14532D] dark:text-emerald-300 hover:bg-emerald-900/10 dark:hover:bg-emerald-400/15 transition-colors">
                                    {nextLink.label}
                                    <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="m8.25 4.5 7.5 7.5-7.5 7.5" /></svg>
                                </Link>
                            ) : <div />}
                        </div>
                    </main>
                </div>

                    {/* Commentary panel (desktop: side panel, mobile: bottom sheet) */}
                    {showCommentary && hasCommentary && (
                        <>
                            {/* Desktop side panel */}
                            <div className="hidden lg:flex w-96 flex-none flex-col overflow-hidden">
                                <CommentaryPanel
                                    moduleKey={commentaryModules[0].key}
                                    bookOsis={currentBook?.osis_id ?? 'Gen'}
                                    chapter={chapterNumber}
                                    availableModules={commentaryModules}
                                    onClose={() => setShowCommentary(false)}
                                    activeVerse={commentaryActiveVerse}
                                />
                            </div>

                            {/* Mobile bottom sheet */}
                            <div className="lg:hidden fixed inset-x-0 bottom-0 z-40 max-h-[50vh] flex flex-col rounded-t-2xl shadow-2xl border-t border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900 overflow-hidden">
                                <div className="flex-none flex justify-center py-2">
                                    <div className="w-10 h-1 bg-gray-300 dark:bg-gray-600 rounded-full" />
                                </div>
                                <div className="flex-1 overflow-hidden">
                                    <CommentaryPanel
                                        moduleKey={commentaryModules[0].key}
                                        bookOsis={currentBook?.osis_id ?? 'Gen'}
                                        chapter={chapterNumber}
                                        availableModules={commentaryModules}
                                        onClose={() => setShowCommentary(false)}
                                        activeVerse={commentaryActiveVerse}
                                    />
                                </div>
                            </div>
                        </>
                    )}
                    {/* Ezra Docked 7-Tool Resizable Study Panel */}
                    {showEzraTools && currentBook && (
                        <EzraToolPanel
                            activeTab={ezraToolTab}
                            onTabChange={setEzraToolTab}
                            onClose={() => { setShowEzraTools(false); localStorage.setItem('ezra_show_tools', 'false'); }}
                            moduleKey={moduleKey}
                            bookOsis={currentBook.osis_id}
                            bookName={currentBook.name}
                            chapter={chapterNumber}
                            selectedVerses={[...selectedVerses].sort((a, b) => a - b)}
                            activeStrongs={dictLookup?.key ?? null}
                            activeNoteFileId={activeNoteFileId}
                            onActiveNoteFileChange={setActiveNoteFileId}
                            activeTagGroupId={activeTagGroupId}
                            onActiveTagGroupChange={setActiveTagGroupId}
                            onTagsChanged={refreshBookVerseTags}
                            onHighFrequencyTagsLoaded={setHighFreqTagIds}
                            onOpenTagPopup={openTagVerseListPopup}
                        />
                    )}
                </div>

                {/* Bishop Scholarly Study Drawer */}
                {currentBook && (
                    <BishopVerseStudyDrawer
                        open={bishopStudyOpen}
                        initialTab={bishopStudyTab}
                        moduleKey={moduleKey}
                        bookOsis={currentBook.osis_id}
                        bookName={currentBook.name}
                        chapter={chapterNumber}
                        verse={selectedVerses.size > 0 ? Math.min(...selectedVerses) : 1}
                        onClose={() => setBishopStudyOpen(false)}
                    />
                )}

                {/* Xiphos & BibleTime Studio Drawer + Teleprompter Auto-Scroll HUD */}
                {autoScroll.speed !== 0 && (
                    <div className="fixed bottom-4 right-4 z-40 flex items-center gap-2 rounded-full bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white shadow-lg">
                        <span>Auto-Scroll {autoScroll.speed > 0 ? '↓' : '↑'} {Math.abs(autoScroll.speed)}x {autoScroll.paused ? '(Paused)' : ''}</span>
                        <button onClick={autoScroll.togglePause} className="rounded bg-white/20 px-1.5 py-0.5">{autoScroll.paused ? '▶' : '⏸'}</button>
                        <button onClick={autoScroll.stop} className="rounded bg-white/20 px-1.5 py-0.5">✕</button>
                    </div>
                )}
                <XiphosBibleTimeStudio
                    open={xiphosStudioOpen}
                    initialTab={xiphosStudioTab}
                    onClose={() => setXiphosStudioOpen(false)}
                    moduleKey={moduleKey}
                    availableModules={modules}
                    bookOsis={currentBook?.osis_id ?? 'Gen'}
                    bookName={currentBook?.name ?? 'Genesis'}
                    chapter={chapterNumber}
                    verse={selectedVerses.size > 0 ? Math.min(...selectedVerses) : 1}
                    hoverPreview={hoverPreview}
                    hoverLocked={hoverLocked}
                    onToggleHoverLock={() => setHoverLocked((l) => !l)}
                    displayOptions={studioDisplay}
                    onChangeDisplayOptions={setStudioDisplay}
                    autoScroll={autoScroll}
                    onNavigate={(b, c) => router.get('/read', { module: moduleKey, book: b, chapter: c })}
                />

                {/* Ezra VerseListPopup for inline tag / xref inspection */}
                {verseListPopup && (
                    <VerseListPopup
                        title={verseListPopup.title}
                        verses={verseListPopup.verses}
                        currentBookOsis={currentBook?.osis_id}
                        moduleKey={moduleKey}
                        onClose={() => setVerseListPopup(null)}
                    />
                )}

                {/* Dictionary Popup */}
                {dictLookup && dictionaryModules.length > 0 && (
                    <DictionaryPopup
                        moduleKey={dictLookup.module}
                        lookupKey={dictLookup.key}
                        position={dictLookup.pos}
                        onClose={() => setDictLookup(null)}
                        availableModules={dictionaryModules}
                    />
                )}

                {/* Verse Action Popover — supports Full & Partial Highlights, Topics/Labels, Bookmarks, Notes & Guest mode */}
                {selectedVerses.size > 0 && popoverPos && currentBook && (
                    <VerseActionPopover
                        selectedVerses={[...selectedVerses].sort((a, b) => a - b)}
                        selectedTextRange={selectedTextRange}
                        bookOsis={currentBook.osis_id}
                        chapter={chapterNumber}
                        moduleKey={moduleKey}
                        verseTexts={Object.fromEntries(verses.map(v => [v.number, v.text.replace(/<[^>]+>/g, '')]))}
                        existingHighlight={
                            selectedVerses.size === 1
                                ? highlightMap.get([...selectedVerses][0]) ?? null
                                : null
                        }
                        position={popoverPos}
                        onAnnotationsChanged={() => {
                            setGuestAnnotationTick(t => t + 1);
                            refreshBookVerseTags();
                        }}
                        onClose={() => {
                            setSelectedVerses(new Set());
                            setSelectedTextRange(null);
                            setPopoverPos(null);
                        }}
                        onShareImage={(verseText, ref) => {
                            setShareImageData({ text: verseText, ref });
                            setSelectedVerses(new Set());
                            setSelectedTextRange(null);
                            setPopoverPos(null);
                        }}
                        onCompare={openVerseCompare}
                    />
                )}

                {/* Inline Morphology Popover (Robinson's Greek / OSHM Hebrew) */}
                {morphPopup && (
                    <div
                        className="fixed z-50 w-72 max-w-[90vw] rounded-xl border border-purple-200 dark:border-purple-800 bg-white dark:bg-gray-900 shadow-xl p-4"
                        style={{ top: Math.min(morphPopup.pos.top, window.innerHeight - 180), left: morphPopup.pos.left }}
                    >
                        <div className="flex items-center justify-between mb-1.5">
                            <span className="text-xs font-semibold uppercase tracking-wide text-purple-600 dark:text-purple-400">
                                {morphPopup.parsed.language} Morphology · {morphPopup.parsed.code}
                            </span>
                            <button
                                type="button"
                                onClick={() => setMorphPopup(null)}
                                className="text-xs text-gray-400 hover:text-gray-600 dark:hover:text-gray-300"
                            >
                                Close
                            </button>
                        </div>
                        <p className="text-sm font-medium text-gray-900 dark:text-white">
                            {morphPopup.parsed.summary}
                        </p>
                    </div>
                )}

                {/* Inline Footnote / Cross-Reference Popover */}
                {notePopup && (
                    <div
                        className="fixed z-50 w-80 max-w-[90vw] rounded-xl border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900 shadow-xl p-4"
                        style={{ top: Math.min(notePopup.pos.top, window.innerHeight - 200), left: notePopup.pos.left }}
                    >
                        <div className="flex items-center justify-between mb-2">
                            <span className={`text-xs font-semibold uppercase tracking-wide ${notePopup.kind === 'xref' ? 'text-emerald-600 dark:text-emerald-400' : 'text-indigo-600 dark:text-indigo-400'}`}>
                                {notePopup.kind === 'xref' ? 'Cross-Reference' : 'Footnote'}
                            </span>
                            <button
                                type="button"
                                onClick={() => setNotePopup(null)}
                                className="text-gray-400 hover:text-gray-600 dark:hover:text-gray-300 text-xs"
                            >
                                Close
                            </button>
                        </div>
                        <p className="text-sm text-gray-700 dark:text-gray-200 leading-relaxed">{notePopup.text}</p>
                        {notePopup.refs && notePopup.refs.length > 0 && (
                            <div className="mt-3 flex flex-wrap gap-1.5">
                                {notePopup.refs.map((ref) => {
                                    const parts = ref.split('.');
                                    const href = parts.length >= 2 ? `/read/${moduleKey}/${parts[0]}/${parts[1]}` : null;
                                    return href ? (
                                        <Link
                                            key={ref}
                                            href={href}
                                            onClick={() => setNotePopup(null)}
                                            className="px-2 py-0.5 text-xs font-medium rounded bg-emerald-50 text-emerald-700 dark:bg-emerald-900/30 dark:text-emerald-300 hover:underline"
                                        >
                                            {ref}
                                        </Link>
                                    ) : null;
                                })}
                            </div>
                        )}
                    </div>
                )}

                {/* Verse Image Modal */}
                {shareImageData && (
                    <VerseImageModal
                        verseText={shareImageData.text}
                        reference={shareImageData.ref}
                        onClose={() => setShareImageData(null)}
                    />
                )}

                {/* Verse Comparison Modal */}
                {compareModal && currentBook && (
                    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" onClick={() => setCompareModal(null)}>
                        <div
                            className="w-full max-w-2xl max-h-[80vh] flex flex-col rounded-2xl border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900 shadow-2xl overflow-hidden"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="flex items-center justify-between px-5 py-3.5 border-b border-gray-200 dark:border-gray-800">
                                <div>
                                    <h3 className="text-base font-semibold text-gray-900 dark:text-white">
                                        Compare Translations
                                    </h3>
                                    <p className="text-xs text-gray-500 dark:text-gray-400">
                                        {currentBook.name} {chapterNumber}:{compareModal.verse}
                                    </p>
                                </div>
                                <div className="flex items-center gap-3">
                                    <label className="flex items-center gap-1.5 text-xs text-gray-600 dark:text-gray-300 cursor-pointer">
                                        <input
                                            type="checkbox"
                                            checked={compareShowDiff}
                                            onChange={e => setCompareShowDiff(e.target.checked)}
                                            className="rounded border-gray-300 text-indigo-600"
                                        />
                                        Highlight Diffs
                                    </label>
                                    <button
                                        type="button"
                                        onClick={() => setCompareModal(null)}
                                        className="rounded-lg p-1.5 text-gray-400 hover:bg-gray-100 dark:hover:bg-gray-800 hover:text-gray-600 dark:hover:text-gray-300"
                                    >
                                        ✕
                                    </button>
                                </div>
                            </div>
                            <div className="flex-1 overflow-y-auto p-5 space-y-3">
                                {compareModal.loading ? (
                                    <p className="text-sm text-gray-500 dark:text-gray-400 text-center py-8">Loading translations...</p>
                                ) : compareModal.entries.length === 0 ? (
                                    <p className="text-sm text-gray-500 dark:text-gray-400 text-center py-8">No installed translations found for this verse.</p>
                                ) : (() => {
                                    const baseEntry = compareModal.entries.find(e => e.module_key === moduleKey) ?? compareModal.entries[0];
                                    return compareModal.entries.map((entry) => (
                                        <div
                                            key={entry.module_key}
                                            className={`rounded-xl border p-4 transition-colors ${
                                                entry.module_key === moduleKey
                                                    ? 'border-indigo-300 dark:border-indigo-700 bg-indigo-50/40 dark:bg-indigo-950/20'
                                                    : 'border-gray-200 dark:border-gray-800 bg-gray-50/60 dark:bg-gray-800/40'
                                            }`}
                                        >
                                            <div className="flex items-center justify-between mb-1.5">
                                                <div className="flex items-center gap-2">
                                                    <span className="text-xs font-bold uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                                                        {entry.module_key}
                                                    </span>
                                                    <span className="text-xs text-gray-500 dark:text-gray-400">
                                                        {entry.module_name}
                                                    </span>
                                                </div>
                                                {entry.module_key !== moduleKey && (
                                                    <Link
                                                        href={`/read/${entry.module_key}/${currentBook.osis_id}/${chapterNumber}`}
                                                        onClick={() => setCompareModal(null)}
                                                        className="text-xs font-medium text-indigo-600 dark:text-indigo-400 hover:underline"
                                                    >
                                                        Switch →
                                                    </Link>
                                                )}
                                            </div>
                                            <div
                                                className="text-sm text-gray-800 dark:text-gray-200 leading-relaxed"
                                                dangerouslySetInnerHTML={{
                                                    __html: compareShowDiff && entry.module_key !== baseEntry.module_key
                                                        ? renderWordDiff(baseEntry.text, entry.text)
                                                        : entry.text,
                                                }}
                                            />
                                        </div>
                                    ));
                                })()}
                            </div>
                        </div>
                    </div>
                )}

            </div>
        </>
    );
}

// ── 3-Level Book → Chapter → Verse Selector ─────────────────────

function BookSelector({ books, currentBookOsis, currentChapter, moduleKey, onSelect, onClose }: {
    books: BookInfo[];
    currentBookOsis: string;
    currentChapter: number;
    moduleKey: string;
    onSelect: (bookOsis: string, chapter: number, verse?: number) => void;
    onClose: () => void;
}) {
    const [selectedBook, setSelectedBook] = useState<string | null>(null);
    const [selectedChapter, setSelectedChapter] = useState<number | null>(null);
    const [bookSearch, setBookSearch] = useState('');
    const [tab, setTab] = useState<'ot' | 'nt'>(
        books.find(b => b.osis_id === currentBookOsis)?.testament === 'NT' ? 'nt' : 'ot'
    );

    const otBooks = books.filter(b => b.testament === 'OT');
    const ntBooks = books.filter(b => b.testament === 'NT');
    const displayBooks = bookSearch.trim()
        ? books.filter(b =>
            b.name.toLowerCase().includes(bookSearch.trim().toLowerCase()) ||
            b.abbreviation.toLowerCase().includes(bookSearch.trim().toLowerCase())
        )
        : (tab === 'ot' ? otBooks : ntBooks);

    const bookForChapters = selectedBook ? books.find(b => b.osis_id === selectedBook) : null;

    return (
        <div className="flex-none border-b border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 shadow-lg max-h-96 overflow-y-auto">
            <div className="mx-auto max-w-5xl px-4 py-3">
                {!selectedBook ? (
                    <>
                        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
                            <div className="flex gap-1">
                                <button
                                    onClick={() => setTab('ot')}
                                    className={`px-3 py-1 text-sm font-medium rounded-lg transition-colors ${tab === 'ot' && !bookSearch ? 'bg-indigo-100 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-300' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                >
                                    Old Testament
                                </button>
                                <button
                                    onClick={() => setTab('nt')}
                                    className={`px-3 py-1 text-sm font-medium rounded-lg transition-colors ${tab === 'nt' && !bookSearch ? 'bg-indigo-100 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-300' : 'text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800'}`}
                                >
                                    New Testament
                                </button>
                            </div>
                            <div className="flex items-center gap-2">
                                <input
                                    type="search"
                                    value={bookSearch}
                                    onChange={e => setBookSearch(e.target.value)}
                                    placeholder="Filter book..."
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2.5 py-1 text-xs text-gray-900 dark:text-white w-36"
                                />
                                <button onClick={onClose} className="text-gray-400 hover:text-gray-600 dark:hover:text-gray-300">
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M6 18 18 6M6 6l12 12" /></svg>
                                </button>
                            </div>
                        </div>
                        <div className="grid grid-cols-4 sm:grid-cols-6 md:grid-cols-8 gap-1">
                            {displayBooks.map(book => (
                                <button
                                    key={book.osis_id}
                                    onClick={() => {
                                        setSelectedBook(book.osis_id);
                                        if (book.chapter_count === 1) setSelectedChapter(1);
                                    }}
                                    className={`px-2 py-1.5 text-xs font-medium rounded transition-colors truncate ${
                                        book.osis_id === currentBookOsis
                                            ? 'bg-indigo-600 text-white'
                                            : 'bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-indigo-100 dark:hover:bg-indigo-900/30'
                                    }`}
                                    title={book.name}
                                >
                                    {book.abbreviation}
                                </button>
                            ))}
                        </div>
                    </>
                ) : selectedChapter === null ? (
                    <>
                        <div className="flex items-center justify-between mb-3">
                            <div className="flex items-center gap-2">
                                <button onClick={() => setSelectedBook(null)} className="text-gray-400 hover:text-gray-600 dark:hover:text-gray-300">
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" /></svg>
                                </button>
                                <span className="text-sm font-medium text-gray-900 dark:text-white">
                                    {bookForChapters?.name} — Select Chapter
                                </span>
                            </div>
                            <button
                                onClick={() => onSelect(selectedBook, 1, 1)}
                                className="text-xs font-medium text-indigo-600 dark:text-indigo-400 hover:underline"
                            >
                                Quick Jump 1:1 →
                            </button>
                        </div>
                        <div className="grid grid-cols-8 sm:grid-cols-10 md:grid-cols-12 gap-1">
                            {bookForChapters && Array.from({ length: bookForChapters.chapter_count }, (_, i) => i + 1).map(ch => (
                                <button
                                    key={ch}
                                    onClick={() => setSelectedChapter(ch)}
                                    onDoubleClick={() => onSelect(selectedBook, ch, 1)}
                                    className={`px-2 py-1.5 text-sm font-medium rounded tabular-nums transition-colors ${
                                        selectedBook === currentBookOsis && ch === currentChapter
                                            ? 'bg-indigo-600 text-white'
                                            : 'bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-indigo-100 dark:hover:bg-indigo-900/30'
                                    }`}
                                >
                                    {ch}
                                </button>
                            ))}
                        </div>
                    </>
                ) : (
                    <>
                        <div className="flex items-center justify-between mb-3">
                            <div className="flex items-center gap-2">
                                <button onClick={() => setSelectedChapter(null)} className="text-gray-400 hover:text-gray-600 dark:hover:text-gray-300">
                                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" /></svg>
                                </button>
                                <span className="text-sm font-medium text-gray-900 dark:text-white">
                                    {bookForChapters?.name} {selectedChapter} — Select Verse
                                </span>
                            </div>
                            <button
                                onClick={() => onSelect(selectedBook, selectedChapter, 1)}
                                className="rounded-lg bg-indigo-600 px-3 py-1 text-xs font-medium text-white hover:bg-indigo-500"
                            >
                                Go to Chapter {selectedChapter}:1
                            </button>
                        </div>
                        <div className="grid grid-cols-8 sm:grid-cols-10 md:grid-cols-12 gap-1">
                            {Array.from({ length: 50 }, (_, i) => i + 1).map(v => (
                                <button
                                    key={v}
                                    onClick={() => onSelect(selectedBook, selectedChapter, v)}
                                    className="px-2 py-1.5 text-xs font-medium rounded tabular-nums bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-indigo-100 dark:hover:bg-indigo-900/30 transition-colors"
                                >
                                    {v}
                                </button>
                            ))}
                        </div>
                    </>
                )}
            </div>
        </div>
    );
}

// ── Module Selector ─────────────────────────────────────────────

function ModuleSelector({ modules, currentModule, bookOsis, chapter, onSelect, onClose }: {
    modules: BibleModule[];
    currentModule: string;
    bookOsis: string;
    chapter: number;
    onSelect: (moduleKey: string) => void;
    onClose: () => void;
}) {
    return (
        <div className="flex-none border-b border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 shadow-lg max-h-60 overflow-y-auto">
            <div className="mx-auto max-w-5xl px-4 py-3">
                <div className="flex items-center justify-between mb-3">
                    <span className="text-sm font-medium text-gray-900 dark:text-white">Select Translation</span>
                    <button onClick={onClose} className="text-gray-400 hover:text-gray-600 dark:hover:text-gray-300">
                        <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor"><path strokeLinecap="round" strokeLinejoin="round" d="M6 18 18 6M6 6l12 12" /></svg>
                    </button>
                </div>
                <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-2">
                    {modules.map(mod => (
                        <button
                            key={mod.key}
                            onClick={() => onSelect(mod.key)}
                            className={`flex flex-col p-3 rounded-lg text-left transition-colors ${
                                mod.key === currentModule
                                    ? 'bg-indigo-100 dark:bg-indigo-900/30 ring-2 ring-indigo-500'
                                    : 'bg-gray-50 dark:bg-gray-800 hover:bg-gray-100 dark:hover:bg-gray-700'
                            }`}
                        >
                            <div className="flex items-center gap-1.5">
                                <span className="text-sm font-semibold text-gray-900 dark:text-white">{mod.key}</span>
                            </div>
                            <span className="text-xs text-gray-500 dark:text-gray-400 truncate">{mod.name}</span>
                        </button>
                    ))}
                </div>
                {modules.length === 0 && (
                    <p className="text-center text-sm text-gray-400 py-4">No Bible modules installed</p>
                )}
            </div>
        </div>
    );
}

// ── Icons ───────────────────────────────────────────────────────

function ChevronDown() {
    return (
        <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" d="m19.5 8.25-7.5 7.5-7.5-7.5" />
        </svg>
    );
}
