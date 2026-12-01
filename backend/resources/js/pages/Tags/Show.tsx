import { useEffect, useState } from 'react';
import { Link } from '@inertiajs/react';
import AppLayout from '@/layouts/AppLayout';
import { BookDistributionBarChart, TagDistributionMatrix, type MatrixData } from '@/components/DistributionCharts';

interface Tag {
    id: string;
    name: string;
    color: string;
    description: string | null;
    bookmarks_count: number;
    notes_count: number;
    highlights_count: number;
}

interface AnnotationItem {
    id: string;
    book_osis_id: string;
    chapter_number: number;
    verse_start?: number;
    verse_number?: number;
    label?: string;
    title?: string;
    content?: string;
    color?: string;
    module_key: string;
    created_at: string;
}

interface TaggedVerse {
    book_osis_id: string;
    book_name: string;
    chapter_number: number;
    verse_number: number;
    reference: string;
    text: string;
    note?: string | null;
}

interface Props {
    tag: Tag;
    bookmarks: AnnotationItem[];
    notes: AnnotationItem[];
    highlights: AnnotationItem[];
}

const CSRF = () => document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';

export default function TagShow({ tag, bookmarks, notes, highlights }: Props) {
    const [taggedVerses, setTaggedVerses] = useState<TaggedVerse[]>([]);
    const [bookStats, setBookStats] = useState<Record<string, number>>({});
    const [matrix, setMatrix] = useState<MatrixData | null>(null);
    const [intro, setIntro] = useState('');
    const [conclusion, setConclusion] = useState('');
    const [savingNote, setSavingNote] = useState(false);
    const [savedMsg, setSavedMsg] = useState<string | null>(null);

    useEffect(() => {
        fetch(`/api/v1/verse-lists/tags?tag_ids=${encodeURIComponent(tag.id)}&module=KJV`, {
            headers: { Accept: 'application/json' },
            credentials: 'same-origin',
        })
            .then(r => (r.ok ? r.json() : null))
            .then(j => {
                if (!j?.data) return;
                setTaggedVerses(j.data.verses ?? []);
                setBookStats(j.data.book_stats ?? {});
                if (j.data.tag_note) {
                    setIntro(j.data.tag_note.introduction ?? '');
                    setConclusion(j.data.tag_note.conclusion ?? '');
                }
            })
            .catch(() => {});

        fetch(`/api/v1/tags/distribution-matrix?tag_ids=${encodeURIComponent(tag.id)}`, {
            headers: { Accept: 'application/json' },
            credentials: 'same-origin',
        })
            .then(r => (r.ok ? r.json() : null))
            .then(j => j?.data && setMatrix(j.data))
            .catch(() => {});
    }, [tag.id]);

    const saveTagNote = async () => {
        setSavingNote(true);
        try {
            const res = await fetch(`/api/v1/tags/${encodeURIComponent(tag.id)}/note`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': CSRF() },
                credentials: 'same-origin',
                body: JSON.stringify({ introduction: intro, conclusion }),
            });
            if (res.ok) {
                setSavedMsg('Tag introduction & conclusion saved.');
                setTimeout(() => setSavedMsg(null), 2000);
            }
        } finally {
            setSavingNote(false);
        }
    };

    return (
        <AppLayout title={`Tag: ${tag.name}`}>
            <div className="mx-auto max-w-4xl px-4 py-8 sm:px-6">
                <div className="flex items-center justify-between mb-4">
                    <Link href="/tags" className="text-sm text-indigo-600 dark:text-indigo-400 hover:underline">
                        ← All Tags
                    </Link>
                    <div className="flex gap-2">
                        <a
                            href={`/api/v1/export/docx/tagged-verses?tag_ids=${encodeURIComponent(tag.id)}&include_notes=0`}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 px-3 py-1.5 text-xs font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800"
                        >
                            Export Verses (.docx)
                        </a>
                        <a
                            href={`/api/v1/export/docx/tagged-verses?tag_ids=${encodeURIComponent(tag.id)}&include_notes=1`}
                            className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500"
                        >
                            Export w/ Notes (.docx)
                        </a>
                    </div>
                </div>

                <div className="mb-6">
                    <h1 className="text-2xl font-bold text-gray-900 dark:text-white mb-2">{tag.name}</h1>
                    {tag.description && <p className="text-gray-500 dark:text-gray-400">{tag.description}</p>}
                    <div className="mt-3 flex flex-wrap gap-4 text-sm text-gray-500">
                        <span>🏷️ {taggedVerses.length} tagged verses</span>
                        <span>📑 {tag.bookmarks_count} bookmarks</span>
                        <span>📝 {tag.notes_count} notes</span>
                        <span>🖍️ {tag.highlights_count} highlights</span>
                    </div>
                </div>

                {/* Ezra Tag Introduction Note */}
                <div className="mb-6 rounded-xl border border-indigo-200 dark:border-indigo-900 bg-indigo-50/30 dark:bg-indigo-950/20 p-4 space-y-2">
                    <div className="flex items-center justify-between">
                        <label className="text-xs font-bold uppercase tracking-wide text-indigo-700 dark:text-indigo-300">
                            Tag Introduction (Markdown)
                        </label>
                        {savedMsg && <span className="text-xs text-emerald-600">{savedMsg}</span>}
                    </div>
                    <textarea
                        rows={3}
                        value={intro}
                        onChange={e => setIntro(e.target.value)}
                        placeholder="Add an introduction for this topical study..."
                        className="w-full rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-2 text-sm"
                    />
                </div>

                {/* Ezra Book Distribution Chart & 2D Tag Matrix */}
                <BookDistributionBarChart bookStats={bookStats} title={`Books Tagged "${tag.name}"`} />
                <TagDistributionMatrix matrix={matrix} />

                {/* Directly Tagged Bible Verses */}
                {taggedVerses.length > 0 && (
                    <Section title={`Tagged Verses (${taggedVerses.length})`}>
                        {taggedVerses.map(v => (
                            <div
                                key={`${v.book_osis_id}-${v.chapter_number}-${v.verse_number}`}
                                className="rounded-lg border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 px-4 py-3"
                            >
                                <Link
                                    href={`/read/KJV/${v.book_osis_id}/${v.chapter_number}?verse=${v.verse_number}`}
                                    className="text-sm font-semibold text-indigo-600 dark:text-indigo-400 hover:underline"
                                >
                                    {v.reference}
                                </Link>
                                <p className="mt-1 text-sm text-gray-800 dark:text-gray-200 leading-relaxed">{v.text}</p>
                                {v.note && (
                                    <p className="mt-1.5 rounded bg-amber-50 dark:bg-amber-950/30 px-2.5 py-1.5 text-xs text-amber-900 dark:text-amber-200">
                                        {v.note}
                                    </p>
                                )}
                            </div>
                        ))}
                    </Section>
                )}

                {/* Bookmarks */}
                {bookmarks.length > 0 && (
                    <Section title="Bookmarks">
                        {bookmarks.map(b => (
                            <ItemCard
                                key={b.id}
                                reference={`${b.book_osis_id} ${b.chapter_number}:${b.verse_start}`}
                                title={b.label}
                                module={b.module_key}
                            />
                        ))}
                    </Section>
                )}

                {/* Notes */}
                {notes.length > 0 && (
                    <Section title="Notes">
                        {notes.map(n => (
                            <ItemCard
                                key={n.id}
                                reference={`${n.book_osis_id} ${n.chapter_number}:${n.verse_start}`}
                                title={n.title}
                                subtitle={n.content?.substring(0, 100)}
                                module={n.module_key}
                            />
                        ))}
                    </Section>
                )}

                {/* Highlights */}
                {highlights.length > 0 && (
                    <Section title="Highlights">
                        {highlights.map(h => (
                            <ItemCard
                                key={h.id}
                                reference={`${h.book_osis_id} ${h.chapter_number}:${h.verse_number}`}
                                module={h.module_key}
                                color={h.color}
                            />
                        ))}
                    </Section>
                )}

                {/* Ezra Tag Conclusion Note */}
                <div className="mt-6 rounded-xl border border-indigo-200 dark:border-indigo-900 bg-indigo-50/30 dark:bg-indigo-950/20 p-4 space-y-2">
                    <label className="text-xs font-bold uppercase tracking-wide text-indigo-700 dark:text-indigo-300">
                        Tag Conclusion (Markdown)
                    </label>
                    <textarea
                        rows={3}
                        value={conclusion}
                        onChange={e => setConclusion(e.target.value)}
                        placeholder="Summarize conclusions and applications..."
                        className="w-full rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-2 text-sm"
                    />
                    <div className="flex justify-end">
                        <button
                            type="button"
                            disabled={savingNote}
                            onClick={saveTagNote}
                            className="rounded-lg bg-indigo-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
                        >
                            {savingNote ? 'Saving...' : 'Save Intro & Conclusion'}
                        </button>
                    </div>
                </div>
            </div>
        </AppLayout>
    );
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
    return (
        <div className="mb-8">
            <h2 className="text-lg font-semibold text-gray-900 dark:text-white mb-3">{title}</h2>
            <div className="space-y-2">{children}</div>
        </div>
    );
}

function ItemCard({ reference, title, subtitle, module, color }: {
    reference: string;
    title?: string | null;
    subtitle?: string | null;
    module: string;
    color?: string | null;
}) {
    const COLORS: Record<string, string> = {
        yellow: 'border-l-yellow-400',
        green: 'border-l-green-400',
        blue: 'border-l-blue-400',
        pink: 'border-l-pink-400',
        purple: 'border-l-purple-400',
        orange: 'border-l-orange-400',
    };

    return (
        <div className={`rounded-lg border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 px-4 py-3 ${color ? `border-l-4 ${COLORS[color] || ''}` : ''}`}>
            <div className="flex items-center justify-between">
                <div>
                    <span className="text-sm font-semibold text-indigo-600 dark:text-indigo-400">{reference}</span>
                    {title && <span className="ml-2 text-sm text-gray-700 dark:text-gray-300">{title}</span>}
                </div>
                <span className="text-xs text-gray-400 font-mono">{module}</span>
            </div>
            {subtitle && <p className="text-xs text-gray-500 mt-1 truncate">{subtitle}</p>}
        </div>
    );
}
