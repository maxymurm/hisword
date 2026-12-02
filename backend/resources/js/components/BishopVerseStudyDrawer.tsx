import { useEffect, useState } from 'react';
import { Link } from '@inertiajs/react';
import ManuscriptImageViewer from '@/components/ManuscriptImageViewer';

export type BishopTab = 'interlinear' | 'witnesses' | 'variants' | 'eusebian' | 'biblesync';

interface BishopVerseStudyDrawerProps {
    open: boolean;
    initialTab?: BishopTab;
    moduleKey: string;
    bookOsis: string;
    bookName: string;
    chapter: number;
    verse: number;
    onClose: () => void;
}

const CSRF = () => document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';

export default function BishopVerseStudyDrawer({
    open,
    initialTab = 'interlinear',
    moduleKey,
    bookOsis,
    bookName,
    chapter,
    verse,
    onClose,
}: BishopVerseStudyDrawerProps) {
    const [tab, setTab] = useState<BishopTab>(initialTab);
    const [loading, setLoading] = useState(false);

    // 1. Interlinear Word-by-Word
    const [wordsData, setWordsData] = useState<any>(null);

    // 2. INTF NTVMR Witnesses
    const [witnessData, setWitnessData] = useState<any>(null);
    const [lightboxImg, setLightboxImg] = useState<{ src: string; title: string } | null>(null);
    const [transcriptionHtml, setTranscriptionHtml] = useState<string | null>(null);

    // 3. INTF NTVMR Variants (Graph / Alignment / Digital ECM)
    const [variantSub, setVariantSub] = useState<'graph' | 'atable' | 'decm'>('graph');
    const [variantHtml, setVariantHtml] = useState('');
    const [decmUrl, setDecmUrl] = useState('');

    // 4. Eusebian Canons I–X
    const [eusebianData, setEusebianData] = useState<any>(null);
    const [selectedCanonTable, setSelectedCanonTable] = useState('I');
    const [canonTableData, setCanonTableData] = useState<any>(null);

    // 5. BibleSync Live Speaker/Audience
    const [syncRole, setSyncRole] = useState<'audience' | 'speaker'>('audience');
    const [syncUser, setSyncUser] = useState(() => localStorage.getItem('biblesync_user') || 'HisWord User');
    const [syncPassphrase, setSyncPassphrase] = useState(() => localStorage.getItem('biblesync_pass') || 'BibleSync');
    const [syncChat, setSyncChat] = useState('');
    const [syncEvents, setSyncEvents] = useState<any[]>([]);
    const [syncStatus, setSyncStatus] = useState<string | null>(null);

    const osisRef = `${bookOsis}.${chapter}.${verse}`;

    useEffect(() => {
        setTab(initialTab);
    }, [initialTab, open]);

    // Fetch active tab data
    useEffect(() => {
        if (!open) return;
        let active = true;
        setLoading(true);

        const load = async () => {
            try {
                if (tab === 'interlinear') {
                    const r = await fetch(`/api/v1/verse-study/words?module=${encodeURIComponent(moduleKey)}&book=${encodeURIComponent(bookOsis)}&chapter=${chapter}&verse=${verse}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
                    if (r.ok && active) setWordsData((await r.json()).data);
                } else if (tab === 'witnesses') {
                    const r = await fetch(`/api/v1/manuscripts/witnesses?osis=${encodeURIComponent(osisRef)}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
                    if (r.ok && active) setWitnessData((await r.json()).data);
                } else if (tab === 'variants') {
                    if (variantSub === 'decm') {
                        const r = await fetch(`/api/v1/manuscripts/decm?osis=${encodeURIComponent(osisRef)}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
                        if (r.ok && active) setDecmUrl((await r.json()).data?.url ?? '');
                    } else {
                        const ep = variantSub === 'graph' ? 'variant-graph' : 'alignment-table';
                        const r = await fetch(`/api/v1/manuscripts/${ep}?osis=${encodeURIComponent(osisRef)}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
                        if (r.ok && active) setVariantHtml((await r.json()).data?.html ?? '');
                    }
                } else if (tab === 'eusebian') {
                    const [pRes, tRes] = await Promise.all([
                        fetch(`/api/v1/eusebian/parallels?book=${encodeURIComponent(bookOsis)}&chapter=${chapter}&verse=${verse}&module=${encodeURIComponent(moduleKey)}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' }),
                        fetch(`/api/v1/eusebian/tables/${selectedCanonTable}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' }),
                    ]);
                    if (pRes.ok && active) setEusebianData((await pRes.json()).data);
                    if (tRes.ok && active) setCanonTableData((await tRes.json()).data);
                } else if (tab === 'biblesync') {
                    await pollBibleSync();
                }
            } finally {
                if (active) setLoading(false);
            }
        };
        load();
        return () => { active = false; };
    }, [open, tab, variantSub, selectedCanonTable, moduleKey, bookOsis, chapter, verse]);

    const pollBibleSync = async () => {
        if (!syncPassphrase.trim()) return;
        const r = await fetch(`/api/v1/biblesync/poll?passphrase=${encodeURIComponent(syncPassphrase)}`, {
            headers: { Accept: 'application/json' },
            credentials: 'same-origin',
        });
        if (r.ok) {
            const j = await r.json();
            setSyncEvents(j?.data?.events ?? []);
        }
    };

    const sendBibleSync = async (cmd: 'nav' | 'chat') => {
        localStorage.setItem('biblesync_user', syncUser);
        localStorage.setItem('biblesync_pass', syncPassphrase);
        const r = await fetch('/api/v1/biblesync/broadcast', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
            credentials: 'same-origin',
            body: JSON.stringify({
                passphrase: syncPassphrase,
                user_name: syncUser,
                cmd,
                osis_ref: cmd === 'nav' ? osisRef : undefined,
                module_key: moduleKey,
                message: cmd === 'chat' ? syncChat : undefined,
            }),
        });
        if (r.ok) {
            setSyncChat('');
            setSyncStatus(cmd === 'nav' ? `Sent ${bookName} ${chapter}:${verse}` : 'Chat sent');
            setTimeout(() => setSyncStatus(null), 2000);
            pollBibleSync();
        }
    };

    if (!open) return null;

    return (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4">
            <div className="flex h-[85vh] w-full max-w-4xl flex-col rounded-2xl border border-gray-200 dark:border-gray-700 bg-white dark:bg-gray-900 shadow-2xl overflow-hidden">
                {/* Header */}
                <div className="flex items-center justify-between border-b border-gray-200 dark:border-gray-800 px-5 py-3">
                    <div>
                        <h2 className="text-sm font-bold text-gray-900 dark:text-white">
                            Bishop Scholarly Verse Study — {bookName} {chapter}:{verse} ({moduleKey})
                        </h2>
                        <p className="text-[11px] text-gray-500">Interlinear · INTF NTVMR Manuscripts &amp; Variants · Eusebian Canons I–X · BibleSync</p>
                    </div>
                    <button type="button" onClick={onClose} className="rounded-lg px-2.5 py-1 text-sm text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800">✕</button>
                </div>

                {/* Tabs */}
                <div className="flex border-b border-gray-200 dark:border-gray-800 bg-gray-50 dark:bg-gray-950 px-3 gap-1 overflow-x-auto text-xs">
                    {([
                        ['interlinear', '🔤 Interlinear'],
                        ['witnesses', '📜 Witnesses (NTVMR)'],
                        ['variants', '🧬 Variant Study'],
                        ['eusebian', '✝️ Eusebian Canons'],
                        ['biblesync', '📡 BibleSync'],
                    ] as const).map(([id, label]) => (
                        <button
                            key={id}
                            type="button"
                            onClick={() => setTab(id)}
                            className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition-colors ${
                                tab === id
                                    ? 'border-indigo-600 text-indigo-600 dark:text-indigo-400'
                                    : 'border-transparent text-gray-500 hover:text-gray-800 dark:hover:text-gray-200'
                            }`}
                        >
                            {label}
                        </button>
                    ))}
                </div>

                {/* Body */}
                <div className="flex-1 overflow-y-auto p-5 text-sm">
                    {loading && <p className="text-xs text-gray-400 mb-3">Loading...</p>}

                    {/* 1. INTERLINEAR WORD-BY-WORD */}
                    {tab === 'interlinear' && wordsData && (
                        <div className="space-y-4">
                            <p className="rounded-lg bg-indigo-50/50 dark:bg-indigo-950/30 p-3 text-sm text-gray-800 dark:text-gray-200">
                                {wordsData.text}
                            </p>
                            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-2.5">
                                {(wordsData.words ?? []).map((w: any) => (
                                    <div key={w.index} className="rounded-lg border border-gray-200 dark:border-gray-800 p-3 space-y-1">
                                        <div className="flex items-baseline justify-between">
                                            <span className="font-bold text-gray-900 dark:text-white">{w.text}</span>
                                            {w.morph && <span className="font-mono text-[10px] text-purple-600 dark:text-purple-400">{w.morph}</span>}
                                        </div>
                                        {w.gloss && <div className="text-xs italic text-gray-500">{w.gloss}</div>}
                                        {w.strongs?.length > 0 && (
                                            <div className="flex flex-wrap gap-1">
                                                {w.strongs.map((s: string) => (
                                                    <span key={s} className="rounded bg-indigo-100 dark:bg-indigo-950 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-indigo-700 dark:text-indigo-300">
                                                        {s}
                                                    </span>
                                                ))}
                                            </div>
                                        )}
                                        {w.lexicons?.length > 0 && (
                                            <p className="text-[11px] text-gray-600 dark:text-gray-400 line-clamp-3">
                                                {w.lexicons[0].original} — {w.lexicons[0].definition}
                                            </p>
                                        )}
                                    </div>
                                ))}
                            </div>
                        </div>
                    )}

                    {/* 2. INTF NTVMR WITNESS STUDY */}
                    {tab === 'witnesses' && witnessData && (
                        <div className="space-y-4">
                            {witnessData.message && (
                                <p className="rounded-lg bg-amber-50 dark:bg-amber-950/30 p-3 text-xs text-amber-800 dark:text-amber-200">{witnessData.message}</p>
                            )}
                            {witnessData.error && (
                                <p className="rounded-lg bg-red-50 dark:bg-red-950/30 p-3 text-xs text-red-700 dark:text-red-300">{witnessData.error}</p>
                            )}
                            {transcriptionHtml && (
                                <div className="rounded-xl border border-amber-300 bg-[#f5deb3]/30 p-4 space-y-2">
                                    <div className="flex justify-between items-center text-xs font-bold">
                                        <span>Diplomatic Transcription</span>
                                        <button type="button" onClick={() => setTranscriptionHtml(null)} className="text-gray-600">Close</button>
                                    </div>
                                    <div className="text-xs overflow-x-auto" dangerouslySetInnerHTML={{ __html: transcriptionHtml }} />
                                </div>
                            )}
                            {(witnessData.manuscripts ?? []).length > 0 && (
                                <div className="overflow-x-auto">
                                    <table className="w-full text-xs border-collapse">
                                        <thead>
                                            <tr className="border-b border-gray-200 dark:border-gray-800 text-left text-gray-500">
                                                <th className="py-2 pr-3">Manuscript (GA#)</th>
                                                <th className="py-2 pr-3">Century</th>
                                                <th className="py-2 pr-3">Folio</th>
                                                <th className="py-2 pr-3">Content / Transcription</th>
                                                <th className="py-2">Image</th>
                                            </tr>
                                        </thead>
                                        <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
                                            {witnessData.manuscripts.flatMap((ms: any) =>
                                                (ms.pages?.length ? ms.pages : [{ folio: '—', biblical_content: '' }]).map((pg: any, i: number) => (
                                                    <tr key={`${ms.doc_id}-${pg.page_id ?? i}`}>
                                                        <td className="py-2 pr-3 font-bold">{ms.ga_num}</td>
                                                        <td className="py-2 pr-3">{ms.century}</td>
                                                        <td className="py-2 pr-3 font-mono">{pg.folio}</td>
                                                        <td className="py-2 pr-3">
                                                            {pg.transcription_url ? (
                                                                <button
                                                                    type="button"
                                                                    onClick={async () => {
                                                                        const r = await fetch(`/api/v1/manuscripts/transcription?uri=${encodeURIComponent(pg.transcription_url)}`, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
                                                                        if (r.ok) setTranscriptionHtml((await r.json()).data?.html || '<p>Empty transcription</p>');
                                                                    }}
                                                                    className="text-indigo-600 dark:text-indigo-400 hover:underline text-left"
                                                                >
                                                                    {pg.biblical_content || 'View Transcription'}
                                                                </button>
                                                            ) : (
                                                                <span>{pg.biblical_content}</span>
                                                            )}
                                                        </td>
                                                        <td className="py-2">
                                                            {pg.thumb_url && (
                                                                <button
                                                                    type="button"
                                                                    onClick={() => setLightboxImg({ src: pg.view_url || pg.thumb_url, title: `${ms.ga_num} — fol. ${pg.folio}` })}
                                                                >
                                                                    <img src={pg.thumb_url} alt={ms.ga_num} className="h-14 rounded-md border border-gray-300 object-cover hover:opacity-80" />
                                                                </button>
                                                            )}
                                                        </td>
                                                    </tr>
                                                )),
                                            )}
                                        </tbody>
                                    </table>
                                </div>
                            )}
                            <p className="text-[11px] text-gray-400">{witnessData.attribution}</p>
                        </div>
                    )}

                    {/* 3. INTF NTVMR VARIANT STUDY */}
                    {tab === 'variants' && (
                        <div className="space-y-4">
                            <div className="flex gap-2">
                                {([['graph', 'Variant Graph (SVG)'], ['atable', 'Alignment Table (NA28/ECM)'], ['decm', 'Digital ECM Apparatus']] as const).map(([id, label]) => (
                                    <button
                                        key={id}
                                        type="button"
                                        onClick={() => setVariantSub(id)}
                                        className={`rounded-lg px-3 py-1.5 text-xs font-medium ${variantSub === id ? 'bg-indigo-600 text-white' : 'bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300'}`}
                                    >
                                        {label}
                                    </button>
                                ))}
                            </div>
                            {variantSub === 'decm' ? (
                                decmUrl ? (
                                    <iframe src={decmUrl} title="Digital ECM Apparatus" className="w-full h-[55vh] rounded-xl border border-gray-300 bg-[#e5e5e5]" />
                                ) : null
                            ) : (
                                <div
                                    className="overflow-x-auto rounded-xl border border-gray-200 dark:border-gray-700 bg-white text-gray-900 p-4"
                                    dangerouslySetInnerHTML={{ __html: variantHtml || '<p class="text-xs text-gray-500">Loading NTVMR collation...</p>' }}
                                />
                            )}
                        </div>
                    )}

                    {/* 4. EUSEBIAN CANONS I–X */}
                    {tab === 'eusebian' && (
                        <div className="space-y-5">
                            {eusebianData?.found ? (
                                <div className="space-y-3">
                                    <div className="flex items-center justify-between">
                                        <span className="font-bold text-indigo-700 dark:text-indigo-300">
                                            Canon Table {eusebianData.table} — Section {eusebianData.section_id}
                                        </span>
                                        <span className="text-xs text-gray-500">{eusebianData.table_description}</span>
                                    </div>
                                    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-3">
                                        {(eusebianData.columns ?? []).map((col: any) => (
                                            <div
                                                key={col.section_id}
                                                className={`rounded-xl border p-3 space-y-1.5 ${col.is_primary ? 'border-indigo-500 bg-indigo-50/40 dark:bg-indigo-950/30' : 'border-gray-200 dark:border-gray-800'}`}
                                            >
                                                <div className="flex items-center justify-between text-xs">
                                                    <Link href={`/read/${moduleKey}/${col.book_osis_id}/${col.chapter}?verse=${col.verse_start}`} onClick={onClose} className="font-bold text-indigo-600 dark:text-indigo-400 hover:underline">
                                                        {col.reference}
                                                    </Link>
                                                    <span className="font-mono text-[10px] text-gray-400">§{col.section_id}</span>
                                                </div>
                                                <div className="space-y-1 text-xs text-gray-700 dark:text-gray-300 leading-relaxed">
                                                    {(col.verses ?? []).map((v: any) => (
                                                        <p key={v.verse}><sup className="mr-1 text-gray-400">{v.verse}</sup>{v.text}</p>
                                                    ))}
                                                </div>
                                            </div>
                                        ))}
                                    </div>
                                </div>
                            ) : (
                                <p className="text-xs text-gray-500">No direct Eusebian parallel recorded for {bookName} {chapter}:{verse}. Browse Canon Tables I–X below:</p>
                            )}

                            <div className="border-t border-gray-200 dark:border-gray-800 pt-4 space-y-3">
                                <div className="flex flex-wrap gap-1.5">
                                    {['I','II','III','IV','V','VI','VII','VIII','IX','X'].map(r => (
                                        <button
                                            key={r}
                                            type="button"
                                            onClick={() => setSelectedCanonTable(r)}
                                            className={`rounded px-2.5 py-1 text-xs font-semibold ${selectedCanonTable === r ? 'bg-indigo-600 text-white' : 'bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300'}`}
                                        >
                                            Table {r}
                                        </button>
                                    ))}
                                </div>
                                {canonTableData && (
                                    <div className="space-y-2 text-xs">
                                        <p className="font-semibold text-gray-600 dark:text-gray-300">{canonTableData.description}</p>
                                        {(canonTableData.entries ?? []).map((e: any, idx: number) => (
                                            <div key={idx} className="flex flex-wrap gap-2 rounded-lg border border-gray-200 dark:border-gray-800 p-2.5">
                                                {(e.passages ?? []).map((p: any) => (
                                                    <Link
                                                        key={p.section_id}
                                                        href={`/read/${moduleKey}/${p.book_osis_id}/${p.chapter}?verse=${p.verse_start}`}
                                                        onClick={onClose}
                                                        className="rounded bg-indigo-50 dark:bg-indigo-950/50 px-2 py-1 font-medium text-indigo-700 dark:text-indigo-300 hover:underline"
                                                    >
                                                        {p.reference} (§{p.section_id})
                                                    </Link>
                                                ))}
                                            </div>
                                        ))}
                                    </div>
                                )}
                            </div>
                        </div>
                    )}

                    {/* 5. BIBLESYNC SPEAKER / AUDIENCE LIVE VERSE SYNC */}
                    {tab === 'biblesync' && (
                        <div className="space-y-4">
                            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
                                <input
                                    type="text"
                                    value={syncUser}
                                    onChange={e => setSyncUser(e.target.value)}
                                    placeholder="Your display name"
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-2"
                                />
                                <input
                                    type="text"
                                    value={syncPassphrase}
                                    onChange={e => setSyncPassphrase(e.target.value)}
                                    placeholder="Session Passphrase (default: BibleSync)"
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-2"
                                />
                                <select
                                    value={syncRole}
                                    onChange={e => setSyncRole(e.target.value as 'audience' | 'speaker')}
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-2"
                                >
                                    <option value="audience">Audience (Receive)</option>
                                    <option value="speaker">Speaker (Broadcast)</option>
                                </select>
                            </div>
                            <div className="flex flex-wrap gap-2 text-xs">
                                <button type="button" onClick={() => sendBibleSync('nav')} className="rounded-lg bg-indigo-600 px-3.5 py-2 font-semibold text-white hover:bg-indigo-500">
                                    Broadcast {bookName} {chapter}:{verse}
                                </button>
                                <button type="button" onClick={pollBibleSync} className="rounded-lg border border-gray-300 dark:border-gray-700 px-3.5 py-2 font-medium">
                                    Refresh Feed
                                </button>
                                {syncStatus && <span className="self-center text-emerald-600 font-medium">{syncStatus}</span>}
                            </div>
                            <div className="flex gap-2 text-xs">
                                <input
                                    type="text"
                                    value={syncChat}
                                    onChange={e => setSyncChat(e.target.value)}
                                    onKeyDown={e => e.key === 'Enter' && syncChat.trim() && sendBibleSync('chat')}
                                    placeholder="Send BibleSync chat message to group..."
                                    className="flex-1 rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-2"
                                />
                                <button type="button" disabled={!syncChat.trim()} onClick={() => sendBibleSync('chat')} className="rounded-lg bg-gray-800 px-3 py-2 text-white disabled:opacity-40">
                                    Send Chat
                                </button>
                            </div>
                            <div className="space-y-1.5 text-xs">
                                <div className="font-semibold text-gray-600 dark:text-gray-400">Received Passages &amp; Messages ({syncEvents.length})</div>
                                {syncEvents.map(ev => (
                                    <div key={ev.id} className="flex items-center justify-between rounded-lg border border-gray-200 dark:border-gray-800 px-3 py-2">
                                        <div>
                                            <span className="font-semibold text-gray-900 dark:text-white mr-2">{ev.user_name}:</span>
                                            {ev.cmd === 'nav' && ev.osis_ref ? (
                                                <Link
                                                    href={`/read/${ev.module_key || moduleKey}/${ev.osis_ref.split('.')[0]}/${ev.osis_ref.split('.')[1] || 1}?verse=${ev.osis_ref.split('.')[2] || 1}`}
                                                    onClick={onClose}
                                                    className="font-semibold text-indigo-600 dark:text-indigo-400 hover:underline"
                                                >
                                                    {ev.osis_ref}
                                                </Link>
                                            ) : (
                                                <span className="text-gray-700 dark:text-gray-300">{ev.message}</span>
                                            )}
                                        </div>
                                        <span className="text-[10px] text-gray-400">{ev.cmd.toUpperCase()}</span>
                                    </div>
                                ))}
                            </div>
                        </div>
                    )}
                </div>
            </div>

            {lightboxImg && (
                <ManuscriptImageViewer
                    src={lightboxImg.src}
                    title={lightboxImg.title}
                    onClose={() => setLightboxImg(null)}
                />
            )}
        </div>
    );
}
