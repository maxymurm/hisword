/**
 * Web Free-Form Passage Reference Parser (`XI.12`), `<Xiphos_Tabs>` Session XML Codec (`XI.9`),
 * BibleTime 6 Display Templates (`BT.3`), 8 Canonical Search Scopes (`BT.4`),
 * and Built-in Bible Study HowTo & Startup Tips (`BT.9`).
 */

export interface ParsedQuickRef {
  book: string;
  chapter: number;
  verse: number;
  endVerse?: number;
}

const BOOK_ALIASES: Record<string, string> = {
  gen: 'Gen', ge: 'Gen', gn: 'Gen', genesis: 'Gen',
  exod: 'Exod', ex: 'Exod', exo: 'Exod', exodus: 'Exod',
  lev: 'Lev', le: 'Lev', lv: 'Lev', leviticus: 'Lev',
  num: 'Num', nu: 'Num', nm: 'Num', numbers: 'Num',
  deut: 'Deut', dt: 'Deut', de: 'Deut', deuteronomy: 'Deut',
  josh: 'Josh', jos: 'Josh', joshua: 'Josh',
  judg: 'Judg', jdg: 'Judg', judges: 'Judg',
  ruth: 'Ruth', ru: 'Ruth',
  '1sam': '1Sam', '1sa': '1Sam', '1samuel': '1Sam',
  '2sam': '2Sam', '2sa': '2Sam', '2samuel': '2Sam',
  '1kgs': '1Kgs', '1ki': '1Kgs', '1kings': '1Kgs',
  '2kgs': '2Kgs', '2ki': '2Kgs', '2kings': '2Kgs',
  '1chr': '1Chr', '1ch': '1Chr', '1chronicles': '1Chr',
  '2chr': '2Chr', '2ch': '2Chr', '2chronicles': '2Chr',
  ezra: 'Ezra', ezr: 'Ezra', neh: 'Neh', nehemiah: 'Neh', esth: 'Esth', esther: 'Esth',
  job: 'Job', jb: 'Job',
  ps: 'Ps', psa: 'Ps', psalm: 'Ps', psalms: 'Ps',
  prov: 'Prov', pr: 'Prov', pro: 'Prov', proverbs: 'Prov',
  eccl: 'Eccl', ecc: 'Eccl', ecclesiastes: 'Eccl',
  song: 'Song', sos: 'Song', cant: 'Song',
  isa: 'Isa', is: 'Isa', isaiah: 'Isa',
  jer: 'Jer', jr: 'Jer', jeremiah: 'Jer',
  lam: 'Lam', la: 'Lam', lamentations: 'Lam',
  ezek: 'Ezek', eze: 'Ezek', ezekiel: 'Ezek',
  dan: 'Dan', dn: 'Dan', daniel: 'Dan',
  hos: 'Hos', hosea: 'Hos', joel: 'Joel', amos: 'Amos', obad: 'Obad', obadiah: 'Obad',
  jonah: 'Jonah', jon: 'Jonah', mic: 'Mic', micah: 'Mic', nah: 'Nah', nahum: 'Nah',
  hab: 'Hab', habakkuk: 'Hab', zeph: 'Zeph', zephaniah: 'Zeph', hag: 'Hag', haggai: 'Hag',
  zech: 'Zech', zec: 'Zech', zechariah: 'Zech', mal: 'Mal', malachi: 'Mal',
  matt: 'Matt', mt: 'Matt', mat: 'Matt', matthew: 'Matt',
  mark: 'Mark', mk: 'Mark', mrk: 'Mark',
  luke: 'Luke', lk: 'Luke', luk: 'Luke',
  john: 'John', jn: 'John', jhn: 'John', joh: 'John',
  acts: 'Acts', ac: 'Acts', act: 'Acts',
  rom: 'Rom', ro: 'Rom', rm: 'Rom', romans: 'Rom',
  '1cor': '1Cor', '1co': '1Cor', '1corinthians': '1Cor',
  '2cor': '2Cor', '2co': '2Cor', '2corinthians': '2Cor',
  gal: 'Gal', ga: 'Gal', galatians: 'Gal',
  eph: 'Eph', ep: 'Eph', ephesians: 'Eph',
  phil: 'Phil', php: 'Phil', philippians: 'Phil',
  col: 'Col', colossians: 'Col',
  '1thess': '1Thess', '1th': '1Thess', '1thessalonians': '1Thess',
  '2thess': '2Thess', '2th': '2Thess', '2thessalonians': '2Thess',
  '1tim': '1Tim', '1ti': '1Tim', '1timothy': '1Tim',
  '2tim': '2Tim', '2ti': '2Tim', '2timothy': '2Tim',
  titus: 'Titus', tit: 'Titus', phlm: 'Phlm', phm: 'Phlm', philemon: 'Phlm',
  heb: 'Heb', hebrews: 'Heb', jas: 'Jas', jm: 'Jas', james: 'Jas',
  '1pet': '1Pet', '1pe': '1Pet', '1peter': '1Pet',
  '2pet': '2Pet', '2pe': '2Pet', '2peter': '2Pet',
  '1john': '1John', '1jn': '1John', '2john': '2John', '2jn': '2John', '3john': '3John', '3jn': '3John',
  jude: 'Jude', jud: 'Jude',
  rev: 'Rev', re: 'Rev', rv: 'Rev', revelation: 'Rev',
};

const SINGLE_CHAPTER = new Set(['Obad', 'Phlm', '2John', '3John', 'Jude']);

export function parseQuickReference(input: string): ParsedQuickRef | null {
  const cleaned = input.trim().replace(/\./g, ':');
  const m = cleaned.match(/^((?:[1-3]\s*)?[a-zA-Z]+)\s*(\d+)?(?::(\d+))?(?:-(\d+))?$/);
  if (!m) return null;

  const bookKey = m[1].replace(/\s+/g, '').toLowerCase();
  const book = BOOK_ALIASES[bookKey];
  if (!book) return null;

  if (!m[2]) return { book, chapter: 1, verse: 1 };
  const n1 = parseInt(m[2], 10);
  if (!m[3] && SINGLE_CHAPTER.has(book)) {
    return { book, chapter: 1, verse: n1, endVerse: m[4] ? parseInt(m[4], 10) : undefined };
  }
  const chapter = Math.max(1, n1);
  const verse = m[3] ? Math.max(1, parseInt(m[3], 10)) : 1;
  const endVerse = m[4] ? Math.max(verse, parseInt(m[4], 10)) : undefined;
  return { book, chapter, verse, endVerse };
}

export interface XiphosTabEntry {
  text_mod: string;
  commentary_mod: string;
  dictlex_mod: string;
  text_commentary_key: string;
  showparallel: boolean;
}

export function exportXiphosTabsXml(tabs: XiphosTabEntry[]): string {
  const esc = (s: string) => s.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  const lines = ['<?xml version="1.0" encoding="UTF-8"?>', '<Xiphos_Tabs>'];
  for (const t of tabs) {
    lines.push(
      `  <tab text_mod="${esc(t.text_mod)}" commentary_mod="${esc(t.commentary_mod)}" dictlex_mod="${esc(t.dictlex_mod)}" text_commentary_key="${esc(t.text_commentary_key)}" showparallel="${t.showparallel ? '1' : '0'}" />`,
    );
  }
  lines.push('</Xiphos_Tabs>');
  return lines.join('\n');
}

export function importXiphosTabsXml(xml: string): XiphosTabEntry[] {
  const parser = new DOMParser();
  const doc = parser.parseFromString(xml, 'application/xml');
  const nodes = Array.from(doc.querySelectorAll('tab'));
  return nodes.map((el) => ({
    text_mod: el.getAttribute('text_mod') || 'KJV',
    commentary_mod: el.getAttribute('commentary_mod') || '',
    dictlex_mod: el.getAttribute('dictlex_mod') || '',
    text_commentary_key: el.getAttribute('text_commentary_key') || 'John 3:16',
    showparallel: el.getAttribute('showparallel') === '1',
  }));
}

export interface BibleTimeDisplayTemplate {
  id: string;
  name: string;
  light: { bg: string; fg: string; jesus: string; xref: string; highlight: string; font: string };
  dark: { bg: string; fg: string; jesus: string; xref: string; highlight: string; font: string };
}

export const BIBLETIME_DISPLAY_TEMPLATES: BibleTimeDisplayTemplate[] = [
  {
    id: 'Simple',
    name: 'Simple (Clean Classic)',
    light: { bg: '#ffffff', fg: '#111827', jesus: '#b91c1c', xref: '#047857', highlight: '#fef08a', font: 'Georgia, serif' },
    dark: { bg: '#111827', fg: '#f3f4f6', jesus: '#f87171', xref: '#34d399', highlight: '#713f12', font: 'Georgia, serif' },
  },
  {
    id: 'Blue',
    name: 'Blue (Scholarly Indigo)',
    light: { bg: '#f0f7ff', fg: '#0f172a', jesus: '#be123c', xref: '#1d4ed8', highlight: '#dbeafe', font: '"Gentium Plus", Georgia, serif' },
    dark: { bg: '#0b192c', fg: '#e2e8f0', jesus: '#fb7185', xref: '#60a5fa', highlight: '#1e3a5f', font: '"Gentium Plus", Georgia, serif' },
  },
  {
    id: 'Green',
    name: 'Green (Forest Parchment)',
    light: { bg: '#f2f9f4', fg: '#143322', jesus: '#9f1239', xref: '#15803d', highlight: '#dcfce7', font: '"Charis SIL", Georgia, serif' },
    dark: { bg: '#0d1f16', fg: '#d1fae5', jesus: '#fda4af', xref: '#4ade80', highlight: '#14532d', font: '"Charis SIL", Georgia, serif' },
  },
  {
    id: 'Christmastide',
    name: 'Christmastide (Warm Cream)',
    light: { bg: '#fdf8f0', fg: '#2b1d12', jesus: '#991b1b', xref: '#166534', highlight: '#fde68a', font: 'Georgia, serif' },
    dark: { bg: '#1f1410', fg: '#fef3c7', jesus: '#f87171', xref: '#86efac', highlight: '#78350f', font: 'Georgia, serif' },
  },
  {
    id: 'HighContrast',
    name: 'High Contrast (WCAG AAA)',
    light: { bg: '#ffffff', fg: '#000000', jesus: '#b00000', xref: '#0000cc', highlight: '#ffff00', font: 'system-ui, sans-serif' },
    dark: { bg: '#000000', fg: '#ffffff', jesus: '#ff6666', xref: '#66ccff', highlight: '#665500', font: 'system-ui, sans-serif' },
  },
  {
    id: 'Crazy',
    name: 'Crazy (Editorial Bold)',
    light: { bg: '#faf5ff', fg: '#2e1065', jesus: '#db2777', xref: '#7c3aed', highlight: '#f5d0fe', font: 'ui-sans-serif, system-ui, sans-serif' },
    dark: { bg: '#1e1033', fg: '#f3e8ff', jesus: '#f472b6', xref: '#c084fc', highlight: '#581c87', font: 'ui-sans-serif, system-ui, sans-serif' },
  },
];

export const BIBLETIME_CANONICAL_SCOPES = [
  { id: 'ot', name: 'Old Testament', range: 'Gen-Mal' },
  { id: 'pentateuch', name: 'Pentateuch / Torah', range: 'Gen-Deut' },
  { id: 'history', name: 'Historical Books', range: 'Josh-Esth' },
  { id: 'wisdom', name: 'Wisdom & Poetry', range: 'Job-Song' },
  { id: 'prophets', name: 'Prophets', range: 'Isa-Mal' },
  { id: 'nt', name: 'New Testament', range: 'Matt-Rev' },
  { id: 'gospels', name: 'Gospels', range: 'Matt-John' },
  { id: 'epistles', name: 'Letters / Epistles', range: 'Rom-Jude' },
  { id: 'paul', name: "Paul's Epistles", range: 'Rom-Phlm' },
];

export const BIBLETIME_TIPS = [
  'Press Ctrl+R anytime in the Reader to open Copy / Export by References (HTML, Plain, Markdown, or LaTeX).',
  'Hold Shift while hovering a footnote, cross-reference, or Strong’s number to lock the live Previewer / Mag pane.',
  'Use Shift+Down / Shift+Up and Space in the Reader for variable-speed Auto-Scroll Teleprompter mode.',
  'Type quick references like "jn 3.16", "1co 13:4-7", or "ps 23" directly in the Reader quick-jump bar.',
  'Double-click any word in the Bible text to look it up immediately in your installed dictionaries.',
  'Prefix searches with [Gen-Deut], strong:G26, morph:V-AAI-3S, heading:, note:, or "grace truth"~5.',
  'Export and import your bookmark trees losslessly via CrossWire <SwordBookmarks> XML (.xml / .btb).',
  'Create a writable SWORD RawFiles Personal Commentary to keep portable verse-by-verse study notes.',
  'Detach the Parallel Reader into a second window synced live via BroadcastChannel.',
  'Switch between Primary, Secondary, and All Textual Variants when inspecting critical Greek editions.',
];

export const BIBLETIME_HOWTO_CHAPTERS = [
  {
    id: 'importance',
    title: '1. Importance of Studying the Bible',
    summary: 'Why Scripture is central to Christian life, teaching, reproof, correction, and training in righteousness.',
    refs: ['2Tim 3:16-17', 'Ps 119:105', 'Josh 1:8', 'Heb 4:12'],
    body: 'Careful, prayerful Bible study anchors faith in God’s revealed Word. Read daily with humility, asking the Holy Spirit to illuminate both the original meaning and its faithful application today.',
  },
  {
    id: 'basics',
    title: '2. Basics of Bible Study',
    summary: 'Observation, context, parallel passages, word studies, and cross-referencing.',
    refs: ['Acts 17:11', 'Neh 8:8', 'Matt 4:4', 'Isa 28:10'],
    body: 'Always observe Who is speaking, To Whom, What is said, Where and When it happens, and Why. Compare parallel translations, trace Strong’s lemmas and morphology, and let Scripture interpret Scripture through cross-references.',
  },
  {
    id: 'interpretation',
    title: '3. Rules of Sound Interpretation (Hermeneutics)',
    summary: 'Literary genre, historical-grammatical context, covenant progression, and faithful application.',
    refs: ['2Pet 1:20-21', 'Luke 24:27', '1Cor 2:13', 'Jas 1:22'],
    body: 'Interpret narrative, poetry, wisdom, prophecy, epistle, and apocalyptic genres according to their natural literary forms. Ground every doctrinal conclusion in clear, contextual passages before moving to application.',
  },
];
