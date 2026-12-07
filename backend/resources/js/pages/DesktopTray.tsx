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
        <div className="min-h-screen bg-[#FAF8F3] dark:bg-[#111315] text-[#1C1917] dark:text-[#ECE8DF] p-4 flex flex-col justify-between">
            <Head title="HisWord Tray" />

            <div className="space-y-3.5">
                <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2.5">
                        <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-gradient-to-br from-[#14532D] to-[#1D6B3C] text-amber-200 shadow-sm">
                            <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M12 6.042A8.967 8.967 0 0 0 6 3.75c-1.052 0-2.062.18-3 .512v14.25A8.987 8.987 0 0 1 6 18c2.305 0 4.408.867 6 2.292m0-14.25a8.966 8.966 0 0 1 6-2.292c1.052 0 2.062.18 3 .512v14.25A8.987 8.987 0 0 0 18 18a8.967 8.967 0 0 0-6 2.292m0-14.25v14.25" />
                            </svg>
                        </span>
                        <div>
                            <h1 className="font-serif text-sm font-bold leading-tight text-[#14532D] dark:text-emerald-300">
                                HisWord Desktop
                            </h1>
                            <p className="text-[11px] text-stone-500 dark:text-stone-400">
                                v{appVersion} · {installedBibles} Bibles · {installedTotal} Modules
                            </p>
                        </div>
                    </div>
                    <span className="rounded-full bg-emerald-900/10 dark:bg-emerald-400/15 px-2.5 py-0.5 text-[10px] font-semibold text-[#14532D] dark:text-emerald-300 ring-1 ring-emerald-800/15">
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
                        className="flex-1 rounded-full border border-stone-300 dark:border-stone-700 bg-white dark:bg-[#181C20] px-3 py-1.5 text-xs focus:border-[#14532D] focus:outline-none"
                    />
                    <button
                        type="submit"
                        className="rounded-full bg-[#14532D] px-3.5 py-1.5 text-xs font-semibold text-[#FAF8F3] hover:bg-[#1D6B3C] transition-colors"
                    >
                        Go
                    </button>
                </form>

                {/* Verse of the Day */}
                <div className="rounded-2xl bg-gradient-to-br from-[#0F3D22] to-[#1D6B3C] p-3.5 text-white shadow-md">
                    <div className="text-[10px] font-semibold uppercase tracking-[0.14em] text-amber-200">
                        Verse of the Day · {verseOfDay.reference}
                    </div>
                    <p className="mt-1.5 font-serif text-xs leading-relaxed text-[#FAF8F3]">
                        &ldquo;{verseOfDay.text}&rdquo;
                    </p>
                </div>

                {/* Quick Actions Grid */}
                <div className="grid grid-cols-2 gap-2">
                    <a
                        href="/read"
                        className="flex items-center gap-2 rounded-xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#181C20] px-2.5 py-2 text-xs font-medium hover:border-emerald-700/40 transition-colors"
                    >
                        <span className="h-2 w-2 rounded-full bg-[#14532D] dark:bg-emerald-400" />
                        Bible Reader
                    </a>
                    <button
                        type="button"
                        onClick={openParallel}
                        className="flex items-center gap-2 rounded-xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#181C20] px-2.5 py-2 text-left text-xs font-medium hover:border-emerald-700/40 transition-colors"
                    >
                        <span className="h-2 w-2 rounded-full bg-[#B47B2B] dark:bg-amber-400" />
                        Parallel Window
                    </button>
                    <a
                        href="/search"
                        className="flex items-center gap-2 rounded-xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#181C20] px-2.5 py-2 text-xs font-medium hover:border-emerald-700/40 transition-colors"
                    >
                        <span className="h-2 w-2 rounded-full bg-teal-600 dark:bg-teal-400" />
                        Search Scripture
                    </a>
                    <a
                        href="/modules"
                        className="flex items-center gap-2 rounded-xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#181C20] px-2.5 py-2 text-xs font-medium hover:border-emerald-700/40 transition-colors"
                    >
                        <span className="h-2 w-2 rounded-full bg-emerald-700 dark:bg-emerald-300" />
                        SWORD Modules
                    </a>
                    <a
                        href="/devotionals"
                        className="flex items-center gap-2 rounded-xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#181C20] px-2.5 py-2 text-xs font-medium hover:border-emerald-700/40 transition-colors"
                    >
                        <span className="h-2 w-2 rounded-full bg-amber-600 dark:bg-amber-300" />
                        Devotionals
                    </a>
                    <a
                        href="/study-pad"
                        className="flex items-center gap-2 rounded-xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#181C20] px-2.5 py-2 text-xs font-medium hover:border-emerald-700/40 transition-colors"
                    >
                        <span className="h-2 w-2 rounded-full bg-stone-500 dark:bg-stone-400" />
                        StudyPad
                    </a>
                </div>
            </div>

            <div className="pt-3 mt-3 border-t border-stone-200/80 dark:border-stone-800 flex items-center justify-between text-[11px] text-stone-500 dark:text-stone-400">
                <span>Ctrl+Shift+B Search · Ctrl+Shift+P Parallel</span>
                <a href="/settings" className="font-medium text-[#14532D] dark:text-emerald-300 hover:underline">
                    Settings
                </a>
            </div>
        </div>
    );
}
