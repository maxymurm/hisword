<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Book;
use App\Models\Chapter;
use App\Models\Module;
use App\Models\Verse;
use App\Services\BibleReaderFactory;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class BibleController extends BaseApiController
{
    public function __construct(
        private BibleReaderFactory $readerFactory,
    ) {}

    /**
     * Read a chapter from a SWORD module.
     *
     * GET /api/v1/read/{moduleKey}/{book}/{chapter}?verse={verse}
     */
    public function read(Request $request, string $moduleKey, string $book, int $chapter): JsonResponse
    {
        $module = Module::where('key', $moduleKey)->firstOrFail();
        $verse = $request->integer('verse');

        if ($verse > 0) {
            $data = $this->readerFactory->readVerse($module, $book, $chapter, $verse);

            return $this->success([
                'module' => $moduleKey,
                'book' => $book,
                'chapter' => $chapter,
                'verse' => $verse,
                'text' => $data,
            ]);
        }

        $verses = $this->readerFactory->readChapter($module, $book, $chapter);

        $pericopes = [];
        foreach ($verses as $vNum => $entry) {
            if (is_array($entry) && !empty($entry['raw']) && preg_match_all('/<title\b[^>]*>(.*?)<\/title>/is', $entry['raw'], $matches)) {
                foreach ($matches[1] as $titleHtml) {
                    $clean = trim(strip_tags($titleHtml));
                    if ($clean !== '') {
                        $pericopes[] = ['verse' => (int) $vNum, 'title' => $clean];
                    }
                }
            }
        }

        return $this->success([
            'module' => $moduleKey,
            'book' => $book,
            'chapter' => $chapter,
            'verse_count' => count($verses),
            'verses' => $verses,
            'pericopes' => $pericopes,
            'navigation' => [
                'prev_chapter' => $chapter > 1 ? $chapter - 1 : null,
                'next_chapter' => $chapter + 1,
            ],
        ]);
    }

    /**
     * Lookup a verse by canonical ARI (AB.3): GET /api/v1/verses/ari/{ari}?version=KJV
     */
    public function showByAri(Request $request, int $ari): JsonResponse
    {
        $decoded = \App\Support\AriHelper::decode($ari);
        $moduleKey = (string) ($request->query('version') ?? $request->query('module') ?? 'KJV');
        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', \App\Enums\ModuleType::Bible)->where('is_installed', true)->firstOrFail();

        $verseNum = max(1, $decoded['verse']);
        $data = $this->readerFactory->readVerse($module, $decoded['osis'], $decoded['chapter'], $verseNum);

        return $this->success([
            'ari' => $ari,
            'module' => $module->key,
            'book_id' => $decoded['book_id'],
            'book_osis_id' => $decoded['osis'],
            'book_name' => $decoded['name'],
            'chapter' => $decoded['chapter'],
            'verse' => $verseNum,
            'reference' => "{$decoded['name']} {$decoded['chapter']}:{$verseNum}",
            'text' => $data,
        ]);
    }

    /**
     * List books for a module.
     */
    public function books(string $module): JsonResponse
    {
        $mod = Module::where('key', $module)->orWhere('id', $module)->firstOrFail();

        $books = $mod->books()
            ->orderBy('book_order')
            ->get(['id', 'osis_id', 'name', 'abbreviation', 'testament', 'book_order', 'chapter_count']);

        return $this->success($books);
    }

    /**
     * List chapters for a book.
     */
    public function chapters(int $book): JsonResponse
    {
        $bookModel = Book::findOrFail($book);

        $chapters = $bookModel->chapters()
            ->orderBy('chapter_number')
            ->get(['id', 'chapter_number', 'verse_count']);

        return $this->success($chapters);
    }

    /**
     * List verses for a chapter.
     */
    public function verses(int $chapter): JsonResponse
    {
        $chapterModel = Chapter::findOrFail($chapter);

        $verses = Verse::where('module_id', $chapterModel->book->module_id)
            ->where('book_osis_id', $chapterModel->book->osis_id)
            ->where('chapter_number', $chapterModel->chapter_number)
            ->orderBy('verse_number')
            ->get(['id', 'verse_number', 'text_raw', 'text_rendered', 'strongs_data', 'footnotes', 'cross_refs']);

        return $this->success($verses);
    }

    /**
     * Show a single verse.
     */
    public function showVerse(int $verse): JsonResponse
    {
        $v = Verse::findOrFail($verse);

        return $this->success($v);
    }

    /**
     * Book-wide Section Headers Outline + SWORD Book Introduction (Ezra Navigation Pane).
     * GET /api/v1/read/{module}/{book}/headers
     */
    public function bookHeaders(string $module, string $book): JsonResponse
    {
        $mod = Module::where('key', $module)->orWhere('id', $module)->firstOrFail();
        $swordManager = app(\App\Services\Sword\SwordManager::class);
        $versification = $swordManager->getVersification($mod);
        $chapterCount = max(1, $versification->getChapterCount($book));

        $bookIntro = null;
        $headers = [];

        if ($swordManager->hasDataFiles($mod)) {
            try {
                $introRes = $swordManager->readVerse($mod, $book, 0, 0);
                $introHtml = trim((string) ($introRes['html'] ?? $introRes['plain'] ?? ''));
                if ($introHtml !== '') {
                    $bookIntro = $introHtml;
                }
            } catch (\Throwable) {
                $bookIntro = null;
            }

            for ($ch = 1; $ch <= $chapterCount; $ch++) {
                try {
                    $chVerses = $swordManager->readChapter($mod, $book, $ch);
                    foreach ($chVerses as $vNum => $vData) {
                        $raw = is_array($vData) ? (string) ($vData['raw'] ?? '') : '';
                        if ($raw !== '' && preg_match_all('/<title[^>]*>(.*?)<\/title>/is', $raw, $m)) {
                            foreach ($m[1] as $titleHtml) {
                                $clean = trim(strip_tags($titleHtml));
                                if ($clean !== '') {
                                    $headers[] = [
                                        'chapter' => $ch,
                                        'verse' => (int) $vNum,
                                        'title' => $clean,
                                    ];
                                }
                            }
                        }
                    }
                } catch (\Throwable) {
                    continue;
                }
            }
        }

        return $this->success([
            'module_key' => $mod->key,
            'book_osis_id' => $book,
            'book_name' => config("bible.osis_to_name.{$book}", $book),
            'chapter_count' => $chapterCount,
            'book_intro' => $bookIntro,
            'headers' => $headers,
        ]);
    }
}
