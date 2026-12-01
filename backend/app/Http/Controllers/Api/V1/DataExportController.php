<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Bookmark;
use App\Models\BookmarkFolder;
use App\Models\Highlight;
use App\Models\History;
use App\Models\Note;
use App\Models\Pin;
use App\Models\ReadingPlanProgress;
use App\Models\Tag;
use App\Models\UserPreference;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;

class DataExportController extends BaseApiController
{
    public const SCHEMA_VERSION = '1.0.0';
    public const APP_NAME = 'HisWord';

    /**
     * Exportable entity types mapped to their model classes.
     */
    protected array $entityMap = [
        'bookmarks' => Bookmark::class,
        'bookmark_folders' => BookmarkFolder::class,
        'generic_bookmarks' => \App\Models\GenericBookmark::class,
        'highlights' => Highlight::class,
        'notes' => Note::class,
        'pins' => Pin::class,
        'tags' => Tag::class,
        'workspaces' => \App\Models\Workspace::class,
        'study_pad_entries' => \App\Models\StudyPadEntry::class,
        'user_documents' => \App\Models\UserDocument::class,
        'history' => History::class,
        'settings' => UserPreference::class,
        'reading_plan_progress' => ReadingPlanProgress::class,
    ];

    public const CSV_COLUMNS = [
        'osisRef', 'bibleRef', 'document', 'book', 'chapterStart', 'verseStart',
        'chapterEnd', 'verseEnd', 'id', 'ordinalStart', 'ordinalEnd', 'createdAt',
        'lastUpdatedOn', 'startOffset', 'endOffset', 'labels', 'notes', 'customIcon',
    ];

    /**
     * POST /export — Generate JSON export of user data.
     *
     * Body:
     *  - types (array, optional): Which entity types to include. Default: all.
     */
    public function export(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'types' => ['sometimes', 'array'],
            'types.*' => ['string', 'in:' . implode(',', array_keys($this->entityMap))],
        ]);

        $types = $validated['types'] ?? array_keys($this->entityMap);
        $user = $request->user();
        $data = [];
        $counts = [];

        foreach ($types as $type) {
            $modelClass = $this->entityMap[$type];
            $query = $modelClass::where('user_id', $user->id);

            // For syncable models, include only non-deleted records
            if (method_exists($modelClass, 'scopeWithDeleted')) {
                // The global scope already excludes deleted, so this works
            }

            $records = $query->get()->toArray();
            $data[$type] = $records;
            $counts[$type] = count($records);
        }

        $export = [
            'app' => self::APP_NAME,
            'schema_version' => self::SCHEMA_VERSION,
            'exported_at' => now()->toIso8601String(),
            'user_id' => $user->id,
            'user_email' => $user->email,
            'counts' => $counts,
            'data' => $data,
        ];

        return $this->success($export, 'Export generated');
    }

    /**
     * POST /export/preview — Preview what an import file contains.
     *
     * Body:
     *  - export_data (object, required): The JSON export data.
     */
    public function importPreview(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'export_data' => ['required', 'array'],
            'export_data.schema_version' => ['required', 'string'],
            'export_data.data' => ['required', 'array'],
        ]);

        $exportData = $validated['export_data'];
        $user = $request->user();

        // Validate schema version
        if (version_compare($exportData['schema_version'], self::SCHEMA_VERSION, '>')) {
            return $this->error(
                'Export file is from a newer version ('.$exportData['schema_version'].').'
                .' Please update the app to import this file.',
                422,
            );
        }

        $preview = [];
        foreach ($exportData['data'] as $type => $records) {
            if (!isset($this->entityMap[$type])) {
                continue;
            }

            $modelClass = $this->entityMap[$type];
            $existingIds = $modelClass::where('user_id', $user->id)
                ->pluck('id')
                ->toArray();

            $incoming = collect($records);
            $newCount = $incoming->filter(fn ($r) => !in_array($r['id'] ?? '', $existingIds))->count();
            $conflictCount = $incoming->filter(fn ($r) => in_array($r['id'] ?? '', $existingIds))->count();

            $preview[$type] = [
                'total' => count($records),
                'new' => $newCount,
                'conflicts' => $conflictCount,
            ];
        }

        return $this->success([
            'schema_version' => $exportData['schema_version'],
            'exported_at' => $exportData['exported_at'] ?? null,
            'source_email' => $exportData['user_email'] ?? null,
            'preview' => $preview,
        ]);
    }

    /**
     * POST /import — Import data from an export file.
     *
     * Body:
     *  - export_data (object, required): The JSON export data.
     *  - conflict_strategy (string): "skip" | "overwrite" | "merge". Default: skip.
     *  - types (array, optional): Which types to import. Default: all found in file.
     */
    public function import(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'export_data' => ['required', 'array'],
            'export_data.schema_version' => ['required', 'string'],
            'export_data.data' => ['required', 'array'],
            'conflict_strategy' => ['sometimes', 'string', 'in:skip,overwrite,merge'],
            'types' => ['sometimes', 'array'],
            'types.*' => ['string', 'in:' . implode(',', array_keys($this->entityMap))],
        ]);

        $exportData = $validated['export_data'];
        $strategy = $validated['conflict_strategy'] ?? 'skip';
        $types = $validated['types'] ?? array_keys($exportData['data']);
        $user = $request->user();

        // Validate schema version
        if (version_compare($exportData['schema_version'], self::SCHEMA_VERSION, '>')) {
            return $this->error(
                'Export file is from a newer version. Please update the app.',
                422,
            );
        }

        $results = [];
        // Map old IDs to new IDs for cross-user imports (FK remapping)
        $idMap = [];

        DB::beginTransaction();
        try {
            // Process bookmark_folders first so FK references work for bookmarks
            $orderedTypes = $this->orderTypesForImport($types);

            foreach ($orderedTypes as $type) {
                if (!isset($exportData['data'][$type]) || !isset($this->entityMap[$type])) {
                    continue;
                }

                $records = $exportData['data'][$type];
                $modelClass = $this->entityMap[$type];

                $imported = 0;
                $skipped = 0;
                $overwritten = 0;

                foreach ($records as $record) {
                    // Strip server-specific fields
                    unset($record['created_at'], $record['updated_at'], $record['deleted_at']);

                    $originalId = $record['id'] ?? null;
                    if (!$originalId) {
                        $skipped++;
                        continue;
                    }

                    // Force user_id to current user
                    $record['user_id'] = $user->id;

                    // Remap FK references using ID map
                    if (isset($record['folder_id']) && isset($idMap[$record['folder_id']])) {
                        $record['folder_id'] = $idMap[$record['folder_id']];
                    }
                    if (isset($record['parent_id']) && isset($idMap[$record['parent_id']])) {
                        $record['parent_id'] = $idMap[$record['parent_id']];
                    }
                    if (isset($record['plan_id']) && isset($idMap[$record['plan_id']])) {
                        $record['plan_id'] = $idMap[$record['plan_id']];
                    }

                    // Check for existing record owned by this user
                    $existing = null;
                    $query = $modelClass::where('user_id', $user->id);
                    if (method_exists($modelClass, 'scopeWithDeleted')) {
                        $query = $modelClass::withDeleted()->where('user_id', $user->id);
                    }
                    $existing = $query->where('id', $originalId)->first();

                    if ($existing) {
                        switch ($strategy) {
                            case 'skip':
                                $skipped++;
                                break;

                            case 'overwrite':
                                unset($record['id']);
                                $existing->fill($record);
                                $existing->save();
                                $overwritten++;
                                break;

                            case 'merge':
                                $fillable = $existing->getFillable();
                                $changed = false;
                                foreach ($fillable as $field) {
                                    if (
                                        isset($record[$field])
                                        && (is_null($existing->$field) || $existing->$field === '' || $existing->$field === [])
                                    ) {
                                        $existing->$field = $record[$field];
                                        $changed = true;
                                    }
                                }
                                if ($changed) {
                                    $existing->save();
                                    $overwritten++;
                                } else {
                                    $skipped++;
                                }
                                break;
                        }
                    } else {
                        // Create new — let model generate UUID if original already exists globally
                        unset($record['id']);
                        $entity = new $modelClass();
                        $entity->fill($record);
                        $entity->save();

                        // Track ID mapping for FK remapping
                        $idMap[$originalId] = $entity->id;
                        $imported++;
                    }
                }

                $results[$type] = [
                    'imported' => $imported,
                    'skipped' => $skipped,
                    'overwritten' => $overwritten,
                    'total' => count($records),
                ];
            }

            DB::commit();
        } catch (\Throwable $e) {
            DB::rollBack();

            return $this->error('Import failed: ' . $e->getMessage(), 500);
        }

        return $this->success([
            'results' => $results,
            'conflict_strategy' => $strategy,
        ], 'Import completed');
    }

    /**
     * POST /export/csv — Export bookmarks as 18-column semicolon-delimited CSV (AndBible BookmarkCsvUtils parity).
     */
    public function exportCsv(Request $request): JsonResponse
    {
        $requested = $request->input('columns');
        $columns = is_array($requested) && count($requested) > 0
            ? array_values(array_intersect($requested, self::CSV_COLUMNS))
            : self::CSV_COLUMNS;

        $bookmarks = Bookmark::where('user_id', $request->user()->id)
            ->where('is_deleted', false)
            ->with('tags')
            ->orderBy('book_osis_id')
            ->orderBy('chapter_number')
            ->orderBy('verse_start')
            ->get();

        $escape = function (?string $v): string {
            $s = (string) ($v ?? '');
            if (str_contains($s, ';') || str_contains($s, '"') || str_contains($s, "\n")) {
                return '"' . str_replace('"', '""', $s) . '"';
            }
            return $s;
        };

        $lines = [implode(';', $columns)];
        foreach ($bookmarks as $bm) {
            $vEnd = $bm->verse_end ?: $bm->verse_start;
            $osis = "{$bm->book_osis_id}.{$bm->chapter_number}.{$bm->verse_start}" . ($vEnd > $bm->verse_start ? "-{$bm->book_osis_id}.{$bm->chapter_number}.{$vEnd}" : '');
            $ref = "{$bm->book_osis_id} {$bm->chapter_number}:{$bm->verse_start}" . ($vEnd > $bm->verse_start ? "-{$vEnd}" : '');
            $labels = $bm->tags->pluck('name')->implode(', ');
            $rowMap = [
                'osisRef' => $osis,
                'bibleRef' => $ref,
                'document' => $bm->module_key ?? 'KJV',
                'book' => $bm->book_osis_id,
                'chapterStart' => (string) $bm->chapter_number,
                'verseStart' => (string) $bm->verse_start,
                'chapterEnd' => (string) $bm->chapter_number,
                'verseEnd' => (string) $vEnd,
                'id' => (string) $bm->id,
                'ordinalStart' => '0',
                'ordinalEnd' => '0',
                'createdAt' => optional($bm->created_at)->toIso8601String() ?? '',
                'lastUpdatedOn' => optional($bm->updated_at)->toIso8601String() ?? '',
                'startOffset' => '',
                'endOffset' => '',
                'labels' => $labels,
                'notes' => (string) ($bm->description ?? ''),
                'customIcon' => (string) ($bm->custom_icon ?? ''),
            ];
            $lines[] = implode(';', array_map(fn ($c) => $escape($rowMap[$c] ?? ''), $columns));
        }

        return $this->success([
            'columns' => $columns,
            'count' => $bookmarks->count(),
            'csv' => implode("\n", $lines),
        ], 'Bookmark CSV generated');
    }

    /**
     * POST /import/csv — Import bookmarks from semicolon-delimited CSV, auto-creating missing labels.
     */
    public function importCsv(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'csv' => ['required', 'string'],
        ]);

        $user = $request->user();
        $lines = preg_split("/\r\n|\n|\r/", trim($validated['csv']));
        if (!$lines || count($lines) < 2) {
            return $this->error('CSV must contain a header row and at least one data row', 422);
        }

        $headers = str_getcsv(array_shift($lines), ';');
        $created = 0;
        $labelsCreated = 0;
        $errors = 0;

        foreach ($lines as $line) {
            if (trim($line) === '') {
                continue;
            }
            $values = str_getcsv($line, ';');
            $row = [];
            foreach ($headers as $idx => $h) {
                $row[trim($h)] = $values[$idx] ?? '';
            }

            $book = trim((string) ($row['book'] ?? ''));
            $chapter = (int) ($row['chapterStart'] ?? 0);
            $verseStart = (int) ($row['verseStart'] ?? 0);
            $verseEnd = (int) ($row['verseEnd'] ?? $verseStart);

            if ($book === '' && !empty($row['osisRef'])) {
                $parts = explode('.', explode('-', $row['osisRef'])[0]);
                $book = $parts[0] ?? '';
                $chapter = (int) ($parts[1] ?? 1);
                $verseStart = (int) ($parts[2] ?? 1);
                $verseEnd = $verseStart;
            }

            if ($book === '' || $chapter < 1 || $verseStart < 1) {
                $errors++;
                continue;
            }

            $bm = Bookmark::create([
                'user_id' => $user->id,
                'book_osis_id' => $book,
                'chapter_number' => $chapter,
                'verse_start' => $verseStart,
                'verse_end' => max($verseStart, $verseEnd),
                'module_key' => $row['document'] ?: 'KJV',
                'label' => $row['bibleRef'] ?: "{$book} {$chapter}:{$verseStart}",
                'description' => $row['notes'] ?? '',
                'custom_icon' => $row['customIcon'] ?: null,
            ]);
            $created++;

            if (!empty($row['labels'])) {
                $tagNames = array_filter(array_map('trim', explode(',', $row['labels'])));
                $tagIds = [];
                foreach ($tagNames as $tagName) {
                    $tag = Tag::where('user_id', $user->id)
                        ->where('name', $tagName)
                        ->where('is_deleted', false)
                        ->first();
                    if (!$tag) {
                        $tag = Tag::create([
                            'user_id' => $user->id,
                            'name' => $tagName,
                            'color' => '#6366f1',
                        ]);
                        $labelsCreated++;
                    }
                    $tagIds[] = $tag->id;
                }
                if ($tagIds) {
                    $bm->tags()->syncWithoutDetaching($tagIds);
                }
            }
        }

        return $this->success([
            'created' => $created,
            'labels_created' => $labelsCreated,
            'errors' => $errors,
        ], 'Bookmark CSV imported');
    }

    /**
     * Order entity types so parent entities are imported before children.
     * E.g., bookmark_folders before bookmarks (FK dependency).
     */
    private function orderTypesForImport(array $types): array
    {
        $priority = [
            'bookmark_folders' => 0,
            'settings' => 1,
            'bookmarks' => 2,
            'highlights' => 3,
            'notes' => 4,
            'pins' => 5,
            'history' => 6,
            'reading_plan_progress' => 7,
        ];

        usort($types, fn ($a, $b) => ($priority[$a] ?? 99) - ($priority[$b] ?? 99));

        return $types;
    }
}
