import { Link } from '@inertiajs/react';
import AppLayout from '@/layouts/AppLayout';

interface DictModule {
    id: string;
    key: string;
    name: string;
    description: string | null;
    language: string;
    type: string;
}

interface Props {
    dictionaries: DictModule[];
}

export default function DictionariesIndex({ dictionaries }: Props) {
    return (
        <AppLayout title="Dictionaries & Lexicons">
            <div className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
                <div className="flex items-center justify-between mb-6">
                    <div>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Dictionaries &amp; Lexicons</h1>
                        <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                            Browse installed SWORD Bible dictionaries, encyclopedias, and Strong&apos;s Hebrew/Greek lexicons.
                        </p>
                    </div>
                    <Link
                        href="/modules?type=dictionary"
                        className="rounded-lg bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white hover:bg-indigo-500 transition-colors"
                    >
                        + Install More
                    </Link>
                </div>

                {dictionaries.length === 0 ? (
                    <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-12 text-center">
                        <p className="text-base font-medium text-gray-700 dark:text-gray-200">No dictionary modules installed yet.</p>
                        <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                            Visit the Module Library to install Strong&apos;s Hebrew, Strong&apos;s Greek, Easton&apos;s, or Smith&apos;s Bible Dictionary.
                        </p>
                    </div>
                ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
                        {dictionaries.map((d) => (
                            <Link
                                key={d.key}
                                href={`/dictionaries/${d.key}`}
                                className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 hover:border-indigo-400 dark:hover:border-indigo-500 hover:shadow-md transition-all"
                            >
                                <div className="flex items-center justify-between mb-2">
                                    <span className="text-xs font-bold uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                                        {d.key}
                                    </span>
                                    <span className="text-xs rounded-full bg-gray-100 dark:bg-gray-800 px-2 py-0.5 text-gray-600 dark:text-gray-300">
                                        {d.language.toUpperCase()}
                                    </span>
                                </div>
                                <h2 className="text-base font-semibold text-gray-900 dark:text-white">{d.name}</h2>
                                {d.description && (
                                    <p className="text-xs text-gray-500 dark:text-gray-400 mt-1 line-clamp-2">{d.description}</p>
                                )}
                            </Link>
                        ))}
                    </div>
                )}
            </div>
        </AppLayout>
    );
}
