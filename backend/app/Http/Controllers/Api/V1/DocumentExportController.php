<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ModuleType;
use App\Models\Module;
use App\Models\Note;
use App\Models\Tag;
use App\Models\TagNote;
use App\Models\Verse;
use App\Models\VerseTag;
use App\Services\Sword\SwordManager;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

/**
 * Ezra-grade rich OOXML (.docx) & unified Ezra CSV document export controller:
 * - Tagged Verse Lists (.docx) grouped by book & contiguous verse ranges
 * - Tagged Verses + Notes + Tag Intro/Conclusion (.docx) with Markdown->OOXML formatting
 * - Book / Chapter 2-Column Word Table (Verse | Markdown Note) + Book-level Note (0:0)
 * - Search Results (.docx)
 * - Ezra Unified User Data CSV (Book, Chapter, Verse, Tags, Tag Groups, Notes)
 */
class DocumentExportController extends BaseApiController
{
    public function __construct(
        protected SwordManager $swordManager,
    ) {}

    /**
     * GET /api/v1/export/docx/tagged-verses?tag_ids=...&include_notes=1&module=KJV
     */
    public function taggedVersesDocx(Request $request): Response
    {
        $userId = $request->user()->id;
        $tagIds = array_values(array_filter(array_map('trim', explode(',', (string) $request->query('tag_ids', '')))));
        $includeNotes = $request->boolean('include_notes', false);
        $moduleKey = (string) $request->query('module', 'KJV');

        $tags = Tag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->when(!empty($tagIds), fn ($q) => $q->whereIn('id', $tagIds))
            ->get();

        $title = $tags->count() === 1
            ? $tags->first()->name
            : ('Tagged Verses (' . $tags->pluck('name')->implode(', ') . ')');

        $rows = VerseTag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->whereIn('tag_id', $tags->pluck('id'))
            ->get();

        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        $canonicalOrder = array_flip(array_keys(config('bible.osis_to_name', [])));
        $bookNames = config('bible.osis_to_name', []);

        $uniqueRefs = [];
        foreach ($rows as $row) {
            $k = "{$row->book_osis_id}.{$row->chapter_number}.{$row->verse_number}";
            $uniqueRefs[$k] = [
                'book' => $row->book_osis_id,
                'chapter' => $row->chapter_number,
                'verse' => $row->verse_number,
            ];
        }
        usort($uniqueRefs, fn ($a, $b) =>
            ($canonicalOrder[$a['book']] ?? 999) <=> ($canonicalOrder[$b['book']] ?? 999)
            ?: ($a['chapter'] <=> $b['chapter'] ?: $a['verse'] <=> $b['verse'])
        );

        $paragraphs = [];
        $paragraphs[] = $this->pHeading($title, 36, '1E3A8A');
        $paragraphs[] = $this->pMeta('Exported on ' . now()->format('F j, Y') . ' — Translation: ' . ($module?->name ?? $moduleKey));

        // Optional Tag Introduction
        $tagNote = $tags->count() === 1
            ? TagNote::where('user_id', $userId)->where('tag_id', $tags->first()->id)->where('is_deleted', false)->first()
            : null;
        if ($includeNotes && $tagNote && !empty($tagNote->introduction)) {
            $paragraphs[] = $this->pHeading('Introduction', 26, '4F46E5');
            foreach ($this->markdownToOoxmlParagraphs($tagNote->introduction) as $mp) {
                $paragraphs[] = $mp;
            }
        }

        // Load notes if requested
        $notesByRef = [];
        if ($includeNotes) {
            $linkedNoteFileId = $tags->count() === 1 ? $tags->first()->note_file_id : null;
            $nQuery = Note::where('user_id', $userId)->where('is_deleted', false);
            $linkedNoteFileId ? $nQuery->where('note_file_id', $linkedNoteFileId) : $nQuery->whereNull('note_file_id');
            foreach ($nQuery->get() as $n) {
                $notesByRef["{$n->book_osis_id}.{$n->chapter_number}.{$n->verse_start}"] = $n->content;
            }
        }

        // Group by book and contiguous verse blocks
        $byBook = [];
        foreach ($uniqueRefs as $ref) {
            $byBook[$ref['book']][] = $ref;
        }

        foreach ($byBook as $book => $refs) {
            $bookTitle = $bookNames[$book] ?? $book;
            $paragraphs[] = $this->pHeading($bookTitle, 28, '1F2937');

            foreach ($this->groupContiguousBlocks($refs) as $block) {
                $first = $block[0];
                $last = $block[count($block) - 1];
                $rangeLabel = $first['verse'] === $last['verse']
                    ? "{$bookTitle} {$first['chapter']}:{$first['verse']}"
                    : "{$bookTitle} {$first['chapter']}:{$first['verse']}-{$last['verse']}";

                $paragraphs[] = $this->pHeading($rangeLabel, 22, '2779AA');
                foreach ($block as $r) {
                    $vText = $this->resolveVerseText($module, $r['book'], $r['chapter'], $r['verse']);
                    $color = $includeNotes ? '2779AA' : '111827';
                    $paragraphs[] = $this->pVerse($r['verse'], $vText, $color);

                    if ($includeNotes) {
                        $noteContent = $notesByRef["{$r['book']}.{$r['chapter']}.{$r['verse']}"] ?? null;
                        if ($noteContent) {
                            foreach ($this->markdownToOoxmlParagraphs($noteContent) as $mp) {
                                $paragraphs[] = $mp;
                            }
                        }
                    }
                }
            }
        }

        // Optional Tag Conclusion
        if ($includeNotes && $tagNote && !empty($tagNote->conclusion)) {
            $paragraphs[] = $this->pHeading('Conclusion', 26, '4F46E5');
            foreach ($this->markdownToOoxmlParagraphs($tagNote->conclusion) as $mp) {
                $paragraphs[] = $mp;
            }
        }

        // Bible translation copyright/license footer
        $paragraphs[] = $this->pMeta($this->translationCopyrightFooter($module, $moduleKey));

        $slug = preg_replace('/[^a-z0-9]+/i', '_', strtolower($title)) ?: 'tagged_verses';
        $filename = now()->format('Y_m_d') . "__{$slug}.docx";

        return $this->buildDocxResponse($paragraphs, $filename);
    }

    /**
     * Ezra 2-Column Book/Chapter Notes DOCX Table (Left: Verse | Right: Markdown Note) + Book Note (0:0).
     * GET /api/v1/export/docx/book-notes?book=John&chapter=3&module=KJV&note_file_id=
     */
    public function bookNotesDocx(Request $request): Response
    {
        $userId = $request->user()->id;
        $book = (string) $request->query('book', 'Gen');
        $chapter = $request->query('chapter') ? (int) $request->query('chapter') : null;
        $moduleKey = (string) $request->query('module', 'KJV');
        $noteFileId = $request->query('note_file_id');

        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        $bookName = config("bible.osis_to_name.{$book}", $book);
        $title = $chapter ? "{$bookName} {$chapter} — Study Notes" : "{$bookName} — Study Notes";

        $notesQuery = Note::where('user_id', $userId)
            ->where('is_deleted', false)
            ->where('book_osis_id', $book);

        if ($noteFileId) {
            $notesQuery->where('note_file_id', $noteFileId);
        } else {
            $notesQuery->whereNull('note_file_id');
        }

        $allNotes = $notesQuery->orderBy('chapter_number')->orderBy('verse_start')->get();
        $bookLevelNote = $allNotes->first(fn ($n) => $n->chapter_number === 0 && $n->verse_start === 0);

        $paragraphs = [];
        $paragraphs[] = $this->pHeading($title, 36, '1E3A8A');
        $paragraphs[] = $this->pMeta('Exported on ' . now()->format('F j, Y') . ' — Translation: ' . ($module?->name ?? $moduleKey));

        if ($bookLevelNote && trim((string) $bookLevelNote->content) !== '') {
            $paragraphs[] = $this->pHeading("{$bookName} — Book Notes", 26, '4F46E5');
            foreach ($this->markdownToOoxmlParagraphs($bookLevelNote->content) as $mp) {
                $paragraphs[] = $mp;
            }
        }

        $verseNotes = $allNotes->filter(fn ($n) => $n->chapter_number > 0 && ($chapter === null || $n->chapter_number === $chapter));
        $byChapter = $verseNotes->groupBy('chapter_number');

        foreach ($byChapter as $chNum => $chNotes) {
            $paragraphs[] = $this->pHeading("{$bookName} {$chNum}", 26, '1F2937');
            $rowsXml = '';
            foreach ($chNotes as $note) {
                $vText = $this->resolveVerseText($module, $book, (int) $chNum, (int) $note->verse_start);
                $leftCell = '<w:tc><w:tcPr><w:tcW w:w="4500" w:type="dxa"/></w:tcPr>'
                    . $this->pVerse((int) $note->verse_start, $vText, '111827')
                    . '</w:tc>';
                $rightInner = implode('', $this->markdownToOoxmlParagraphs((string) $note->content));
                $rightCell = '<w:tc><w:tcPr><w:tcW w:w="4500" w:type="dxa"/></w:tcPr>'
                    . ($rightInner ?: '<w:p/>')
                    . '</w:tc>';
                $rowsXml .= '<w:tr><w:trPr><w:cantSplit/></w:trPr>' . $leftCell . $rightCell . '</w:tr>';
            }

            $paragraphs[] = '<w:tbl><w:tblPr><w:tblBorders>'
                . '<w:top w:val="single" w:sz="4" w:color="CBD5E1"/>'
                . '<w:bottom w:val="single" w:sz="4" w:color="CBD5E1"/>'
                . '<w:insideH w:val="single" w:sz="4" w:color="E2E8F0"/>'
                . '<w:insideV w:val="single" w:sz="4" w:color="E2E8F0"/>'
                . '</w:tblBorders></w:tblPr>' . $rowsXml . '</w:tbl>';
        }

        $paragraphs[] = $this->pMeta($this->translationCopyrightFooter($module, $moduleKey));

        $filename = now()->format('Y_m_d') . "__notes_{$book}" . ($chapter ? "_{$chapter}" : '') . '.docx';
        return $this->buildDocxResponse($paragraphs, $filename);
    }

    /**
     * Ezra Search Results DOCX export.
     * GET /api/v1/export/docx/search?q=love&module=KJV
     */
    public function searchResultsDocx(Request $request): Response
    {
        $q = trim((string) $request->query('q', ''));
        $moduleKey = (string) $request->query('module', 'KJV');
        $module = Module::where('key', $moduleKey)->where('is_installed', true)->first()
            ?? Module::where('type', ModuleType::Bible)->where('is_installed', true)->first();

        $likeOp = config('database.default') === 'pgsql' ? 'ILIKE' : 'LIKE';
        $verses = Verse::when($module, fn ($query) => $query->where('module_id', $module->id))
            ->when($q !== '', fn ($query) => $query->where('text_raw', $likeOp, "%{$q}%"))
            ->orderBy('book_osis_id')
            ->orderBy('chapter_number')
            ->orderBy('verse_number')
            ->limit(250)
            ->get();

        $bookNames = config('bible.osis_to_name', []);
        $paragraphs = [
            $this->pHeading("Search Results: \"{$q}\"", 36, '1E3A8A'),
            $this->pMeta(count($verses) . ' verses — Translation: ' . ($module?->name ?? $moduleKey)),
        ];

        foreach ($verses as $v) {
            $ref = ($bookNames[$v->book_osis_id] ?? $v->book_osis_id) . " {$v->chapter_number}:{$v->verse_number}";
            $paragraphs[] = $this->pHeading($ref, 22, '2779AA');
            $paragraphs[] = $this->pVerse($v->verse_number, strip_tags((string) $v->text_raw), '111827');
        }

        $paragraphs[] = $this->pMeta($this->translationCopyrightFooter($module, $moduleKey));
        return $this->buildDocxResponse($paragraphs, now()->format('Y_m_d') . '__search_results.docx');
    }

    /**
     * Ezra Unified User Data CSV Export (Book, Chapter, Verse, Tags, Tag Groups, Notes).
     * GET /api/v1/export/csv/ezra
     */
    public function ezraCsv(Request $request): Response
    {
        $userId = $request->user()->id;

        $verseTags = VerseTag::where('user_id', $userId)
            ->where('is_deleted', false)
            ->with(['tag.tagGroups'])
            ->get();

        $notes = Note::where('user_id', $userId)
            ->where('is_deleted', false)
            ->get();

        $rowsByRef = [];
        foreach ($verseTags as $vt) {
            $key = "{$vt->book_osis_id}.{$vt->chapter_number}.{$vt->verse_number}";
            if (!isset($rowsByRef[$key])) {
                $rowsByRef[$key] = [
                    'book' => $vt->book_osis_id,
                    'chapter' => $vt->chapter_number,
                    'verse' => $vt->verse_number,
                    'tags' => [],
                    'groups' => [],
                    'notes' => [],
                ];
            }
            if ($vt->tag) {
                $rowsByRef[$key]['tags'][$vt->tag->name] = true;
                foreach ($vt->tag->tagGroups as $g) {
                    if (!$g->is_deleted) {
                        $rowsByRef[$key]['groups'][$g->title] = true;
                    }
                }
            }
        }

        foreach ($notes as $n) {
            $key = "{$n->book_osis_id}.{$n->chapter_number}.{$n->verse_start}";
            if (!isset($rowsByRef[$key])) {
                $rowsByRef[$key] = [
                    'book' => $n->book_osis_id,
                    'chapter' => $n->chapter_number,
                    'verse' => $n->verse_start,
                    'tags' => [],
                    'groups' => [],
                    'notes' => [],
                ];
            }
            $rowsByRef[$key]['notes'][] = (string) $n->content;
        }

        $csvEscape = static fn (string $v): string => '"' . str_replace('"', '""', $v) . '"';
        $lines = ['Book;Chapter;Verse;Tags;TagGroups;Notes'];

        foreach ($rowsByRef as $r) {
            $lines[] = implode(';', [
                $csvEscape((string) $r['book']),
                $r['chapter'],
                $r['verse'],
                $csvEscape(implode(', ', array_keys($r['tags']))),
                $csvEscape(implode(', ', array_keys($r['groups']))),
                $csvEscape(implode(' | ', $r['notes'])),
            ]);
        }

        return response(implode("\n", $lines))
            ->header('Content-Type', 'text/csv; charset=utf-8')
            ->header('Content-Disposition', 'attachment; filename="hisword_ezra_user_data_export.csv"');
    }

    private function groupContiguousBlocks(array $refs): array
    {
        $blocks = [];
        $current = [];
        foreach ($refs as $r) {
            if (empty($current)) {
                $current[] = $r;
                continue;
            }
            $prev = $current[count($current) - 1];
            if ($prev['chapter'] === $r['chapter'] && $r['verse'] === $prev['verse'] + 1) {
                $current[] = $r;
            } else {
                $blocks[] = $current;
                $current = [$r];
            }
        }
        if (!empty($current)) {
            $blocks[] = $current;
        }
        return $blocks;
    }

    private function xmlEscape(string $s): string
    {
        return htmlspecialchars($s, ENT_XML1 | ENT_QUOTES, 'UTF-8');
    }

    private function pHeading(string $text, int $sizeHalfPt, string $hexColor): string
    {
        return '<w:p><w:r><w:rPr><w:b/><w:sz w:val="' . $sizeHalfPt . '"/><w:color w:val="' . $hexColor . '"/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape($text) . '</w:t></w:r></w:p>';
    }

    private function pMeta(string $text): string
    {
        return '<w:p><w:r><w:rPr><w:i/><w:sz w:val="18"/><w:color w:val="6B7280"/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape($text) . '</w:t></w:r></w:p>';
    }

    private function pVerse(int $verseNum, string $text, string $hexColor): string
    {
        return '<w:p>'
            . '<w:r><w:rPr><w:vertAlign w:val="superscript"/><w:sz w:val="16"/><w:color w:val="6B7280"/></w:rPr><w:t xml:space="preserve">' . $verseNum . ' </w:t></w:r>'
            . '<w:r><w:rPr><w:color w:val="' . $hexColor . '"/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape($text) . '</w:t></w:r>'
            . '</w:p>';
    }

    /**
     * Convert Markdown notes (headings, bold, italic, code, blockquotes, bullets) into styled OOXML paragraphs.
     */
    private function markdownToOoxmlParagraphs(string $markdown): array
    {
        $out = [];
        foreach (preg_split('/\r?\n/', $markdown) as $line) {
            $trimmed = trim($line);
            if ($trimmed === '') {
                continue;
            }
            if (preg_match('/^#{1,3}\s+(.+)$/', $trimmed, $m)) {
                $out[] = $this->pHeading($m[1], 24, '1F2937');
            } elseif (str_starts_with($trimmed, '> ')) {
                $out[] = '<w:p><w:pPr><w:pBdr><w:left w:val="single" w:sz="12" w:space="8" w:color="4F46E5"/></w:pBdr></w:pPr>'
                    . '<w:r><w:rPr><w:i/><w:color w:val="4B5563"/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape(substr($trimmed, 2)) . '</w:t></w:r></w:p>';
            } elseif (preg_match('/^[-*]\s+(.+)$/', $trimmed, $m)) {
                $out[] = '<w:p><w:r><w:t xml:space="preserve">• </w:t></w:r>' . $this->inlineMarkdownRuns($m[1]) . '</w:p>';
            } else {
                $out[] = '<w:p>' . $this->inlineMarkdownRuns($trimmed) . '</w:p>';
            }
        }
        return $out;
    }

    private function inlineMarkdownRuns(string $text): string
    {
        $parts = preg_split('/(\*\*[^*]+\*\*|\*[^*]+\*|`[^`]+`)/', $text, -1, PREG_SPLIT_DELIM_CAPTURE);
        $runs = '';
        foreach ($parts ?: [$text] as $seg) {
            if ($seg === '') {
                continue;
            }
            if (str_starts_with($seg, '**') && str_ends_with($seg, '**')) {
                $runs .= '<w:r><w:rPr><w:b/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape(substr($seg, 2, -2)) . '</w:t></w:r>';
            } elseif (str_starts_with($seg, '*') && str_ends_with($seg, '*')) {
                $runs .= '<w:r><w:rPr><w:i/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape(substr($seg, 1, -1)) . '</w:t></w:r>';
            } elseif (str_starts_with($seg, '`') && str_ends_with($seg, '`')) {
                $runs .= '<w:r><w:rPr><w:highlight w:val="yellow"/></w:rPr><w:t xml:space="preserve">' . $this->xmlEscape(substr($seg, 1, -1)) . '</w:t></w:r>';
            } else {
                $runs .= '<w:r><w:t xml:space="preserve">' . $this->xmlEscape($seg) . '</w:t></w:r>';
            }
        }
        return $runs;
    }

    private function translationCopyrightFooter(?Module $module, string $fallbackKey): string
    {
        $name = $module?->name ?? $fallbackKey;
        $meta = is_array($module?->meta) ? $module->meta : [];
        $license = $meta['distribution_license'] ?? $meta['copyright'] ?? 'Public Domain / SWORD Module';
        return "Scripture quotations taken from {$name} ({$license}). Generated by HisWord.";
    }

    private function resolveVerseText(?Module $module, string $book, int $chapter, int $verse): string
    {
        if ($module && $this->swordManager->hasDataFiles($module)) {
            try {
                $res = $this->swordManager->readVerse($module, $book, $chapter, $verse);
                $text = trim((string) ($res['plain'] ?? strip_tags($res['html'] ?? '')));
                if ($text !== '') {
                    return $text;
                }
            } catch (\Throwable) {
                // fallback
            }
        }

        $dbVerse = Verse::when($module, fn ($q) => $q->where('module_id', $module->id))
            ->where('book_osis_id', $book)
            ->where('chapter_number', $chapter)
            ->where('verse_number', $verse)
            ->value('text_raw');

        return trim(strip_tags((string) ($dbVerse ?? '')));
    }

    private function buildDocxResponse(array $paragraphs, string $filename): Response
    {
        $documentXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
            . '<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>'
            . implode('', $paragraphs)
            . '<w:sectPr/></w:body></w:document>';

        $contentTypesXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
            . '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">'
            . '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>'
            . '<Default Extension="xml" ContentType="application/xml"/>'
            . '<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>'
            . '</Types>';

        $relsXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>'
            . '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
            . '<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>'
            . '</Relationships>';

        $tmpFile = tempnam(sys_get_temp_dir(), 'hisword_ezra_docx_');
        $zip = new \ZipArchive();
        $zip->open($tmpFile, \ZipArchive::CREATE | \ZipArchive::OVERWRITE);
        $zip->addFromString('[Content_Types].xml', $contentTypesXml);
        $zip->addFromString('_rels/.rels', $relsXml);
        $zip->addFromString('word/document.xml', $documentXml);
        $zip->close();

        $binary = (string) file_get_contents($tmpFile);
        @unlink($tmpFile);

        return response($binary)
            ->header('Content-Type', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document')
            ->header('Content-Disposition', "attachment; filename=\"{$filename}\"");
    }
}
