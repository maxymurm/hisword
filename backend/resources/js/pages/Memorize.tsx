import { useEffect, useMemo, useState } from 'react';
import AppLayout from '@/layouts/AppLayout';

type MemorizeMode = 'blur' | 'scramble' | 'first_letter' | 'type_in' | 'flashcard';

interface MemoryVerse {
    reference: string;
    text: string;
}

const STARTER_VERSES: MemoryVerse[] = [
    { reference: 'John 3:16', text: 'For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.' },
    { reference: 'Psalm 23:1', text: 'The LORD is my shepherd; I shall not want.' },
    { reference: 'Proverbs 3:5-6', text: 'Trust in the LORD with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths.' },
    { reference: 'Romans 8:28', text: 'And we know that all things work together for good to them that love God, to them who are the called according to his purpose.' },
    { reference: 'Philippians 4:13', text: 'I can do all things through Christ which strengtheneth me.' },
    { reference: 'Joshua 1:9', text: 'Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the LORD thy God is with thee whithersoever thou goest.' },
];

export default function Memorize() {
    const params = typeof window !== 'undefined' ? new URLSearchParams(window.location.search) : null;
    const initialRef = params?.get('ref') || STARTER_VERSES[0].reference;
    const initialText = params?.get('text') || STARTER_VERSES[0].text;

    const [reference, setReference] = useState(initialRef);
    const [passageText, setPassageText] = useState(initialText);
    const [mode, setMode] = useState<MemorizeMode>('blur');
    const [blurLevel, setBlurLevel] = useState(2); // 1..5
    const [peekingIndices, setPeekingIndices] = useState<Set<number>>(new Set());
    const [placedCount, setPlacedCount] = useState(0);
    const [wrongToken, setWrongToken] = useState<string | null>(null);
    const [holdingPeek, setHoldingPeek] = useState(false);
    const [typedInput, setTypedInput] = useState('');
    const [flipped, setFlipped] = useState(false);

    const words = useMemo(() => passageText.trim().split(/\s+/).filter(Boolean), [passageText]);

    // Deterministic cumulative blur indices matching AndBible WordBlur (5 levels: 20/40/60/80/100%)
    const blurredIndices = useMemo(() => {
        const ratio = blurLevel * 0.2;
        const set = new Set<number>();
        words.forEach((_, idx) => {
            const hash = ((idx * 37 + 13) % 100) / 100;
            if (blurLevel >= 5 || hash < ratio) set.add(idx);
        });
        return set;
    }, [words, blurLevel]);

    // Remaining shuffled tiles for Word Scramble mode
    const remainingTiles = useMemo(() => {
        const remaining = words.slice(placedCount);
        const counts = new Map<string, number>();
        remaining.forEach((w) => counts.set(w, (counts.get(w) || 0) + 1));
        return Array.from(counts.entries()).sort((a, b) => a[0].toLowerCase().localeCompare(b[0].toLowerCase()));
    }, [words, placedCount]);

    useEffect(() => {
        setPlacedCount(0);
        setTypedInput('');
        setFlipped(false);
        setPeekingIndices(new Set());
    }, [reference, passageText, mode]);

    // 2-second auto-reblur peek (AndBible WordBlur parity)
    const peekWord = (idx: number) => {
        setPeekingIndices((prev) => new Set(prev).add(idx));
        setTimeout(() => {
            setPeekingIndices((prev) => {
                const next = new Set(prev);
                next.delete(idx);
                return next;
            });
        }, 2000);
    };

    const handleScrambleTap = (word: string) => {
        const expected = words[placedCount];
        if (word === expected) {
            setPlacedCount((c) => c + 1);
            setWrongToken(null);
        } else {
            setWrongToken(word);
            setTimeout(() => setWrongToken(null), 500);
        }
    };

    const typeAccuracy = useMemo(() => {
        const expectedWords = words.map((w) => w.toLowerCase().replace(/[^a-z0-9]/g, ''));
        const typedWords = typedInput.trim().split(/\s+/).filter(Boolean).map((w) => w.toLowerCase().replace(/[^a-z0-9]/g, ''));
        if (typedWords.length === 0) return 0;
        let correct = 0;
        typedWords.forEach((tw, idx) => {
            if (expectedWords[idx] && tw === expectedWords[idx]) correct++;
        });
        return Math.round((correct / expectedWords.length) * 100);
    }, [words, typedInput]);

    return (
        <AppLayout title="Scripture Memorization">
            <div className="max-w-4xl mx-auto px-4 py-8 space-y-6">
                <div>
                    <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Scripture Memorization</h1>
                    <p className="text-sm text-gray-500 dark:text-gray-400">
                        Practice with Word Blur (2s timed peek), Word Scramble tiles, First-Letter hints, Type-In recall, and Flashcards.
                    </p>
                </div>

                {/* Preset Verses */}
                <div className="flex flex-wrap gap-2">
                    {STARTER_VERSES.map((v) => (
                        <button
                            key={v.reference}
                            type="button"
                            onClick={() => { setReference(v.reference); setPassageText(v.text); }}
                            className={`rounded-lg px-3 py-1.5 text-xs font-medium border ${
                                reference === v.reference
                                    ? 'bg-indigo-600 text-white border-indigo-600'
                                    : 'border-gray-200 dark:border-gray-700 text-gray-700 dark:text-gray-300'
                            }`}
                        >
                            {v.reference}
                        </button>
                    ))}
                </div>

                {/* Mode Tabs */}
                <div className="flex flex-wrap gap-2">
                    {(
                        [
                            ['blur', 'Word Blur'],
                            ['scramble', 'Word Scramble'],
                            ['first_letter', 'First Letter'],
                            ['type_in', 'Type-In Recall'],
                            ['flashcard', 'Flashcard'],
                        ] as Array<[MemorizeMode, string]>
                    ).map(([m, label]) => (
                        <button
                            key={m}
                            type="button"
                            onClick={() => setMode(m)}
                            className={`rounded-full px-4 py-1.5 text-sm font-semibold ${
                                mode === m
                                    ? 'bg-indigo-600 text-white'
                                    : 'bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-300'
                            }`}
                        >
                            {label}
                        </button>
                    ))}
                </div>

                {/* Active Practice Area */}
                <div className="rounded-2xl border border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 p-6 shadow-sm space-y-4">
                    <div className="flex items-center justify-between">
                        <h2 className="text-lg font-bold text-indigo-600 dark:text-indigo-400">{reference}</h2>
                        {mode === 'blur' && (
                            <div className="flex items-center gap-2 text-xs">
                                <span>Level {blurLevel}/5</span>
                                <input
                                    type="range"
                                    min={1}
                                    max={5}
                                    value={blurLevel}
                                    onChange={(e) => setBlurLevel(Number(e.target.value))}
                                />
                            </div>
                        )}
                    </div>

                    {mode === 'blur' && (
                        <div className="flex flex-wrap gap-1.5 text-lg leading-relaxed">
                            {words.map((word, idx) => {
                                const hidden = blurredIndices.has(idx) && !peekingIndices.has(idx);
                                return (
                                    <button
                                        key={idx}
                                        type="button"
                                        onClick={() => peekWord(idx)}
                                        className={`rounded px-1.5 py-0.5 transition-all ${
                                            hidden
                                                ? 'bg-gray-200 dark:bg-gray-700 text-transparent select-none blur-[4px]'
                                                : 'text-gray-900 dark:text-gray-100'
                                        }`}
                                        title="Tap to peek for 2 seconds"
                                    >
                                        {word}
                                    </button>
                                );
                            })}
                        </div>
                    )}

                    {mode === 'scramble' && (
                        <div className="space-y-4">
                            <div className="min-h-[84px] rounded-xl bg-gray-50 dark:bg-gray-800/60 p-4 text-lg leading-relaxed">
                                {holdingPeek ? (
                                    <span className="text-indigo-600 dark:text-indigo-300">{passageText}</span>
                                ) : (
                                    <>
                                        <span className="text-gray-900 dark:text-white">{words.slice(0, placedCount).join(' ')} </span>
                                        {placedCount < words.length ? (
                                            <span className="inline-block border-b-2 border-indigo-500 px-3 text-indigo-500 font-mono">___</span>
                                        ) : (
                                            <span className="ml-2 inline-flex items-center rounded-full bg-green-100 text-green-800 px-3 py-0.5 text-xs font-bold">
                                                ✓ Mastered!
                                            </span>
                                        )}
                                    </>
                                )}
                            </div>
                            <div className="flex flex-wrap gap-2">
                                {remainingTiles.map(([word, count]) => (
                                    <button
                                        key={word}
                                        type="button"
                                        onClick={() => handleScrambleTap(word)}
                                        className={`rounded-lg border px-3 py-1.5 text-sm font-medium transition-colors ${
                                            wrongToken === word
                                                ? 'border-red-500 bg-red-100 text-red-700'
                                                : 'border-gray-300 dark:border-gray-700 hover:bg-indigo-50 dark:hover:bg-indigo-900/30 text-gray-800 dark:text-gray-200'
                                        }`}
                                    >
                                        {word}{count > 1 ? ` ×${count}` : ''}
                                    </button>
                                ))}
                            </div>
                            <div className="flex gap-2">
                                <button
                                    type="button"
                                    onMouseDown={() => setHoldingPeek(true)}
                                    onMouseUp={() => setHoldingPeek(false)}
                                    onMouseLeave={() => setHoldingPeek(false)}
                                    onTouchStart={() => setHoldingPeek(true)}
                                    onTouchEnd={() => setHoldingPeek(false)}
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 px-3 py-1.5 text-xs font-medium"
                                >
                                    Hold to Peek
                                </button>
                                <button
                                    type="button"
                                    onClick={() => setPlacedCount(0)}
                                    className="rounded-lg border border-gray-300 dark:border-gray-700 px-3 py-1.5 text-xs font-medium"
                                >
                                    Reset
                                </button>
                            </div>
                        </div>
                    )}

                    {mode === 'first_letter' && (
                        <p className="text-lg font-mono leading-relaxed text-gray-800 dark:text-gray-200">
                            {words.map((w) => (w.length > 1 ? w[0] + '_'.repeat(Math.min(w.length - 1, 5)) : w)).join(' ')}
                        </p>
                    )}

                    {mode === 'type_in' && (
                        <div className="space-y-3">
                            <textarea
                                value={typedInput}
                                onChange={(e) => setTypedInput(e.target.value)}
                                rows={4}
                                placeholder="Type the passage from memory..."
                                className="w-full rounded-xl border border-gray-300 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 p-3 text-base"
                            />
                            <div className="flex items-center justify-between text-sm">
                                <span className="font-semibold text-indigo-600 dark:text-indigo-400">Accuracy: {typeAccuracy}%</span>
                                <button
                                    type="button"
                                    onClick={() => setTypedInput('')}
                                    className="text-xs text-gray-500 hover:underline"
                                >
                                    Clear
                                </button>
                            </div>
                        </div>
                    )}

                    {mode === 'flashcard' && (
                        <button
                            type="button"
                            onClick={() => setFlipped((f) => !f)}
                            className="w-full min-h-[160px] rounded-xl bg-indigo-50 dark:bg-indigo-950/40 p-6 text-center flex flex-col items-center justify-center gap-2"
                        >
                            {flipped ? (
                                <p className="text-lg font-serif text-gray-900 dark:text-gray-100">{passageText}</p>
                            ) : (
                                <>
                                    <p className="text-2xl font-bold text-indigo-700 dark:text-indigo-300">{reference}</p>
                                    <p className="text-xs text-gray-500">Click to flip card</p>
                                </>
                            )}
                        </button>
                    )}
                </div>

                {/* Custom Passage Editor */}
                <div className="rounded-xl border border-gray-200 dark:border-gray-800 p-4 space-y-3">
                    <h3 className="text-sm font-semibold text-gray-700 dark:text-gray-300">Practice Any Passage</h3>
                    <input
                        value={reference}
                        onChange={(e) => setReference(e.target.value)}
                        placeholder="Reference (e.g. Psalm 119:105)"
                        className="w-full rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-1.5 text-sm"
                    />
                    <textarea
                        value={passageText}
                        onChange={(e) => setPassageText(e.target.value)}
                        rows={3}
                        placeholder="Paste scripture text here..."
                        className="w-full rounded-lg border border-gray-300 dark:border-gray-700 bg-white dark:bg-gray-900 px-3 py-1.5 text-sm"
                    />
                </div>
            </div>
        </AppLayout>
    );
}
