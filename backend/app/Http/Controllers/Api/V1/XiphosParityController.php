<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\Bookmark;
use App\Models\BookmarkFolder;
use App\Models\Module;
use App\Services\Sword\Passage\PassageParser;
use App\Services\Sword\Readers\RawFilesReader;
use App\Services\Sword\SwordManager;
use App\Services\Sword\SwordSearcher;
use App\Services\Xiphos\PassageExportService;
use App\Services\Xiphos\PrayerJournalService;
use App\Services\Xiphos\SwordBookmarkXmlService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\BinaryFileResponse;
use Symfony\Component\HttpFoundation\Response;
use ZipArchive;

/**
 * Unified API controller for Xiphos (`XI.1`–`XI.11`) and BibleTime (`BT.1`, `BT.4`–`BT.7`)
 * study studio features: Prayer Lists/Journals + RW GenBook export, Verse Lists,
 * Passage Exporter (HTML/Plain/Markdown/LaTeX), Multi-Module Search & Analysis,
 * `<SwordBookmarks>` XML Import/Export, Module Archive `.zip` & Index Maintenance,
 * Batch Mag Info Resolver, and Writable SWORD `RawFiles` Personal Commentary.
 */
class XiphosParityController extends Controller
{
    public function __construct(
        private readonly SwordManager $swordManager,
        private readonly SwordSearcher $swordSearcher,
        private readonly PassageParser $passageParser,
        private readonly PrayerJournalService $prayerJournalService,
        private readonly SwordBookmarkXmlService $bookmarkXmlService,
        private readonly PassageExportService $passageExportService,
    ) {}

    // ── XI.1: Prayer Lists & Journals (6 Templates + Portable SWORD RawGenBook Export) ──

    public function prayerTemplates(Request $request): JsonResponse
    {
        $template = $request->query('template');
        if ($template !== null) {
            return response()->json([
                'template' => $template,
                'nodes' => $this->prayerJournalService->generateTemplate((string) $template, (string) $request->query('title', 'My Journal')),
            ]);
        }

        return response()->json(['templates' => PrayerJournalService::TEMPLATES]);
    }

    public function exportPrayerJournalSword(Request $request): BinaryFileResponse
    {
        $data = $request->validate([
            'module_key' => 'required|string|max:40',
            'description' => 'nullable|string|max:200',
            'nodes' => 'required|array|min:1',
            'nodes.*.id' => 'required|string',
            'nodes.*.parent_id' => 'nullable|string',
            'nodes.*.title' => 'required|string',
            'nodes.*.content' => 'nullable|string',
        ]);

        $tmpZip = tempnam(sys_get_temp_dir(), 'hisword_prayer_') . '.zip';
        $this->prayerJournalService->exportAsSwordGenBookZip(
            $data['module_key'],
            $data['description'] ?? $data['module_key'],
            $data['nodes'],
            $tmpZip,
        );

        return response()->download($tmpZip, strtolower(preg_replace('/[^A-Za-z0-9_]/', '', $data['module_key']) ?: 'journal') . '.zip')
            ->deleteFileAfterSend(true);
    }

    // ── XI.2: Dedicated Interactive Verse List Parser & Exporter ──

    public function parseVerseList(Request $request): JsonResponse
    {
        $data = $request->validate([
            'references' => 'required|string|max:4000',
            'module' => 'nullable|string|max:64',
            'format' => 'nullable|string|in:json,html,plain,xml',
            'with_scripture' => 'nullable|boolean',
        ]);

        $moduleKey = $data['module'] ?? 'KJV';
        $module = Module::whereRaw('LOWER(key) = ?', [strtolower($moduleKey)])->first();
        $v11n = $module?->versification ?? 'KJV';
        $verses = $this->passageParser->expandToVerses($data['references'], $v11n, 500);

        $entries = [];
        foreach ($verses as $v) {
            $text = '';
            if ($module && $this->swordManager->hasDataFiles($module)) {
                try {
                    $read = $this->swordManager->readVerse($module, $v['book'], $v['chapter'], $v['verse']);
                    $text = (string) ($read['plain'] ?? '');
                } catch (\Throwable) {
                }
            }
            $entries[] = [
                'book' => $v['book'],
                'chapter' => $v['chapter'],
                'verse' => $v['verse'],
                'osis' => "{$v['book']}.{$v['chapter']}.{$v['verse']}",
                'reference' => "{$v['book']} {$v['chapter']}:{$v['verse']}",
                'text' => $text,
            ];
        }

        $fmt = strtolower((string) ($data['format'] ?? 'json'));
        if ($fmt === 'xml') {
            $xml = $this->bookmarkXmlService->exportXml([], array_map(fn ($e) => [
                'key' => $e['osis'],
                'modulename' => $moduleKey,
                'description' => $e['reference'],
            ], $entries));

            return response()->json(['entries' => $entries, 'exported' => $xml, 'format' => 'xml']);
        }
        if ($fmt === 'html' || $fmt === 'plain') {
            $formatted = $this->bookmarkXmlService->exportFormatted(
                array_map(fn ($e) => [
                    'key' => $e['reference'],
                    'modulename' => $moduleKey,
                    'description' => '',
                    'scripture' => $e['text'],
                ], $entries),
                'Verse List',
                $fmt,
                (bool) ($data['with_scripture'] ?? true),
            );

            return response()->json(['entries' => $entries, 'exported' => $formatted, 'format' => $fmt]);
        }

        return response()->json(['module' => $moduleKey, 'count' => count($entries), 'entries' => $entries]);
    }

    // ── XI.3 & BT.6: Passage Exporter (HTML / Plain / Markdown / LaTeX + Multi-Work Parallel) ──

    public function exportPassage(Request $request): JsonResponse
    {
        $data = $request->validate([
            'reference' => 'required|string|max:500',
            'module' => 'nullable|string|max:64',
            'modules' => 'nullable|array|max:6',
            'modules.*' => 'string|max:64',
            'format' => 'nullable|string|in:html,plain,markdown,md,latex,tex',
            'verse_numbers' => 'nullable|boolean',
            'include_version' => 'nullable|boolean',
            'reference_last' => 'nullable|boolean',
            'verse_per_line' => 'nullable|boolean',
            'reference_only' => 'nullable|boolean',
        ]);

        $keys = $data['modules'] ?? [$data['module'] ?? 'KJV'];
        $modules = [];
        foreach ($keys as $k) {
            $m = Module::whereRaw('LOWER(key) = ?', [strtolower($k)])->first();
            if ($m) {
                $modules[] = $m;
            } else {
                $stub = new Module(['key' => $k, 'name' => $k, 'versification' => 'KJV']);
                $modules[] = $stub;
            }
        }

        $result = $this->passageExportService->export($modules, $data['reference'], $data);

        return response()->json($result);
    }

    // ── XI.4 & BT.4: Multi-Module Search (Regex / Attribute / Custom Range / Search-Within / Analysis) ──

    public function multiModuleSearch(Request $request): JsonResponse
    {
        $data = $request->validate([
            'query' => 'required|string|max:300',
            'modules' => 'required|array|min:1|max:8',
            'modules.*' => 'string|max:64',
            'search_type' => 'nullable|string|in:multi_word,phrase,regex,attribute',
            'attribute_field' => 'nullable|string|in:footnote,morph,lemma,strong,heading,xref',
            'range' => 'nullable|string|max:300',
            'within_refs' => 'nullable|array',
            'case_sensitive' => 'nullable|boolean',
            'whole_word' => 'nullable|boolean',
            'limit' => 'nullable|integer|min:1|max:200',
            'offset' => 'nullable|integer|min:0',
        ]);

        $results = [];
        $analysisBooks = [];

        foreach ($data['modules'] as $modKey) {
            $module = Module::whereRaw('LOWER(key) = ?', [strtolower($modKey)])->first();
            if (!$module) {
                $results[$modKey] = ['hits' => [], 'total' => 0, 'book_stats' => [], 'indexed' => false];
                continue;
            }

            $res = $this->swordSearcher->search(
                module: $module,
                query: $data['query'],
                limit: (int) ($data['limit'] ?? 25),
                offset: (int) ($data['offset'] ?? 0),
                searchType: (string) ($data['search_type'] ?? 'multi_word'),
                caseSensitive: (bool) ($data['case_sensitive'] ?? false),
                wholeWord: (bool) ($data['whole_word'] ?? false),
                rangeExpression: $data['range'] ?? null,
                withinRefs: $data['within_refs'] ?? null,
                attributeField: $data['attribute_field'] ?? null,
            );
            $res['indexed'] = $this->swordSearcher->hasIndex($module);
            $results[$modKey] = $res;

            foreach ($res['book_stats'] as $book => $cnt) {
                $analysisBooks[$book][$modKey] = $cnt;
            }
        }

        return response()->json([
            'query' => $data['query'],
            'modules' => $data['modules'],
            'results' => $results,
            'analysis' => [
                'books' => $analysisBooks,
                'totals' => array_map(fn ($r) => $r['total'], $results),
            ],
        ]);
    }

    public function exportSearchAnalysis(Request $request): Response
    {
        $data = $request->validate([
            'query' => 'required|string|max:300',
            'modules' => 'required|array|min:1|max:8',
            'modules.*' => 'string|max:64',
            'format' => 'nullable|string|in:csv,html',
        ]);

        $searchRes = $this->multiModuleSearch($request)->getData(true);
        $books = $searchRes['analysis']['books'] ?? [];
        $mods = $data['modules'];
        $fmt = strtolower((string) ($data['format'] ?? 'csv'));

        if ($fmt === 'html') {
            $html = '<!DOCTYPE html><html><head><meta charset="utf-8"><title>Search Analysis: '
                . htmlspecialchars($data['query'], ENT_QUOTES, 'UTF-8')
                . '</title><style>body{font-family:sans-serif;padding:24px}table{border-collapse:collapse;width:100%}th,td{border:1px solid #cbd5e1;padding:6px 10px;text-align:left}</style></head><body>'
                . '<h2>Search Analysis: ' . htmlspecialchars($data['query'], ENT_QUOTES, 'UTF-8') . '</h2><table><thead><tr><th>Book</th>';
            foreach ($mods as $m) {
                $html .= '<th>' . htmlspecialchars($m, ENT_QUOTES, 'UTF-8') . '</th>';
            }
            $html .= '</tr></thead><tbody>';
            foreach ($books as $bk => $counts) {
                $html .= '<tr><td>' . htmlspecialchars($bk, ENT_QUOTES, 'UTF-8') . '</td>';
                foreach ($mods as $m) {
                    $html .= '<td>' . ((int) ($counts[$m] ?? 0)) . '</td>';
                }
                $html .= '</tr>';
            }
            $html .= '</tbody></table></body></html>';

            return response($html, 200, ['Content-Type' => 'text/html; charset=UTF-8']);
        }

        $csvLines = ['Book,' . implode(',', $mods)];
        foreach ($books as $bk => $counts) {
            $row = [$bk];
            foreach ($mods as $m) {
                $row[] = (string) ((int) ($counts[$m] ?? 0));
            }
            $csvLines[] = implode(',', $row);
        }

        return response(implode("\n", $csvLines), 200, ['Content-Type' => 'text/csv; charset=UTF-8']);
    }

    // ── XI.8 & BT.5: CrossWire `<SwordBookmarks>` XML Import & Export ──

    public function exportBookmarksXml(Request $request): Response
    {
        $user = $request->user();
        $folderId = $request->query('folder_id');

        $folderQuery = BookmarkFolder::where('user_id', $user->id)->orderBy('name');
        if ($folderId) {
            $folderQuery->where('id', $folderId);
        }
        $dbFolders = $folderQuery->get();

        $bookmarksQuery = Bookmark::where('user_id', $user->id);
        if ($folderId) {
            $bookmarksQuery->where('folder_id', $folderId);
        }
        $dbBookmarks = $bookmarksQuery->get();

        $byFolder = [];
        $rootBookmarks = [];
        foreach ($dbBookmarks as $bm) {
            $entry = [
                'key' => "{$bm->book_osis_id}.{$bm->chapter_number}.{$bm->verse_start}"
                    . ($bm->verse_end && $bm->verse_end > $bm->verse_start ? "-{$bm->book_osis_id}.{$bm->chapter_number}.{$bm->verse_end}" : ''),
                'modulename' => $bm->module_key ?? 'KJV',
                'description' => (string) ($bm->description ?? $bm->label ?? ''),
                'title' => (string) ($bm->label ?? ''),
            ];
            if ($bm->folder_id) {
                $byFolder[$bm->folder_id][] = $entry;
            } else {
                $rootBookmarks[] = $entry;
            }
        }

        $folders = [];
        foreach ($dbFolders as $f) {
            $folders[] = [
                'caption' => $f->name,
                'bookmarks' => $byFolder[$f->id] ?? [],
                'folders' => [],
            ];
        }

        $xml = $this->bookmarkXmlService->exportXml($folders, $rootBookmarks);

        return response($xml, 200, [
            'Content-Type' => 'application/xml; charset=UTF-8',
            'Content-Disposition' => 'attachment; filename="hisword-bookmarks.xml"',
        ]);
    }

    public function importBookmarksXml(Request $request): JsonResponse
    {
        $data = $request->validate([
            'xml' => 'required|string|max:2000000',
        ]);

        $user = $request->user();
        $parsed = $this->bookmarkXmlService->importXml($data['xml']);
        $importedCount = 0;

        $saveList = function (array $items, ?string $folderId) use ($user, &$importedCount): void {
            foreach ($items as $bm) {
                $ranges = $this->passageParser->parse($bm['key']);
                $first = $ranges[0] ?? null;
                if (!$first) {
                    continue;
                }
                Bookmark::create([
                    'user_id' => $user->id,
                    'folder_id' => $folderId,
                    'book_osis_id' => $first['start']['book'],
                    'chapter_number' => $first['start']['chapter'],
                    'verse_start' => $first['start']['verse'],
                    'verse_end' => $first['end']['verse'] >= $first['start']['verse'] ? $first['end']['verse'] : $first['start']['verse'],
                    'module_key' => $bm['modulename'] ?: 'KJV',
                    'label' => $bm['title'] ?: ($bm['description'] ?: $bm['key']),
                    'description' => $bm['description'] ?? '',
                ]);
                $importedCount++;
            }
        };

        $saveList($parsed['bookmarks'], null);

        $walkFolders = function (array $folders, ?string $parentId) use (&$walkFolders, $user, $saveList): void {
            foreach ($folders as $f) {
                $folder = BookmarkFolder::firstOrCreate(
                    ['user_id' => $user->id, 'name' => $f['caption'], 'parent_id' => $parentId],
                    ['color' => '#4f46e5'],
                );
                $saveList($f['bookmarks'] ?? [], $folder->id);
                if (!empty($f['folders'])) {
                    $walkFolders($f['folders'], $folder->id);
                }
            }
        };
        $walkFolders($parsed['folders'], null);

        return response()->json([
            'imported' => $importedCount,
            'folders_parsed' => count($parsed['folders']),
        ]);
    }

    // ── XI.10 & BT.1: Module Index Maintenance & Archive `.zip` ──

    public function moduleIndexes(): JsonResponse
    {
        $modules = Module::where('is_installed', true)->orderBy('key')->get();
        $indexed = [];
        $unindexed = [];

        foreach ($modules as $mod) {
            $info = $this->swordSearcher->getIndexInfo($mod);
            $item = [
                'key' => $mod->key,
                'name' => $mod->name,
                'type' => $mod->type,
                'indexed' => $info['indexed'],
                'verse_count' => $info['verse_count'],
                'file_size_bytes' => $info['file_size_bytes'],
            ];
            if ($info['indexed']) {
                $indexed[] = $item;
            } else {
                $unindexed[] = $item;
            }
        }

        return response()->json([
            'indexed' => $indexed,
            'unindexed' => $unindexed,
            'total_installed' => $modules->count(),
        ]);
    }

    public function buildModuleIndex(string $key): JsonResponse
    {
        $module = Module::whereRaw('LOWER(key) = ?', [strtolower($key)])->firstOrFail();
        $count = $this->swordSearcher->buildIndex($module);

        return response()->json([
            'key' => $module->key,
            'indexed' => true,
            'verse_count' => $count,
        ]);
    }

    public function deleteModuleIndex(string $key): JsonResponse
    {
        $module = Module::whereRaw('LOWER(key) = ?', [strtolower($key)])->firstOrFail();
        $this->swordSearcher->deleteIndex($module);

        return response()->json(['key' => $module->key, 'indexed' => false]);
    }

    public function archiveModule(string $key): BinaryFileResponse|JsonResponse
    {
        $module = Module::whereRaw('LOWER(key) = ?', [strtolower($key)])->firstOrFail();
        $disk = Storage::disk(config('bible.module_storage_disk', 'local'));
        $baseDir = $module->data_path
            ? $disk->path($module->data_path)
            : $disk->path(config('bible.module_storage_path', 'sword-modules') . '/' . strtolower($module->key));

        if (!is_dir($baseDir)) {
            return response()->json(['error' => 'Installed module files not found on disk.'], 404);
        }

        $tmpZip = tempnam(sys_get_temp_dir(), 'hisword_mod_') . '.zip';
        $zip = new ZipArchive();
        if ($zip->open($tmpZip, ZipArchive::CREATE | ZipArchive::OVERWRITE) !== true) {
            return response()->json(['error' => 'Failed to create archive.'], 500);
        }

        $it = new \RecursiveIteratorIterator(
            new \RecursiveDirectoryIterator($baseDir, \FilesystemIterator::SKIP_DOTS),
        );
        foreach ($it as $file) {
            if ($file->isFile()) {
                $rel = ltrim(str_replace(['\\', $baseDir], ['/', ''], $file->getPathname()), '/');
                $zip->addFile($file->getPathname(), $rel);
            }
        }
        $zip->close();

        return response()->download($tmpZip, strtolower($module->key) . '.zip')->deleteFileAfterSend(true);
    }

    // ── BT.2: Batch Info Resolver for Live Hover Previewer / Mag Pane ──

    public function resolveHoverInfo(Request $request): JsonResponse
    {
        $type = strtolower((string) $request->query('type', 'reference'));
        $value = trim((string) $request->query('value', ''));
        $moduleKey = (string) $request->query('module', 'KJV');

        if ($value === '') {
            return response()->json(['type' => $type, 'title' => '', 'body' => '']);
        }

        if ($type === 'reference' || $type === 'crossref') {
            $module = Module::whereRaw('LOWER(key) = ?', [strtolower($moduleKey)])->first();
            $coords = $this->passageParser->expandToVerses($value, $module?->versification ?? 'KJV', 10);
            $lines = [];
            foreach ($coords as $c) {
                $txt = '';
                if ($module && $this->swordManager->hasDataFiles($module)) {
                    $read = $this->swordManager->readVerse($module, $c['book'], $c['chapter'], $c['verse']);
                    $txt = (string) ($read['plain'] ?? '');
                }
                $lines[] = ['reference' => "{$c['book']} {$c['chapter']}:{$c['verse']}", 'text' => $txt];
            }

            return response()->json(['type' => $type, 'title' => $value, 'verses' => $lines]);
        }

        if ($type === 'strongs' || $type === 'dictionary') {
            $dicts = Module::where('type', 'dictionary')->where('is_installed', true)->get();
            $entries = [];
            foreach ($dicts as $dict) {
                try {
                    if (!$this->swordManager->hasDataFiles($dict)) {
                        continue;
                    }
                    $entry = $this->swordManager->readDictionaryEntry($dict, $value);
                    if (!empty($entry['html'])) {
                        $entries[] = ['module' => $dict->key, 'name' => $dict->name, 'html' => $entry['html']];
                    }
                } catch (\Throwable) {
                }
            }

            return response()->json(['type' => $type, 'title' => $value, 'entries' => $entries]);
        }

        return response()->json(['type' => $type, 'title' => $value, 'body' => $value]);
    }

    // ── BT.7: Writable SWORD RawFiles Personal Commentary API ──

    public function createPersonalCommentary(Request $request): JsonResponse
    {
        $data = $request->validate([
            'key' => 'nullable|string|max:32',
            'name' => 'nullable|string|max:120',
        ]);

        $key = preg_replace('/[^A-Za-z0-9_]/', '', (string) ($data['key'] ?? 'Personal')) ?: 'Personal';
        $lower = strtolower($key);
        $relPath = config('bible.module_storage_path', 'sword-modules') . '/' . $lower;
        $disk = Storage::disk(config('bible.module_storage_disk', 'local'));
        $absPath = $disk->path($relPath);
        if (!is_dir($absPath)) {
            mkdir($absPath, 0775, true);
        }

        $module = Module::updateOrCreate(
            ['key' => $key],
            [
                'name' => $data['name'] ?? 'Personal Commentary',
                'type' => 'commentary',
                'language' => 'en',
                'mod_drv' => 'RawFiles',
                'source_type_format' => 'ThML',
                'versification' => 'KJV',
                'data_path' => $relPath,
                'is_installed' => true,
            ],
        );

        return response()->json(['module' => $module, 'writable' => true], 201);
    }

    public function writePersonalCommentary(Request $request, string $moduleKey, string $book, int $chapter, int $verse): JsonResponse
    {
        $data = $request->validate([
            'content' => 'nullable|string|max:200000',
        ]);

        $module = Module::whereRaw('LOWER(key) = ?', [strtolower($moduleKey)])->firstOrFail();
        if (strtolower((string) $module->mod_drv) !== 'rawfiles') {
            return response()->json(['error' => 'Only SWORD RawFiles commentaries are writable.'], 422);
        }

        $disk = Storage::disk(config('bible.module_storage_disk', 'local'));
        $absPath = $disk->path($module->data_path ?: (config('bible.module_storage_path', 'sword-modules') . '/' . strtolower($module->key)));
        $reader = new RawFilesReader($absPath, $this->swordManager->getVersification($module));
        $reader->writeVerse($book, $chapter, $verse, (string) ($data['content'] ?? ''));

        return response()->json([
            'module' => $module->key,
            'reference' => "{$book}.{$chapter}.{$verse}",
            'saved' => true,
        ]);
    }
}
