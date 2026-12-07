import type { ReactNode } from 'react';
import AppLayout from '@/layouts/AppLayout';
import type { PageProps } from '@/types';
import VerseOfDayWidget from '@/components/VerseOfDayWidget';

export default function Home({ auth }: PageProps) {
    return (
        <AppLayout title="Home">
            <div className="space-y-8 pb-10">
                {/* Editorial Welcome Header */}
                <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pt-2">
                    <div>
                        <p className="text-xs font-semibold uppercase tracking-[0.18em] text-[#B47B2B] dark:text-amber-400">
                            Scripture Sanctuary · Offline-First SWORD Engine
                        </p>
                        <h1 className="mt-1.5 font-serif text-3xl sm:text-4xl font-bold tracking-tight text-[#1C1917] dark:text-[#FAF8F3]">
                            {auth.user ? `Welcome back, ${auth.user.name}` : 'HisWord'}
                        </h1>
                        <p className="mt-1.5 text-sm sm:text-base text-stone-600 dark:text-stone-400 max-w-2xl">
                            Read, listen, and study Scripture in Greek, Hebrew, and 1,000+ SWORD editions with seamless cross-device sync.
                        </p>
                    </div>
                    <div className="flex items-center gap-2.5">
                        <a
                            href="/read"
                            className="inline-flex items-center gap-2 rounded-full bg-[#14532D] px-5 py-2.5 text-sm font-semibold text-[#FAF8F3] shadow-md hover:bg-[#1D6B3C] transition"
                        >
                            Open Reader
                            <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M13.5 4.5 21 12m0 0-7.5 7.5M21 12H3" />
                            </svg>
                        </a>
                        <a
                            href="/modules"
                            className="inline-flex items-center gap-2 rounded-full border border-stone-300 dark:border-stone-700 bg-white/80 dark:bg-stone-900 px-4 py-2.5 text-sm font-medium text-stone-700 dark:text-stone-200 hover:border-emerald-700/40 transition"
                        >
                            Library
                        </a>
                    </div>
                </div>

                {/* Verse of the Day Hero */}
                <VerseOfDayWidget />

                {/* Bento Quick Actions */}
                <div>
                    <div className="mb-4 flex items-center justify-between">
                        <h2 className="font-serif text-xl font-semibold text-[#1C1917] dark:text-[#FAF8F3]">
                            Study Sanctuary
                        </h2>
                        <span className="text-xs font-medium text-stone-500 dark:text-stone-400">
                            Press <kbd className="rounded bg-stone-200/80 dark:bg-stone-800 px-1.5 py-0.5 font-mono text-[11px]">?</kbd> for shortcuts
                        </span>
                    </div>

                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                        <QuickCard
                            accent="emerald"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M12 6.042A8.967 8.967 0 0 0 6 3.75c-1.052 0-2.062.18-3 .512v14.25A8.987 8.987 0 0 1 6 18c2.305 0 4.408.867 6 2.292m0-14.25a8.966 8.966 0 0 1 6-2.292c1.052 0 2.062.18 3 .512v14.25A8.987 8.987 0 0 0 18 18a8.967 8.967 0 0 0-6 2.292m0-14.25v14.25" />
                                </svg>
                            }
                            title="Bible Reader"
                            description="Editorial serif typography, parallel columns, commentary, Strong's lexicon, and audio TTS."
                            href="/read"
                        />
                        <QuickCard
                            accent="amber"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="m21 21-5.197-5.197m0 0A7.5 7.5 0 1 0 5.196 5.196a7.5 7.5 0 0 0 10.607 10.607Z" />
                                </svg>
                            }
                            title="Scripture Search"
                            description="Boolean, phrase, Strong's number, and full-text search across every installed Bible."
                            href="/search"
                        />
                        <QuickCard
                            accent="teal"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M20.25 6.375c0 2.278-3.694 4.125-8.25 4.125S3.75 8.653 3.75 6.375m16.5 0c0-2.278-3.694-4.125-8.25-4.125S3.75 4.097 3.75 6.375m16.5 0v11.25c0 2.278-3.694 4.125-8.25 4.125s-8.25-1.847-8.25-4.125V6.375" />
                                </svg>
                            }
                            title="SWORD Modules"
                            description="Install Bibles, commentaries, Greek & Hebrew dictionaries, devotionals, and maps."
                            href="/modules"
                        />
                        <QuickCard
                            accent="emerald"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="m16.862 4.487 1.687-1.688a1.875 1.875 0 1 1 2.652 2.652L10.582 16.07a4.5 4.5 0 0 1-1.897 1.13L6 18l.8-2.685a4.5 4.5 0 0 1 1.13-1.897l8.932-8.931Zm0 0L19.5 7.125" />
                                </svg>
                            }
                            title="Notes & StudyPad"
                            description="Capture verse-linked reflections, sermon notes, and topical study outlines."
                            href="/notes"
                        />
                        <QuickCard
                            accent="amber"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M17.593 3.322c1.1.128 1.907 1.077 1.907 2.185V21L12 17.25 4.5 21V5.507c0-1.108.806-2.057 1.907-2.185a48.507 48.507 0 0 1 11.186 0Z" />
                                </svg>
                            }
                            title="Bookmarks & Labels"
                            description="Organize passages with custom folders, multi-color labels, and highlight groups."
                            href="/bookmarks"
                        />
                        <QuickCard
                            accent="teal"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M6.75 3v2.25M17.25 3v2.25M3 18.75V7.5a2.25 2.25 0 0 1 2.25-2.25h13.5A2.25 2.25 0 0 1 21 7.5v11.25m-18 0A2.25 2.25 0 0 0 5.25 21h13.5A2.25 2.25 0 0 0 21 18.75m-18 0v-7.5A2.25 2.25 0 0 1 5.25 9h13.5A2.25 2.25 0 0 1 21 11.25v7.5" />
                                </svg>
                            }
                            title="Reading Plans"
                            description="Track daily Scripture streaks across chronological and canonical reading schedules."
                            href="/plans"
                        />
                        <QuickCard
                            accent="stone"
                            icon={
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.75} stroke="currentColor">
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M9.594 3.94c.09-.542.56-.94 1.11-.94h2.593c.55 0 1.02.398 1.11.94l.213 1.281c.063.374.313.686.645.87.074.04.147.083.22.127.325.196.72.257 1.075.124l1.217-.456a1.125 1.125 0 0 1 1.37.49l1.296 2.247a1.125 1.125 0 0 1-.26 1.431l-1.003.827c-.293.241-.438.613-.43.992a7.723 7.723 0 0 1 0 .255c-.008.378.137.75.43.991l1.004.827c.424.35.534.955.26 1.43l-1.298 2.247a1.125 1.125 0 0 1-1.369.491l-1.217-.456c-.355-.133-.75-.072-1.076.124a6.47 6.47 0 0 1-.22.128c-.331.183-.581.495-.644.869l-.213 1.281c-.09.543-.56.94-1.11.94h-2.594c-.55 0-1.019-.398-1.11-.94l-.213-1.281c-.062-.374-.312-.686-.644-.87a6.52 6.52 0 0 1-.22-.127c-.325-.196-.72-.257-1.076-.124l-1.217.456a1.125 1.125 0 0 1-1.369-.49l-1.297-2.247a1.125 1.125 0 0 1 .26-1.431l1.004-.827c.292-.24.437-.613.43-.991a6.932 6.932 0 0 1 0-.255c.007-.38-.138-.751-.43-.992l-1.004-.827a1.125 1.125 0 0 1-.26-1.43l1.297-2.247a1.125 1.125 0 0 1 1.37-.491l1.216.456c.356.133.751.072 1.076-.124.072-.044.146-.086.22-.128.332-.183.582-.495.644-.869l.214-1.28Z" />
                                    <path strokeLinecap="round" strokeLinejoin="round" d="M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z" />
                                </svg>
                            }
                            title="Settings & Themes"
                            description="Customize typography, paper reading palettes, TTS voice, and cloud sync."
                            href="/settings"
                        />
                    </div>
                </div>
            </div>
        </AppLayout>
    );
}

const ACCENT_STYLES: Record<string, string> = {
    emerald: 'bg-emerald-900/10 text-[#14532D] dark:bg-emerald-400/15 dark:text-emerald-300',
    amber: 'bg-amber-600/12 text-[#9A631D] dark:bg-amber-400/15 dark:text-amber-300',
    teal: 'bg-teal-700/10 text-teal-800 dark:bg-teal-400/15 dark:text-teal-300',
    stone: 'bg-stone-200/80 text-stone-700 dark:bg-stone-800 dark:text-stone-300',
};

function QuickCard({ icon, title, description, href, accent }: {
    icon: ReactNode;
    title: string;
    description: string;
    href: string;
    accent: 'emerald' | 'amber' | 'teal' | 'stone';
}) {
    return (
        <a
            href={href}
            className="group relative flex flex-col rounded-2xl border border-stone-200/90 dark:border-stone-800 bg-white/90 dark:bg-[#15191D] p-5 shadow-xs hover:shadow-md hover:-translate-y-0.5 hover:border-emerald-700/35 dark:hover:border-emerald-500/40 transition-all duration-200"
        >
            <div className="mb-3.5 flex items-center justify-between">
                <span className={`inline-flex h-10 w-10 items-center justify-center rounded-xl ${ACCENT_STYLES[accent]}`}>
                    {icon}
                </span>
                <svg className="h-4 w-4 text-stone-300 dark:text-stone-600 group-hover:text-[#14532D] dark:group-hover:text-emerald-400 group-hover:translate-x-0.5 transition-all" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" d="M13.5 4.5 21 12m0 0-7.5 7.5M21 12H3" />
                </svg>
            </div>
            <h3 className="font-serif text-lg font-semibold text-[#1C1917] dark:text-[#FAF8F3] group-hover:text-[#14532D] dark:group-hover:text-emerald-300 transition-colors">
                {title}
            </h3>
            <p className="mt-1 text-sm leading-relaxed text-stone-500 dark:text-stone-400">{description}</p>
        </a>
    );
}
