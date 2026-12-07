export interface GuestHighlight {
    id: string;
    book_osis_id: string;
    chapter_number: number;
    verse: number;
    color: string;
    text_range_start: number | null;
    text_range_end: number | null;
    created_at: string;
}

export interface GuestNote {
    id: string;
    book_osis_id: string;
    chapter_number: number;
    verse_start: number;
    verse_end?: number;
    title: string;
    content: string;
    created_at: string;
}

export interface GuestBookmark {
    id: string;
    book_osis_id: string;
    chapter_number: number;
    verse_start: number;
    verse_end?: number;
    label: string;
    description: string;
    created_at: string;
}

export interface GuestTopicAssignment {
    book_osis_id: string;
    chapter_number: number;
    verse: number;
    topic: string;
}

const KEYS = {
    highlights: 'hisword_guest_highlights_v1',
    notes: 'hisword_guest_notes_v1',
    bookmarks: 'hisword_guest_bookmarks_v1',
    topics: 'hisword_guest_topics_v1',
    topicAssignments: 'hisword_guest_topic_assignments_v1',
} as const;

const DEFAULT_TOPICS = ['Grace', 'Faith', 'Promise', 'Prayer', 'Salvation'];

function readJson<T>(key: string, fallback: T): T {
    if (typeof window === 'undefined') return fallback;
    try {
        const raw = localStorage.getItem(key);
        return raw ? (JSON.parse(raw) as T) : fallback;
    } catch {
        return fallback;
    }
}

function writeJson(key: string, value: unknown): void {
    if (typeof window === 'undefined') return;
    try {
        localStorage.setItem(key, JSON.stringify(value));
    } catch {
        // Ignore storage quota errors
    }
}

export function getGuestHighlightsForChapter(bookOsis: string, chapter: number): GuestHighlight[] {
    return readJson<GuestHighlight[]>(KEYS.highlights, []).filter(
        (h) => h.book_osis_id === bookOsis && h.chapter_number === chapter,
    );
}

export function addGuestHighlight(entry: Omit<GuestHighlight, 'id' | 'created_at'>): GuestHighlight {
    const all = readJson<GuestHighlight[]>(KEYS.highlights, []);
    // If adding a full-verse highlight, replace any previous full-verse highlight on the same verse
    const filtered =
        entry.text_range_start == null && entry.text_range_end == null
            ? all.filter(
                  (h) =>
                      !(
                          h.book_osis_id === entry.book_osis_id &&
                          h.chapter_number === entry.chapter_number &&
                          h.verse === entry.verse &&
                          h.text_range_start == null &&
                          h.text_range_end == null
                      ),
              )
            : all;

    const created: GuestHighlight = {
        ...entry,
        id: `gh_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
        created_at: new Date().toISOString(),
    };
    writeJson(KEYS.highlights, [...filtered, created]);
    return created;
}

export function removeGuestHighlightsForVerses(bookOsis: string, chapter: number, verses: number[]): void {
    const verseSet = new Set(verses);
    const remaining = readJson<GuestHighlight[]>(KEYS.highlights, []).filter(
        (h) => !(h.book_osis_id === bookOsis && h.chapter_number === chapter && verseSet.has(h.verse)),
    );
    writeJson(KEYS.highlights, remaining);
}

export function getGuestNotesForChapter(bookOsis: string, chapter: number): GuestNote[] {
    return readJson<GuestNote[]>(KEYS.notes, []).filter(
        (n) => n.book_osis_id === bookOsis && n.chapter_number === chapter,
    );
}

export function addGuestNote(entry: Omit<GuestNote, 'id' | 'created_at'>): GuestNote {
    const all = readJson<GuestNote[]>(KEYS.notes, []);
    const created: GuestNote = {
        ...entry,
        id: `gn_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
        created_at: new Date().toISOString(),
    };
    writeJson(KEYS.notes, [...all, created]);
    return created;
}

export function getGuestBookmarksForChapter(bookOsis: string, chapter: number): GuestBookmark[] {
    return readJson<GuestBookmark[]>(KEYS.bookmarks, []).filter(
        (b) => b.book_osis_id === bookOsis && b.chapter_number === chapter,
    );
}

export function addGuestBookmark(entry: Omit<GuestBookmark, 'id' | 'created_at'>): GuestBookmark {
    const all = readJson<GuestBookmark[]>(KEYS.bookmarks, []);
    const created: GuestBookmark = {
        ...entry,
        id: `gb_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
        created_at: new Date().toISOString(),
    };
    writeJson(KEYS.bookmarks, [...all, created]);
    return created;
}

export function getGuestTopics(): string[] {
    const saved = readJson<string[]>(KEYS.topics, []);
    return Array.from(new Set([...DEFAULT_TOPICS, ...saved]));
}

export function getGuestVerseTopicsForChapter(bookOsis: string, chapter: number): Record<number, string[]> {
    const rows = readJson<GuestTopicAssignment[]>(KEYS.topicAssignments, []).filter(
        (r) => r.book_osis_id === bookOsis && r.chapter_number === chapter,
    );
    const map: Record<number, string[]> = {};
    for (const r of rows) {
        const list = map[r.verse] ?? [];
        if (!list.includes(r.topic)) list.push(r.topic);
        map[r.verse] = list;
    }
    return map;
}

export function assignGuestTopicToVerses(bookOsis: string, chapter: number, verses: number[], topicName: string): void {
    const clean = topicName.trim();
    if (!clean) return;
    const topics = readJson<string[]>(KEYS.topics, []);
    if (!topics.includes(clean)) {
        writeJson(KEYS.topics, [...topics, clean]);
    }
    const existing = readJson<GuestTopicAssignment[]>(KEYS.topicAssignments, []);
    const next = [...existing];
    for (const verse of verses) {
        const exists = next.some(
            (r) => r.book_osis_id === bookOsis && r.chapter_number === chapter && r.verse === verse && r.topic === clean,
        );
        if (!exists) {
            next.push({ book_osis_id: bookOsis, chapter_number: chapter, verse, topic: clean });
        }
    }
    writeJson(KEYS.topicAssignments, next);
}
