import { useState, useEffect } from 'react';
import { router } from '@inertiajs/react';
import AppLayout from '@/layouts/AppLayout';
import { useSync, SyncStatus } from '@/hooks/useSync';
import { isPushSupported, isSubscribed, subscribeToPush, unsubscribeFromPush } from '@/services/pushNotifications';

interface Props {
    user: { name: string; email: string } | null;
    appVersion: string;
    phpVersion: string;
    laravelVersion: string;
}

const READER_SETTING_KEYS = [
    'reader_font_size',
    'reader_paragraph_mode',
    'reader_show_strongs',
    'reader_show_morph',
    'reader_show_red_letter',
    'reader_show_footnotes',
    'reader_show_xrefs',
    'reader_show_headings',
    'reader_show_glosses',
    'reader_font_family',
    'reader_line_height',
    'reader_margins',
    'reader_strip_hvp',
    'reader_strip_cantillation',
    'reader_strip_greek_accents',
    'reader_show_commentary',
    'theme',
];

function applyDocumentTheme(mode: 'system' | 'light' | 'dark' | 'sepia') {
    const html = document.documentElement;
    html.classList.remove('dark', 'theme-sepia');
    if (mode === 'dark') {
        html.classList.add('dark');
    } else if (mode === 'sepia') {
        html.classList.add('theme-sepia');
    } else if (mode === 'system' && window.matchMedia('(prefers-color-scheme: dark)').matches) {
        html.classList.add('dark');
    }
}

export default function Settings({ user, appVersion, phpVersion, laravelVersion }: Props) {
    const { status: syncStatus, pendingCount, lastSync, syncNow } = useSync();

    // Aligned with Reader.tsx `reader_*` localStorage keys (with legacy `ps-*` fallback)
    const [fontSize, setFontSize] = useState(() =>
        parseInt(localStorage.getItem('reader_font_size') || localStorage.getItem('ps-font-size') || '18', 10)
    );
    const [paragraphMode, setParagraphMode] = useState(() =>
        localStorage.getItem('reader_paragraph_mode') === 'true' || localStorage.getItem('ps-view-mode') === 'paragraph'
    );
    const [fontFamily, setFontFamily] = useState(() =>
        localStorage.getItem('reader_font_family') || 'system'
    );
    const [lineHeight, setLineHeight] = useState(() =>
        parseFloat(localStorage.getItem('reader_line_height') || '1.8')
    );
    const [margins, setMargins] = useState(() =>
        parseInt(localStorage.getItem('reader_margins') || '16', 10)
    );

    // SWORD Display Toggles (aligned with Reader.tsx)
    const [showStrongs, setShowStrongs] = useState(() => localStorage.getItem('reader_show_strongs') !== 'false');
    const [showMorph, setShowMorph] = useState(() => localStorage.getItem('reader_show_morph') === 'true');
    const [showRedLetters, setShowRedLetters] = useState(() => localStorage.getItem('reader_show_red_letter') !== 'false');
    const [showFootnotes, setShowFootnotes] = useState(() => localStorage.getItem('reader_show_footnotes') !== 'false');
    const [showXrefs, setShowXrefs] = useState(() => localStorage.getItem('reader_show_xrefs') !== 'false');
    const [showHeadings, setShowHeadings] = useState(() => localStorage.getItem('reader_show_headings') !== 'false');
    const [showGlosses, setShowGlosses] = useState(() => localStorage.getItem('reader_show_glosses') === 'true');
    const [stripHvp, setStripHvp] = useState(() => localStorage.getItem('reader_strip_hvp') === 'true');
    const [stripCantillation, setStripCantillation] = useState(() => localStorage.getItem('reader_strip_cantillation') === 'true');
    const [stripGreekAccents, setStripGreekAccents] = useState(() => localStorage.getItem('reader_strip_greek_accents') === 'true');

    // Appearance & Language
    const [theme, setTheme] = useState<'system' | 'light' | 'dark' | 'sepia'>(() =>
        (localStorage.getItem('theme') as 'system' | 'light' | 'dark' | 'sepia') || 'system'
    );
    const [language, setLanguage] = useState(() => localStorage.getItem('locale') || 'en');
    const [cacheSize, setCacheSize] = useState<string>('Calculating...');
    const [pushEnabled, setPushEnabled] = useState(false);
    const [statusMessage, setStatusMessage] = useState<string | null>(null);
    const pushSupported = isPushSupported();

    useEffect(() => {
        if ('caches' in window) {
            caches.keys().then(async (names) => {
                let total = 0;
                for (const name of names) {
                    const cache = await caches.open(name);
                    const keys = await cache.keys();
                    total += keys.length;
                }
                setCacheSize(`${total} cached items`);
            }).catch(() => setCacheSize('Unknown'));
        } else {
            setCacheSize('Not available');
        }

        if (pushSupported) {
            isSubscribed().then(setPushEnabled);
        }
    }, [pushSupported]);

    const saveSetting = (key: string, value: string) => {
        localStorage.setItem(key, value);
        if (user) {
            const token = document.querySelector<HTMLMetaElement>('meta[name="csrf-token"]')?.content || '';
            fetch('/api/v1/settings', {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'X-CSRF-TOKEN': token },
                credentials: 'same-origin',
                body: JSON.stringify({ key, value }),
            }).catch(() => {});
        }
    };

    const clearCache = async () => {
        if ('caches' in window) {
            const names = await caches.keys();
            await Promise.all(names.map(name => caches.delete(name)));
            setCacheSize('0 cached items');
            setStatusMessage('Offline cache cleared.');
        }
    };

    const resetAllSettings = () => {
        READER_SETTING_KEYS.forEach(k => localStorage.removeItem(k));
        ['ps-font-size', 'ps-view-mode', 'ps-show-strongs', 'ps-red-letters', 'ps-theme', 'ps-language'].forEach(k =>
            localStorage.removeItem(k)
        );
        setFontSize(18);
        setParagraphMode(false);
        setFontFamily('system');
        setLineHeight(1.8);
        setMargins(16);
        setShowStrongs(true);
        setShowMorph(false);
        setShowRedLetters(true);
        setShowFootnotes(true);
        setShowXrefs(true);
        setShowHeadings(true);
        setShowGlosses(false);
        setStripHvp(false);
        setStripCantillation(false);
        setStripGreekAccents(false);
        setTheme('system');
        applyDocumentTheme('system');
        setStatusMessage('All reader and appearance settings reset to defaults.');
    };

    const handleLanguageChange = (newLang: string) => {
        setLanguage(newLang);
        saveSetting('locale', newLang);
        router.post('/locale', { lang: newLang }, { preserveScroll: true });
    };

    return (
        <AppLayout title="Settings">
            <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6">
                <div className="flex items-center justify-between mb-6">
                    <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Settings</h1>
                    <button
                        onClick={resetAllSettings}
                        className="rounded-lg border border-gray-300 dark:border-gray-700 px-3 py-1.5 text-xs font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors"
                    >
                        Reset Defaults
                    </button>
                </div>

                {statusMessage && (
                    <div className="mb-6 rounded-lg bg-indigo-50 dark:bg-indigo-950/40 border border-indigo-200 dark:border-indigo-800 px-4 py-2.5 text-sm text-indigo-700 dark:text-indigo-300">
                        {statusMessage}
                    </div>
                )}

                {/* Reader Typography */}
                <SettingsSection title="Reader Typography" icon="📖">
                    <SettingsRow label="Font Size" description={`${fontSize}px`}>
                        <input
                            type="range"
                            min={12}
                            max={32}
                            value={fontSize}
                            onChange={e => {
                                const v = parseInt(e.target.value, 10);
                                setFontSize(v);
                                saveSetting('reader_font_size', String(v));
                            }}
                            className="w-32 accent-indigo-600"
                        />
                    </SettingsRow>

                    <SettingsRow label="Font Family" description="Includes SIL Biblical Greek, Hebrew & Myanmar fonts">
                        <select
                            value={fontFamily}
                            onChange={e => {
                                setFontFamily(e.target.value);
                                saveSetting('reader_font_family', e.target.value);
                            }}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm"
                        >
                            <option value="system">System Sans</option>
                            <option value="serif">Serif (Georgia)</option>
                            <option value="gentium">Gentium Plus (Polytonic Greek)</option>
                            <option value="ezra">Ezra SIL (Biblical Hebrew)</option>
                            <option value="charis">Charis SIL (Serif Study)</option>
                            <option value="padauk">Padauk (Myanmar)</option>
                            <option value="mono">Monospace</option>
                        </select>
                    </SettingsRow>

                    <SettingsRow label="Line Height" description={`${lineHeight.toFixed(1)}×`}>
                        <input
                            type="range"
                            min={1.2}
                            max={2.6}
                            step={0.1}
                            value={lineHeight}
                            onChange={e => {
                                const v = parseFloat(e.target.value);
                                setLineHeight(v);
                                saveSetting('reader_line_height', String(v));
                            }}
                            className="w-32 accent-indigo-600"
                        />
                    </SettingsRow>

                    <SettingsRow label="Reading Margins" description={`${margins}px`}>
                        <input
                            type="range"
                            min={0}
                            max={64}
                            step={4}
                            value={margins}
                            onChange={e => {
                                const v = parseInt(e.target.value, 10);
                                setMargins(v);
                                saveSetting('reader_margins', String(v));
                            }}
                            className="w-32 accent-indigo-600"
                        />
                    </SettingsRow>

                    <SettingsRow label="View Mode">
                        <select
                            value={paragraphMode ? 'paragraph' : 'verse'}
                            onChange={e => {
                                const isPara = e.target.value === 'paragraph';
                                setParagraphMode(isPara);
                                saveSetting('reader_paragraph_mode', String(isPara));
                            }}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm"
                        >
                            <option value="verse">Verse-by-verse</option>
                            <option value="paragraph">Paragraph</option>
                        </select>
                    </SettingsRow>
                </SettingsSection>

                {/* SWORD Display Toggles */}
                <SettingsSection title="SWORD Text Display" icon="📜">
                    <SettingsRow label="Red Letters (Words of Christ)">
                        <Toggle checked={showRedLetters} onChange={v => { setShowRedLetters(v); saveSetting('reader_show_red_letter', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Strong's Numbers" description="Show clickable H/G lexical tags">
                        <Toggle checked={showStrongs} onChange={v => { setShowStrongs(v); saveSetting('reader_show_strongs', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Morphology Codes" description="Show Robinson / OSHM grammar tags">
                        <Toggle checked={showMorph} onChange={v => { setShowMorph(v); saveSetting('reader_show_morph', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Footnotes">
                        <Toggle checked={showFootnotes} onChange={v => { setShowFootnotes(v); saveSetting('reader_show_footnotes', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Cross-References">
                        <Toggle checked={showXrefs} onChange={v => { setShowXrefs(v); saveSetting('reader_show_xrefs', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Section Headings / Pericopes" description="Canonical Psalm titles are always preserved">
                        <Toggle checked={showHeadings} onChange={v => { setShowHeadings(v); saveSetting('reader_show_headings', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Glosses / Ruby Annotations">
                        <Toggle checked={showGlosses} onChange={v => { setShowGlosses(v); saveSetting('reader_show_glosses', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Hide Hebrew Vowel Points (Niqqud)">
                        <Toggle checked={stripHvp} onChange={v => { setStripHvp(v); saveSetting('reader_strip_hvp', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Hide Hebrew Cantillation Marks">
                        <Toggle checked={stripCantillation} onChange={v => { setStripCantillation(v); saveSetting('reader_strip_cantillation', String(v)); }} />
                    </SettingsRow>
                    <SettingsRow label="Hide Greek Polytonic Accents">
                        <Toggle checked={stripGreekAccents} onChange={v => { setStripGreekAccents(v); saveSetting('reader_strip_greek_accents', String(v)); }} />
                    </SettingsRow>
                </SettingsSection>

                {/* Appearance */}
                <SettingsSection title="Appearance" icon="🎨">
                    <SettingsRow label="Theme">
                        <select
                            value={theme}
                            onChange={e => {
                                const v = e.target.value as 'system' | 'light' | 'dark' | 'sepia';
                                setTheme(v);
                                saveSetting('theme', v);
                                applyDocumentTheme(v);
                            }}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm"
                        >
                            <option value="system">System</option>
                            <option value="light">Light</option>
                            <option value="dark">Dark</option>
                            <option value="sepia">Sepia</option>
                        </select>
                    </SettingsRow>

                    <SettingsRow label="Language">
                        <div className="flex items-center gap-2">
                            <select
                                value={language}
                                onChange={e => handleLanguageChange(e.target.value)}
                                className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm"
                            >
                                <option value="en">English (US)</option>
                                <option value="en-GB">English (UK)</option>
                                <option value="af">Afrikaans</option>
                                <option value="ar">العربية (Arabic — RTL)</option>
                                <option value="bg">Български (Bulgarian)</option>
                                <option value="br">Brezhoneg (Breton)</option>
                                <option value="cs">Čeština (Czech)</option>
                                <option value="cy">Cymraeg (Welsh)</option>
                                <option value="da">Dansk (Danish)</option>
                                <option value="de">Deutsch</option>
                                <option value="es">Español</option>
                                <option value="et">Eesti (Estonian)</option>
                                <option value="fa">فارسی (Persian — RTL)</option>
                                <option value="fi">Suomi (Finnish)</option>
                                <option value="fr">Français</option>
                                <option value="he">עברית (Hebrew — RTL)</option>
                                <option value="hu">Magyar (Hungarian)</option>
                                <option value="it">Italiano</option>
                                <option value="ja">日本語</option>
                                <option value="ko">한국어</option>
                                <option value="lt">Lietuvių (Lithuanian)</option>
                                <option value="lv">Latviešu (Latvian)</option>
                                <option value="my">မြန်မာ (Burmese)</option>
                                <option value="nb">Norsk Bokmål</option>
                                <option value="nl">Nederlands</option>
                                <option value="pl">Polski (Polish)</option>
                                <option value="pt">Português</option>
                                <option value="pt-BR">Português (Brasil)</option>
                                <option value="ro">Română (Romanian)</option>
                                <option value="ru">Русский</option>
                                <option value="sk">Slovenčina (Slovak)</option>
                                <option value="sl">Slovenščina (Slovenian)</option>
                                <option value="sv">Svenska</option>
                                <option value="th">ไทย (Thai)</option>
                                <option value="tpi">Tok Pisin</option>
                                <option value="tr">Türkçe (Turkish)</option>
                                <option value="uk">Українська</option>
                                <option value="vi">Tiếng Việt (Vietnamese)</option>
                                <option value="zh-Hans">中文 (简体)</option>
                                <option value="zh-Hant">中文 (繁體)</option>
                            </select>
                            <button
                                type="button"
                                onClick={() => {
                                    const nav = navigator.language || 'en';
                                    const supported = ['en','en-GB','af','ar','bg','br','cs','cy','da','de','es','et','fa','fi','fr','he','hu','it','ja','ko','lt','lv','my','nb','nl','pl','pt','pt-BR','ro','ru','sk','sl','sv','th','tpi','tr','uk','vi','zh-Hans','zh-Hant'];
                                    const match = supported.find(l => l.toLowerCase() === nav.toLowerCase())
                                        ?? supported.find(l => l.toLowerCase() === nav.split('-')[0].toLowerCase())
                                        ?? 'en';
                                    handleLanguageChange(match);
                                    setStatusMessage(`Detected system locale: ${match}`);
                                }}
                                className="rounded-lg border border-gray-300 dark:border-gray-700 px-2.5 py-1.5 text-xs font-medium text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800"
                            >
                                Auto-Detect
                            </button>
                        </div>
                    </SettingsRow>
                    <SettingsRow label="Bible Book-Name Language (BT.10)" description="Localize Bible book names independently of app UI language">
                        <select
                            defaultValue={localStorage.getItem('bookname_language') || 'auto'}
                            onChange={(e) => {
                                saveSetting('bookname_language', e.target.value);
                                setStatusMessage(`Book-name language set to ${e.target.value}`);
                            }}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-xs"
                        >
                            <option value="auto">Follow App UI Language</option>
                            <option value="en">English (Genesis..Revelation)</option>
                            <option value="de">Deutsch (1. Mose..Offenbarung)</option>
                            <option value="es">Español (Génesis..Apocalipsis)</option>
                            <option value="fr">Français (Genèse..Apocalypse)</option>
                            <option value="ar">العربية (التكوين..الرؤيا)</option>
                            <option value="he">עברית (בראשית..)</option>
                            <option value="ru">Русский (Бытие..Откровение)</option>
                            <option value="zh-Hans">中文 (创世记..启示录)</option>
                        </select>
                    </SettingsRow>
                    <SettingsRow label="Show Devotional & Tip on Startup (XI.12 / BT.9)" description="Display daily devotional and study tip banner when opening HisWord">
                        <Toggle
                            checked={localStorage.getItem('show_startup_devotional') === 'true'}
                            onChange={(v) => {
                                saveSetting('show_startup_devotional', String(v));
                                setStatusMessage(v ? 'Startup devotional & tips enabled.' : 'Startup devotional & tips disabled.');
                            }}
                        />
                    </SettingsRow>
                    <SettingsRow label="Copy Reference Before Text" description="Place 'John 3:16' above copied verse text">
                        <Toggle
                            checked={localStorage.getItem('ezra_copy_ref_before') === 'true'}
                            onChange={v => {
                                saveSetting('ezra_copy_ref_before', String(v));
                                setStatusMessage(v ? 'Reference placed before copied text.' : 'Reference placed after copied text.');
                            }}
                        />
                    </SettingsRow>
                    <SettingsRow label="Limit Text Width (60ch)" description="Optimal column width for long study sessions">
                        <Toggle
                            checked={localStorage.getItem('ezra_limit_width') !== 'false'}
                            onChange={v => {
                                saveSetting('ezra_limit_width', String(v));
                                setStatusMessage(v ? 'Reading column width limited to 60ch.' : 'Wide reading column enabled.');
                            }}
                        />
                    </SettingsRow>
                    <SettingsRow label="User Content Font (Tags & Notes)" description="Separate typeface for notes and tag badges">
                        <select
                            defaultValue={localStorage.getItem('ezra_user_font') || 'same'}
                            onChange={e => {
                                saveSetting('ezra_user_font', e.target.value);
                                setStatusMessage(`User content font set to ${e.target.value}.`);
                            }}
                            className="rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-800 px-3 py-1.5 text-sm"
                        >
                            <option value="same">Same as Bible content</option>
                            <option value="sans-serif">Sans-serif</option>
                            <option value="serif">Serif</option>
                            <option value="monospace">Monospace</option>
                        </select>
                    </SettingsRow>
                </SettingsSection>

                {/* Storage & Sync */}
                <SettingsSection title="Storage & Sync" icon="☁️">
                    <SettingsRow label="Cache Status" description={cacheSize}>
                        <button
                            onClick={clearCache}
                            className="rounded-lg bg-red-50 dark:bg-red-950/30 px-3 py-1.5 text-sm font-medium text-red-600 dark:text-red-400 hover:bg-red-100 dark:hover:bg-red-900/30 transition-colors"
                        >
                            Clear Cache
                        </button>
                    </SettingsRow>

                    <SettingsRow label="Sync Status" description={pendingCount > 0 ? `${pendingCount} pending` : lastSync ? `Last: ${new Date(lastSync).toLocaleString()}` : undefined}>
                        <div className="flex items-center gap-2">
                            <SyncIndicator status={syncStatus} />
                            {syncStatus === 'pending' && (
                                <button onClick={syncNow} className="text-xs font-medium text-indigo-600 dark:text-indigo-400 hover:underline">
                                    Sync Now
                                </button>
                            )}
                        </div>
                    </SettingsRow>

                    {pushSupported && (
                        <SettingsRow label="Push Notifications" description={Notification.permission === 'denied' ? 'Blocked by browser' : undefined}>
                            <Toggle
                                checked={pushEnabled}
                                onChange={async (v) => {
                                    if (v) {
                                        const ok = await subscribeToPush();
                                        setPushEnabled(ok);
                                    } else {
                                        await unsubscribeFromPush();
                                        setPushEnabled(false);
                                    }
                                }}
                            />
                        </SettingsRow>
                    )}
                </SettingsSection>

                {/* Account */}
                {user && (
                    <SettingsSection title="Account" icon="👤">
                        <SettingsRow label="Name">
                            <span className="text-sm text-gray-700 dark:text-gray-300">{user.name}</span>
                        </SettingsRow>
                        <SettingsRow label="Email">
                            <span className="text-sm text-gray-700 dark:text-gray-300">{user.email}</span>
                        </SettingsRow>
                        <SettingsRow label="Profile">
                            <a href="/profile" className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline">
                                Edit Profile →
                            </a>
                        </SettingsRow>
                    </SettingsSection>
                )}

                {/* About */}
                <SettingsSection title="About" icon="ℹ️">
                    <SettingsRow label="App Version">
                        <span className="text-sm text-gray-500 dark:text-gray-400">{appVersion}</span>
                    </SettingsRow>
                    <SettingsRow label="PHP">
                        <span className="text-sm text-gray-500 dark:text-gray-400">{phpVersion}</span>
                    </SettingsRow>
                    <SettingsRow label="Laravel">
                        <span className="text-sm text-gray-500 dark:text-gray-400">{laravelVersion}</span>
                    </SettingsRow>
                    <SettingsRow label="Credits & Licenses">
                        <a href="/about" className="text-sm font-medium text-indigo-600 dark:text-indigo-400 hover:underline">
                            View About & Licenses →
                        </a>
                    </SettingsRow>
                </SettingsSection>
            </div>
        </AppLayout>
    );
}

function SettingsSection({ title, icon, children }: { title: string; icon: string; children: React.ReactNode }) {
    return (
        <div className="mb-8">
            <h2 className="flex items-center gap-2 text-lg font-semibold text-gray-900 dark:text-white mb-4">
                <span>{icon}</span> {title}
            </h2>
            <div className="rounded-xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 divide-y divide-gray-100 dark:divide-gray-800 overflow-hidden">
                {children}
            </div>
        </div>
    );
}

function SettingsRow({ label, description, children }: { label: string; description?: string; children: React.ReactNode }) {
    return (
        <div className="flex items-center justify-between px-4 py-3.5 gap-4">
            <div>
                <div className="text-sm font-medium text-gray-900 dark:text-white">{label}</div>
                {description && <div className="text-xs text-gray-500 dark:text-gray-400">{description}</div>}
            </div>
            <div className="shrink-0">{children}</div>
        </div>
    );
}

function Toggle({ checked, onChange }: { checked: boolean; onChange: (v: boolean) => void }) {
    return (
        <button
            role="switch"
            aria-checked={checked}
            onClick={() => onChange(!checked)}
            className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
                checked ? 'bg-indigo-600' : 'bg-gray-300 dark:bg-gray-600'
            }`}
        >
            <span className={`inline-block h-4 w-4 rounded-full bg-white transition-transform ${
                checked ? 'translate-x-6' : 'translate-x-1'
            }`} />
        </button>
    );
}

const SYNC_LABELS: Record<SyncStatus, { label: string; color: string; dot: string }> = {
    synced:  { label: 'Synced',         color: 'text-green-600 dark:text-green-400',   dot: 'bg-green-500' },
    pending: { label: 'Pending',        color: 'text-amber-600 dark:text-amber-400',   dot: 'bg-amber-500' },
    syncing: { label: 'Syncing…',       color: 'text-blue-600 dark:text-blue-400',     dot: 'bg-blue-500 animate-pulse' },
    offline: { label: 'Offline',        color: 'text-gray-500 dark:text-gray-400',     dot: 'bg-gray-400' },
    error:   { label: 'Sync Error',     color: 'text-red-600 dark:text-red-400',       dot: 'bg-red-500' },
};

function SyncIndicator({ status }: { status: SyncStatus }) {
    const { label, color, dot } = SYNC_LABELS[status];
    return (
        <span className={`flex items-center gap-1.5 text-sm ${color}`}>
            <span className={`h-2 w-2 rounded-full ${dot}`} />
            {label}
        </span>
    );
}
