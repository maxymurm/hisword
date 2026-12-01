import { useEffect, useState } from 'react';
import { Link } from '@inertiajs/react';

export interface VerseListItem {
    book_osis_id: string;
    book_name: string;
    chapter_number: number;
    verse_number: number;
    reference: string;
    text: string;
    note?: string | null;
}

interface VerseListPopupProps {
    title: string;
    verses: VerseListItem[];
    currentBookOsis?: string;
    moduleKey: string;
    onClose: () => void;
    onOpenInNewTab?: () => void;
}

/**
 * Ezra-style VerseListPopup with "Only current book (N)" filter and in-place ±3 Context Expansion.
 */
export default function VerseListPopup({
    title,
    verses,
    currentBookOsis,
    moduleKey,
    onClose,
    onOpenInNewTab,
}: VerseListPopupProps) {
    const [onlyCurrentBook, setOnlyCurrentBook] = useState(false);
    const [expandedContext, setExpandedContext] = useState<Record<string, Array<{ number: number; text: string }>>>({});

    useEffect(() => {
        const onKey = (e: KeyboardEvent) => {
            if (e.key === 'Escape') onClose();
        };
        window.addEventListener('keydown', onKey);
        return () => window.removeEventListener('keydown', onKey);
    }, [onClose]);

    const currentBookCount = currentBookOsis
        ? verses.filter(v => v.book_osis_id === currentBookOsis).length
        : 0;

    const displayed = onlyCurrentBook && currentBookOsis
        ? verses.filter(v => v.book_osis_id === currentBookOsis)
        : verses;

    const expandContext = async (item: VerseListItem) => {
        const key = `${item.book_osis_id}.${item.chapter_number}.${item.verse_number}`;
        if (expandedContext[key]) {
            const copy = { ...expandedContext };
            delete copy[key];
            setExpandedContext(copy);
            return;
        }
        try {
            const res = await fetch(`/api/v1/read/${encodeURIComponent(moduleKey)}/${encodeURIComponent(item.book_osis_id)}/${item.chapter_number}`, {
                headers: { Accept: 'application/json' },
                credentials: 'same-origin',
            });
            if (!res.ok) return;
            const json = await res.json();
            const allVerses: Array<{ verse_number?: number; number?: number; text?: string; text_raw?: string }> =
                json?.data?.verses ?? json?.verses ?? [];
            const start = Math.max(1, item.verse_number - 3);
            const end = item.verse_number + 3;
            const ctx = allVerses
                .map(v => ({
                    number: Number(v.verse_number ?? v.number ?? 0),
                    text: String(v.text ?? v.text_raw ?? '').replace(/<[^>]+>/g, ''),
                }))
                .filter(v => v.number >= start && v.number <= end);
            setExpandedContext(prev => ({ ...prev, [key]: ctx }));
        } catch {
            // ignore
        }
    };

    return (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
            <div className="flex max-h-[82vh] w-full max-w-2xl flex-col rounded-2xl border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900 shadow-2xl overflow-hidden">
                <div className="flex items-center justify-between border-b border-gray-200 dark:border-gray-800 px-5 py-3.5">
                    <div>
                        <h3 className="text-sm font-bold text-gray-900 dark:text-white">
                            {title} <span className="text-gray-400 font-normal">({displayed.length})</span>
                        </h3>
                        {currentBookOsis && currentBookCount > 0 && (
                            <label className="mt-1 inline-flex items-center gap-1.5 text-xs text-gray-600 dark:text-gray-300 cursor-pointer">
                                <input
                                    type="checkbox"
                                    checked={onlyCurrentBook}
                                    onChange={e => setOnlyCurrentBook(e.target.checked)}
                                    className="rounded"
                                />
                                Only current book ({currentBookCount})
                            </label>
                        )}
                    </div>
                    <div className="flex items-center gap-2">
                        {onOpenInNewTab && (
                            <button
                                type="button"
                                onClick={onOpenInNewTab}
                                className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-indigo-500"
                            >
                                Open in Tab
                            </button>
                        )}
                        <button
                            type="button"
                            onClick={onClose}
                            className="rounded-lg px-2 py-1 text-sm text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800"
                        >
                            ✕
                        </button>
                    </div>
                </div>

                <div className="flex-1 overflow-y-auto divide-y divide-gray-100 dark:divide-gray-800 p-4 space-y-3">
                    {displayed.length === 0 ? (
                        <p className="py-8 text-center text-sm text-gray-400">No verses found.</p>
                    ) : (
                        displayed.map(item => {
                            const key = `${item.book_osis_id}.${item.chapter_number}.${item.verse_number}`;
                            const ctx = expandedContext[key];
                            return (
                                <div key={key} className="pt-3 first:pt-0">
                                    <div className="flex items-center justify-between mb-1">
                                        <Link
                                            href={`/read/${moduleKey}/${item.book_osis_id}/${item.chapter_number}?verse=${item.verse_number}`}
                                            onClick={onClose}
                                            className="text-xs font-semibold text-indigo-600 dark:text-indigo-400 hover:underline"
                                        >
                                            {item.reference}
                                        </Link>
                                        <button
                                            type="button"
                                            onClick={() => expandContext(item)}
                                            className="text-[11px] text-gray-500 hover:text-indigo-600 dark:hover:text-indigo-400"
                                        >
                                            {ctx ? 'Hide Context' : 'Show Context (±3)'}
                                        </button>
                                    </div>
                                    {ctx ? (
                                        <div className="space-y-1 rounded-lg bg-gray-50 dark:bg-gray-800/70 p-2.5 text-xs leading-relaxed">
                                            {ctx.map(c => (
                                                <p
                                                    key={c.number}
                                                    className={
                                                        c.number === item.verse_number
                                                            ? 'font-semibold text-indigo-700 dark:text-indigo-300 bg-indigo-50 dark:bg-indigo-950/40 px-1.5 py-0.5 rounded'
                                                            : 'text-gray-700 dark:text-gray-300'
                                                    }
                                                >
                                                    <sup className="mr-1 text-gray-400">{c.number}</sup>
                                                    {c.text}
                                                </p>
                                            ))}
                                        </div>
                                    ) : (
                                        <p className="text-sm text-gray-800 dark:text-gray-200 leading-relaxed">{item.text}</p>
                                    )}
                                    {item.note && (
                                        <p className="mt-1.5 rounded bg-amber-50 dark:bg-amber-950/30 px-2.5 py-1.5 text-xs text-amber-900 dark:text-amber-200">
                                            {item.note}
                                        </p>
                                    )}
                                </div>
                            );
                        })
                    )}
                </div>
            </div>
        </div>
    );
}
