import { FormEvent, useState } from 'react';
import { Head, router } from '@inertiajs/react';
import { parseQuickReference } from '@/utils/passageParser';

interface Props {
    appVersion: string;
    isDesktop: boolean;
    installedBibles: number;
    installedTotal: number;
    verseOfDay: {
        reference: string;
        text: string;
        module: string;
        book: string;
        chapter: number;
    };
}

export default function DesktopTray({
    appVersion,
    isDesktop,
    installedBibles,
    installedTotal,
    verseOfDay,
}: Props) {
    const [jumpInput, setJumpInput] = useState('');

    const handleQuickJump = (e: FormEvent) => {
        e.preventDefault();
        const parsed = parseQuickReference(jumpInput);
        if (!parsed) return;
        setJumpInput('');
        router.get('/read', { module: verseOfDay.module, book: parsed.book, chapter: parsed.chapter });
    };

    const openParallel = async () => {
        try {
            const csrf = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content ?? '';
            const res = await fetch('/desktop/window/parallel', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf, Accept: 'application/json' },
                body: JSON.stringify({ module: verseOfDay.module, book: verseOfDay.book, chapter: verseOfDay.chapter }),
            });
            const data = await res.json();
            if (data.mode === 'web' && data.url) {
                window.open(data.url, '_blank');
            }
        } catch {
            router.get('/read');
        }
    };

    return (
        <div className="min-h-screen bg-white dark:bg-gray-950 text-gray-900 dark:text-gray-100 p-4 flex flex-col justify-between">
            <Head title="HisWord Tray" />

            <div className="space-y-4">
                <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                        <span className="text-xl" aria-hidden="true">📖</span>
                        <div>
                            <h1 className="text-sm font-bold leading-tight">HisWord Desktop</h1>
                            <p className="text-[11px] text-gray-500 dark:text-gray-400">
                                v{appVersion} · {installedBibles} Bibles · {installedTotal} Modules
                            </p>
                        </div>
                    </div>
                    <span className="rounded-full bg-indigo-50 dark:bg-indigo-950/60 px-2 py-0.5 text-[10px] font-semibold text-indigo-600 dark:text-indigo-300">
                        {isDesktop ? 'Native Offline' : 'Tray Preview'}
                    </span>
                </div>

                {/* Quick Jump */}
                <form onSubmit={handleQuickJump} className="flex gap-1.5">
                    <input
                        type="text"
                        value={jumpInput}
                        onChange={(e) => setJumpInput(e.target.value)}
                        placeholder="Quick jump (e.g. jn 3:16, ps 23)"
                        className="flex-1 rounded-lg border border-gray-300 dark:border-gray-700 bg-gray-50 dark:bg-gray-900 px-2.5 py-1.5 text-xs focus:border-indigo-500 focus:outline-none"
                    />
                    <button
                        type="submit"
                        className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500 transition-colors"
                    >
                        Go
                    </button>
                </form>

                {/* Verse of the Day */}
                <div className="rounded-xl border border-indigo-100 dark:border-indigo-900/50 bg-indigo-50/50 dark:bg-indigo-950/30 p-3">
                    <div className="text-[10px] font-semibold uppercase tracking-wider text-indigo-600 dark:text-indigo-400">
                        Verse of the Day · {verseOfDay.reference}
                    </div>
                    <p className="mt-1 text-xs leading-relaxed text-gray-800 dark:text-gray-200 italic">
                        &ldquo;{verseOfDay.text}&rdquo;
                    </p>
                </div>

                {/* Quick Actions Grid */}
                <div className="grid grid-cols-2 gap-2">
                    <a
                        href="/read"
                        className="rounded-lg border border-gray-200 dark:border-gray-800 p-2 text-xs font-medium hover:bg-gray-50 dark:hover:bg-gray-900 transition-colors"
                    >
                        📖 Bible Reader
                    </a>
                    <button
                        type="button"
                        onClick={openParallel}
                        className="rounded-lg border border-gray-200 dark:border-gray-800 p-2 text-left text-xs font-medium hover:bg-gray-50 dark:hover:bg-gray-900 transition-colors"
                    >
                        🪟 Parallel Window
                    </button>
                    <a
                        href="/search"
                        className="rounded-lg border border-gray-200 dark:border-gray-800 p-2 text-xs font-medium hover:bg-gray-50 dark:hover:bg-gray-900 transition-colors"
                    >
                        🔍 Search Scripture
                    </a>
                    <a
                        href="/modules"
                        className="rounded-lg border border-gray-200 dark:border-gray-800 p-2 text-xs font-medium hover:bg-gray-50 dark:hover:bg-gray-900 transition-colors"
                    >
                        📦 SWORD Modules
                    </a>
                    <a
                        href="/devotionals"
                        className="rounded-lg border border-gray-200 dark:border-gray-800 p-2 text-xs font-medium hover:bg-gray-50 dark:hover:bg-gray-900 transition-colors"
                    >
                        🌅 Devotionals
                    </a>
                    <a
                        href="/study-pad"
                        className="rounded-lg border border-gray-200 dark:border-gray-800 p-2 text-xs font-medium hover:bg-gray-50 dark:hover:bg-gray-900 transition-colors"
                    >
                        📝 StudyPad
                    </a>
                </div>
            </div>

            <div className="pt-3 mt-3 border-t border-gray-200 dark:border-gray-800 flex items-center justify-between text-[11px] text-gray-500">
                <span>Ctrl+Shift+B Search · Ctrl+Shift+P Parallel</span>
                <a href="/settings" className="text-indigo-600 dark:text-indigo-400 hover:underline">
                    Settings
                </a>
            </div>
        </div>
    );
}
