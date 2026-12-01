import { useState } from 'react';
import AppLayout from '@/layouts/AppLayout';
import { Link, router } from '@inertiajs/react';

interface SongBookItem {
    id: number;
    slug: string;
    title: string;
    description: string | null;
    language: string;
    songs_count: number;
}

interface SwordHymnal {
    key: string;
    name: string;
    description: string | null;
    language: string | null;
}

interface SongHit {
    id: number;
    number: number;
    title: string;
    author: string | null;
    song_book?: { slug: string; title: string };
}

interface Props {
    songBooks: SongBookItem[];
    swordHymnals: SwordHymnal[];
    query: string;
    searchResults: SongHit[];
}

export default function SongsIndex({ songBooks, swordHymnals, query, searchResults }: Props) {
    const [q, setQ] = useState(query || '');

    const onSearch = (e: React.FormEvent) => {
        e.preventDefault();
        router.get('/songs', q.trim() ? { q: q.trim() } : {}, { preserveState: true });
    };

    return (
        <AppLayout title="Songs & Hymns">
            <div className="max-w-4xl mx-auto px-4 py-8">
                <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
                    <div>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Songs &amp; Hymns</h1>
                        <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                            Browse hymnals, church songbooks, and installed SWORD GenBook hymnals.
                        </p>
                    </div>
                </div>

                <form onSubmit={onSearch} className="mb-8 flex gap-2">
                    <input
                        type="text"
                        value={q}
                        onChange={(e) => setQ(e.target.value)}
                        placeholder="Search by hymn number, title, author, or lyrics..."
                        className="flex-1 rounded-xl border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-4 py-2.5 text-sm text-gray-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
                    />
                    <button
                        type="submit"
                        className="rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-medium text-white hover:bg-indigo-500 transition-colors"
                    >
                        Search
                    </button>
                </form>

                {query && (
                    <section className="mb-8">
                        <div className="flex items-center justify-between mb-3">
                            <h2 className="text-sm font-semibold uppercase tracking-wider text-gray-500 dark:text-gray-400">
                                Search Results for &ldquo;{query}&rdquo; ({searchResults.length})
                            </h2>
                            <Link href="/songs" className="text-xs text-indigo-600 dark:text-indigo-400 hover:underline">
                                Clear search
                            </Link>
                        </div>
                        {searchResults.length === 0 ? (
                            <p className="text-sm text-gray-500 dark:text-gray-400 py-4">No matching hymns found.</p>
                        ) : (
                            <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 divide-y divide-gray-100 dark:divide-gray-800">
                                {searchResults.map((song) => (
                                    <Link
                                        key={song.id}
                                        href={`/songs/${song.song_book?.slug ?? 'classic-hymns'}?number=${song.number}`}
                                        className="flex items-center justify-between px-4 py-3 hover:bg-gray-50 dark:hover:bg-gray-800/60 transition-colors"
                                    >
                                        <div>
                                            <span className="font-semibold text-indigo-600 dark:text-indigo-400 mr-2">
                                                #{song.number}
                                            </span>
                                            <span className="font-medium text-gray-900 dark:text-white">
                                                {song.title}
                                            </span>
                                            {song.author && (
                                                <span className="text-xs text-gray-500 dark:text-gray-400 ml-2">
                                                    — {song.author}
                                                </span>
                                            )}
                                        </div>
                                        <span className="text-xs text-gray-400">{song.song_book?.title}</span>
                                    </Link>
                                ))}
                            </div>
                        )}
                    </section>
                )}

                <section className="mb-8">
                    <h2 className="text-sm font-semibold uppercase tracking-wider text-gray-500 dark:text-gray-400 mb-3">
                        Hymnals &amp; Songbooks
                    </h2>
                    {songBooks.length === 0 ? (
                        <div className="rounded-xl border border-dashed border-gray-300 dark:border-gray-700 p-10 text-center">
                            <div className="text-4xl mb-3">🎵</div>
                            <p className="text-sm text-gray-500 dark:text-gray-400">
                                No songbooks seeded yet. Run <code className="px-1.5 py-0.5 rounded bg-gray-100 dark:bg-gray-800">php artisan db:seed --class=HymnalSeeder</code> to load Classic Christian Hymns.
                            </p>
                        </div>
                    ) : (
                        <div className="grid gap-4 sm:grid-cols-2">
                            {songBooks.map((book) => (
                                <Link
                                    key={book.id}
                                    href={`/songs/${book.slug}`}
                                    className="block p-5 rounded-xl bg-white dark:bg-gray-900 border border-gray-200 dark:border-gray-800 hover:border-indigo-500 transition"
                                >
                                    <div className="flex items-start gap-3">
                                        <div className="w-11 h-11 rounded-lg bg-indigo-100 dark:bg-indigo-900/40 flex items-center justify-center text-xl">
                                            🎵
                                        </div>
                                        <div className="flex-1">
                                            <h3 className="font-semibold text-gray-900 dark:text-white">{book.title}</h3>
                                            {book.description && (
                                                <p className="text-xs text-gray-500 dark:text-gray-400 mt-1 line-clamp-2">
                                                    {book.description}
                                                </p>
                                            )}
                                            <div className="flex items-center gap-2 mt-2 text-xs text-gray-400">
                                                <span>{book.songs_count} hymns</span>
                                                <span>·</span>
                                                <span className="uppercase">{book.language}</span>
                                            </div>
                                        </div>
                                    </div>
                                </Link>
                            ))}
                        </div>
                    )}
                </section>

                {swordHymnals.length > 0 && (
                    <section>
                        <h2 className="text-sm font-semibold uppercase tracking-wider text-gray-500 dark:text-gray-400 mb-3">
                            SWORD GenBook Hymnals
                        </h2>
                        <div className="grid gap-3 sm:grid-cols-2">
                            {swordHymnals.map((mod) => (
                                <Link
                                    key={mod.key}
                                    href={`/books/${mod.key}`}
                                    className="block p-4 rounded-xl bg-white dark:bg-gray-900 border border-gray-200 dark:border-gray-800 hover:border-amber-500 transition"
                                >
                                    <div className="font-semibold text-gray-900 dark:text-white">{mod.name}</div>
                                    {mod.description && (
                                        <p className="text-xs text-gray-500 dark:text-gray-400 mt-1">{mod.description}</p>
                                    )}
                                </Link>
                            ))}
                        </div>
                    </section>
                )}
            </div>
        </AppLayout>
    );
}
