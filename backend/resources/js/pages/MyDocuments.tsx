import { useEffect, useState } from 'react';
import AppLayout from '@/layouts/AppLayout';

interface DocPage {
    id: string;
    title: string;
    content: string;
}

interface UserDoc {
    id: string;
    slug: string;
    title: string;
    description: string | null;
    format: 'markdown' | 'html' | 'osis';
    pages_json: DocPage[] | null;
}

export default function MyDocuments() {
    const [docs, setDocs] = useState<UserDoc[]>([]);
    const [selectedDoc, setSelectedDoc] = useState<UserDoc | null>(null);
    const [newTitle, setNewTitle] = useState('');
    const [newFormat, setNewFormat] = useState<'markdown' | 'html' | 'osis'>('markdown');
    const [pageTitle, setPageTitle] = useState('');
    const [pageBody, setPageBody] = useState('');
    const [status, setStatus] = useState<string | null>(null);

    const csrf = () => document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';

    const loadDocs = async () => {
        const resp = await fetch('/api/v1/my-documents', { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
        if (resp.ok) {
            const payload = await resp.json();
            setDocs(payload.data || []);
        }
    };

    useEffect(() => {
        loadDocs();
    }, []);

    const createDoc = async () => {
        if (!newTitle.trim()) return;
        const resp = await fetch('/api/v1/my-documents', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': csrf() },
            credentials: 'same-origin',
            body: JSON.stringify({
                title: newTitle.trim(),
                format: newFormat,
                pages_json: [{ id: 'p1', title: 'Introduction', content: '' }],
            }),
        });
        if (resp.ok) {
            const payload = await resp.json();
            setNewTitle('');
            await loadDocs();
            setSelectedDoc(payload.data);
            setStatus('Document created.');
        }
    };

    const addPage = async () => {
        if (!selectedDoc || !pageTitle.trim()) return;
        const updatedPages = [
            ...(selectedDoc.pages_json || []),
            { id: `p_${Date.now()}`, title: pageTitle.trim(), content: pageBody },
        ];
        const resp = await fetch(`/api/v1/my-documents/${selectedDoc.id}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': csrf() },
            credentials: 'same-origin',
            body: JSON.stringify({ pages_json: updatedPages }),
        });
        if (resp.ok) {
            const payload = await resp.json();
            setSelectedDoc(payload.data);
            setPageTitle('');
            setPageBody('');
            await loadDocs();
            setStatus('Page saved.');
        }
    };

    return (
        <AppLayout title="My Documents">
            <div className="max-w-6xl mx-auto px-4 py-8 space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white">My Documents</h1>
                        <p className="text-sm text-gray-500 dark:text-gray-400">
                            Author custom multi-page study books, sermon series, and notes in Markdown, HTML, or OSIS.
                        </p>
                    </div>
                    {status && <span className="text-xs font-semibold text-indigo-600 dark:text-indigo-400">{status}</span>}
                </div>

                <div className="flex flex-wrap gap-2">
                    <input
                        value={newTitle}
                        onChange={(e) => setNewTitle(e.target.value)}
                        placeholder="New custom document title..."
                        className="flex-1 min-w-[220px] rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-2 text-sm"
                    />
                    <select
                        value={newFormat}
                        onChange={(e) => setNewFormat(e.target.value as 'markdown' | 'html' | 'osis')}
                        className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-2 text-sm"
                    >
                        <option value="markdown">Markdown</option>
                        <option value="html">HTML</option>
                        <option value="osis">OSIS XML</option>
                    </select>
                    <button
                        type="button"
                        onClick={createDoc}
                        className="rounded-lg bg-indigo-600 text-white px-4 py-2 text-sm font-semibold hover:bg-indigo-500"
                    >
                        + Create Book
                    </button>
                </div>

                <div className="grid grid-cols-1 md:grid-cols-12 gap-6">
                    <aside className="md:col-span-4 space-y-2">
                        {docs.map((doc) => (
                            <button
                                key={doc.id}
                                type="button"
                                onClick={() => setSelectedDoc(doc)}
                                className={`w-full text-left rounded-xl border p-3 ${
                                    selectedDoc?.id === doc.id
                                        ? 'border-indigo-500 bg-indigo-50 dark:bg-indigo-950/30'
                                        : 'border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900'
                                }`}
                            >
                                <p className="font-semibold text-gray-900 dark:text-white">{doc.title}</p>
                                <p className="text-xs text-gray-500">
                                    {doc.format.toUpperCase()} · {(doc.pages_json || []).length} page(s)
                                </p>
                            </button>
                        ))}
                        {docs.length === 0 && (
                            <p className="text-sm text-gray-400">No custom documents yet. Create one above!</p>
                        )}
                    </aside>

                    <main className="md:col-span-8 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-5 space-y-4">
                        {selectedDoc ? (
                            <>
                                <h2 className="text-xl font-bold text-gray-900 dark:text-white">{selectedDoc.title}</h2>
                                <div className="space-y-3">
                                    {(selectedDoc.pages_json || []).map((p) => (
                                        <div key={p.id} className="rounded-lg border border-gray-100 dark:border-gray-800 p-3">
                                            <h3 className="font-semibold text-indigo-600 dark:text-indigo-400">{p.title}</h3>
                                            <p className="text-sm text-gray-700 dark:text-gray-300 whitespace-pre-line mt-1">
                                                {p.content || '(empty page)'}
                                            </p>
                                        </div>
                                    ))}
                                </div>
                                <div className="border-t border-gray-200 dark:border-gray-800 pt-4 space-y-2">
                                    <h4 className="text-xs font-bold uppercase text-gray-500">Add New Page</h4>
                                    <input
                                        value={pageTitle}
                                        onChange={(e) => setPageTitle(e.target.value)}
                                        placeholder="Page title (e.g. Chapter 1: Grace)"
                                        className="w-full rounded-lg border border-gray-300 dark:border-gray-700 bg-transparent px-3 py-1.5 text-sm"
                                    />
                                    <textarea
                                        value={pageBody}
                                        onChange={(e) => setPageBody(e.target.value)}
                                        rows={4}
                                        placeholder="Write content with Bible references like John 3:16..."
                                        className="w-full rounded-lg border border-gray-300 dark:border-gray-700 bg-transparent px-3 py-1.5 text-sm font-mono"
                                    />
                                    <button
                                        type="button"
                                        onClick={addPage}
                                        className="rounded-lg bg-indigo-600 text-white px-4 py-1.5 text-xs font-semibold"
                                    >
                                        Add Page
                                    </button>
                                </div>
                            </>
                        ) : (
                            <p className="text-center text-gray-400 py-12">Select a document to view or add pages.</p>
                        )}
                    </main>
                </div>
            </div>
        </AppLayout>
    );
}
