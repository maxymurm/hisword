import { useState } from 'react';
import AppLayout from '@/layouts/AppLayout';

export default function Export() {
    const [bookOsis, setBookOsis] = useState('John');
    const [chapter, setChapter] = useState('3');
    const [moduleKey, setModuleKey] = useState('KJV');
    const [includeNotes, setIncludeNotes] = useState(true);
    const [disclaimerUrl, setDisclaimerUrl] = useState<string | null>(null);

    const exports = [
        {
            title: 'Study Notes',
            description: 'Export all your study notes with verse references.',
            icon: '📝',
            formats: [
                { label: 'Word (.docx)', url: '/export/notes?format=docx' },
                { label: 'PDF (print)', url: '/export/notes?format=pdf' },
                { label: 'Markdown (.md)', url: '/export/notes?format=md' },
                { label: 'HTML (printable)', url: '/export/notes?format=html' },
            ],
        },
        {
            title: 'Bookmarks',
            description: 'Export your bookmarked verses and folders.',
            icon: '📑',
            formats: [
                { label: 'Word (.docx)', url: '/export/bookmarks?format=docx' },
                { label: 'PDF (print)', url: '/export/bookmarks?format=pdf' },
                { label: 'Markdown (.md)', url: '/export/bookmarks?format=md' },
                { label: 'HTML (printable)', url: '/export/bookmarks?format=html' },
            ],
        },
        {
            title: 'Highlights',
            description: 'Export all highlighted verses with color information.',
            icon: '🖍️',
            formats: [
                { label: 'Word (.docx)', url: '/export/highlights?format=docx' },
                { label: 'PDF (print)', url: '/export/highlights?format=pdf' },
                { label: 'Markdown (.md)', url: '/export/highlights?format=md' },
                { label: 'HTML (printable)', url: '/export/highlights?format=html' },
            ],
        },
        {
            title: 'Ezra Unified User Data (CSV)',
            description: 'Export all direct verse tags, tag groups, and verse notes in semicolon-delimited CSV.',
            icon: '📊',
            formats: [
                { label: 'Ezra CSV (.csv)', url: '/api/v1/export/csv/ezra' },
            ],
        },
    ];

    const triggerDocxWithDisclaimer = (url: string) => {
        setDisclaimerUrl(url);
    };

    return (
        <AppLayout title="Export">
            <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6">
                <h1 className="text-2xl font-bold text-gray-900 dark:text-white mb-2">Export Data</h1>
                <p className="text-gray-500 dark:text-gray-400 mb-8">
                    Download your study data in Word (.docx), PDF, Markdown, HTML, or Ezra CSV formats.
                </p>

                {/* Ezra Rich DOCX Generator (Tagged Verses & 2-Column Book Notes) */}
                <div className="mb-6 rounded-xl border border-indigo-200 dark:border-indigo-900 bg-indigo-50/40 dark:bg-indigo-950/20 p-5 space-y-4">
                    <div>
                        <h2 className="text-base font-bold text-indigo-950 dark:text-indigo-200">
                            Ezra Word (.docx) Study Export
                        </h2>
                        <p className="text-xs text-indigo-700 dark:text-indigo-300 mt-0.5">
                            Export 2-column Verse | Markdown-Note Word tables or Tagged Verse Lists with Tag Intro/Conclusion &amp; translation copyright footer.
                        </p>
                    </div>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-sm">
                        <input
                            type="text"
                            value={moduleKey}
                            onChange={e => setModuleKey(e.target.value)}
                            placeholder="Module (e.g. KJV)"
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-1.5 text-sm"
                        />
                        <input
                            type="text"
                            value={bookOsis}
                            onChange={e => setBookOsis(e.target.value)}
                            placeholder="Book OSIS (e.g. John)"
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-1.5 text-sm"
                        />
                        <input
                            type="text"
                            value={chapter}
                            onChange={e => setChapter(e.target.value)}
                            placeholder="Chapter (blank = whole book)"
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-1.5 text-sm"
                        />
                    </div>
                    <label className="inline-flex items-center gap-2 text-xs text-gray-700 dark:text-gray-300 cursor-pointer">
                        <input
                            type="checkbox"
                            checked={includeNotes}
                            onChange={e => setIncludeNotes(e.target.checked)}
                            className="rounded"
                        />
                        Include verse notes &amp; Tag Introduction/Conclusion in Tagged Verses DOCX
                    </label>
                    <div className="flex flex-wrap gap-2">
                        <button
                            type="button"
                            onClick={() =>
                                triggerDocxWithDisclaimer(
                                    `/api/v1/export/docx/tagged-verses?module=${encodeURIComponent(moduleKey)}&include_notes=${includeNotes ? '1' : '0'}`,
                                )
                            }
                            className="rounded-lg bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-500"
                        >
                            Export Tagged Verses (.docx)
                        </button>
                        <button
                            type="button"
                            onClick={() =>
                                triggerDocxWithDisclaimer(
                                    `/api/v1/export/docx/book-notes?book=${encodeURIComponent(bookOsis)}&module=${encodeURIComponent(moduleKey)}${chapter ? `&chapter=${encodeURIComponent(chapter)}` : ''}`,
                                )
                            }
                            className="rounded-lg bg-emerald-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-emerald-500"
                        >
                            Export 2-Col Book Notes (.docx)
                        </button>
                    </div>
                </div>

                <div className="space-y-4">
                    {exports.map(exp => (
                        <div key={exp.title} className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5">
                            <div className="flex items-start gap-4">
                                <span className="text-3xl">{exp.icon}</span>
                                <div className="flex-1">
                                    <h2 className="text-lg font-semibold text-gray-900 dark:text-white">{exp.title}</h2>
                                    <p className="text-sm text-gray-500 dark:text-gray-400 mb-3">{exp.description}</p>
                                    <div className="flex flex-wrap gap-2">
                                        {exp.formats.map(fmt => (
                                            <a
                                                key={fmt.url}
                                                href={fmt.url}
                                                className="inline-flex items-center gap-1.5 rounded-lg bg-gray-100 dark:bg-gray-800 px-3 py-1.5 text-sm font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-200 dark:hover:bg-gray-700 transition-colors"
                                            >
                                                <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={2} stroke="currentColor">
                                                    <path strokeLinecap="round" strokeLinejoin="round" d="M3 16.5v2.25A2.25 2.25 0 0 0 5.25 21h13.5A2.25 2.25 0 0 0 21 18.75V16.5M16.5 12 12 16.5m0 0L7.5 12m4.5 4.5V3" />
                                                </svg>
                                                {fmt.label}
                                            </a>
                                        ))}
                                    </div>
                                </div>
                            </div>
                        </div>
                    ))}
                </div>

                {/* Copyright Disclaimer Modal for Bible Text DOCX Exports */}
                {disclaimerUrl && (
                    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
                        <div className="w-full max-w-md rounded-2xl bg-white dark:bg-gray-900 border border-gray-200 dark:border-gray-700 p-5 shadow-2xl space-y-3">
                            <h3 className="text-base font-bold text-gray-900 dark:text-white">
                                Bible Translation Copyright Notice
                            </h3>
                            <p className="text-sm text-gray-600 dark:text-gray-300">
                                Exported documents containing Scripture quotations include translation attribution in the footer. Please respect the copyright and distribution license of <strong>{moduleKey}</strong> when sharing exported files.
                            </p>
                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setDisclaimerUrl(null)}
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 px-3 py-1.5 text-xs font-medium"
                                >
                                    Cancel
                                </button>
                                <a
                                    href={disclaimerUrl}
                                    onClick={() => setDisclaimerUrl(null)}
                                    className="rounded-lg bg-indigo-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500"
                                >
                                    Agree &amp; Download .docx
                                </a>
                            </div>
                        </div>
                    </div>
                )}
            </div>
        </AppLayout>
    );
}
