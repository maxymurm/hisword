import AppLayout from '@/layouts/AppLayout';
import { Link, router } from '@inertiajs/react';

interface ParallelVerse {
    number: number;
    html: string;
}

interface PassageRef {
    label: string;
    book: string;
    chapter: number;
    verse_start: number;
    verse_end: number;
    verses?: ParallelVerse[];
}

interface ParallelSet {
    id: string;
    category: string;
    title: string;
    passages: PassageRef[];
}

interface Props {
    category: string;
    sets: ParallelSet[];
    activeSet: ParallelSet | null;
    modules: Array<{ key: string; name: string }>;
    activeModule: string;
}

const CATEGORIES = [
    { key: 'all', label: 'All Parallels' },
    { key: 'gospels', label: 'Gospel Harmony' },
    { key: 'ot_history', label: 'OT Histories' },
    { key: 'ot_in_nt', label: 'OT Quotes in NT' },
];

export default function ParallelPassages({ category, sets, activeSet, modules, activeModule }: Props) {
    const navigate = (params: { category?: string; id?: string; module?: string }) => {
        router.get('/parallel-passages', {
            category: params.category ?? category,
            id: params.id ?? activeSet?.id ?? '',
            module: params.module ?? activeModule,
        }, { preserveState: true, preserveScroll: true });
    };

    return (
        <AppLayout title="Parallel Passages & Gospel Harmony">
            <div className="max-w-7xl mx-auto px-4 py-6">
                <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
                    <div>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white">
                            Parallel Passages &amp; Gospel Harmony
                        </h1>
                        <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                            Compare synoptic Gospels, Kings &amp; Chronicles, and Old Testament quotations in the New Testament side-by-side.
                        </p>
                    </div>

                    {modules.length > 0 && (
                        <select
                            value={activeModule}
                            onChange={(e) => navigate({ module: e.target.value })}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-2 text-sm text-gray-900 dark:text-white"
                            aria-label="Select Bible translation"
                        >
                            {modules.map((m) => (
                                <option key={m.key} value={m.key}>{m.key} — {m.name}</option>
                            ))}
                        </select>
                    )}
                </div>

                {/* Category tabs */}
                <div className="flex flex-wrap gap-2 mb-6">
                    {CATEGORIES.map((cat) => (
                        <button
                            key={cat.key}
                            type="button"
                            onClick={() => navigate({ category: cat.key, id: '' })}
                            className={`px-3.5 py-1.5 rounded-full text-sm font-medium transition-colors ${
                                category === cat.key
                                    ? 'bg-indigo-600 text-white'
                                    : 'bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-gray-700'
                            }`}
                        >
                            {cat.label}
                        </button>
                    ))}
                </div>

                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                    {/* Sidebar list */}
                    <aside className="lg:col-span-3 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-3 max-h-[75vh] overflow-y-auto space-y-1">
                        {sets.map((item) => (
                            <button
                                key={item.id}
                                type="button"
                                onClick={() => navigate({ id: item.id })}
                                className={`w-full text-left px-3 py-2.5 rounded-lg text-sm transition-colors ${
                                    activeSet?.id === item.id
                                        ? 'bg-indigo-100 dark:bg-indigo-900/40 text-indigo-700 dark:text-indigo-300 font-semibold'
                                        : 'text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800'
                                }`}
                            >
                                <div>{item.title}</div>
                                <div className="text-xs text-gray-400 mt-0.5">
                                    {item.passages.map((p) => p.book).join(' · ')}
                                </div>
                            </button>
                        ))}
                    </aside>

                    {/* Side-by-side parallel columns */}
                    <main className="lg:col-span-9">
                        {activeSet ? (
                            <div>
                                <h2 className="text-xl font-bold text-gray-900 dark:text-white mb-4">
                                    {activeSet.title}
                                </h2>
                                <div className={`grid gap-4 ${
                                    activeSet.passages.length >= 3
                                        ? 'grid-cols-1 md:grid-cols-2 xl:grid-cols-3'
                                        : 'grid-cols-1 md:grid-cols-2'
                                }`}>
                                    {activeSet.passages.map((p) => (
                                        <div
                                            key={p.label}
                                            className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 flex flex-col"
                                        >
                                            <div className="flex items-center justify-between pb-2.5 mb-3 border-b border-gray-100 dark:border-gray-800">
                                                <h3 className="font-semibold text-indigo-600 dark:text-indigo-400">
                                                    {p.label}
                                                </h3>
                                                <Link
                                                    href={`/read/${activeModule}/${p.book}/${p.chapter}`}
                                                    className="text-xs text-gray-500 hover:text-indigo-600 dark:hover:text-indigo-400"
                                                >
                                                    Open chapter &rarr;
                                                </Link>
                                            </div>
                                            {p.verses && p.verses.length > 0 ? (
                                                <div className="space-y-2 text-sm text-gray-800 dark:text-gray-200 leading-relaxed">
                                                    {p.verses.map((v) => (
                                                        <p key={v.number}>
                                                            <sup className="font-bold text-indigo-500 mr-1">{v.number}</sup>
                                                            <span dangerouslySetInnerHTML={{ __html: v.html }} />
                                                        </p>
                                                    ))}
                                                </div>
                                            ) : (
                                                <p className="text-xs text-gray-400 italic py-4">
                                                    Install a SWORD Bible module (e.g. KJV) to view passage text inline.
                                                </p>
                                            )}
                                        </div>
                                    ))}
                                </div>
                            </div>
                        ) : (
                            <p className="text-gray-500 dark:text-gray-400 py-12 text-center">
                                Select a parallel passage set from the left.
                            </p>
                        )}
                    </main>
                </div>
            </div>
        </AppLayout>
    );
}
