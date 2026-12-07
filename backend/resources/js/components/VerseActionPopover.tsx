import { useEffect, useMemo, useState } from 'react';
import { router, usePage } from '@inertiajs/react';
import type { PageProps } from '@/types';
import {
    addGuestBookmark,
    addGuestHighlight,
    addGuestNote,
    assignGuestTopicToVerses,
    getGuestTopics,
    removeGuestHighlightsForVerses,
} from '@/utils/guestAnnotations';

// ── Types ───────────────────────────────────────────────────────

export interface SelectedTextRange {
    verse: number;
    start: number;
    end: number;
    snippet: string;
}

interface VerseActionProps {
    selectedVerses: number[];
    verseTexts?: Record<number, string>;
    selectedTextRange?: SelectedTextRange | null;
    bookOsis: string;
    chapter: number;
    moduleKey: string;
    existingHighlight?: string | null;
    existingHighlightIds?: string[];
    onClose: () => void;
    onAnnotationsChanged?: () => void;
    onShareImage?: (verseText: string, reference: string) => void;
    onCompare?: (verse: number) => void;
    onExtendSelection?: () => void;
    onSpeakFromVerse?: (verse: number) => void;
    onMemorize?: (verseText: string, reference: string) => void;
    position: { top: number; left: number };
}

const HIGHLIGHT_COLORS = [
    { key: 'yellow', bg: 'bg-amber-300', ring: 'ring-amber-500', label: 'Yellow' },
    { key: 'green', bg: 'bg-emerald-400', ring: 'ring-emerald-600', label: 'Green' },
    { key: 'blue', bg: 'bg-sky-400', ring: 'ring-sky-600', label: 'Blue' },
    { key: 'pink', bg: 'bg-rose-400', ring: 'ring-rose-600', label: 'Pink' },
    { key: 'purple', bg: 'bg-violet-400', ring: 'ring-violet-600', label: 'Purple' },
    { key: 'orange', bg: 'bg-orange-400', ring: 'ring-orange-600', label: 'Orange' },
    { key: 'red', bg: 'bg-red-400', ring: 'ring-red-600', label: 'Red' },
    { key: 'teal', bg: 'bg-teal-400', ring: 'ring-teal-600', label: 'Teal' },
];

type PopoverView = 'main' | 'partial' | 'topics' | 'bookmark' | 'note';

// ── Verse Action Popover ────────────────────────────────────────

export default function VerseActionPopover({
    selectedVerses,
    verseTexts,
    selectedTextRange,
    bookOsis,
    chapter,
    moduleKey,
    existingHighlight,
    existingHighlightIds,
    onClose,
    onAnnotationsChanged,
    onShareImage,
    onCompare,
    onExtendSelection,
    onSpeakFromVerse,
    onMemorize,
    position,
}: VerseActionProps) {
    const { auth } = usePage<PageProps>().props;
    const isAuthed = Boolean(auth.user);
    const [view, setView] = useState<PopoverView>('main');
    const [saving, setSaving] = useState(false);

    const verseStart = Math.min(...selectedVerses);
    const verseEnd = Math.max(...selectedVerses);
    const reference = `${bookOsis} ${chapter}:${verseStart}${verseEnd > verseStart ? `-${verseEnd}` : ''}`;

    const apiCall = async (method: string, url: string, body?: object) => {
        setSaving(true);
        try {
            const token = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content;
            const resp = await fetch(url, {
                method,
                headers: {
                    'Content-Type': 'application/json',
                    Accept: 'application/json',
                    'X-CSRF-TOKEN': token || '',
                },
                credentials: 'same-origin',
                body: body ? JSON.stringify(body) : undefined,
            });
            return resp;
        } finally {
            setSaving(false);
        }
    };

    // Full-verse OR drag-selected partial-verse highlight
    const handleHighlight = async (color: string, rangeOverride?: { verse: number; start: number; end: number } | null) => {
        const range = rangeOverride !== undefined ? rangeOverride : selectedTextRange;
        if (range && range.end > range.start) {
            if (isAuthed) {
                await apiCall('POST', '/api/v1/highlights', {
                    book_osis_id: bookOsis,
                    chapter_number: chapter,
                    verse_number: range.verse,
                    color,
                    module_key: moduleKey,
                    text_range_start: range.start,
                    text_range_end: range.end,
                });
                router.reload({ only: ['highlights'] });
            } else {
                addGuestHighlight({
                    book_osis_id: bookOsis,
                    chapter_number: chapter,
                    verse: range.verse,
                    color,
                    text_range_start: range.start,
                    text_range_end: range.end,
                });
            }
            onAnnotationsChanged?.();
            onClose();
            return;
        }

        if (isAuthed) {
            for (const verse of selectedVerses) {
                await apiCall('POST', '/api/v1/highlights', {
                    book_osis_id: bookOsis,
                    chapter_number: chapter,
                    verse_number: verse,
                    color,
                    module_key: moduleKey,
                });
            }
            router.reload({ only: ['highlights'] });
        } else {
            for (const verse of selectedVerses) {
                addGuestHighlight({
                    book_osis_id: bookOsis,
                    chapter_number: chapter,
                    verse,
                    color,
                    text_range_start: null,
                    text_range_end: null,
                });
            }
        }
        onAnnotationsChanged?.();
        onClose();
    };

    const handleRemoveHighlight = async () => {
        if (!isAuthed) {
            removeGuestHighlightsForVerses(bookOsis, chapter, selectedVerses);
            onAnnotationsChanged?.();
            onClose();
            return;
        }
        if (existingHighlightIds && existingHighlightIds.length > 0) {
            for (const id of existingHighlightIds) {
                await apiCall('DELETE', `/api/v1/highlights/${id}`);
            }
        } else {
            try {
                const resp = await fetch(
                    `/api/v1/highlights?book_osis_id=${encodeURIComponent(bookOsis)}&chapter_number=${chapter}`,
                    { headers: { Accept: 'application/json' }, credentials: 'same-origin' },
                );
                if (resp.ok) {
                    const payload = await resp.json();
                    const list: Array<{ id: string; verse_number: number }> = payload.data || [];
                    for (const hl of list.filter((h) => selectedVerses.includes(h.verse_number))) {
                        await apiCall('DELETE', `/api/v1/highlights/${hl.id}`);
                    }
                }
            } catch {
                // Ignore network errors
            }
        }
        onAnnotationsChanged?.();
        onClose();
        router.reload({ only: ['highlights'] });
    };

    const combinedVerseText = selectedVerses
        .slice()
        .sort((a, b) => a - b)
        .map((v) => {
            const t = verseTexts?.[v]?.trim();
            return t ? (selectedVerses.length > 1 ? `${v} ${t}` : t) : null;
        })
        .filter(Boolean)
        .join(' ');

    const handlePin = async () => {
        if (isAuthed) {
            await apiCall('POST', '/api/v1/pins', {
                book_osis_id: bookOsis,
                chapter_number: chapter,
                verse_start: verseStart,
                verse_end: verseEnd > verseStart ? verseEnd : null,
                module_key: moduleKey,
                label: reference,
            });
        } else {
            addGuestBookmark({
                book_osis_id: bookOsis,
                chapter_number: chapter,
                verse_start: verseStart,
                verse_end: verseEnd > verseStart ? verseEnd : undefined,
                label: `Pin · ${reference}`,
                description: combinedVerseText.slice(0, 120),
            });
        }
        onAnnotationsChanged?.();
        onClose();
    };

    const handleCopy = () => {
        const textToCopy = combinedVerseText ? `${combinedVerseText}\n— ${reference} (${moduleKey})` : reference;
        navigator.clipboard?.writeText(textToCopy);
        onClose();
    };

    const handleMemorize = () => {
        const passage = combinedVerseText || reference;
        if (onMemorize) {
            onMemorize(passage, reference);
        } else {
            router.get('/memorize', { ref: reference, text: passage });
        }
        onClose();
    };

    const clampedTop = typeof window !== 'undefined' ? Math.max(12, Math.min(position.top, window.innerHeight - 410)) : position.top;
    const clampedLeft = typeof window !== 'undefined' ? Math.max(12, Math.min(position.left, window.innerWidth - 332)) : position.left;

    return (
        <div
            data-testid="verse-action-popover"
            className="fixed z-50 w-80 max-w-[94vw] rounded-2xl border border-emerald-900/15 dark:border-emerald-400/20 bg-[#FAF8F3]/98 dark:bg-[#161A1E]/98 backdrop-blur-xl shadow-2xl overflow-hidden text-[#1C1917] dark:text-[#ECE8DF]"
            style={{ top: clampedTop, left: clampedLeft }}
            onClick={(e) => e.stopPropagation()}
        >
            {/* Header */}
            <div className="flex items-center justify-between px-4 py-2.5 border-b border-stone-200/80 dark:border-stone-800">
                <div>
                    <span className="font-serif text-sm font-bold text-[#14532D] dark:text-emerald-300">{reference}</span>
                    {!isAuthed && (
                        <span className="ml-2 rounded-full bg-amber-500/15 px-2 py-0.5 text-[10px] font-medium text-[#9A631D] dark:text-amber-300">
                            Local
                        </span>
                    )}
                </div>
                <div className="flex items-center gap-1.5">
                    {onExtendSelection && (
                        <button
                            type="button"
                            onClick={onExtendSelection}
                            title="Extend selection to next verse (+)"
                            className="rounded-full px-2 py-0.5 text-xs font-bold bg-emerald-900/10 dark:bg-emerald-400/15 text-[#14532D] dark:text-emerald-300 hover:bg-emerald-900/20"
                        >
                            +
                        </button>
                    )}
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label="Close verse actions"
                        className="rounded-full p-1 text-stone-400 hover:bg-stone-200/60 dark:hover:bg-stone-800 hover:text-stone-700 dark:hover:text-stone-200"
                    >
                        <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor">
                            <path strokeLinecap="round" strokeLinejoin="round" d="M6 18 18 6M6 6l12 12" />
                        </svg>
                    </button>
                </div>
            </div>

            {/* Instant 1-Click Highlight Swatch Strip (Full Verse or Selected Words) */}
            {view === 'main' && (
                <div className="px-3.5 py-2.5 border-b border-stone-200/70 dark:border-stone-800 bg-white/60 dark:bg-black/20">
                    <div className="flex items-center justify-between mb-2">
                        <span className="text-[11px] font-semibold uppercase tracking-wider text-stone-500 dark:text-stone-400">
                            {selectedTextRange
                                ? `Highlight Words: “${selectedTextRange.snippet.slice(0, 22)}${selectedTextRange.snippet.length > 22 ? '…' : ''}”`
                                : 'Full-Verse Highlight'}
                        </span>
                        <button
                            type="button"
                            data-testid="popover-clear-highlight-btn"
                            onClick={handleRemoveHighlight}
                            disabled={saving}
                            className="text-[11px] font-medium text-stone-500 hover:text-red-600 dark:hover:text-red-400 transition-colors"
                        >
                            Clear
                        </button>
                    </div>
                    <div className="flex items-center justify-between gap-1.5">
                        {HIGHLIGHT_COLORS.map((c) => (
                            <button
                                key={c.key}
                                type="button"
                                data-testid={`highlight-swatch-${c.key}`}
                                onClick={() => handleHighlight(c.key)}
                                disabled={saving}
                                title={`${selectedTextRange ? 'Highlight selected words' : 'Highlight verse'} (${c.label})`}
                                className={`h-6 w-6 rounded-full ${c.bg} hover:scale-115 transition-transform shadow-xs ${
                                    existingHighlight === c.key ? 'ring-2 ring-offset-2 ring-[#14532D] dark:ring-emerald-300' : ''
                                }`}
                            />
                        ))}
                    </div>
                </div>
            )}

            {/* Main actions */}
            {view === 'main' && (
                <div className="p-2 space-y-0.5 max-h-72 overflow-y-auto">
                    {selectedVerses.length === 1 && verseTexts?.[verseStart] && (
                        <ActionButton
                            testId="popover-partial-btn"
                            label="Highlight Words (Partial)"
                            shortcut="W"
                            onClick={() => setView('partial')}
                            icon={
                                <svg className="h-4 w-4 text-[#B47B2B] dark:text-amber-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="m16.862 4.487 1.687-1.688a1.875 1.875 0 1 1 2.652 2.652L6.832 19.82a4.5 4.5 0 0 1-1.897 1.13l-2.685.8.8-2.685a4.5 4.5 0 0 1 1.13-1.897L16.863 4.487Z" />
                                </svg>
                            }
                        />
                    )}
                    <ActionButton
                        testId="popover-topics-btn"
                        label="Topics & Labels"
                        shortcut="T"
                        onClick={() => setView('topics')}
                        icon={
                            <svg className="h-4 w-4 text-[#14532D] dark:text-emerald-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M9.568 3H5.25A2.25 2.25 0 0 0 3 5.25v4.318c0 .597.237 1.17.659 1.591l9.581 9.581c.699.699 1.78.872 2.607.33a18.095 18.095 0 0 0 5.223-5.223c.542-.827.369-1.908-.33-2.607L11.16 3.66A2.25 2.25 0 0 0 9.568 3Z" />
                                <path strokeLinecap="round" strokeLinejoin="round" d="M6 6h.008v.008H6V6Z" />
                            </svg>
                        }
                    />
                    <ActionButton
                        testId="popover-bookmark-btn"
                        label="Add Bookmark"
                        shortcut="B"
                        onClick={() => setView('bookmark')}
                        icon={
                            <svg className="h-4 w-4 text-[#14532D] dark:text-emerald-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M17.593 3.322c1.1.128 1.907 1.077 1.907 2.185V21L12 17.25 4.5 21V5.507c0-1.108.806-2.057 1.907-2.185a48.507 48.507 0 0 1 11.186 0Z" />
                            </svg>
                        }
                    />
                    <ActionButton
                        testId="popover-note-btn"
                        label="Add Note"
                        shortcut="N"
                        onClick={() => setView('note')}
                        icon={
                            <svg className="h-4 w-4 text-[#B47B2B] dark:text-amber-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M19.5 14.25v-2.625a3.375 3.375 0 0 0-3.375-3.375h-1.5A1.125 1.125 0 0 1 13.5 7.125v-1.5a3.375 3.375 0 0 0-3.375-3.375H8.25m0 12.75h7.5m-7.5 3H12M10.5 2.25H5.625c-.621 0-1.125.504-1.125 1.125v17.25c0 .621.504 1.125 1.125 1.125h12.75c.621 0 1.125-.504 1.125-1.125V11.25a9 9 0 0 0-9-9Z" />
                            </svg>
                        }
                    />
                    <ActionButton
                        label="Pin Passage"
                        shortcut="P"
                        disabled={saving}
                        onClick={handlePin}
                        icon={
                            <svg className="h-4 w-4 text-stone-500 dark:text-stone-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M15 10.5a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z" />
                                <path strokeLinecap="round" strokeLinejoin="round" d="M19.5 10.5c0 7.142-7.5 11.25-7.5 11.25S4.5 17.642 4.5 10.5a7.5 7.5 0 1 1 15 0Z" />
                            </svg>
                        }
                    />
                    {onCompare && (
                        <ActionButton
                            label="Compare Translations"
                            shortcut="V"
                            onClick={() => onCompare(verseStart)}
                            icon={
                                <svg className="h-4 w-4 text-stone-500 dark:text-stone-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M7.5 21 3 16.5m0 0L7.5 12M3 16.5h13.5m0-13.5L21 7.5m0 0L16.5 12M21 7.5H7.5" />
                                </svg>
                            }
                        />
                    )}
                    {onSpeakFromVerse && (
                        <ActionButton
                            label="Speak From Verse"
                            shortcut="S"
                            onClick={() => { onSpeakFromVerse(verseStart); onClose(); }}
                            icon={
                                <svg className="h-4 w-4 text-[#14532D] dark:text-emerald-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M19.114 5.636a9 9 0 0 1 0 12.728M16.463 8.288a5.25 5.25 0 0 1 0 7.424M6.75 8.25l4.72-4.72a.75.75 0 0 1 1.28.53v15.88a.75.75 0 0 1-1.28.53l-4.72-4.72H4.51c-.88 0-1.704-.507-1.938-1.354A9.009 9.009 0 0 1 2.25 12c0-.83.112-1.633.322-2.396C2.806 8.756 3.63 8.25 4.51 8.25H6.75Z" />
                                </svg>
                            }
                        />
                    )}
                    <ActionButton
                        label="Memorize Passage"
                        shortcut="M"
                        onClick={handleMemorize}
                        icon={
                            <svg className="h-4 w-4 text-stone-500 dark:text-stone-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M4.26 10.147a60.438 60.438 0 0 0-.491 6.347A48.62 48.62 0 0 1 12 20.904a48.62 48.62 0 0 1 8.232-4.41 60.46 60.46 0 0 0-.491-6.347m-15.482 0a50.636 50.636 0 0 0-2.658-.813A59.906 59.906 0 0 1 12 3.493a59.903 59.903 0 0 1 10.399 5.84c-.896.248-1.783.52-2.658.814m-15.482 0A50.717 50.717 0 0 1 12 13.489a50.702 50.702 0 0 1 7.74-3.342" />
                            </svg>
                        }
                    />
                    <ActionButton
                        label={combinedVerseText ? 'Copy Verse & Reference' : 'Copy Reference'}
                        shortcut="C"
                        onClick={handleCopy}
                        icon={
                            <svg className="h-4 w-4 text-stone-500 dark:text-stone-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M15.75 17.25v3.375c0 .621-.504 1.125-1.125 1.125h-9.75a1.125 1.125 0 0 1-1.125-1.125V7.875c0-.621.504-1.125 1.125-1.125H6.75a9.06 9.06 0 0 1 1.5.124m7.5 10.376h3.375c.621 0 1.125-.504 1.125-1.125V11.25c0-4.46-3.243-8.161-7.5-8.876a9.06 9.06 0 0 0-1.5-.124H9.375c-.621 0-1.125.504-1.125 1.125v3.5m7.5 10.375H9.375a1.125 1.125 0 0 1-1.125-1.125v-9.25m12 6.625v-1.875a3.375 3.375 0 0 0-3.375-3.375h-1.5a1.125 1.125 0 0 1-1.125-1.125v-1.5a3.375 3.375 0 0 0-3.375-3.375H9.75" />
                            </svg>
                        }
                    />
                    <ActionButton
                        label="Share as Image"
                        shortcut="I"
                        onClick={() => onShareImage?.(combinedVerseText || reference, reference)}
                        icon={
                            <svg className="h-4 w-4 text-stone-500 dark:text-stone-400" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="m2.25 15.75 5.159-5.159a2.25 2.25 0 0 1 3.182 0l5.159 5.159m-1.5-1.5 1.409-1.409a2.25 2.25 0 0 1 3.182 0l2.909 2.909m-18 3.75h16.5a1.5 1.5 0 0 0 1.5-1.5V6a1.5 1.5 0 0 0-1.5-1.5H3.75A1.5 1.5 0 0 0 2.25 6v12a1.5 1.5 0 0 0 1.5 1.5Z" />
                            </svg>
                        }
                    />
                    {!isAuthed && (
                        <div className="mt-1 px-2.5 py-1.5 rounded-xl bg-emerald-900/5 dark:bg-emerald-400/10 flex items-center justify-between text-[11px]">
                            <span className="text-stone-500 dark:text-stone-400">Saved locally on device</span>
                            <a href="/login" className="font-semibold text-[#14532D] dark:text-emerald-300 hover:underline">
                                Sign in to sync →
                            </a>
                        </div>
                    )}
                </div>
            )}

            {/* Partial-Verse Word Range Highlight Picker */}
            {view === 'partial' && verseTexts?.[verseStart] && (
                <PartialHighlightPicker
                    verseNumber={verseStart}
                    verseText={verseTexts[verseStart]}
                    saving={saving}
                    onBack={() => setView('main')}
                    onApply={(start, end, color) => handleHighlight(color, { verse: verseStart, start, end })}
                />
            )}

            {/* Inline Topics / Labels Picker */}
            {view === 'topics' && (
                <TopicsPicker
                    isAuthed={isAuthed}
                    bookOsis={bookOsis}
                    chapter={chapter}
                    selectedVerses={selectedVerses}
                    onBack={() => setView('main')}
                    onDone={() => {
                        onAnnotationsChanged?.();
                        onClose();
                    }}
                />
            )}

            {/* Bookmark Form */}
            {view === 'bookmark' && (
                <BookmarkForm
                    isAuthed={isAuthed}
                    bookOsis={bookOsis}
                    chapter={chapter}
                    verseStart={verseStart}
                    verseEnd={verseEnd}
                    moduleKey={moduleKey}
                    reference={reference}
                    onClose={() => {
                        onAnnotationsChanged?.();
                        onClose();
                    }}
                    onBack={() => setView('main')}
                />
            )}

            {/* Note Form */}
            {view === 'note' && (
                <NoteForm
                    isAuthed={isAuthed}
                    bookOsis={bookOsis}
                    chapter={chapter}
                    verseStart={verseStart}
                    verseEnd={verseEnd}
                    moduleKey={moduleKey}
                    onClose={() => {
                        onAnnotationsChanged?.();
                        onClose();
                    }}
                    onBack={() => setView('main')}
                />
            )}
        </div>
    );
}

// ── Action Button ───────────────────────────────────────────────

function ActionButton({
    icon,
    label,
    onClick,
    shortcut,
    disabled,
    testId,
}: {
    icon: React.ReactNode;
    label: string;
    onClick: () => void;
    shortcut?: string;
    disabled?: boolean;
    testId?: string;
}) {
    return (
        <button
            type="button"
            data-testid={testId}
            onClick={onClick}
            disabled={disabled}
            className="flex items-center gap-2.5 w-full px-3 py-2 rounded-xl text-xs font-medium hover:bg-emerald-900/8 dark:hover:bg-emerald-400/12 transition-colors disabled:opacity-50"
        >
            <span className="flex-none">{icon}</span>
            <span className="flex-1 text-left">{label}</span>
            {shortcut && (
                <kbd className="text-[10px] text-stone-400 dark:text-stone-500 bg-stone-200/70 dark:bg-stone-800 px-1.5 py-0.5 rounded font-mono">
                    {shortcut}
                </kbd>
            )}
        </button>
    );
}

// ── Partial-Verse Word Range Picker ─────────────────────────────

function PartialHighlightPicker({
    verseNumber,
    verseText,
    saving,
    onBack,
    onApply,
}: {
    verseNumber: number;
    verseText: string;
    saving: boolean;
    onBack: () => void;
    onApply: (startOffset: number, endOffset: number, color: string) => void;
}) {
    const words = useMemo(() => {
        const list: Array<{ text: string; start: number; end: number }> = [];
        const regex = /\S+/g;
        let match: RegExpExecArray | null;
        while ((match = regex.exec(verseText)) !== null) {
            list.push({ text: match[0], start: match.index, end: match.index + match[0].length });
        }
        return list;
    }, [verseText]);

    const [startIdx, setStartIdx] = useState<number | null>(null);
    const [endIdx, setEndIdx] = useState<number | null>(null);
    const [color, setColor] = useState('yellow');

    const handleWordClick = (idx: number) => {
        if (startIdx === null || endIdx !== null) {
            setStartIdx(idx);
            setEndIdx(null);
        } else {
            setEndIdx(idx);
        }
    };

    const low = startIdx !== null ? Math.min(startIdx, endIdx ?? startIdx) : null;
    const high = startIdx !== null ? Math.max(startIdx, endIdx ?? startIdx) : null;

    return (
        <div className="p-3.5 space-y-3">
            <div className="flex items-center gap-2">
                <button type="button" onClick={onBack} className="text-stone-400 hover:text-stone-600 dark:hover:text-stone-200">
                    <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" strokeWidth={2} stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" />
                    </svg>
                </button>
                <span className="font-serif text-sm font-semibold">Highlight Words (v.{verseNumber})</span>
            </div>
            <p className="text-[11px] text-stone-500 dark:text-stone-400">
                Click the first word, then the last word of the phrase to highlight:
            </p>
            <div className="flex flex-wrap gap-1 max-h-40 overflow-y-auto p-2 rounded-xl bg-white/80 dark:bg-black/25 border border-stone-200/80 dark:border-stone-800">
                {words.map((w, idx) => {
                    const selected = low !== null && high !== null && idx >= low && idx <= high;
                    const activeColor = HIGHLIGHT_COLORS.find((c) => c.key === color)?.bg ?? 'bg-amber-300';
                    return (
                        <button
                            key={`${w.start}-${idx}`}
                            type="button"
                            data-testid={`partial-word-${idx}`}
                            onClick={() => handleWordClick(idx)}
                            className={`rounded-md px-1.5 py-0.5 text-xs transition-colors ${
                                selected
                                    ? `${activeColor} text-stone-950 font-semibold`
                                    : 'bg-stone-100 dark:bg-stone-800 hover:bg-stone-200 dark:hover:bg-stone-700'
                            }`}
                        >
                            {w.text}
                        </button>
                    );
                })}
            </div>
            <div className="flex items-center justify-between gap-1.5">
                {HIGHLIGHT_COLORS.map((c) => (
                    <button
                        key={c.key}
                        type="button"
                        onClick={() => setColor(c.key)}
                        title={c.label}
                        className={`h-6 w-6 rounded-full ${c.bg} transition-transform ${
                            color === c.key ? 'scale-115 ring-2 ring-offset-1 ring-[#14532D] dark:ring-emerald-300' : 'opacity-80 hover:opacity-100'
                        }`}
                    />
                ))}
            </div>
            <div className="flex gap-2">
                <button
                    type="button"
                    onClick={onBack}
                    className="flex-1 rounded-full border border-stone-300 dark:border-stone-700 py-1.5 text-xs font-medium hover:bg-stone-100 dark:hover:bg-stone-800"
                >
                    Cancel
                </button>
                <button
                    type="button"
                    data-testid="partial-apply-btn"
                    disabled={saving || low === null || high === null}
                    onClick={() => {
                        if (low === null || high === null) return;
                        onApply(words[low].start, words[high].end, color);
                    }}
                    className="flex-1 rounded-full bg-[#14532D] hover:bg-[#1D6B3C] py-1.5 text-xs font-semibold text-[#FAF8F3] disabled:opacity-45"
                >
                    {saving ? 'Saving…' : 'Highlight Words'}
                </button>
            </div>
        </div>
    );
}

// ── Inline Topics / Labels Picker ───────────────────────────────

function TopicsPicker({
    isAuthed,
    bookOsis,
    chapter,
    selectedVerses,
    onBack,
    onDone,
}: {
    isAuthed: boolean;
    bookOsis: string;
    chapter: number;
    selectedVerses: number[];
    onBack: () => void;
    onDone: () => void;
}) {
    const [topics, setTopics] = useState<Array<{ id: string; name: string }>>([]);
    const [newTopic, setNewTopic] = useState('');
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        if (!isAuthed) {
            setTopics(getGuestTopics().map((name) => ({ id: name, name })));
            return;
        }
        fetch(`/api/v1/labels?book_osis_id=${encodeURIComponent(bookOsis)}`, {
            headers: { Accept: 'application/json' },
            credentials: 'same-origin',
        })
            .then((r) => (r.ok ? r.json() : null))
            .then((j) => {
                const list = (j?.data ?? []).map((t: { id: string; name: string }) => ({ id: t.id, name: t.name }));
                setTopics(list);
            })
            .catch(() => {});
    }, [isAuthed, bookOsis]);

    const assignExisting = async (topic: { id: string; name: string }) => {
        setSaving(true);
        try {
            if (!isAuthed) {
                assignGuestTopicToVerses(bookOsis, chapter, selectedVerses, topic.name);
                onDone();
                return;
            }
            const token = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';
            await fetch('/api/v1/verse-tags/batch', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': token },
                credentials: 'same-origin',
                body: JSON.stringify({
                    tag_id: topic.id,
                    verses: selectedVerses.map((v) => ({ book_osis_id: bookOsis, chapter_number: chapter, verse_number: v })),
                }),
            });
            onDone();
        } finally {
            setSaving(false);
        }
    };

    const createAndAssign = async () => {
        const clean = newTopic.trim();
        if (!clean) return;
        setSaving(true);
        try {
            if (!isAuthed) {
                assignGuestTopicToVerses(bookOsis, chapter, selectedVerses, clean);
                setNewTopic('');
                onDone();
                return;
            }
            const token = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';
            const res = await fetch('/api/v1/labels', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': token },
                credentials: 'same-origin',
                body: JSON.stringify({ name: clean }),
            });
            if (res.ok) {
                const j = await res.json();
                const id = j?.data?.id;
                if (id) {
                    await fetch('/api/v1/verse-tags/batch', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': token },
                        credentials: 'same-origin',
                        body: JSON.stringify({
                            tag_id: id,
                            verses: selectedVerses.map((v) => ({ book_osis_id: bookOsis, chapter_number: chapter, verse_number: v })),
                        }),
                    });
                }
            }
            setNewTopic('');
            onDone();
        } finally {
            setSaving(false);
        }
    };

    return (
        <div className="p-3.5 space-y-3">
            <div className="flex items-center gap-2">
                <button type="button" onClick={onBack} className="text-stone-400 hover:text-stone-600 dark:hover:text-stone-200">
                    <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" strokeWidth={2} stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" />
                    </svg>
                </button>
                <span className="font-serif text-sm font-semibold">Topics & Labels</span>
            </div>

            <div className="flex gap-1.5">
                <input
                    data-testid="topic-new-input"
                    value={newTopic}
                    onChange={(e) => setNewTopic(e.target.value)}
                    onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); createAndAssign(); } }}
                    placeholder="New topic (e.g. Grace, Prophecy)"
                    className="flex-1 rounded-full border border-stone-300 dark:border-stone-700 bg-white dark:bg-stone-900 px-3 py-1.5 text-xs focus:border-[#14532D] focus:outline-none"
                />
                <button
                    type="button"
                    data-testid="topic-create-btn"
                    disabled={saving || !newTopic.trim()}
                    onClick={createAndAssign}
                    className="rounded-full bg-[#14532D] hover:bg-[#1D6B3C] px-3 py-1.5 text-xs font-semibold text-[#FAF8F3] disabled:opacity-45"
                >
                    Tag
                </button>
            </div>

            {topics.length > 0 && (
                <div className="flex flex-wrap gap-1.5 max-h-36 overflow-y-auto">
                    {topics.map((t) => (
                        <button
                            key={t.id}
                            type="button"
                            disabled={saving}
                            onClick={() => assignExisting(t)}
                            className="rounded-full border border-emerald-800/20 dark:border-emerald-400/25 bg-emerald-900/8 dark:bg-emerald-400/12 px-2.5 py-1 text-xs font-medium text-[#14532D] dark:text-emerald-300 hover:bg-emerald-900/15 transition-colors"
                        >
                            + {t.name}
                        </button>
                    ))}
                </div>
            )}
        </div>
    );
}

// ── Bookmark Form ───────────────────────────────────────────────

function BookmarkForm({
    isAuthed,
    bookOsis,
    chapter,
    verseStart,
    verseEnd,
    moduleKey,
    reference,
    onClose,
    onBack,
}: {
    isAuthed: boolean;
    bookOsis: string;
    chapter: number;
    verseStart: number;
    verseEnd: number;
    moduleKey: string;
    reference: string;
    onClose: () => void;
    onBack: () => void;
}) {
    const [label, setLabel] = useState(reference);
    const [description, setDescription] = useState('');
    const [saving, setSaving] = useState(false);

    const save = async () => {
        setSaving(true);
        if (!isAuthed) {
            addGuestBookmark({
                book_osis_id: bookOsis,
                chapter_number: chapter,
                verse_start: verseStart,
                verse_end: verseEnd > verseStart ? verseEnd : verseStart,
                label: label || reference,
                description,
            });
            setSaving(false);
            onClose();
            return;
        }
        const token = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content;
        await fetch('/api/v1/bookmarks', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                Accept: 'application/json',
                'X-CSRF-TOKEN': token || '',
            },
            credentials: 'same-origin',
            body: JSON.stringify({
                book_osis_id: bookOsis,
                chapter_number: chapter,
                verse_start: verseStart,
                verse_end: verseEnd > verseStart ? verseEnd : verseStart,
                module_key: moduleKey,
                label,
                description,
            }),
        });
        setSaving(false);
        onClose();
    };

    return (
        <div className="p-3.5 space-y-3">
            <div className="flex items-center gap-2">
                <button type="button" onClick={onBack} className="text-stone-400 hover:text-stone-600 dark:hover:text-stone-200">
                    <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" strokeWidth={2} stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" />
                    </svg>
                </button>
                <span className="font-serif text-sm font-semibold">Add Bookmark</span>
            </div>
            <input
                data-testid="bookmark-label-input"
                value={label}
                onChange={(e) => setLabel(e.target.value)}
                placeholder="Bookmark title"
                className="w-full rounded-xl border border-stone-300 dark:border-stone-700 bg-white dark:bg-stone-900 px-3 py-1.5 text-xs focus:border-[#14532D] focus:outline-none"
            />
            <textarea
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Description (optional)"
                rows={2}
                className="w-full rounded-xl border border-stone-300 dark:border-stone-700 bg-white dark:bg-stone-900 px-3 py-1.5 text-xs focus:border-[#14532D] focus:outline-none resize-none"
            />
            <div className="flex gap-2">
                <button type="button" onClick={onBack} className="flex-1 text-xs py-1.5 rounded-full border border-stone-300 dark:border-stone-700 hover:bg-stone-100 dark:hover:bg-stone-800">
                    Cancel
                </button>
                <button
                    type="button"
                    data-testid="bookmark-save-btn"
                    onClick={save}
                    disabled={saving}
                    className="flex-1 text-xs py-1.5 rounded-full bg-[#14532D] hover:bg-[#1D6B3C] text-[#FAF8F3] font-semibold disabled:opacity-50"
                >
                    {saving ? 'Saving…' : 'Save'}
                </button>
            </div>
        </div>
    );
}

// ── Note Form ───────────────────────────────────────────────────

function NoteForm({
    isAuthed,
    bookOsis,
    chapter,
    verseStart,
    verseEnd,
    moduleKey,
    onClose,
    onBack,
}: {
    isAuthed: boolean;
    bookOsis: string;
    chapter: number;
    verseStart: number;
    verseEnd: number;
    moduleKey: string;
    onClose: () => void;
    onBack: () => void;
}) {
    const [title, setTitle] = useState('');
    const [content, setContent] = useState('');
    const [saving, setSaving] = useState(false);

    const save = async () => {
        setSaving(true);
        if (!isAuthed) {
            addGuestNote({
                book_osis_id: bookOsis,
                chapter_number: chapter,
                verse_start: verseStart,
                verse_end: verseEnd > verseStart ? verseEnd : undefined,
                title,
                content,
            });
            setSaving(false);
            onClose();
            return;
        }
        const token = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content;
        await fetch('/api/v1/notes', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                Accept: 'application/json',
                'X-CSRF-TOKEN': token || '',
            },
            credentials: 'same-origin',
            body: JSON.stringify({
                book_osis_id: bookOsis,
                chapter_number: chapter,
                verse_start: verseStart,
                verse_end: verseEnd > verseStart ? verseEnd : null,
                module_key: moduleKey,
                title,
                content,
                content_format: 'markdown',
            }),
        });
        setSaving(false);
        onClose();
        router.reload({ only: ['notes'] });
    };

    return (
        <div className="p-3.5 space-y-3">
            <div className="flex items-center gap-2">
                <button type="button" onClick={onBack} className="text-stone-400 hover:text-stone-600 dark:hover:text-stone-200">
                    <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" strokeWidth={2} stroke="currentColor">
                        <path strokeLinecap="round" strokeLinejoin="round" d="M15.75 19.5 8.25 12l7.5-7.5" />
                    </svg>
                </button>
                <span className="font-serif text-sm font-semibold">Add Study Note</span>
            </div>
            <input
                data-testid="note-title-input"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Note title"
                className="w-full rounded-xl border border-stone-300 dark:border-stone-700 bg-white dark:bg-stone-900 px-3 py-1.5 text-xs focus:border-[#14532D] focus:outline-none"
            />
            <textarea
                data-testid="note-content-input"
                value={content}
                onChange={(e) => setContent(e.target.value)}
                placeholder="Write your reflection… (Markdown supported)"
                rows={4}
                className="w-full rounded-xl border border-stone-300 dark:border-stone-700 bg-white dark:bg-stone-900 px-3 py-1.5 text-xs focus:border-[#14532D] focus:outline-none resize-none"
            />
            <div className="flex gap-2">
                <button type="button" onClick={onBack} className="flex-1 text-xs py-1.5 rounded-full border border-stone-300 dark:border-stone-700 hover:bg-stone-100 dark:hover:bg-stone-800">
                    Cancel
                </button>
                <button
                    type="button"
                    data-testid="note-save-btn"
                    onClick={save}
                    disabled={saving || !title.trim()}
                    className="flex-1 text-xs py-1.5 rounded-full bg-[#14532D] hover:bg-[#1D6B3C] text-[#FAF8F3] font-semibold disabled:opacity-50"
                >
                    {saving ? 'Saving…' : 'Save Note'}
                </button>
            </div>
        </div>
    );
}
