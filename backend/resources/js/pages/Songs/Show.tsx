import { useState, useMemo } from 'react';
import AppLayout from '@/layouts/AppLayout';
import { Link, router } from '@inertiajs/react';

interface SongItem {
    id: number;
    number: number;
    title: string;
    lyrics: string;
    author: string | null;
    tune: string | null;
    key: string | null;
    meter: string | null;
    scripture_ref: string | null;
}

interface Props {
    songBook: {
        id: number;
        slug: string;
        title: string;
        description: string | null;
    };
    songs: SongItem[];
    activeSong: SongItem | null;
}

export default function SongsShow({ songBook, songs, activeSong }: Props) {
    const [filter, setFilter] = useState('');
    const [fontSize, setFontSize] = useState(18);
    const [copied, setCopied] = useState(false);

    const formatLyrics = (song: SongItem) => {
        const meta = [
            song.author ? `Author: ${song.author}` : null,
            song.tune ? `Tune: ${song.tune}` : null,
            song.key ? `Key: ${song.key}` : null,
        ].filter(Boolean).join(' · ');
        return `#${song.number}. ${song.title}${meta ? `\n${meta}` : ''}\n\n${song.lyrics}`;
    };

    const handleCopy = async () => {
        if (!activeSong) return;
        try {
            await navigator.clipboard.writeText(formatLyrics(activeSong));
            setCopied(true);
            setTimeout(() => setCopied(false), 2000);
        } catch {
            // Clipboard unavailable
        }
    };

    const handleShare = async () => {
        if (!activeSong) return;
        const text = formatLyrics(activeSong);
        if (navigator.share) {
            try {
                await navigator.share({ title: `${activeSong.number}. ${activeSong.title}`, text });
                return;
            } catch {
                // User cancelled or share unavailable
            }
        }
        await handleCopy();
    };

    const filteredSongs = useMemo(() => {
        const q = filter.trim().toLowerCase();
        if (!q) return songs;
        return songs.filter(
            (s) =>
                String(s.number).includes(q) ||
                s.title.toLowerCase().includes(q) ||
                (s.author || '').toLowerCase().includes(q)
        );
    }, [songs, filter]);

    const selectSong = (num: number) => {
        router.get(`/songs/${songBook.slug}`, { number: num }, { preserveState: true, preserveScroll: false });
    };

    const currentIdx = activeSong ? songs.findIndex((s) => s.id === activeSong.id) : -1;
    const prevSong = currentIdx > 0 ? songs[currentIdx - 1] : null;
    const nextSong = currentIdx >= 0 && currentIdx < songs.length - 1 ? songs[currentIdx + 1] : null;

    return (
        <AppLayout title={activeSong ? `${activeSong.number}. ${activeSong.title} — ${songBook.title}` : songBook.title}>
            <div className="max-w-6xl mx-auto px-4 py-6">
                <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
                    <div>
                        <Link href="/songs" className="text-xs font-medium text-indigo-600 dark:text-indigo-400 hover:underline">
                            &larr; All Songbooks
                        </Link>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white mt-1">{songBook.title}</h1>
                    </div>
                    <div className="flex items-center gap-2">
                        {activeSong && (
                            <>
                                <button
                                    type="button"
                                    onClick={handleCopy}
                                    className="rounded-lg border border-gray-200 dark:border-gray-700 px-2.5 py-1 text-xs font-medium text-gray-700 dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-800"
                                >
                                    {copied ? 'Copied!' : 'Copy Lyrics'}
                                </button>
                                <button
                                    type="button"
                                    onClick={handleShare}
                                    className="rounded-lg border border-indigo-200 dark:border-indigo-700 px-2.5 py-1 text-xs font-medium text-indigo-700 dark:text-indigo-300 hover:bg-indigo-50 dark:hover:bg-indigo-900/40"
                                >
                                    Share
                                </button>
                            </>
                        )}
                        <button
                            type="button"
                            onClick={() => setFontSize((s) => Math.max(14, s - 2))}
                            className="rounded-lg border border-gray-200 dark:border-gray-700 px-2.5 py-1 text-xs font-bold text-gray-600 dark:text-gray-300"
                        >
                            A-
                        </button>
                        <button
                            type="button"
                            onClick={() => setFontSize((s) => Math.min(28, s + 2))}
                            className="rounded-lg border border-gray-200 dark:border-gray-700 px-2.5 py-1 text-xs font-bold text-gray-600 dark:text-gray-300"
                        >
                            A+
                        </button>
                    </div>
                </div>

                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                    {/* Hymn Index Sidebar */}
                    <aside className="lg:col-span-4 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 max-h-[75vh] flex flex-col">
                        <input
                            type="text"
                            value={filter}
                            onChange={(e) => setFilter(e.target.value)}
                            placeholder="Filter by # or title..."
                            className="mb-3 w-full rounded-lg border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 px-3 py-1.5 text-sm text-gray-900 dark:text-white"
                        />
                        <div className="flex-1 overflow-y-auto space-y-1">
                            {filteredSongs.map((s) => (
                                <button
                                    key={s.id}
                                    type="button"
                                    onClick={() => selectSong(s.number)}
                                    className={`w-full text-left px-3 py-2 rounded-lg text-sm transition-colors flex items-baseline gap-2 ${
                                        activeSong?.id === s.id
                                            ? 'bg-indigo-100 dark:bg-indigo-900/40 text-indigo-700 dark:text-indigo-300 font-semibold'
                                            : 'text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800'
                                    }`}
                                >
                                    <span className="text-xs font-mono text-indigo-500 w-7 shrink-0">#{s.number}</span>
                                    <span className="truncate">{s.title}</span>
                                </button>
                            ))}
                        </div>
                    </aside>

                    {/* Lyric Sheet */}
                    <main className="lg:col-span-8 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-6 flex flex-col justify-between min-h-[60vh]">
                        {activeSong ? (
                            <>
                                <div>
                                    <div className="pb-4 mb-6 border-b border-gray-100 dark:border-gray-800">
                                        <span className="text-xs font-semibold uppercase tracking-wide text-indigo-600 dark:text-indigo-400">
                                            Hymn #{activeSong.number}
                                        </span>
                                        <h2 className="text-2xl font-bold text-gray-900 dark:text-white mt-1">
                                            {activeSong.title}
                                        </h2>
                                        <div className="flex flex-wrap gap-2 mt-3 text-xs text-gray-500 dark:text-gray-400">
                                            {activeSong.author && <span className="px-2 py-0.5 rounded bg-gray-100 dark:bg-gray-800">Author: {activeSong.author}</span>}
                                            {activeSong.tune && <span className="px-2 py-0.5 rounded bg-gray-100 dark:bg-gray-800">Tune: {activeSong.tune}</span>}
                                            {activeSong.key && <span className="px-2 py-0.5 rounded bg-gray-100 dark:bg-gray-800">Key: {activeSong.key}</span>}
                                            {activeSong.meter && <span className="px-2 py-0.5 rounded bg-gray-100 dark:bg-gray-800">Meter: {activeSong.meter}</span>}
                                            {activeSong.scripture_ref && (
                                                <span className="px-2 py-0.5 rounded bg-indigo-50 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-300">
                                                    Scripture: {activeSong.scripture_ref}
                                                </span>
                                            )}
                                        </div>
                                    </div>

                                    <div
                                        style={{ fontSize: `${fontSize}px`, lineHeight: 1.75 }}
                                        className="whitespace-pre-line font-serif text-gray-800 dark:text-gray-200"
                                    >
                                        {activeSong.lyrics}
                                    </div>
                                </div>

                                {(prevSong || nextSong) && (
                                    <div className="mt-8 pt-4 border-t border-gray-100 dark:border-gray-800 flex items-center justify-between gap-4">
                                        {prevSong ? (
                                            <button
                                                type="button"
                                                onClick={() => selectSong(prevSong.number)}
                                                className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline truncate"
                                            >
                                                &larr; #{prevSong.number} {prevSong.title}
                                            </button>
                                        ) : <span />}
                                        {nextSong ? (
                                            <button
                                                type="button"
                                                onClick={() => selectSong(nextSong.number)}
                                                className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline truncate"
                                            >
                                                #{nextSong.number} {nextSong.title} &rarr;
                                            </button>
                                        ) : <span />}
                                    </div>
                                )}
                            </>
                        ) : (
                            <p className="text-center text-gray-400 py-12">Select a hymn from the index to read.</p>
                        )}
                    </main>
                </div>
            </div>
        </AppLayout>
    );
}
