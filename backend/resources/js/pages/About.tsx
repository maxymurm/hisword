import { Link } from '@inertiajs/react';
import AppLayout from '@/layouts/AppLayout';

interface Props {
    appVersion: string;
    phpVersion: string;
    laravelVersion: string;
    installedCount: number;
}

export default function About({ appVersion, phpVersion, laravelVersion, installedCount }: Props) {
    return (
        <AppLayout title="About HisWord">
            <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6 space-y-8">
                <div>
                    <h1 className="text-2xl font-bold text-gray-900 dark:text-white">About HisWord</h1>
                    <p className="text-sm text-gray-500 dark:text-gray-400 mt-1">
                        Cross-platform SWORD Bible study suite built for deep, offline-first Scripture study.
                    </p>
                </div>

                <section className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 space-y-2">
                    <h2 className="text-base font-semibold text-gray-900 dark:text-white">System Diagnostics</h2>
                    <div className="grid grid-cols-2 gap-2 text-sm text-gray-600 dark:text-gray-300">
                        <div>App Version: <span className="font-mono font-semibold">{appVersion}</span></div>
                        <div>Installed SWORD Modules: <span className="font-mono font-semibold">{installedCount}</span></div>
                        <div>PHP Runtime: <span className="font-mono">{phpVersion}</span></div>
                        <div>Laravel Framework: <span className="font-mono">{laravelVersion}</span></div>
                    </div>
                </section>

                <section className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 space-y-2">
                    <h2 className="text-base font-semibold text-gray-900 dark:text-white">CrossWire SWORD Project Credits</h2>
                    <p className="text-sm text-gray-600 dark:text-gray-300 leading-relaxed">
                        HisWord implements the open CrossWire SWORD module format (zText, RawText, zCom, RawCom, zLD, RawLD4, RawGenBook)
                        inspired by the CrossWire Bible Society, PocketSword, and AndBible communities.
                    </p>
                </section>

                <section className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 space-y-2">
                    <h2 className="text-base font-semibold text-gray-900 dark:text-white">SIL Open Font License (OFL 1.1)</h2>
                    <p className="text-sm text-gray-600 dark:text-gray-300 leading-relaxed">
                        Biblical &amp; multilingual typefaces bundled in HisWord are provided by SIL International under the SIL Open Font License 1.1:
                    </p>
                    <ul className="list-disc pl-5 text-sm text-gray-600 dark:text-gray-300 space-y-1">
                        <li><strong>Gentium Plus</strong> — Polytonic Biblical Greek &amp; Latin</li>
                        <li><strong>Ezra SIL (SILEOT)</strong> — Biblical Hebrew with full Niqqud &amp; Cantillation</li>
                        <li><strong>Charis SIL</strong> — Scholarly Serif typeface</li>
                        <li><strong>Padauk</strong> — Myanmar script support</li>
                    </ul>
                    <a
                        href="/fonts/OFL.txt"
                        target="_blank"
                        rel="noreferrer"
                        className="inline-block text-xs font-medium text-indigo-600 dark:text-indigo-400 hover:underline pt-1"
                    >
                        Read full SIL OFL 1.1 License Text →
                    </a>
                </section>

                <div>
                    <Link href="/settings" className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline">
                        &larr; Back to Settings
                    </Link>
                </div>
            </div>
        </AppLayout>
    );
}
