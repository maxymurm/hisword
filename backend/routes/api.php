<?php

use Illuminate\Support\Facades\Route;

/*
|--------------------------------------------------------------------------
| HisWord API Routes (v1)
|--------------------------------------------------------------------------
|
| All API routes are prefixed with /api/v1 via RouteServiceProvider.
| Auth routes are public; all others require Sanctum token.
|
*/

Route::prefix('v1')->group(function () {

    // ── Public Health, Guest Read & Share Routes ──
    Route::get('/health', fn () => response()->json([
        'status' => 'ok',
        'app' => 'HisWord',
        'version' => '1.0.0',
        'timestamp' => now()->toIso8601String(),
    ]));

    Route::get('share/verse/{ari}', [\App\Http\Controllers\Api\V1\ShareController::class, 'verse'])
        ->where('ari', '[0-9]+');
    Route::get('share/verse/{ari}/image', [\App\Http\Controllers\Api\V1\ShareController::class, 'verseImage'])
        ->where('ari', '[0-9]+');

    Route::prefix('public')->middleware('throttle:60,1')->group(function () {
        Route::get('versions', [\App\Http\Controllers\Api\V1\ModuleController::class, 'index']);
        Route::get('verse-of-the-day', [\App\Http\Controllers\Api\V1\VerseOfDayController::class, 'today']);
        Route::get('compare/verse/{ari}', [\App\Http\Controllers\Api\V1\CompareController::class, 'verse'])->where('ari', '[0-9]+');
        Route::get('compare/chapter/{bookId}/{chapter}', [\App\Http\Controllers\Api\V1\CompareController::class, 'chapter'])->whereNumber(['bookId', 'chapter']);
        Route::get('song-books', [\App\Http\Controllers\Api\V1\SongController::class, 'index']);
        Route::get('reading-plans', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'index']);
    });

    // ── Public Auth Routes (rate limited) ─────────
    Route::prefix('auth')->middleware('throttle:10,1')->group(function () {
        Route::post('/register', [\App\Http\Controllers\Api\V1\AuthController::class, 'register']);
        Route::post('/login', [\App\Http\Controllers\Api\V1\AuthController::class, 'login']);
        Route::post('/social', [\App\Http\Controllers\Api\V1\SocialAuthController::class, 'authenticate']);
        Route::get('/social/{provider}/redirect', [\App\Http\Controllers\Api\V1\SocialAuthController::class, 'redirect']);
        Route::post('/forgot-password', [\App\Http\Controllers\Api\V1\AuthController::class, 'forgotPassword']);
        Route::post('/reset-password', [\App\Http\Controllers\Api\V1\AuthController::class, 'resetPassword']);
    });

    // ── Protected Routes (rate limited) ────────────
    Route::middleware(['auth:sanctum', 'throttle:60,1'])->group(function () {

        // Auth
        Route::prefix('auth')->group(function () {
            Route::get('/user', [\App\Http\Controllers\Api\V1\AuthController::class, 'user']);
            Route::put('/user', [\App\Http\Controllers\Api\V1\AuthController::class, 'updateUser']);
            Route::get('/profile', [\App\Http\Controllers\Api\V1\AuthController::class, 'user']);
            Route::put('/profile', [\App\Http\Controllers\Api\V1\AuthController::class, 'updateUser']);
            Route::post('/change-password', [\App\Http\Controllers\Api\V1\AuthController::class, 'changePassword']);
            Route::delete('/account', [\App\Http\Controllers\Api\V1\AuthController::class, 'deleteAccount']);
            Route::delete('/social/{provider}', [\App\Http\Controllers\Api\V1\SocialAuthController::class, 'disconnect']);
            Route::post('/logout', [\App\Http\Controllers\Api\V1\AuthController::class, 'logout']);
            Route::post('/logout-all', [\App\Http\Controllers\Api\V1\AuthController::class, 'logoutAll']);
        });

        // Bible Content
        Route::get('read/{module}/{book}/headers', [\App\Http\Controllers\Api\V1\BibleController::class, 'bookHeaders']);
        Route::get('read/{moduleKey}/{book}/{chapter}', [\App\Http\Controllers\Api\V1\BibleController::class, 'read'])
            ->where('chapter', '[0-9]+');
        Route::get('modules/available', [\App\Http\Controllers\Api\V1\ModuleController::class, 'available']);
        Route::get('modules/upgrades', [\App\Http\Controllers\Web\ModuleController::class, 'upgrades']);
        Route::post('modules/bulk-update', [\App\Http\Controllers\Web\ModuleController::class, 'bulkUpdate']);
        Route::apiResource('modules', \App\Http\Controllers\Api\V1\ModuleController::class)->only(['index', 'show']);
        Route::post('modules/{module}/install', [\App\Http\Controllers\Api\V1\ModuleController::class, 'install']);
        Route::post('modules/{module}/uninstall', [\App\Http\Controllers\Api\V1\ModuleController::class, 'uninstall']);
        Route::get('modules/{module}/books', [\App\Http\Controllers\Api\V1\BibleController::class, 'books']);

        // Module Sources
        Route::apiResource('module-sources', \App\Http\Controllers\Api\V1\ModuleSourceController::class);
        Route::get('books/{book}/chapters', [\App\Http\Controllers\Api\V1\BibleController::class, 'chapters']);
        Route::get('chapters/{chapter}/verses', [\App\Http\Controllers\Api\V1\BibleController::class, 'verses']);
        Route::get('verses/ari/{ari}', [\App\Http\Controllers\Api\V1\BibleController::class, 'showByAri'])->where('ari', '[0-9]+');
        Route::get('verses/{verse}', [\App\Http\Controllers\Api\V1\BibleController::class, 'showVerse']);

        // Per-User Version / Module Library (AB.3)
        Route::get('my-versions', [\App\Http\Controllers\Api\V1\UserModuleController::class, 'index']);
        Route::put('my-versions/reorder', [\App\Http\Controllers\Api\V1\UserModuleController::class, 'reorder']);
        Route::post('my-versions/{module}/download', [\App\Http\Controllers\Api\V1\UserModuleController::class, 'download']);
        Route::delete('my-versions/{module}/download', [\App\Http\Controllers\Api\V1\UserModuleController::class, 'remove']);
        Route::post('my-versions/{module}/favorite', [\App\Http\Controllers\Api\V1\UserModuleController::class, 'favorite']);
        Route::post('my-versions/{module}/mark-read', [\App\Http\Controllers\Api\V1\UserModuleController::class, 'markRead']);

        // Compare Versions (Verse & Chapter)
        Route::get('compare/verse/{ari}', [\App\Http\Controllers\Api\V1\CompareController::class, 'verse'])->where('ari', '[0-9]+');
        Route::get('compare/chapter/{bookId}/{chapter}', [\App\Http\Controllers\Api\V1\CompareController::class, 'chapter'])->whereNumber(['bookId', 'chapter']);

        // Search & Search History
        Route::get('search', [\App\Http\Controllers\Api\V1\SearchController::class, 'search']);
        Route::get('search/suggest', [\App\Http\Controllers\Api\V1\SearchController::class, 'suggest']);
        Route::get('search/suggestions', [\App\Http\Controllers\Api\V1\SearchController::class, 'historySuggestions']);
        Route::get('search/history', [\App\Http\Controllers\Api\V1\SearchController::class, 'history']);
        Route::delete('search/history', [\App\Http\Controllers\Api\V1\SearchController::class, 'clearHistory']);

        // Commentaries
        Route::get('commentaries', [\App\Http\Controllers\Api\V1\CommentaryController::class, 'index']);
        Route::get('commentaries/verse', [\App\Http\Controllers\Api\V1\CommentaryController::class, 'verseBatch']);
        Route::get('commentaries/{module}', [\App\Http\Controllers\Api\V1\CommentaryController::class, 'show']);
        Route::get('commentaries/{module}/entry', [\App\Http\Controllers\Api\V1\CommentaryController::class, 'entry']);

        // Dictionaries
        Route::get('dictionaries', [\App\Http\Controllers\Api\V1\DictionaryController::class, 'index']);
        Route::get('dictionaries/{module}/letters', [\App\Http\Controllers\Api\V1\DictionaryController::class, 'letters']);
        Route::get('dictionaries/{module}', [\App\Http\Controllers\Api\V1\DictionaryController::class, 'show']);
        Route::get('dictionaries/{module}/entry/{key}', [\App\Http\Controllers\Api\V1\DictionaryController::class, 'entry']);
        Route::get('dictionaries/{module}/entries', [\App\Http\Controllers\Api\V1\DictionaryController::class, 'entries']);

        // General Books (SWORD GenBooks)
        Route::get('genbooks', [\App\Http\Controllers\Api\V1\GenBookController::class, 'index']);
        Route::get('genbooks/{module}/tree', [\App\Http\Controllers\Api\V1\GenBookController::class, 'tree']);
        Route::get('genbooks/{module}/entry', [\App\Http\Controllers\Api\V1\GenBookController::class, 'entry']);

        // User Content (CRUD + Batch + Label Attachment + Pin History)
        Route::apiResource('bookmarks', \App\Http\Controllers\Api\V1\BookmarkController::class);
        Route::apiResource('bookmark-folders', \App\Http\Controllers\Api\V1\BookmarkFolderController::class);
        Route::apiResource('highlights', \App\Http\Controllers\Api\V1\HighlightController::class);
        Route::apiResource('notes', \App\Http\Controllers\Api\V1\NoteController::class);
        Route::get('pins/{pin}/history', [\App\Http\Controllers\Api\V1\PinController::class, 'history']);
        Route::apiResource('pins', \App\Http\Controllers\Api\V1\PinController::class);
        Route::apiResource('labels', \App\Http\Controllers\Api\V1\LabelController::class);
        Route::post('markers/batch', [\App\Http\Controllers\Api\V1\MarkerBatchController::class, 'batchStore']);
        Route::delete('markers/batch', [\App\Http\Controllers\Api\V1\MarkerBatchController::class, 'batchDestroy']);
        Route::post('markers/{type}/{id}/labels/{label}', [\App\Http\Controllers\Api\V1\MarkerBatchController::class, 'attachLabel']);
        Route::delete('markers/{type}/{id}/labels/{label}', [\App\Http\Controllers\Api\V1\MarkerBatchController::class, 'detachLabel']);

        // History
        Route::get('history/last', [\App\Http\Controllers\Api\V1\HistoryController::class, 'last']);
        Route::get('history', [\App\Http\Controllers\Api\V1\HistoryController::class, 'index']);
        Route::post('history', [\App\Http\Controllers\Api\V1\HistoryController::class, 'store']);
        Route::delete('history', [\App\Http\Controllers\Api\V1\HistoryController::class, 'destroyAll']);
        Route::delete('history/{history}', [\App\Http\Controllers\Api\V1\HistoryController::class, 'destroy']);

        // Sync
        Route::get('sync/status', [\App\Http\Controllers\Api\V1\SyncController::class, 'status']);
        Route::post('sync/push', [\App\Http\Controllers\Api\V1\SyncController::class, 'push']);
        Route::post('sync/pull', [\App\Http\Controllers\Api\V1\SyncController::class, 'pull']);
        Route::post('sync/markers', [\App\Http\Controllers\Api\V1\SyncController::class, 'pushMarkers']);
        Route::post('sync/markers/pull', [\App\Http\Controllers\Api\V1\SyncController::class, 'pullMarkers']);

        // Broadcasting auth for Sanctum Bearer token clients (mobile)
        Route::post('broadcasting/auth', [\App\Http\Controllers\Api\V1\BroadcastingAuthController::class, 'authenticate']);

        // Devices
        Route::apiResource('devices', \App\Http\Controllers\Api\V1\DeviceController::class);

        // Reading Plans
        Route::get('reading-plans/active', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'active']);
        Route::get('reading-plans', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'index']);
        Route::get('reading-plans/{plan}', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'show']);
        Route::post('reading-plans/{plan}/subscribe', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'subscribe']);
        Route::get('reading-plans/{plan}/progress', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'progress']);
        Route::put('reading-plans/{plan}/progress', [\App\Http\Controllers\Api\V1\ReadingPlanController::class, 'updateProgress']);

        // User Preferences
        Route::get('settings', [\App\Http\Controllers\Api\V1\UserPreferenceController::class, 'index']);
        Route::put('settings', [\App\Http\Controllers\Api\V1\UserPreferenceController::class, 'update']);
        Route::post('settings/reset', [\App\Http\Controllers\Api\V1\UserPreferenceController::class, 'reset']);
        Route::get('settings/diff', [\App\Http\Controllers\Api\V1\UserPreferenceController::class, 'diff']);

        // Data Export/Import (JSON + 18-column CSV)
        Route::post('export', [\App\Http\Controllers\Api\V1\DataExportController::class, 'export']);
        Route::post('export/csv', [\App\Http\Controllers\Api\V1\DataExportController::class, 'exportCsv']);
        Route::post('import', [\App\Http\Controllers\Api\V1\DataExportController::class, 'import']);
        Route::post('import/csv', [\App\Http\Controllers\Api\V1\DataExportController::class, 'importCsv']);
        Route::post('import/preview', [\App\Http\Controllers\Api\V1\DataExportController::class, 'importPreview']);

        // Generic Bookmarks (Commentaries, GenBooks, Dictionaries, ePubs — AN.4)
        Route::get('generic-bookmarks', [\App\Http\Controllers\Api\V1\GenericBookmarkController::class, 'index']);
        Route::post('generic-bookmarks', [\App\Http\Controllers\Api\V1\GenericBookmarkController::class, 'store']);
        Route::put('generic-bookmarks/{id}', [\App\Http\Controllers\Api\V1\GenericBookmarkController::class, 'update']);
        Route::delete('generic-bookmarks/{id}', [\App\Http\Controllers\Api\V1\GenericBookmarkController::class, 'destroy']);

        // Unlimited Named Workspaces & Multi-Window Layouts (AN.5)
        Route::get('workspaces', [\App\Http\Controllers\Api\V1\WorkspaceController::class, 'index']);
        Route::post('workspaces', [\App\Http\Controllers\Api\V1\WorkspaceController::class, 'store']);
        Route::put('workspaces/reorder', [\App\Http\Controllers\Api\V1\WorkspaceController::class, 'reorder']);
        Route::put('workspaces/{id}', [\App\Http\Controllers\Api\V1\WorkspaceController::class, 'update']);
        Route::post('workspaces/{id}/clone', [\App\Http\Controllers\Api\V1\WorkspaceController::class, 'clone']);
        Route::delete('workspaces/{id}', [\App\Http\Controllers\Api\V1\WorkspaceController::class, 'destroy']);

        // Label-Backed Interleaved StudyPads (AN.7)
        Route::get('studypads/search', [\App\Http\Controllers\Api\V1\StudyPadEntryController::class, 'search']);
        Route::get('studypads/{tagId}/entries', [\App\Http\Controllers\Api\V1\StudyPadEntryController::class, 'index']);
        Route::post('studypads/{tagId}/entries', [\App\Http\Controllers\Api\V1\StudyPadEntryController::class, 'store']);
        Route::put('studypads/{tagId}/reorder', [\App\Http\Controllers\Api\V1\StudyPadEntryController::class, 'reorder']);
        Route::put('studypads/entries/{entryId}', [\App\Http\Controllers\Api\V1\StudyPadEntryController::class, 'update']);
        Route::delete('studypads/entries/{entryId}', [\App\Http\Controllers\Api\V1\StudyPadEntryController::class, 'destroy']);

        // MyDocuments — User Custom Books/Pages (AN.15)
        Route::get('my-documents', [\App\Http\Controllers\Api\V1\UserDocumentController::class, 'index']);
        Route::post('my-documents', [\App\Http\Controllers\Api\V1\UserDocumentController::class, 'store']);
        Route::put('my-documents/{id}', [\App\Http\Controllers\Api\V1\UserDocumentController::class, 'update']);
        Route::delete('my-documents/{id}', [\App\Http\Controllers\Api\V1\UserDocumentController::class, 'destroy']);

        // Optional BYO-Key AI Study Prompts & Offline Cache (AN.15)
        Route::get('ai-study/prompts', [\App\Http\Controllers\Api\V1\AiStudyController::class, 'prompts']);
        Route::post('ai-study/prompts', [\App\Http\Controllers\Api\V1\AiStudyController::class, 'storePrompt']);
        Route::delete('ai-study/prompts/{id}', [\App\Http\Controllers\Api\V1\AiStudyController::class, 'destroyPrompt']);
        Route::get('ai-study/cache', [\App\Http\Controllers\Api\V1\AiStudyController::class, 'cacheIndex']);
        Route::post('ai-study/cache', [\App\Http\Controllers\Api\V1\AiStudyController::class, 'storeCache']);

        // ── Ezra Bible App Parity Endpoints (EZ.2 – EZ.4) ──────────────
        // Tag Groups
        Route::get('tag-groups', [\App\Http\Controllers\Api\V1\TagGroupController::class, 'index']);
        Route::post('tag-groups', [\App\Http\Controllers\Api\V1\TagGroupController::class, 'store']);
        Route::put('tag-groups/{tagGroup}', [\App\Http\Controllers\Api\V1\TagGroupController::class, 'update']);
        Route::delete('tag-groups/{tagGroup}', [\App\Http\Controllers\Api\V1\TagGroupController::class, 'destroy']);
        Route::post('tag-groups/{tagGroup}/tags', [\App\Http\Controllers\Api\V1\TagGroupController::class, 'addTags']);
        Route::delete('tag-groups/{tagGroup}/tags/{tag}', [\App\Http\Controllers\Api\V1\TagGroupController::class, 'removeTag']);

        // Direct Verse Tagging, Tag Statistics, 2D Matrix, Multi-Tag Verse Lists & Tag Notes
        Route::post('verse-tags/batch', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'batchAssign']);
        Route::delete('verse-tags/batch', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'batchRemove']);
        Route::get('verse-tags/book/{book}', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'forBook']);
        Route::get('tags/book-statistics/{book}', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'bookStatistics']);
        Route::get('tags/distribution-matrix', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'distributionMatrix']);
        Route::get('tags/{tag}/note', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'showTagNote']);
        Route::put('tags/{tag}/note', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'upsertTagNote']);
        Route::get('verse-lists/tags', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'multiTagVerseList']);
        Route::get('verse-lists/xrefs', [\App\Http\Controllers\Api\V1\VerseTagController::class, 'xrefVerseList']);

        // Note Files (Switchable Notebooks)
        Route::get('note-files', [\App\Http\Controllers\Api\V1\NoteFileController::class, 'index']);
        Route::post('note-files', [\App\Http\Controllers\Api\V1\NoteFileController::class, 'store']);
        Route::put('note-files/{noteFile}', [\App\Http\Controllers\Api\V1\NoteFileController::class, 'update']);
        Route::delete('note-files/{noteFile}', [\App\Http\Controllers\Api\V1\NoteFileController::class, 'destroy']);

        // Deep Word Study (EZ.4) + Bishop Scholarly Study, NTVMR Manuscripts, Eusebian Canons & BibleSync (BS.1-BS.5)
        Route::get('word-study/{strongsParam}', [\App\Http\Controllers\Web\WordStudyController::class, 'show']);
        Route::get('verse-study/words', [\App\Http\Controllers\Web\WordStudyController::class, 'verseWords']);
        Route::get('manuscripts/witnesses', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'witnesses']);
        Route::get('manuscripts/transcription', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'transcription']);
        Route::get('manuscripts/variant-graph', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'variantGraph']);
        Route::get('manuscripts/alignment-table', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'alignmentTable']);
        Route::get('manuscripts/decm', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'digitalEcm']);
        Route::get('eusebian/chapter', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'eusebianChapter']);
        Route::get('eusebian/parallels', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'eusebianParallels']);
        Route::get('eusebian/tables/{roman}', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'eusebianTable']);
        Route::post('biblesync/broadcast', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'bibleSyncBroadcast']);
        Route::get('biblesync/poll', [\App\Http\Controllers\Api\V1\BishopStudyController::class, 'bibleSyncPoll']);

        // Xiphos (XI.1-XI.11) & BibleTime (BT.1-BT.7) Parity Endpoints
        Route::get('xiphos/prayer-templates', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'prayerTemplates']);
        Route::post('xiphos/prayer-journals/export-sword', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'exportPrayerJournalSword']);
        Route::post('verse-lists/parse', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'parseVerseList']);
        Route::post('export/passage', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'exportPassage']);
        Route::post('search/multi-module', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'multiModuleSearch']);
        Route::post('search/analysis/export', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'exportSearchAnalysis']);
        Route::get('bookmarks/export/xml', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'exportBookmarksXml']);
        Route::post('bookmarks/import/xml', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'importBookmarksXml']);
        Route::get('modules/indexes', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'moduleIndexes']);
        Route::post('modules/{key}/index', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'buildModuleIndex']);
        Route::delete('modules/{key}/index', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'deleteModuleIndex']);
        Route::get('modules/{key}/archive', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'archiveModule']);
        Route::get('info/resolve', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'resolveHoverInfo']);
        Route::post('modules/create-personal', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'createPersonalCommentary']);
        Route::put('commentaries/{moduleKey}/{book}/{chapter}/{verse}', [\App\Http\Controllers\Api\V1\XiphosParityController::class, 'writePersonalCommentary']);

        // Ezra Rich Document Exports (DOCX & Ezra CSV)
        Route::get('export/docx/tagged-verses', [\App\Http\Controllers\Api\V1\DocumentExportController::class, 'taggedVersesDocx']);
        Route::get('export/docx/book-notes', [\App\Http\Controllers\Api\V1\DocumentExportController::class, 'bookNotesDocx']);
        Route::get('export/docx/search', [\App\Http\Controllers\Api\V1\DocumentExportController::class, 'searchResultsDocx']);
        Route::get('export/csv/ezra', [\App\Http\Controllers\Api\V1\DocumentExportController::class, 'ezraCsv']);

        // Devotionals (SWORD + Editorial CMS)
        Route::get('devotionals/editorial', [\App\Http\Controllers\Api\V1\EditorialDevotionalController::class, 'index']);
        Route::get('devotionals/editorial/today', [\App\Http\Controllers\Api\V1\EditorialDevotionalController::class, 'today']);
        Route::get('devotionals/editorial/{slug}', [\App\Http\Controllers\Api\V1\EditorialDevotionalController::class, 'show']);
        Route::get('devotionals', [\App\Http\Controllers\Api\V1\DevotionalController::class, 'index']);
        Route::get('devotionals/{module}/today', [\App\Http\Controllers\Api\V1\DevotionalController::class, 'today']);
        Route::get('devotionals/{module}/entry/{date}', [\App\Http\Controllers\Api\V1\DevotionalController::class, 'forDate']);

        // Songs & Hymns
        Route::get('song-books', [\App\Http\Controllers\Api\V1\SongController::class, 'index']);
        Route::get('song-books/{songBook}', [\App\Http\Controllers\Api\V1\SongController::class, 'showBook']);
        Route::get('song-books/{songBook}/songs', [\App\Http\Controllers\Api\V1\SongController::class, 'songs']);
        Route::get('songs/search', [\App\Http\Controllers\Api\V1\SongController::class, 'search']);
        Route::get('songs/{song}', [\App\Http\Controllers\Api\V1\SongController::class, 'showSong']);

        // Verse of the Day
        Route::get('verse-of-the-day', [\App\Http\Controllers\Api\V1\VerseOfDayController::class, 'today']);
        Route::get('verse-of-the-day/{date}', [\App\Http\Controllers\Api\V1\VerseOfDayController::class, 'forDate']);

        // Cross-References & Footnotes
        Route::get('cross-references', [\App\Http\Controllers\Api\V1\CrossReferenceController::class, 'forVerse']);
        Route::get('cross-references/chapter', [\App\Http\Controllers\Api\V1\CrossReferenceController::class, 'forChapter']);
        Route::get('footnotes', [\App\Http\Controllers\Api\V1\FootnoteController::class, 'forVerse']);
        Route::get('footnotes/chapter', [\App\Http\Controllers\Api\V1\FootnoteController::class, 'forChapter']);

        // Parallel Passages (Gospel Harmony & OT/NT Parallels)
        Route::get('parallel-passages', [\App\Http\Controllers\Api\V1\ParallelPassageController::class, 'index']);
        Route::get('parallel-passages/{id}', [\App\Http\Controllers\Api\V1\ParallelPassageController::class, 'show']);

        // Audio Bible
        Route::get('audio/{module}/available', [\App\Http\Controllers\Api\V1\AudioController::class, 'available']);
        Route::get('audio/{module}/{book}', [\App\Http\Controllers\Api\V1\AudioController::class, 'bookChapters']);
        Route::get('audio/{module}/{book}/{chapter}', [\App\Http\Controllers\Api\V1\AudioController::class, 'stream'])
            ->where('chapter', '[0-9]+');
        Route::get('audio/next', [\App\Http\Controllers\Api\V1\AudioController::class, 'next']);

        // Push Notifications
        Route::post('notifications/subscribe', [\App\Http\Controllers\Api\V1\NotificationController::class, 'subscribe']);
        Route::post('notifications/unsubscribe', [\App\Http\Controllers\Api\V1\NotificationController::class, 'unsubscribe']);
        Route::put('notifications/token', [\App\Http\Controllers\Api\V1\NotificationController::class, 'updateToken']);
        Route::post('notifications/sync-nudge', [\App\Http\Controllers\Api\V1\NotificationController::class, 'syncNudge']);
        Route::put('notifications/preferences', [\App\Http\Controllers\Api\V1\NotificationController::class, 'updatePreferences']);
        Route::get('notifications', [\App\Http\Controllers\Api\V1\NotificationController::class, 'history']);
        Route::get('notifications/unread-count', [\App\Http\Controllers\Api\V1\NotificationController::class, 'unreadCount']);
        Route::post('notifications/{id}/read', [\App\Http\Controllers\Api\V1\NotificationController::class, 'markRead']);
        Route::post('notifications/read-all', [\App\Http\Controllers\Api\V1\NotificationController::class, 'markAllRead']);
    });
});
