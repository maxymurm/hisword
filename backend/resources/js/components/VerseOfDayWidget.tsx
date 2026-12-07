import { useState, useEffect } from 'react';

interface VerseOfDay {
    ref: string;
    text: string;
}

export default function VerseOfDayWidget() {
    const [verse, setVerse] = useState<VerseOfDay | null>(null);

    useEffect(() => {
        fetch('/verse-of-day')
            .then(r => r.json())
            .then(data => setVerse(data.verse))
            .catch(() => {});
    }, []);

    if (!verse) return null;

    return (
        <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-[#0F3D22] via-[#14532D] to-[#1D6B3C] p-6 sm:p-8 text-white shadow-xl ring-1 ring-white/10">
            <div className="pointer-events-none absolute -top-12 -right-12 h-48 w-48 rounded-full bg-amber-300/15 blur-2xl" />
            <div className="pointer-events-none absolute -bottom-12 -left-10 h-40 w-40 rounded-full bg-emerald-300/10 blur-2xl" />
            <div className="relative">
                <div className="mb-4 inline-flex items-center gap-2 rounded-full bg-white/12 px-3 py-1 text-[11px] font-semibold uppercase tracking-[0.16em] text-amber-200 ring-1 ring-amber-200/25">
                    <span className="h-1.5 w-1.5 rounded-full bg-amber-300" />
                    Verse of the Day
                </div>
                <blockquote className="mb-5 font-serif text-xl sm:text-2xl leading-relaxed tracking-[-0.01em] text-[#FAF8F3]">
                    &ldquo;{verse.text}&rdquo;
                </blockquote>
                <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-white/15">
                    <span className="font-serif text-sm sm:text-base font-semibold tracking-wide text-amber-200">
                        {verse.ref}
                    </span>
                    <div className="flex items-center gap-2">
                        <a
                            href="/read"
                            className="inline-flex items-center gap-1.5 rounded-full bg-[#FAF8F3] px-3.5 py-1.5 text-xs font-semibold text-[#14532D] shadow-sm hover:bg-amber-50 transition"
                        >
                            Read Chapter
                            <svg className="h-3.5 w-3.5" fill="none" viewBox="0 0 24 24" strokeWidth={2.2} stroke="currentColor">
                                <path strokeLinecap="round" strokeLinejoin="round" d="M13.5 4.5 21 12m0 0-7.5 7.5M21 12H3" />
                            </svg>
                        </a>
                        <button
                            type="button"
                            onClick={() => navigator.clipboard?.writeText(`${verse.text} — ${verse.ref}`)}
                            className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3.5 py-1.5 text-xs font-medium text-white hover:bg-white/25 transition"
                        >
                            Copy
                        </button>
                    </div>
                </div>
            </div>
        </div>
    );
}
