import { useEffect, useState } from 'react';
import { Link } from '@inertiajs/react';

interface SectionHeader {
    chapter: number;
    verse: number;
    title: string;
}

interface EzraNavigationPaneProps {
    moduleKey: string;
    bookOsis: string;
    bookName: string;
    chapterCount: number;
    currentChapter: number;
    taggedChapters: number[];
    showSectionHeaders: boolean;
    onToggleSectionHeaders: () => void;
    onClose: () => void;
    onBookIntroLoaded?: (intro: string | null) => void;
}

/**
 * Ezra-style Left Navigation Pane:
 * - Vertical chapter jump list with active chapter highlight & per-chapter tag indicators
 * - Expandable Section Headers outline across the entire book
 */
export default function EzraNavigationPane({
    moduleKey,
    bookOsis,
    bookName,
    chapterCount,
    currentChapter,
    taggedChapters,
    showSectionHeaders,
    onToggleSectionHeaders,
    onClose,
    onBookIntroLoaded,
}: EzraNavigationPaneProps) {
    const [headers, setHeaders] = useState<SectionHeader[]>([]);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        let active = true;
        setLoading(true);
        fetch(`/api/v1/read/${encodeURIComponent(moduleKey)}/${encodeURIComponent(bookOsis)}/headers`, {
            headers: { Accept: 'application/json' },
            credentials: 'same-origin',
        })
            .then(r => (r.ok ? r.json() : null))
            .then(json => {
                if (!active || !json?.data) return;
                setHeaders(json.data.headers ?? []);
                onBookIntroLoaded?.(json.data.book_intro ?? null);
            })
            .catch(() => {})
            .finally(() => active && setLoading(false));
        return () => {
            active = false;
        };
    }, [moduleKey, bookOsis]);

    const taggedSet = new Set(taggedChapters);
    const headersByChapter = new Map<number, SectionHeader[]>();
    for (const h of headers) {
        const list = headersByChapter.get(h.chapter) ?? [];
        list.push(h);
        headersByChapter.set(h.chapter, list);
    }

    return (
        <aside className="hidden md:flex w-56 flex-none flex-col border-r border-gray-200 dark:border-gray-800 bg-gray-50/70 dark:bg-gray-900/80 overflow-hidden">
            <div className="flex items-center justify-between border-b border-gray-200 dark:border-gray-800 px-3 py-2.5">
                <span className="text-xs font-bold text-gray-800 dark:text-gray-200 truncate">{bookName}</span>
                <div className="flex items-center gap-1">
                    <button
                        type="button"
                        onClick={onToggleSectionHeaders}
                        title="Toggle Section Headers Outline"
                        className={`rounded px-1.5 py-0.5 text-[10px] font-medium ${
                            showSectionHeaders
                                ? 'bg-indigo-600 text-white'
                                : 'bg-gray-200 dark:bg-gray-800 text-gray-600 dark:text-gray-300'
                        }`}
                    >
                        Outline
                    </button>
                    <button
                        type="button"
                        onClick={onClose}
                        className="rounded px-1 text-xs text-gray-400 hover:text-gray-600"
                    >
                        ✕
                    </button>
                </div>
            </div>

            <div className="flex-1 overflow-y-auto p-2 space-y-1 text-xs">
                {Array.from({ length: chapterCount }, (_, i) => i + 1).map(ch => {
                    const isCurrent = ch === currentChapter;
                    const chHeaders = headersByChapter.get(ch) ?? [];
                    return (
                        <div key={ch}>
                            <Link
                                href={`/read/${moduleKey}/${bookOsis}/${ch}`}
                                className={`flex items-center justify-between rounded-md px-2.5 py-1.5 transition-colors ${
                                    isCurrent
                                        ? 'bg-indigo-600 text-white font-semibold'
                                        : 'text-gray-700 dark:text-gray-300 hover:bg-gray-200/70 dark:hover:bg-gray-800'
                                }`}
                            >
                                <span>Chapter {ch}</span>
                                {taggedSet.has(ch) && (
                                    <span title="Contains tagged verses" className="text-[10px]">
                                        🏷️
                                    </span>
                                )}
                            </Link>
                            {showSectionHeaders && chHeaders.length > 0 && (
                                <div className="ml-3 mt-0.5 space-y-0.5 border-l border-gray-200 dark:border-gray-700 pl-2">
                                    {chHeaders.map((h, idx) => (
                                        <Link
                                            key={`${ch}-${h.verse}-${idx}`}
                                            href={`/read/${moduleKey}/${bookOsis}/${ch}?verse=${h.verse}`}
                                            className="block truncate py-0.5 text-[11px] text-gray-500 dark:text-gray-400 hover:text-indigo-600 dark:hover:text-indigo-400"
                                            title={h.title}
                                        >
                                            {h.title}
                                        </Link>
                                    ))}
                                </div>
                            )}
                        </div>
                    );
                })}
                {loading && <p className="px-2 py-1 text-[11px] text-gray-400">Loading outline...</p>}
            </div>
        </aside>
    );
}
