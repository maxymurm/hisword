<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Module;
use App\Services\Sword\SwordManager;
use App\Services\Sword\SwordSearcher;
use App\Services\Sword\Versification\KjvVersification;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class WordStudyController extends Controller
{
    public function __construct(
        protected SwordManager $swordManager,
        protected SwordSearcher $searcher,
        protected KjvVersification $versification,
    ) {}

    /**
     * Get live SWORD-backed word study data for a Strong's number or word:
     * - Parses Greek/Hebrew lemma, transliteration, phonetic pronunciation, and related Strong's cross-references
     * - Aggregates entries from ALL installed Strong's lexicons
     * - Computes Strong's-tag or word occurrences + canonical book distribution
     */
    public function show(Request $request, ?string $strongsParam = null): JsonResponse
    {
        $validated = $request->validate([
            'word'    => ['sometimes', 'nullable', 'string', 'max:100'],
            'strongs' => ['sometimes', 'nullable', 'string', 'max:20'],
            'module'  => ['sometimes', 'nullable', 'string', 'max:50'],
        ]);

        $strongs = $strongsParam
            ? strtoupper(trim($strongsParam))
            : (isset($validated['strongs']) ? strtoupper(trim($validated['strongs'])) : null);
        $word = trim((string) ($validated['word'] ?? $strongs ?? ''));
        if ($word === '') {
            return response()->json(['message' => 'word or strongs is required'], 422);
        }
        $bibleModuleKey = $validated['module'] ?? 'KJV';

        $lexiconData = $this->lookupAllLexicons($strongs ?? $word);
        $occurrences = $this->computeOccurrences($word, $strongs, $bibleModuleKey);

        return response()->json([
            'word'             => $word,
            'strongs'          => $strongs,
            'definition'       => $lexiconData['primary'],
            'dictionaries'     => $lexiconData['all_entries'],
            'occurrences'      => $occurrences['stats'],
            'related_words'    => $lexiconData['related'],
            'cross_references' => $occurrences['samples'],
            'blb_url'          => $strongs && preg_match('/^[HG]\d+$/i', $strongs)
                ? 'https://www.blueletterbible.org/lexicon/' . strtolower($strongs) . '/kjv/' . (str_starts_with($strongs, 'H') ? 'wlc' : 'tr') . '/0-1/'
                : null,
        ]);
    }

    /**
     * CrossWire Bishop Verse-Level Word-by-Word Interlinear Breakdown (`BS.1`).
     * GET /api/v1/verse-study/words?module=KJV&book=John&chapter=3&verse=16
     */
    public function verseWords(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'module'  => ['sometimes', 'nullable', 'string', 'max:50'],
            'book'    => ['required', 'string', 'max:20'],
            'chapter' => ['required', 'integer', 'min:1'],
            'verse'   => ['required', 'integer', 'min:1'],
        ]);

        $moduleKey = $validated['module'] ?? 'KJV';
        $mod = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', 'bible')->where('is_installed', true)->first();

        $raw = '';
        $plain = '';
        if ($mod && $this->swordManager->hasDataFiles($mod)) {
            try {
                $res = $this->swordManager->readVerse($mod, $validated['book'], (int) $validated['chapter'], (int) $validated['verse']);
                $raw = (string) ($res['raw'] ?? '');
                $plain = trim((string) ($res['plain'] ?? strip_tags($res['html'] ?? '')));
            } catch (\Throwable) {
                $raw = '';
            }
        }
        if ($raw === '' && $plain === '') {
            $v = \App\Models\Verse::when($mod, fn ($q) => $q->where('module_id', $mod->id))
                ->where('book_osis_id', $validated['book'])
                ->where('chapter_number', (int) $validated['chapter'])
                ->where('verse_number', (int) $validated['verse'])
                ->first();
            $raw = (string) ($v?->text_raw ?? '');
            $plain = trim(strip_tags($raw));
        }

        $words = [];
        $idx = 0;
        if ($raw !== '' && preg_match_all('/<w\b([^>]*)>(.*?)<\/w>/is', $raw, $matches, PREG_SET_ORDER)) {
            foreach ($matches as $m) {
                $attrs = $m[1];
                $surface = trim(strip_tags($m[2]));
                if ($surface === '') {
                    continue;
                }
                $strongsList = [];
                if (preg_match('/lemma="([^"]+)"/i', $attrs, $lm) && preg_match_all('/strong:([HG]0?\d+)/i', $lm[1], $sm)) {
                    foreach ($sm[1] as $s) {
                        $up = strtoupper($s);
                        $strongsList[] = substr($up, 0, 1) . (ltrim(substr($up, 1), '0') ?: '0');
                    }
                }
                $morph = preg_match('/morph="([^"]+)"/i', $attrs, $mm)
                    ? trim(preg_replace('/^[a-zA-Z0-9_-]+:/', '', $mm[1]) ?? $mm[1])
                    : null;
                $gloss = preg_match('/gloss="([^"]+)"/i', $attrs, $gm) ? trim($gm[1]) : null;

                $lexicons = [];
                foreach ($strongsList as $sk) {
                    $looked = $this->lookupAllLexicons($sk);
                    foreach ($looked['all_entries'] as $le) {
                        $lexicons[] = $le;
                    }
                }

                $words[] = [
                    'index' => $idx++,
                    'text' => $surface,
                    'strongs' => array_values(array_unique($strongsList)),
                    'morph' => $morph,
                    'gloss' => $gloss,
                    'lexicons' => $lexicons,
                ];
            }
        }

        // Fallback tokenization if the translation lacks OSIS <w> markup
        if (empty($words) && $plain !== '') {
            foreach (preg_split('/\s+/', $plain) ?: [] as $tok) {
                $clean = trim($tok);
                if ($clean === '') continue;
                $words[] = [
                    'index' => $idx++,
                    'text' => $clean,
                    'strongs' => [],
                    'morph' => null,
                    'gloss' => null,
                    'lexicons' => [],
                ];
            }
        }

        $bookName = config('bible.osis_to_name.' . $validated['book'], $validated['book']);

        return response()->json([
            'data' => [
                'module_key' => $mod?->key ?? $moduleKey,
                'reference' => "{$bookName} {$validated['chapter']}:{$validated['verse']}",
                'osis_ref' => "{$validated['book']}.{$validated['chapter']}.{$validated['verse']}",
                'text' => $plain,
                'has_strongs' => collect($words)->contains(fn ($w) => !empty($w['strongs'])),
                'words' => $words,
            ],
        ]);
    }

    private function lookupAllLexicons(string $key): array
    {
        $upper = strtoupper(trim($key));
        $isHebrew = str_starts_with($upper, 'H') && ctype_digit(substr($upper, 1));
        $isGreek = str_starts_with($upper, 'G') && ctype_digit(substr($upper, 1));

        $allEntries = [];
        $relatedKeys = [];
        $primary = null;

        if ($isHebrew || $isGreek) {
            $numPadded = str_pad(substr($upper, 1), 5, '0', STR_PAD_LEFT);
            $numPlain = ltrim(substr($upper, 1), '0') ?: '0';

            $candidates = Module::where('type', 'dictionary')
                ->where('is_installed', true)
                ->orderBy('name')
                ->get()
                ->filter(function (Module $m) use ($isHebrew) {
                    $k = strtolower($m->key);
                    $features = strtolower(is_array($m->features) ? implode(' ', $m->features) : '');
                    return $isHebrew
                        ? (str_contains($k, 'hebrew') || str_contains($features, 'hebrewdef'))
                        : (str_contains($k, 'greek') || str_contains($features, 'greekdef'));
                });

            foreach ($candidates as $dictMod) {
                if (!$this->swordManager->hasDataFiles($dictMod)) {
                    continue;
                }
                foreach ([$numPadded, $upper, $numPlain, ($isHebrew ? 'H' : 'G') . $numPadded] as $lookupKey) {
                    try {
                        $entry = $this->swordManager->readDictionaryEntry($dictMod, $lookupKey);
                        $rawHtml = (string) ($entry['html'] ?? $entry['raw'] ?? '');
                        $plain = trim(strip_tags($rawHtml));
                        if ($plain !== '') {
                            $parsed = $this->parseStrongsMetadata($plain, $upper, $isHebrew);
                            foreach ($parsed['related'] as $relKey) {
                                if ($relKey !== $upper) {
                                    $relatedKeys[$relKey] = true;
                                }
                            }
                            $entryPayload = [
                                'module_key'      => $dictMod->key,
                                'module_name'     => $dictMod->name,
                                'strongs'         => $upper,
                                'original'        => $parsed['lemma'],
                                'transliteration' => $parsed['transliteration'],
                                'pronunciation'   => $parsed['pronunciation'],
                                'part_of_speech'  => $isHebrew ? 'Hebrew Lexicon' : 'Greek Lexicon',
                                'definition'      => $plain,
                                'html'            => $rawHtml,
                                'kjv_usage'       => "Source: {$dictMod->name}",
                            ];
                            $allEntries[] = $entryPayload;
                            if ($primary === null) {
                                $primary = $entryPayload;
                            }
                            break;
                        }
                    } catch (\Throwable) {
                        continue;
                    }
                }
            }
        }

        if ($primary === null) {
            $primary = [
                'strongs'         => $upper,
                'original'        => $key,
                'transliteration' => '',
                'pronunciation'   => '',
                'part_of_speech'  => $isHebrew ? 'Hebrew Lexicon' : ($isGreek ? 'Greek Lexicon' : ''),
                'definition'      => 'Install StrongsRealHebrew or StrongsRealGreek SWORD lexicon modules to view full definitions.',
                'kjv_usage'       => '',
            ];
        }

        $related = [];
        foreach (array_slice(array_keys($relatedKeys), 0, 12) as $rel) {
            $related[] = [
                'strongs' => $rel,
                'lemma' => '',
                'transliteration' => '',
                'pronunciation' => '',
            ];
        }

        return [
            'primary' => $primary,
            'all_entries' => $allEntries,
            'related' => $related,
        ];
    }

    /**
     * Extract original script lemma (Greek/Hebrew Unicode), transliteration, phonetic pronunciation,
     * and related Strong's cross-references (H#### / G####) from a Strong's lexicon entry.
     */
    private function parseStrongsMetadata(string $plain, string $strongsKey, bool $isHebrew): array
    {
        $lemma = $strongsKey;
        $translit = '';
        $pronunciation = '';

        // Match Unicode Hebrew (\x{0590}-\x{05FF}) or Greek (\x{0370}-\x{03FF}, \x{1F00}-\x{1FFF})
        $scriptPattern = $isHebrew
            ? '/([\x{0590}-\x{05FF}]+)/u'
            : '/([\x{0370}-\x{03FF}\x{1F00}-\x{1FFF}]+)/u';
        if (preg_match($scriptPattern, $plain, $m)) {
            $lemma = trim($m[1]);
        }

        // Common Strong's format: `00026 ἀγάπη agapē (ag-ah'-pay)` or `translit; pron`
        if (preg_match('/\(([^()]{2,40})\)/u', $plain, $pm)) {
            $pronunciation = trim($pm[1]);
        }
        if ($lemma !== $strongsKey) {
            $afterLemma = substr($plain, (int) strpos($plain, $lemma) + strlen($lemma));
            if (preg_match('/^\s*[,;:]?\s*([A-Za-z\x{00C0}-\x{024F}\'\-]{2,35})/u', $afterLemma, $tm)) {
                $translit = trim($tm[1]);
            }
        }

        $related = [];
        if (preg_match_all('/\b([HG]0?\d{1,5})\b/i', $plain, $rm)) {
            foreach ($rm[1] as $ref) {
                $prefix = strtoupper(substr($ref, 0, 1));
                $num = ltrim(substr($ref, 1), '0') ?: '0';
                $related[] = $prefix . $num;
            }
        }
        $related = array_values(array_unique($related));

        return [
            'lemma' => $lemma,
            'transliteration' => $translit,
            'pronunciation' => $pronunciation,
            'related' => $related,
        ];
    }

    private function computeOccurrences(string $word, ?string $strongs, string $moduleKey): array
    {
        $bible = Module::where('key', $moduleKey)->where('type', 'bible')->first()
            ?? Module::where('type', 'bible')->where('is_installed', true)->first();

        $ot = 0;
        $nt = 0;
        $byBookCounts = [];
        $samples = [];
        $total = 0;

        // First try Strong's-tagged DB occurrence lookup when Strong's key is supplied
        if ($strongs && preg_match('/^[HG]\d+$/i', $strongs)) {
            $likeOp = config('database.default') === 'pgsql' ? 'ILIKE' : 'LIKE';
            $unpadded = substr($strongs, 0, 1) . ltrim(substr($strongs, 1), '0');
            $vQuery = \App\Models\Verse::query();
            if ($bible) {
                $vQuery->where('module_id', $bible->id);
            }
            $vQuery->where(function ($sub) use ($likeOp, $strongs, $unpadded) {
                $sub->where('text_raw', $likeOp, "%{$strongs}%")
                    ->orWhere('text_raw', $likeOp, "%{$unpadded}%")
                    ->orWhere('strongs_data', $likeOp, "%{$strongs}%")
                    ->orWhere('strongs_data', $likeOp, "%{$unpadded}%");
            });

            $dbVerses = $vQuery->limit(500)->get();
            if ($dbVerses->isNotEmpty()) {
                $bookNames = config('bible.osis_to_name', []);
                $total = $dbVerses->count();
                foreach ($dbVerses as $v) {
                    $osis = $v->book_osis_id;
                    $bookName = $bookNames[$osis] ?? $osis;
                    $testament = strtoupper($this->versification->getTestament($osis));
                    if ($testament === 'NT') {
                        $nt++;
                    } else {
                        $ot++;
                    }
                    $byBookCounts[$bookName] = ($byBookCounts[$bookName] ?? 0) + 1;
                    if (count($samples) < 10) {
                        $samples[] = [
                            'reference' => "{$bookName} {$v->chapter_number}:{$v->verse_number}",
                            'book_osis_id' => $osis,
                            'chapter' => $v->chapter_number,
                            'verse' => $v->verse_number,
                            'text' => strip_tags((string) $v->text_raw),
                        ];
                    }
                }
            }
        }

        // Fall back to SWORD FTS5 word occurrence search
        if ($total === 0 && $bible && $this->searcher->hasIndex($bible)) {
            try {
                $res = $this->searcher->search($bible, $word, 500, 0);
                $total = (int) ($res['total'] ?? 0);
                foreach ($res['hits'] ?? [] as $hit) {
                    $osis = $hit['book_osis_id'] ?? '';
                    $bookName = $hit['book_name'] ?? $osis;
                    $testament = strtoupper($this->versification->getTestament($osis));
                    if ($testament === 'NT') {
                        $nt++;
                    } else {
                        $ot++;
                    }
                    $byBookCounts[$bookName] = ($byBookCounts[$bookName] ?? 0) + 1;
                    if (count($samples) < 10) {
                        $samples[] = [
                            'reference' => $hit['reference'] ?? "{$bookName} {$hit['chapter_number']}:{$hit['verse_number']}",
                            'book_osis_id' => $osis,
                            'chapter' => (int) ($hit['chapter_number'] ?? 1),
                            'verse' => (int) ($hit['verse_number'] ?? 1),
                            'text'      => strip_tags((string) ($hit['highlight'] ?? '')),
                        ];
                    }
                }
            } catch (\Throwable) {
                // Fall back to empty stats
            }
        }

        arsort($byBookCounts);
        $byBook = [];
        foreach (array_slice($byBookCounts, 0, 20, true) as $book => $count) {
            $byBook[] = ['book' => $book, 'count' => $count];
        }

        return [
            'stats' => [
                'total'   => $total,
                'ot'      => $ot,
                'nt'      => $nt,
                'by_book' => $byBook,
            ],
            'samples' => $samples,
        ];
    }
}
