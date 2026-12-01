<?php

namespace App\Console\Commands;

use App\Enums\HighlightColor;
use App\Models\Bookmark;
use App\Models\Highlight;
use App\Models\Note;
use App\Models\Pin;
use App\Models\Tag;
use App\Models\User;
use App\Support\AriHelper;
use Illuminate\Console\Command;
use PDO;

/**
 * Migrate legacy Android Bible (yuku.alkitab) SQLite database markers, labels,
 * marker-label links, and progress marks into a HisWord user account.
 */
class MigrateLegacyData extends Command
{
    protected $signature = 'migrate:legacy
        {sqlite_path : Path to the legacy Alkitab SQLite database file}
        {user_email : Target HisWord user email}
        {--module=KJV : Default SWORD module key for imported markers}';

    protected $description = 'Import legacy Android Bible (yuku.alkitab) SQLite bookmarks, notes, highlights, labels, and progress marks';

    public function handle(): int
    {
        $path = (string) $this->argument('sqlite_path');
        $email = (string) $this->argument('user_email');
        $moduleKey = (string) $this->option('module');

        if (! file_exists($path)) {
            $this->error("SQLite file not found: {$path}");
            return self::FAILURE;
        }

        $user = User::where('email', $email)->first();
        if (! $user) {
            $this->error("User not found: {$email}");
            return self::FAILURE;
        }

        $pdo = new PDO('sqlite:' . $path);
        $pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);

        $labelMap = [];
        $stats = ['labels' => 0, 'bookmarks' => 0, 'notes' => 0, 'highlights' => 0, 'pins' => 0];

        if ($this->tableExists($pdo, 'Label')) {
            foreach ($pdo->query('SELECT _id, title, backgroundColor, ordering FROM Label') as $row) {
                $hex = $row['backgroundColor'] ? sprintf('#%06x', ((int) $row['backgroundColor']) & 0xFFFFFF) : '#6366f1';
                $tag = Tag::firstOrCreate(
                    ['user_id' => $user->id, 'name' => (string) $row['title']],
                    ['color' => $hex, 'sort_order' => (int) ($row['ordering'] ?? 0)]
                );
                $labelMap[(int) $row['_id']] = $tag->id;
                $stats['labels']++;
            }
        }

        $markerModelMap = [];
        if ($this->tableExists($pdo, 'Marker')) {
            foreach ($pdo->query('SELECT _id, ari, kind, caption, verseCount FROM Marker') as $row) {
                // Legacy yuku.alkitab uses 0-based bookId in ARI (0=Gen..65=Rev); shift +1
                $rawAri = (int) $row['ari'];
                $bookId = (($rawAri >> 16) & 0xFF) + 1;
                $chapter = max(1, ($rawAri >> 8) & 0xFF);
                $verse = max(1, $rawAri & 0xFF);
                $verseCount = max(1, (int) ($row['verseCount'] ?? 1));
                $osis = AriHelper::osisForBookId($bookId);
                $kind = (int) $row['kind'];
                $caption = (string) ($row['caption'] ?? '');

                if ($kind === 0) {
                    $m = Bookmark::create([
                        'user_id' => $user->id,
                        'book_osis_id' => $osis,
                        'chapter_number' => $chapter,
                        'verse_start' => $verse,
                        'verse_end' => $verse + $verseCount - 1,
                        'module_key' => $moduleKey,
                        'label' => $caption,
                    ]);
                    $markerModelMap[(int) $row['_id']] = $m;
                    $stats['bookmarks']++;
                } elseif ($kind === 1) {
                    $m = Note::create([
                        'user_id' => $user->id,
                        'book_osis_id' => $osis,
                        'chapter_number' => $chapter,
                        'verse_start' => $verse,
                        'verse_end' => $verse + $verseCount - 1,
                        'module_key' => $moduleKey,
                        'title' => mb_substr($caption, 0, 80),
                        'content' => $caption,
                    ]);
                    $markerModelMap[(int) $row['_id']] = $m;
                    $stats['notes']++;
                } elseif ($kind === 2) {
                    $m = Highlight::create([
                        'user_id' => $user->id,
                        'book_osis_id' => $osis,
                        'chapter_number' => $chapter,
                        'verse_number' => $verse,
                        'verse_end' => $verseCount > 1 ? ($verse + $verseCount - 1) : null,
                        'color' => $this->mapLegacyColor($caption),
                        'module_key' => $moduleKey,
                    ]);
                    $markerModelMap[(int) $row['_id']] = $m;
                    $stats['highlights']++;
                }
            }
        }

        if ($this->tableExists($pdo, 'Marker_Label')) {
            foreach ($pdo->query('SELECT marker_id, label_id FROM Marker_Label') as $row) {
                $model = $markerModelMap[(int) $row['marker_id']] ?? null;
                $tagId = $labelMap[(int) $row['label_id']] ?? null;
                if ($model && $tagId) {
                    $model->tags()->syncWithoutDetaching([$tagId]);
                }
            }
        }

        if ($this->tableExists($pdo, 'ProgressMark')) {
            foreach ($pdo->query('SELECT preset_id, caption, ari FROM ProgressMark WHERE ari > 0') as $row) {
                $rawAri = (int) $row['ari'];
                $bookId = (($rawAri >> 16) & 0xFF) + 1;
                $chapter = max(1, ($rawAri >> 8) & 0xFF);
                $verse = max(1, $rawAri & 0xFF);
                Pin::updateOrCreate(
                    ['user_id' => $user->id, 'preset_id' => (int) $row['preset_id']],
                    [
                        'book_osis_id' => AriHelper::osisForBookId($bookId),
                        'chapter_number' => $chapter,
                        'verse_number' => $verse,
                        'module_key' => $moduleKey,
                        'label' => $row['caption'] ?: ('Pin ' . ((int) $row['preset_id'] + 1)),
                    ]
                );
                $stats['pins']++;
            }
        }

        $this->info('Legacy AndroidBible migration completed: ' . json_encode($stats));
        return self::SUCCESS;
    }

    private function tableExists(PDO $pdo, string $table): bool
    {
        $stmt = $pdo->prepare("SELECT name FROM sqlite_master WHERE type='table' AND name=?");
        $stmt->execute([$table]);
        return (bool) $stmt->fetchColumn();
    }

    private function mapLegacyColor(string $captionJson): string
    {
        $decoded = json_decode($captionJson, true);
        $rgb = is_array($decoded) ? (int) ($decoded['c'] ?? 0) : 0;
        $r = ($rgb >> 16) & 0xFF;
        $g = ($rgb >> 8) & 0xFF;
        $b = $rgb & 0xFF;

        if ($r > 200 && $g > 180 && $b < 140) return HighlightColor::Yellow->value;
        if ($g > $r && $g > $b) return HighlightColor::Green->value;
        if ($b > $r && $b > $g) return HighlightColor::Blue->value;
        if ($r > 200 && $b > 150) return HighlightColor::Pink->value;
        if ($r > 140 && $b > 140) return HighlightColor::Purple->value;
        if ($r > 200 && $g > 100) return HighlightColor::Orange->value;
        if ($r > 180) return HighlightColor::Red->value;
        return HighlightColor::Yellow->value;
    }
}
