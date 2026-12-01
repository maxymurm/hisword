import { useEffect, useRef } from 'react';

interface TabSearchBarProps {
    open: boolean;
    query: string;
    caseSensitive: boolean;
    wholeWord: boolean;
    searchType: 'phrase' | 'multi_word';
    currentMatch: number;
    totalMatches: number;
    onQueryChange: (q: string) => void;
    onToggleCaseSensitive: () => void;
    onToggleWholeWord: () => void;
    onSearchTypeChange: (t: 'phrase' | 'multi_word') => void;
    onNext: () => void;
    onPrev: () => void;
    onClose: () => void;
}

export default function TabSearchBar({
    open,
    query,
    caseSensitive,
    wholeWord,
    searchType,
    currentMatch,
    totalMatches,
    onQueryChange,
    onToggleCaseSensitive,
    onToggleWholeWord,
    onSearchTypeChange,
    onNext,
    onPrev,
    onClose,
}: TabSearchBarProps) {
    const inputRef = useRef<HTMLInputElement>(null);

    useEffect(() => {
        if (open) {
            setTimeout(() => inputRef.current?.focus(), 20);
        }
    }, [open]);

    if (!open) return null;

    return (
        <div className="flex flex-wrap items-center gap-2 border-b border-indigo-200 dark:border-indigo-900 bg-indigo-50/90 dark:bg-gray-900 px-3 py-2 text-xs">
            <span className="font-semibold text-indigo-700 dark:text-indigo-300">Find in Page</span>
            <input
                ref={inputRef}
                type="text"
                value={query}
                onChange={e => onQueryChange(e.target.value)}
                onKeyDown={e => {
                    if (e.key === 'Escape') {
                        e.preventDefault();
                        onClose();
                    } else if (e.key === 'Enter') {
                        e.preventDefault();
                        if (e.shiftKey) onPrev();
                        else onNext();
                    }
                }}
                placeholder="Find in chapter (Enter = next, Shift+Enter = prev)..."
                className="min-w-[200px] flex-1 max-w-sm rounded-md border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2.5 py-1 text-xs text-gray-900 dark:text-white focus:border-indigo-500 focus:outline-none"
            />
            <span className="tabular-nums font-medium text-gray-600 dark:text-gray-300 min-w-[44px] text-center">
                {totalMatches > 0 ? `${currentMatch + 1}/${totalMatches}` : '0/0'}
            </span>
            <button
                type="button"
                onClick={onPrev}
                disabled={totalMatches === 0}
                title="Previous match (Shift+Enter)"
                className="rounded border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1 hover:bg-gray-100 dark:hover:bg-gray-700 disabled:opacity-40"
            >
                ▲
            </button>
            <button
                type="button"
                onClick={onNext}
                disabled={totalMatches === 0}
                title="Next match (Enter)"
                className="rounded border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1 hover:bg-gray-100 dark:hover:bg-gray-700 disabled:opacity-40"
            >
                ▼
            </button>
            <select
                value={searchType}
                onChange={e => onSearchTypeChange(e.target.value as 'phrase' | 'multi_word')}
                className="rounded border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-2 py-1 text-xs text-gray-700 dark:text-gray-200"
            >
                <option value="phrase">Exact Phrase</option>
                <option value="multi_word">Multi-Word</option>
            </select>
            <label className="inline-flex items-center gap-1 text-gray-700 dark:text-gray-300 cursor-pointer">
                <input type="checkbox" checked={caseSensitive} onChange={onToggleCaseSensitive} className="rounded" />
                Aa
            </label>
            <label className="inline-flex items-center gap-1 text-gray-700 dark:text-gray-300 cursor-pointer">
                <input type="checkbox" checked={wholeWord} onChange={onToggleWholeWord} className="rounded" />
                Word
            </label>
            <button
                type="button"
                onClick={onClose}
                className="ml-auto rounded px-2 py-1 text-gray-500 hover:bg-gray-200 dark:hover:bg-gray-800"
                title="Close (Esc)"
            >
                ✕
            </button>
        </div>
    );
}
