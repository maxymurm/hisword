import { useMemo, useState } from 'react';
import AppLayout from '@/layouts/AppLayout';
import { Link, router } from '@inertiajs/react';

interface Props {
    module: { key: string; name: string; description: string | null };
    entry: { date: string; text: string | null };
    today: string;
}

// Complete 66-book canonical mapping for inline scripture reference linkification (AB.9)
const BOOK_TO_OSIS: Record<string, string> = {
    genesis: 'Gen', gen: 'Gen', exodus: 'Exod', exod: 'Exod', leviticus: 'Lev', lev: 'Lev',
    numbers: 'Num', num: 'Num', deuteronomy: 'Deut', deut: 'Deut', joshua: 'Josh', josh: 'Josh',
    judges: 'Judg', judg: 'Judg', ruth: 'Ruth',
    '1 samuel': '1Sam', '1sam': '1Sam', '2 samuel': '2Sam', '2sam': '2Sam',
    '1 kings': '1Kgs', '1kgs': '1Kgs', '2 kings': '2Kgs', '2kgs': '2Kgs',
    '1 chronicles': '1Chr', '1chr': '1Chr', '2 chronicles': '2Chr', '2chr': '2Chr',
    ezra: 'Ezra', nehemiah: 'Neh', neh: 'Neh', esther: 'Esth', esth: 'Esth', job: 'Job',
    psalms: 'Ps', psalm: 'Ps', ps: 'Ps', psa: 'Ps', proverbs: 'Prov', prov: 'Prov',
    ecclesiastes: 'Eccl', eccl: 'Eccl', 'song of solomon': 'Song', song: 'Song',
    isaiah: 'Isa', isa: 'Isa', jeremiah: 'Jer', jer: 'Jer', lamentations: 'Lam', lam: 'Lam',
    ezekiel: 'Ezek', ezek: 'Ezek', daniel: 'Dan', dan: 'Dan', hosea: 'Hos', hos: 'Hos',
    joel: 'Joel', amos: 'Amos', obadiah: 'Obad', obad: 'Obad', jonah: 'Jonah',
    micah: 'Mic', mic: 'Mic', nahum: 'Nah', nah: 'Nah', habakkuk: 'Hab', hab: 'Hab',
    zephaniah: 'Zeph', zeph: 'Zeph', haggai: 'Hag', hag: 'Hag', zechariah: 'Zech', zech: 'Zech',
    malachi: 'Mal', mal: 'Mal',
    matthew: 'Matt', matt: 'Matt', mark: 'Mark', luke: 'Luke', john: 'John', acts: 'Acts',
    romans: 'Rom', rom: 'Rom',
    '1 corinthians': '1Cor', '1cor': '1Cor', '2 corinthians': '2Cor', '2cor': '2Cor',
    galatians: 'Gal', gal: 'Gal', ephesians: 'Eph', eph: 'Eph', philippians: 'Phil', phil: 'Phil',
    colossians: 'Col', col: 'Col',
    '1 thessalonians': '1Thess', '1thess': '1Thess', '2 thessalonians': '2Thess', '2thess': '2Thess',
    '1 timothy': '1Tim', '1tim': '1Tim', '2 timothy': '2Tim', '2tim': '2Tim',
    titus: 'Titus', philemon: 'Phlm', phlm: 'Phlm', hebrews: 'Heb', heb: 'Heb',
    james: 'Jas', jas: 'Jas',
    '1 peter': '1Pet', '1pet': '1Pet', '2 peter': '2Pet', '2pet': '2Pet',
    '1 john': '1John', '1john': '1John', '2 john': '2John', '2john': '2John', '3 john': '3John', '3john': '3John',
    jude: 'Jude', revelation: 'Rev', rev: 'Rev',
};

function linkifyScriptureReferences(html: string): string {
    const bookPattern = Object.keys(BOOK_TO_OSIS)
        .sort((a, b) => b.length - a.length)
        .map((k) => k.replace(/\s+/g, '\\s+'))
        .join('|');
    const regex = new RegExp(`\\b(${bookPattern})\\.?\\s+(\\d{1,3}):(\\d{1,3})`, 'gi');
    return html.replace(regex, (match, book, ch, v) => {
        const key = book.toLowerCase().replace(/\s+/g, ' ').trim();
        const osis = BOOK_TO_OSIS[key];
        if (!osis) return match;
        return `<a href="/read/KJV/${osis}/${ch}?verse=${v}" class="text-indigo-600 dark:text-indigo-400 font-medium underline hover:text-indigo-500">${match}</a>`;
    });
}

export default function DevotionalShow({ module, entry, today }: Props) {
    const [monthNum, dayNum] = entry.date.split('.').map(Number);
    const isoDate = `2026-${String(monthNum || 1).padStart(2, '0')}-${String(dayNum || 1).padStart(2, '0')}`;
    const [copied, setCopied] = useState(false);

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

    async function handleCopy() {
        const plain = (entry.text ?? '').replace(/<[^>]+>/g, '');
        const text = `${module.name} (${entry.date})\n\n${plain}`;
        await navigator.clipboard.writeText(text);
        setCopied(true);
        setTimeout(() => setCopied(false), 2000);
    }

    async function handleShare() {
        const plain = (entry.text ?? '').replace(/<[^>]+>/g, '');
        const text = `${module.name} (${entry.date})\n\n${plain}`;
        if (navigator.share) {
            await navigator.share({ title: `${module.name} (${entry.date})`, text, url: window.location.href });
        } else {
            await handleCopy();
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

                <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
                    <h1 className="text-2xl font-bold text-gray-900 dark:text-white">{module.name}</h1>
                    {entry.text && (
                        <div className="flex items-center gap-2">
                            <button
                                onClick={handleCopy}
                                className="px-3 py-1.5 rounded-lg bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300 hover:bg-gray-200 dark:hover:bg-gray-700 text-xs font-medium"
                            >
                                {copied ? 'Copied!' : 'Copy'}
                            </button>
                            <button
                                onClick={handleShare}
                                className="px-3 py-1.5 rounded-lg bg-indigo-600 text-white hover:bg-indigo-500 text-xs font-medium"
                            >
                                Share
                            </button>
                        </div>
                    )}
                </div>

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
                        <Link
                            href={`/devotionals/${module.key}`}
                            className="px-3 py-1.5 rounded-lg bg-indigo-50 dark:bg-indigo-900/30 text-indigo-600 dark:text-indigo-400 hover:bg-indigo-100 text-sm font-medium"
                        >
                            Today
                        </Link>
                    )}
                </div>

                <div className="rounded-xl bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 p-6">
                    {linkedHtml ? (
                        <div
                            className="prose dark:prose-invert max-w-none leading-relaxed"
                            dangerouslySetInnerHTML={{ __html: linkedHtml }}
                        />
                    ) : (
                        <p className="text-gray-500 dark:text-gray-400 text-center py-8">
                            No devotional entry available for {entry.date}.
                        </p>
                    )}
                </div>
            </div>
        </AppLayout>
    );
}
