import { useState, useMemo } from 'react';
import AppLayout from '@/layouts/AppLayout';
import { Link, router } from '@inertiajs/react';

interface TreeNode {
    label: string;
    key: string;
    hasEntry: boolean;
    children: TreeNode[];
}

interface Props {
    module: {
        key: string;
        name: string;
        description: string | null;
        language: string | null;
    };
    keys: string[];
    tree: TreeNode[];
    selectedKey: string;
    entryHtml: string | null;
}

export default function GenBooksShow({ module, keys, tree, selectedKey, entryHtml }: Props) {
    const [filter, setFilter] = useState('');
    const [collapsed, setCollapsed] = useState<Set<string>>(new Set());

    const currentIdx = useMemo(() => keys.indexOf(selectedKey), [keys, selectedKey]);
    const prevKey = currentIdx > 0 ? keys[currentIdx - 1] : null;
    const nextKey = currentIdx >= 0 && currentIdx < keys.length - 1 ? keys[currentIdx + 1] : null;

    const selectKey = (key: string) => {
        router.get(`/books/${module.key}`, { key }, { preserveScroll: false, preserveState: true });
    };

    const toggleCollapse = (nodeKey: string) => {
        setCollapsed((prev) => {
            const next = new Set(prev);
            if (next.has(nodeKey)) next.delete(nodeKey);
            else next.add(nodeKey);
            return next;
        });
    };

    const filteredKeys = useMemo(() => {
        const q = filter.trim().toLowerCase();
        if (!q) return null;
        return keys.filter((k) => k.toLowerCase().includes(q));
    }, [filter, keys]);

    const renderTree = (nodes: TreeNode[], depth = 0) => (
        <ul className={depth > 0 ? 'ml-3 border-l border-gray-200 dark:border-gray-700 pl-2 space-y-0.5' : 'space-y-0.5'}>
            {nodes.map((node) => {
                const hasChildren = node.children.length > 0;
                const isCollapsed = collapsed.has(node.key);
                const isSelected = node.key === selectedKey;

                return (
                    <li key={node.key}>
                        <div className="flex items-center gap-1">
                            {hasChildren ? (
                                <button
                                    type="button"
                                    onClick={() => toggleCollapse(node.key)}
                                    className="w-5 h-5 flex items-center justify-center text-xs text-gray-400 hover:text-gray-600 dark:hover:text-gray-200"
                                    aria-label={isCollapsed ? 'Expand' : 'Collapse'}
                                >
                                    {isCollapsed ? '▸' : '▾'}
                                </button>
                            ) : (
                                <span className="w-5" />
                            )}
                            <button
                                type="button"
                                onClick={() => selectKey(node.key)}
                                className={`flex-1 text-left px-2 py-1.5 rounded-lg text-sm truncate transition-colors ${
                                    isSelected
                                        ? 'bg-indigo-100 dark:bg-indigo-900/40 text-indigo-700 dark:text-indigo-300 font-medium'
                                        : 'text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800'
                                }`}
                                title={node.label}
                            >
                                {node.label}
                            </button>
                        </div>
                        {hasChildren && !isCollapsed && renderTree(node.children, depth + 1)}
                    </li>
                );
            })}
        </ul>
    );

    return (
        <AppLayout title={module.name}>
            <div className="max-w-6xl mx-auto px-4 py-6">
                <div className="flex items-center justify-between mb-6">
                    <div>
                        <Link href="/books" className="text-xs font-medium text-indigo-600 dark:text-indigo-400 hover:underline">
                            &larr; All General Books
                        </Link>
                        <h1 className="text-2xl font-bold text-gray-900 dark:text-white mt-1">{module.name}</h1>
                        {module.description && (
                            <p className="text-sm text-gray-500 dark:text-gray-400 mt-0.5">{module.description}</p>
                        )}
                    </div>
                </div>

                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
                    {/* Collapsible Table of Contents */}
                    <aside className="lg:col-span-4 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-4 max-h-[75vh] flex flex-col">
                        <h2 className="text-xs font-semibold uppercase tracking-wider text-gray-500 dark:text-gray-400 mb-3">
                            Table of Contents ({keys.length})
                        </h2>
                        <input
                            type="text"
                            value={filter}
                            onChange={(e) => setFilter(e.target.value)}
                            placeholder="Filter sections..."
                            className="mb-3 w-full rounded-lg border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 px-3 py-1.5 text-sm text-gray-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
                        />
                        <div className="flex-1 overflow-y-auto pr-1">
                            {filteredKeys ? (
                                <ul className="space-y-1">
                                    {filteredKeys.map((k) => (
                                        <li key={k}>
                                            <button
                                                type="button"
                                                onClick={() => selectKey(k)}
                                                className={`w-full text-left px-2.5 py-1.5 rounded-lg text-sm transition-colors ${
                                                    k === selectedKey
                                                        ? 'bg-indigo-100 dark:bg-indigo-900/40 text-indigo-700 dark:text-indigo-300 font-medium'
                                                        : 'text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800'
                                                }`}
                                            >
                                                {k.replace(/^\//, '').replace(/\//g, ' › ')}
                                            </button>
                                        </li>
                                    ))}
                                </ul>
                            ) : tree.length > 0 ? (
                                renderTree(tree)
                            ) : (
                                <p className="text-sm text-gray-400 py-4 text-center">No table of contents entries found.</p>
                            )}
                        </div>
                    </aside>

                    {/* Reader Pane */}
                    <main className="lg:col-span-8 rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-6 flex flex-col justify-between min-h-[60vh]">
                        <div>
                            {selectedKey && (
                                <div className="mb-4 pb-3 border-b border-gray-100 dark:border-gray-800">
                                    <p className="text-xs text-gray-400">
                                        {selectedKey.replace(/^\//, '').replace(/\//g, ' › ')}
                                    </p>
                                    <h2 className="text-xl font-semibold text-gray-900 dark:text-white mt-1">
                                        {selectedKey.split('/').filter(Boolean).pop() || selectedKey}
                                    </h2>
                                </div>
                            )}

                            {entryHtml ? (
                                <div
                                    className="prose prose-gray dark:prose-invert max-w-none leading-relaxed"
                                    dangerouslySetInnerHTML={{ __html: entryHtml }}
                                />
                            ) : (
                                <p className="text-sm text-gray-500 dark:text-gray-400 py-12 text-center">
                                    Select a section from the table of contents to read.
                                </p>
                            )}
                        </div>

                        {(prevKey || nextKey) && (
                            <div className="mt-8 pt-4 border-t border-gray-100 dark:border-gray-800 flex items-center justify-between gap-4">
                                {prevKey ? (
                                    <button
                                        type="button"
                                        onClick={() => selectKey(prevKey)}
                                        className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline truncate"
                                    >
                                        &larr; {prevKey.split('/').filter(Boolean).pop()}
                                    </button>
                                ) : <span />}
                                {nextKey ? (
                                    <button
                                        type="button"
                                        onClick={() => selectKey(nextKey)}
                                        className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline truncate"
                                    >
                                        {nextKey.split('/').filter(Boolean).pop()} &rarr;
                                    </button>
                                ) : <span />}
                            </div>
                        )}
                    </main>
                </div>
            </div>
        </AppLayout>
    );
}
