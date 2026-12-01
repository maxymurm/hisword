import { useMemo } from 'react';
import AppLayout from '@/layouts/AppLayout';
import { Link, router } from '@inertiajs/react';

interface Props {
    module: { key: string; name: string; description: string | null };
    entry: { date: string; text: string | null };
    today: string;
}

const BOOK_TO_OSIS: Record<string, string> = {
    genesis: 'Gen', gen: 'Gen', exodus: 'Exod', exod: 'Exod', leviticus: 'Lev', numbers: 'Num', deuteronomy: 'Deut',
    joshua: 'Josh', judges: 'Judg', ruth: 'Ruth', psalms: 'Ps', psalm: 'Ps', ps: 'Ps', proverbs: 'Prov', prov: 'Prov',
    ecclesiastes: 'Eccl', isaiah: 'Isa', isa: 'Isa', jeremiah: 'Jer', jer: 'Jer', ezekiel: 'Ezek', daniel: 'Dan',
    matthew: 'Matt', matt: 'Matt', mark: 'Mark', luke: 'Luke', john: 'John', acts: 'Acts', romans: 'Rom', rom: 'Rom',
    galatians: 'Gal', ephesians: 'Eph', eph: 'Eph', philippians: 'Phil', phil: 'Phil', colossians: 'Col',
    hebrews: 'Heb', heb: 'Heb', james: 'Jas', revelation: 'Rev', rev: 'Rev',
};

function linkifyScriptureReferences(html: string): string {
    const bookPattern = Object.keys(BOOK_TO_OSIS).join('|');
    const regex = new RegExp(`\\b(${bookPattern})\\.?\\s+(\\d{1,3}):(\\d{1,3})`, 'gi');
    return html.replace(regex, (match, book, ch, v) => {
        const osis = BOOK_TO_OSIS[book.toLowerCase()];
        if (!osis) return match;
        return `<a href="/read/KJV/${osis}/${ch}?verse=${v}" class="text-indigo-600 dark:text-indigo-400 font-medium underline hover:text-indigo-500">${match}</a>`;
    });
}

export default function DevotionalShow({ module, entry, today }: Props) {
    const [monthNum, dayNum] = entry.date.split('.').map(Number);
    const isoDate = `2026-${String(monthNum || 1).padStart(2, '0')}-${String(dayNum || 1).padStart(2, '0')}`;

    function navigateDate(offset: number) {
        const date = new Date(2026, (monthNum || 1) - 1, (dayNum || 1) + offset);
        const newDate = `${String(date.getMonth() + 1).padStart(2, '0')}.${String(date.getDate()).padStart(2, '0')}`;
        router.visit(`/devotionals/${module.key}?date=${newDate}`);
    }

    function handleCalendarChange(val: string) {
        const parts = val.split('-');
        if (parts.length === 3) {
            router.visit(`/devotionals/${module.key}?date=${parts[1]}.${parts[2]}`);
        }
    }

    const linkedHtml = useMemo(
        () => (entry.text ? linkifyScriptureReferences(entry.text) : null),
        [entry.text],
    );

    return (
        <AppLayout title={`${module.name} — Devotional`}>
            <div className="max-w-3xl mx-auto px-4 py-8">
                <Link href="/devotionals" className="text-sm text-indigo-600 dark:text-indigo-400 hover:underline mb-4 inline-block">
                    &larr; All Devotionals
                </Link>

                <h1 className="text-2xl font-bold text-gray-900 dark:text-white mb-1">{module.name}</h1>

                {/* Date navigation + Calendar Picker */}
                <div className="flex flex-wrap items-center gap-3 mb-6">
                    <button onClick={() => navigateDate(-1)} className="px-3 py-1.5 rounded-lg bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-gray-200 dark:hover:bg-gray-700 text-sm">
                        &larr; Previous
                    </button>
                    <input
                        type="date"
                        value={isoDate}
                        onChange={(e) => handleCalendarChange(e.target.value)}
                        className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm text-gray-900 dark:text-white"
                    />
                    {entry.date === today && (
                        <span className="text-xs px-2 py-0.5 rounded-full bg-indigo-100 dark:bg-indigo-900/50 text-indigo-600 dark:text-indigo-400 font-medium">
                            Today
                        </span>
                    )}
                    <button onClick={() => navigateDate(1)} className="px-3 py-1.5 rounded-lg bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-gray-200 dark:hover:bg-gray-700 text-sm">
                        Next &rarr;
                    </button>
                    {entry.date !== today && (
                        <button
                            onClick={() => router.visit(`/devotionals/${module.key}`)}
                            className="text-sm text-indigo-600 dark:text-indigo-400 hover:underline"
                        >
                            Go to today
                        </button>
                    )}
                </div>

                {/* Devotional content with clickable scripture references */}
                <div className="bg-white dark:bg-gray-800 rounded-xl border border-gray-200 dark:border-gray-700 p-6">
                    {linkedHtml ? (
                        <div
                            className="prose dark:prose-invert max-w-none leading-relaxed"
                            dangerouslySetInnerHTML={{ __html: linkedHtml }}
                        />
                    ) : (
                        <p className="text-center text-gray-500 dark:text-gray-400 py-8">
                            No devotional entry for this date.
                        </p>
                    )}
                </div>
            </div>
        </AppLayout>
    );
}
