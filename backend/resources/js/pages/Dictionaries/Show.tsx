import { useState } from 'react';
import { Link, router } from '@inertiajs/react';
import AppLayout from '@/layouts/AppLayout';

interface Props {
    module: { id: string; key: string; name: string; description: string | null; language: string; type: string };
    keys: string[];
    totalKeys: number;
    search: string;
    selectedKey: string;
    entryHtml: string | null;
}

export default function DictionaryShow({ module, keys, totalKeys, search, selectedKey, entryHtml }: Props) {
    const [query, setQuery] = useState(search);

    const handleSearch = (e: React.FormEvent) => {
        e.preventDefault();
        router.get(`/dictionaries/${module.key}`, { q: query || undefined }, { preserveState: true });
    };

    const selectKey = (key: string) => {
        router.get(`/dictionaries/${module.key}`, { q: query || undefined, key }, { preserveState: true, preserveScroll: true });
    };

    return (
        <AppLayout title={`${module.name} — Dictionary`}>
            <div className="mx-auto max-w-6xl px-4 py-6 sm:px-6">
                <div className="mb-4 flex items-center justify-between">
                    <div>
                        <Link href="/dictionaries" className="text-xs text-indigo-600 dark:text-indigo-400 hover:underline">
                            &larr; All Dictionaries
                        </Link>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white mt-1">{module.name}</h1>
                        <p className="text-xs text-gray-500 dark:text-gray-400">{totalKeys.toLocaleString()} entries</p>
                    </div>
                    <form onSubmit={handleSearch} className="flex gap-2">
                        <input
                            type="search"
                            value={query}
                            onChange={(e) => setQuery(e.target.value)}
                            placeholder="Search entry or Strong's #..."
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm text-gray-900 dark:text-white"
                        />
                        <button
                            type="submit"
                            className="rounded-lg bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white hover:bg-indigo-500"
                        >
                            Find
                        </button>
                    </form>
                </div>

                <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                    {/* Entries sidebar */}
                    <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 max-h-[70vh] overflow-y-auto divide-y divide-gray-100 dark:divide-gray-800">
                        {keys.length === 0 ? (
                            <p className="p-4 text-sm text-gray-500">No matching entries.</p>
                        ) : (
                            keys.map((k) => (
                                <button
                                    key={k}
                                    onClick={() => selectKey(k)}
                                    className={`w-full text-left px-4 py-2.5 text-sm transition-colors ${
                                        k === selectedKey
                                            ? 'bg-indigo-50 dark:bg-indigo-950/40 font-semibold text-indigo-700 dark:text-indigo-300'
                                            : 'text-gray-700 dark:text-gray-300 hover:bg-gray-50 dark:hover:bg-gray-800'
                                    }`}
                                >
                                    {k}
                                </button>
                            ))
                        )}
                    </div>

                    {/* Definition pane */}
                    <div className="md:col-span-2 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-6">
                        {selectedKey ? (
                            <>
                                <h2 className="text-xl font-bold text-indigo-600 dark:text-indigo-400 mb-4">{selectedKey}</h2>
                                {entryHtml ? (
                                    <div
                                        className="prose dark:prose-invert max-w-none leading-relaxed text-sm"
                                        dangerouslySetInnerHTML={{ __html: entryHtml }}
                                    />
                                ) : (
                                    <p className="text-sm text-gray-500">No definition text found for this entry.</p>
                                )}
                            </>
                        ) : (
                            <p className="text-sm text-gray-500">Select an entry from the list to read its definition.</p>
                        )}
                    </div>
                </div>
            </div>
        </AppLayout>
    );
}
