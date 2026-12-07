import { PropsWithChildren, useState, useEffect } from 'react';
import { Head, Link, usePage } from '@inertiajs/react';
import type { PageProps } from '@/types';
import BottomNav from '@/components/BottomNav';
import FlashMessage from '@/components/FlashMessage';
import InstallPrompt from '@/components/InstallPrompt';
import ThemeToggle from '@/components/ThemeToggle';
import { ScreenReaderAnnouncer, SkipToContent } from '@/components/Accessibility';
import { I18nProvider, useTranslation } from '@/utils/i18n';
import LanguageSelector from '@/components/LanguageSelector';
import NotificationCenter from '@/components/NotificationCenter';
import ShortcutsModal from '@/components/ShortcutsModal';
import { useKeyboardShortcuts } from '@/hooks/useKeyboardShortcuts';
import { useFocusTrap } from '@/hooks/useAccessibility';

interface LayoutProps {
    title?: string;
}

export default function AppLayout({ title, children }: PropsWithChildren<LayoutProps>) {
    return (
        <I18nProvider>
            <AppLayoutInner title={title}>{children}</AppLayoutInner>
        </I18nProvider>
    );
}

function AppLayoutInner({ title, children }: PropsWithChildren<LayoutProps>) {
    const { auth, flash } = usePage<PageProps>().props;
    const { t, dir } = useTranslation();
    const [sidebarOpen, setSidebarOpen] = useState(false);
    const [notificationsOpen, setNotificationsOpen] = useState(false);
    useKeyboardShortcuts();
    const sidebarRef = useFocusTrap<HTMLDivElement>(sidebarOpen);

    // Close sidebar on Escape
    useEffect(() => {
        if (!sidebarOpen) return;
        const handler = (e: KeyboardEvent) => { if (e.key === 'Escape') setSidebarOpen(false); };
        window.addEventListener('keydown', handler);
        return () => window.removeEventListener('keydown', handler);
    }, [sidebarOpen]);

    return (
        <>
            <Head title={title} />
            <SkipToContent />
            <ScreenReaderAnnouncer />
            <ShortcutsModal />

            <div className="min-h-full bg-[#FAF8F3] dark:bg-[#0E1113] text-[#1C1917] dark:text-[#ECE8DF]">
                {/* Header */}
                <header className="sticky top-0 z-40 bg-[#FAF8F3]/85 dark:bg-[#111417]/85 backdrop-blur-xl border-b border-stone-200/80 dark:border-stone-800/80" role="banner">
                    <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
                        <div className="flex h-14 items-center justify-between">
                            {/* Left: Logo + Nav */}
                            <div className="flex items-center gap-6">
                                <button
                                    type="button"
                                    aria-label={sidebarOpen ? 'Close navigation menu' : 'Open navigation menu'}
                                    aria-expanded={sidebarOpen}
                                    className="lg:hidden -m-2 p-2 min-w-[44px] min-h-[44px] text-stone-600 dark:text-stone-300"
                                    onClick={() => setSidebarOpen(!sidebarOpen)}
                                >
                                    <svg className="h-6 w-6" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                        <path strokeLinecap="round" strokeLinejoin="round" d="M3.75 6.75h16.5M3.75 12h16.5m-16.5 5.25h16.5" />
                                    </svg>
                                </button>

                                <Link href="/" className="flex items-center gap-2.5 group">
                                    <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-gradient-to-br from-[#14532D] to-[#1D6B3C] text-amber-200 shadow-sm ring-1 ring-emerald-900/20">
                                        <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" strokeWidth={1.8} stroke="currentColor">
                                            <path strokeLinecap="round" strokeLinejoin="round" d="M12 6.042A8.967 8.967 0 0 0 6 3.75c-1.052 0-2.062.18-3 .512v14.25A8.987 8.987 0 0 1 6 18c2.305 0 4.408.867 6 2.292m0-14.25a8.966 8.966 0 0 1 6-2.292c1.052 0 2.062.18 3 .512v14.25A8.987 8.987 0 0 0 18 18a8.967 8.967 0 0 0-6 2.292m0-14.25v14.25" />
                                        </svg>
                                    </span>
                                    <span className="font-serif font-bold text-xl tracking-tight text-[#14532D] dark:text-emerald-300">
                                        HisWord
                                    </span>
                                </Link>

                                <nav className="hidden lg:flex items-center gap-1" aria-label="Main navigation">
                                    <NavLink href="/" active={route().current('home')}>{t('nav.home')}</NavLink>
                                    <NavLink href="/read" active={route().current('reader')}>{t('nav.read')}</NavLink>
                                    <NavLink href="/search" active={route().current('search')}>{t('nav.search')}</NavLink>
                                    <NavLink href="/modules" active={route().current('modules')}>Modules</NavLink>
                                    <NavLink href="/bookmarks" active={route().current('bookmarks')}>{t('nav.bookmarks')}</NavLink>
                                    <NavLink href="/notes" active={route().current('notes')}>{t('nav.notes')}</NavLink>
                                    <NavLink href="/plans" active={route().current('plans')}>{t('nav.plans')}</NavLink>
                                    <NavLink href="/books" active={route().current('books') || route().current('books.show')}>Books</NavLink>
                                    <NavLink href="/songs" active={route().current('songs') || route().current('songs.show')}>Songs</NavLink>
                                </nav>
                            </div>

                            {/* Right: Theme + User */}
                            <div className="flex items-center gap-3">
                                <LanguageSelector compact />
                                <ThemeToggle />
                                {auth.user && (
                                    <>
                                        <button
                                            type="button"
                                            onClick={() => setNotificationsOpen((open) => !open)}
                                            className="rounded-lg p-2 text-gray-500 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors"
                                            aria-label="Notifications"
                                        >
                                            <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                                <path strokeLinecap="round" strokeLinejoin="round" d="M14.857 17.082a23.848 23.848 0 0 0 5.454-1.31A8.967 8.967 0 0 1 18 9.75V9A6 6 0 0 0 6 9v.75a8.967 8.967 0 0 1-2.312 6.022c1.733.64 3.56 1.085 5.455 1.31m5.714 0a24.255 24.255 0 0 1-5.714 0m5.714 0a3 3 0 1 1-5.714 0" />
                                            </svg>
                                        </button>
                                        <NotificationCenter
                                            isOpen={notificationsOpen}
                                            onClose={() => setNotificationsOpen(false)}
                                        />
                                    </>
                                )}

                                {auth.user ? (
                                    <div className="flex items-center gap-2">
                                        <span className="text-sm text-gray-600 dark:text-gray-400 hidden sm:block">
                                            {auth.user.name}
                                        </span>
                                        <Link
                                            href="/profile"
                                            className="rounded-full bg-emerald-100 dark:bg-emerald-950 p-1.5 text-emerald-800 dark:text-emerald-300 hover:bg-emerald-200 dark:hover:bg-emerald-900 transition-colors"
                                        >
                                            <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                                <path strokeLinecap="round" strokeLinejoin="round" d="M15.75 6a3.75 3.75 0 1 1-7.5 0 3.75 3.75 0 0 1 7.5 0ZM4.501 20.118a7.5 7.5 0 0 1 14.998 0" />
                                            </svg>
                                        </Link>
                                        <Link
                                            href="/logout"
                                            method="post"
                                            as="button"
                                            className="text-sm text-red-600 dark:text-red-400 hover:text-red-700 transition-colors"
                                        >
                                            {t('auth.logout')}
                                        </Link>
                                    </div>
                                ) : (
                                    <div className="flex items-center gap-2">
                                        <Link
                                            href="/login"
                                            className="text-sm font-medium text-stone-600 dark:text-stone-300 hover:text-[#14532D] dark:hover:text-emerald-300 transition-colors"
                                        >
                                            {t('auth.login')}
                                        </Link>
                                        <Link
                                            href="/register"
                                            className="rounded-full bg-[#14532D] px-3.5 py-1.5 text-sm font-medium text-[#FAF8F3] hover:bg-[#1D6B3C] transition-colors shadow-sm"
                                        >
                                            {t('auth.register')}
                                        </Link>
                                    </div>
                                )}
                            </div>
                        </div>
                    </div>
                </header>

                {/* Mobile sidebar */}
                {sidebarOpen && (
                    <div className="fixed inset-0 z-50 lg:hidden" role="dialog" aria-modal="true" aria-label="Navigation menu">
                        <div className="fixed inset-0 bg-black/30" onClick={() => setSidebarOpen(false)} aria-hidden="true" />
                        <div ref={sidebarRef} className="fixed inset-y-0 left-0 w-64 bg-[#FAF8F3] dark:bg-[#14171A] p-6 shadow-xl border-r border-stone-200 dark:border-stone-800">
                            <div className="flex items-center justify-between mb-8">
                                <span className="font-serif font-bold text-xl text-[#14532D] dark:text-emerald-300">
                                    HisWord
                                </span>
                                <button onClick={() => setSidebarOpen(false)} className="text-gray-500">
                                    <svg className="h-6 w-6" fill="none" viewBox="0 0 24 24" strokeWidth={1.5} stroke="currentColor">
                                        <path strokeLinecap="round" strokeLinejoin="round" d="M6 18 18 6M6 6l12 12" />
                                    </svg>
                                </button>
                            </div>
                            <nav className="flex flex-col gap-1" aria-label="Mobile navigation">
                                <MobileNavLink href="/" onClick={() => setSidebarOpen(false)}>{t('nav.home')}</MobileNavLink>
                                <MobileNavLink href="/read" onClick={() => setSidebarOpen(false)}>{t('nav.read')}</MobileNavLink>
                                <MobileNavLink href="/search" onClick={() => setSidebarOpen(false)}>{t('nav.search')}</MobileNavLink>
                                <MobileNavLink href="/modules" onClick={() => setSidebarOpen(false)}>Modules</MobileNavLink>
                                <MobileNavLink href="/bookmarks" onClick={() => setSidebarOpen(false)}>{t('nav.bookmarks')}</MobileNavLink>
                                <MobileNavLink href="/notes" onClick={() => setSidebarOpen(false)}>{t('nav.notes')}</MobileNavLink>
                                <MobileNavLink href="/plans" onClick={() => setSidebarOpen(false)}>{t('nav.plans')}</MobileNavLink>
                                <MobileNavLink href="/settings" onClick={() => setSidebarOpen(false)}>{t('nav.settings')}</MobileNavLink>
                            </nav>
                        </div>
                    </div>
                )}

                {/* Flash Messages */}
                <FlashMessage flash={flash} />

                {/* Main content */}
                <main id="main-content" className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 py-6">
                    {children}
                </main>

                {/* PWA Install Prompt */}
                <InstallPrompt />

                {/* Mobile Bottom Navigation */}
                <BottomNav />
            </div>
        </>
    );
}

function NavLink({ href, active, children }: { href: string; active?: boolean; children: React.ReactNode }) {
    return (
        <Link
            href={href}
            aria-current={active ? 'page' : undefined}
            className={`
                rounded-full px-3 py-1.5 text-sm font-medium transition-colors
                focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-600 focus-visible:ring-offset-2
                ${active
                    ? 'bg-emerald-900/10 dark:bg-emerald-400/15 text-[#14532D] dark:text-emerald-300 font-semibold'
                    : 'text-stone-600 dark:text-stone-400 hover:bg-stone-200/60 dark:hover:bg-stone-800/70 hover:text-stone-900 dark:hover:text-stone-100'
                }
            `}
        >
            {children}
        </Link>
    );
}

function MobileNavLink({ href, onClick, children }: { href: string; onClick: () => void; children: React.ReactNode }) {
    return (
        <Link
            href={href}
            onClick={onClick}
            className="rounded-lg px-3 py-2 text-sm font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors"
        >
            {children}
        </Link>
    );
}
