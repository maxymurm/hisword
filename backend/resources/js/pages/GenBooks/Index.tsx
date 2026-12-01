import AppLayout from '@/layouts/AppLayout';
import { Link } from '@inertiajs/react';

interface GenBookModule {
    key: string;
    name: string;
    description: string | null;
    language: string | null;
}

interface Props {
    books: GenBookModule[];
}

export default function GenBooksIndex({ books }: Props) {
    return (
        <AppLayout title="General Books">
            <div className="max-w-3xl mx-auto px-4 py-8">
                <h1 className="text-2xl font-bold text-gray-900 dark:text-white mb-2">General Books</h1>
                <p className="text-gray-500 dark:text-gray-400 mb-8">
                    Christian classics, confessions, catechisms, and study books from installed SWORD GenBook modules.
                </p>

                {books.length === 0 ? (
                    <div className="text-center py-16">
                        <div className="text-4xl mb-4">📚</div>
                        <p className="text-gray-500 dark:text-gray-400 mb-4">No General Book modules installed yet.</p>
                        <Link href="/modules?type=genbook" className="text-indigo-600 dark:text-indigo-400 hover:underline">
                            Browse General Book modules &rarr;
                        </Link>
                    </div>
                ) : (
                    <div className="grid gap-4">
                        {books.map((book) => (
                            <Link
                                key={book.key}
                                href={`/books/${book.key}`}
                                className="block p-5 rounded-xl bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 hover:border-indigo-500 transition"
                            >
                                <div className="flex items-start gap-4">
                                    <div className="w-12 h-12 rounded-lg bg-amber-100 dark:bg-amber-900/40 flex items-center justify-center text-2xl">
                                        📚
                                    </div>
                                    <div className="flex-1">
                                        <h3 className="font-semibold text-gray-900 dark:text-white">{book.name}</h3>
                                        {book.description && (
                                            <p className="text-sm text-gray-500 dark:text-gray-400 mt-1 line-clamp-2">{book.description}</p>
                                        )}
                                        <div className="flex items-center gap-2 mt-2">
                                            <span className="text-xs font-medium text-indigo-600 dark:text-indigo-400">{book.key}</span>
                                            {book.language && (
                                                <span className="text-xs text-gray-400">{book.language}</span>
                                            )}
                                        </div>
                                    </div>
                                    <span className="text-gray-400">&rarr;</span>
                                </div>
                            </Link>
                        ))}
                    </div>
                )}
            </div>
        </AppLayout>
    );
}
