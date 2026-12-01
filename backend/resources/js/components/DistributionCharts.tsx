import { useState } from 'react';

const OT_BOOKS = [
    'Gen','Exod','Lev','Num','Deut','Josh','Judg','Ruth','1Sam','2Sam','1Kgs','2Kgs','1Chr','2Chr',
    'Ezra','Neh','Esth','Job','Ps','Prov','Eccl','Song','Isa','Jer','Lam','Ezek','Dan','Hos','Joel',
    'Amos','Obad','Jonah','Mic','Nah','Hab','Zeph','Hag','Zech','Mal',
];

const NT_BOOKS = [
    'Matt','Mark','Luke','John','Acts','Rom','1Cor','2Cor','Gal','Eph','Phil','Col','1Thess','2Thess',
    '1Tim','2Tim','Titus','Phlm','Heb','Jas','1Pet','2Pet','1John','2John','3John','Jude','Rev',
];

/**
 * Ezra-style Canonical Book Occurrence Bar Chart (auto-scoped OT / NT / All 66 books).
 */
export function BookDistributionBarChart({
    bookStats,
    onSelectBook,
    title = 'Distribution Across Bible Books',
}: {
    bookStats: Record<string, number>;
    onSelectBook?: (bookOsis: string) => void;
    title?: string;
}) {
    const keys = Object.keys(bookStats).filter(k => (bookStats[k] ?? 0) > 0);
    if (keys.length < 2) return null;

    const hasOt = keys.some(k => OT_BOOKS.includes(k));
    const hasNt = keys.some(k => NT_BOOKS.includes(k));
    const scopeBooks = hasOt && !hasNt ? OT_BOOKS : (!hasOt && hasNt ? NT_BOOKS : [...OT_BOOKS, ...NT_BOOKS]);
    const maxVal = Math.max(1, ...keys.map(k => bookStats[k] ?? 0));

    return (
        <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 mb-4">
            <div className="flex items-center justify-between mb-2">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-gray-600 dark:text-gray-300">
                    {title} ({keys.length} books)
                </h3>
                <span className="text-[11px] text-gray-400">Peak: {maxVal}</span>
            </div>
            <div className="flex items-end gap-[2px] h-28 overflow-x-auto pb-5 pt-2">
                {scopeBooks.map(osis => {
                    const count = bookStats[osis] ?? 0;
                    const heightPct = count > 0 ? Math.max(8, Math.round((count / maxVal) * 100)) : 0;
                    return (
                        <button
                            key={osis}
                            type="button"
                            onClick={() => count > 0 && onSelectBook?.(osis)}
                            title={`${osis}: ${count}`}
                            className="group relative flex flex-col items-center justify-end flex-1 min-w-[10px] h-full focus:outline-none"
                        >
                            <div
                                style={{ height: `${heightPct}%` }}
                                className={`w-full rounded-t transition-colors ${
                                    count > 0
                                        ? 'bg-indigo-500 hover:bg-indigo-600 dark:bg-indigo-400 cursor-pointer'
                                        : 'bg-gray-100 dark:bg-gray-800 h-[2px]'
                                }`}
                            />
                            <span className="absolute -bottom-4 text-[8px] text-gray-400 truncate max-w-[20px]">
                                {count > 0 ? osis : ''}
                            </span>
                        </button>
                    );
                })}
            </div>
        </div>
    );
}

export interface MatrixData {
    books: Array<{ osis_id: string; name: string }>;
    max_value: number;
    rows: Array<{
        tag: { id: string; name: string; color?: string };
        total: number;
        cells: Array<{ book_osis_id: string; count: number; intensity: number }>;
    }>;
}

const HEATMAP_CLASSES: Record<number, string> = {
    0: 'bg-transparent text-gray-300 dark:text-gray-700',
    1: 'bg-[#dadada] text-gray-800',
    2: 'bg-[#b4c1ce] text-gray-900',
    3: 'bg-[#8ca8c2] text-gray-900',
    4: 'bg-[#6190b6] text-white',
    5: 'bg-[#2779aa] text-white font-semibold',
};

/**
 * Ezra-style 2D Tag × Bible Book Heatmap Distribution Matrix with 1-click Copy HTML Table.
 */
export function TagDistributionMatrix({ matrix }: { matrix: MatrixData | null }) {
    const [copied, setCopied] = useState(false);

    if (!matrix || matrix.books.length < 2 || matrix.rows.length === 0) return null;

    const copyHtmlTable = async () => {
        const headers = `<tr><th>Tag</th>${matrix.books.map(b => `<th>${b.osis_id}</th>`).join('')}<th>Total</th></tr>`;
        const body = matrix.rows
            .map(r => `<tr><td>${r.tag.name}</td>${r.cells.map(c => `<td>${c.count || ''}</td>`).join('')}<td>${r.total}</td></tr>`)
            .join('');
        const html = `<table border="1" cellspacing="0" cellpadding="4"><thead>${headers}</thead><tbody>${body}</tbody></table>`;
        try {
            if (typeof ClipboardItem !== 'undefined' && navigator.clipboard?.write) {
                await navigator.clipboard.write([
                    new ClipboardItem({
                        'text/html': new Blob([html], { type: 'text/html' }),
                        'text/plain': new Blob([html], { type: 'text/plain' }),
                    }),
                ]);
            } else {
                await navigator.clipboard?.writeText(html);
            }
            setCopied(true);
            setTimeout(() => setCopied(false), 1800);
        } catch {
            // ignore
        }
    };

    return (
        <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 mb-4">
            <div className="flex items-center justify-between mb-3">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-gray-600 dark:text-gray-300">
                    Tag Distribution Matrix
                </h3>
                <button
                    type="button"
                    onClick={copyHtmlTable}
                    className="rounded-md border border-gray-300 dark:border-gray-700 px-2.5 py-1 text-xs font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800"
                >
                    {copied ? '✓ Copied Table' : 'Copy Table to Clipboard'}
                </button>
            </div>
            <div className="overflow-x-auto">
                <table className="w-full text-xs border-collapse">
                    <thead>
                        <tr className="border-b border-gray-200 dark:border-gray-800">
                            <th className="py-1.5 pr-3 text-left font-medium text-gray-600 dark:text-gray-400">Tag</th>
                            {matrix.books.map(b => (
                                <th key={b.osis_id} className="px-1 py-1.5 text-center font-medium text-gray-500" title={b.name}>
                                    {b.osis_id}
                                </th>
                            ))}
                            <th className="pl-2 py-1.5 text-right font-semibold text-gray-600 dark:text-gray-400">Σ</th>
                        </tr>
                    </thead>
                    <tbody>
                        {matrix.rows.map(row => (
                            <tr key={row.tag.id} className="border-b border-gray-100 dark:border-gray-800/60">
                                <td className="py-1.5 pr-3 font-medium text-gray-800 dark:text-gray-200 whitespace-nowrap">
                                    {row.tag.name}
                                </td>
                                {row.cells.map(c => (
                                    <td
                                        key={c.book_osis_id}
                                        className={`px-1.5 py-1 text-center tabular-nums border border-white/40 dark:border-gray-900 ${HEATMAP_CLASSES[c.intensity] ?? ''}`}
                                    >
                                        {c.count > 0 ? c.count : '·'}
                                    </td>
                                ))}
                                <td className="pl-2 py-1.5 text-right font-semibold text-gray-700 dark:text-gray-300 tabular-nums">
                                    {row.total}
                                </td>
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
        </div>
    );
}
