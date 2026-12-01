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
     * Get live SWORD-backed word study data for a Strong's number or word.
     */
    public function show(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'word'    => ['required', 'string', 'max:100'],
            'strongs' => ['sometimes', 'nullable', 'string', 'max:20'],
            'module'  => ['sometimes', 'nullable', 'string', 'max:50'],
        ]);

        $word = trim($validated['word']);
        $strongs = isset($validated['strongs']) ? strtoupper(trim($validated['strongs'])) : null;
        $bibleModuleKey = $validated['module'] ?? 'KJV';

        $definition = $this->lookupLexiconDefinition($strongs ?? $word);
        $occurrences = $this->computeOccurrences($word, $bibleModuleKey);

        return response()->json([
            'word'             => $word,
            'strongs'          => $strongs,
            'definition'       => $definition,
            'occurrences'      => $occurrences['stats'],
            'related_words'    => [],
            'cross_references' => $occurrences['samples'],
        ]);
    }

    private function lookupLexiconDefinition(string $key): array
    {
        $upper = strtoupper(trim($key));
        $isHebrew = str_starts_with($upper, 'H') && ctype_digit(substr($upper, 1));
        $isGreek = str_starts_with($upper, 'G') && ctype_digit(substr($upper, 1));

        if ($isHebrew || $isGreek) {
            $numPadded = str_pad(substr($upper, 1), 5, '0', STR_PAD_LEFT);
            $numPlain = ltrim(substr($upper, 1), '0') ?: '0';

            $candidates = Module::where('type', 'dictionary')
                ->where('is_installed', true)
                ->get()
                ->filter(function (Module $m) use ($isHebrew) {
                    $k = strtolower($m->key);
                    return $isHebrew ? str_contains($k, 'hebrew') : str_contains($k, 'greek');
                });

            foreach ($candidates as $dictMod) {
                if (! $this->swordManager->hasDataFiles($dictMod)) {
                    continue;
                }
                foreach ([$numPadded, $upper, $numPlain, ($isHebrew ? 'H' : 'G') . $numPadded] as $lookupKey) {
                    try {
                        $entry = $this->swordManager->readDictionaryEntry($dictMod, $lookupKey);
                        $plain = trim(strip_tags((string) ($entry['html'] ?? $entry['raw'] ?? '')));
                        if ($plain !== '') {
                            return [
                                'strongs'         => $upper,
                                'original'        => $upper,
                                'transliteration' => '',
                                'pronunciation'   => '',
                                'part_of_speech'  => $isHebrew ? 'Hebrew Lexicon' : 'Greek Lexicon',
                                'definition'      => $plain,
                                'kjv_usage'       => "Source: {$dictMod->name}",
                            ];
                        }
                    } catch (\Throwable) {
                        continue;
                    }
                }
            }
        }

        return [
            'strongs'         => $upper,
            'original'        => $key,
            'transliteration' => '',
            'pronunciation'   => '',
            'part_of_speech'  => '',
            'definition'      => 'Install StrongsRealHebrew or StrongsRealGreek SWORD lexicon modules to view full definitions.',
            'kjv_usage'       => '',
        ];
    }

    private function computeOccurrences(string $word, string $moduleKey): array
    {
        $bible = Module::where('key', $moduleKey)->where('type', 'bible')->first()
            ?? Module::where('type', 'bible')->where('is_installed', true)->first();

        $ot = 0;
        $nt = 0;
        $byBookCounts = [];
        $samples = [];
        $total = 0;

        if ($bible && $this->searcher->hasIndex($bible)) {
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
                    if (count($samples) < 8) {
                        $samples[] = [
                            'reference' => $hit['reference'] ?? "{$bookName} {$hit['chapter_number']}:{$hit['verse_number']}",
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
        foreach (array_slice($byBookCounts, 0, 15, true) as $book => $count) {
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
