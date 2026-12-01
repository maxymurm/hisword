<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Bookmark;
use App\Models\Highlight;
use App\Models\History;
use App\Models\Note;
use Carbon\Carbon;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;

class StatisticsController extends Controller
{
    public function index(Request $request): Response
    {
        return Inertia::render('Statistics', [
            'bible_stats' => $this->getBibleStats(),
            'reading_stats' => $this->getReadingStats($request),
            'annotation_stats' => $this->getAnnotationStats($request),
        ]);
    }

    private function getBibleStats(): array
    {
        return [
            'total_books' => 66,
            'total_chapters' => 1189,
            'total_verses' => 31102,
            'total_words' => 783137,
            'ot' => [
                'books' => 39,
                'chapters' => 929,
                'verses' => 23145,
                'words' => 592439,
                'longest_book' => ['name' => 'Psalms', 'chapters' => 150, 'verses' => 2461],
                'shortest_book' => ['name' => 'Obadiah', 'chapters' => 1, 'verses' => 21],
            ],
            'nt' => [
                'books' => 27,
                'chapters' => 260,
                'verses' => 7957,
                'words' => 190698,
                'longest_book' => ['name' => 'Luke', 'chapters' => 24, 'verses' => 1151],
                'shortest_book' => ['name' => '3 John', 'chapters' => 1, 'verses' => 14],
            ],
            'longest_verse' => ['ref' => 'Esther 8:9', 'words' => 90],
            'shortest_verse' => ['ref' => 'John 11:35', 'words' => 2, 'text' => 'Jesus wept.'],
            'middle_verse' => ['ref' => 'Psalm 118:8', 'text' => 'It is better to trust in the LORD than to put confidence in man.'],
            'word_frequency' => [
                ['word' => 'the', 'count' => 63924],
                ['word' => 'and', 'count' => 51696],
                ['word' => 'of', 'count' => 34617],
                ['word' => 'to', 'count' => 13562],
                ['word' => 'LORD', 'count' => 7736],
                ['word' => 'God', 'count' => 4473],
                ['word' => 'shall', 'count' => 9838],
                ['word' => 'he', 'count' => 10420],
                ['word' => 'unto', 'count' => 8997],
                ['word' => 'for', 'count' => 8971],
            ],
        ];
    }

    private function getReadingStats(Request $request): array
    {
        $user = $request->user();
        if (!$user) {
            return ['logged_in' => false];
        }

        $entries = History::where('user_id', $user->id)
            ->where('is_deleted', false)
            ->orderByDesc('created_at')
            ->get(['book_osis_id', 'chapter_number', 'duration_seconds', 'created_at']);

        $chaptersRead = $entries->unique(fn ($e) => $e->book_osis_id . ':' . $e->chapter_number)->count();
        $totalDurationMinutes = (int) round($entries->sum('duration_seconds') / 60);
        if ($totalDurationMinutes === 0 && $entries->isNotEmpty()) {
            $totalDurationMinutes = $entries->count() * 3;
        }
        $versesReadEstimate = $chaptersRead * 26;

        // Favorite book
        $favoriteBook = $entries
            ->groupBy('book_osis_id')
            ->map->count()
            ->sortDesc()
            ->keys()
            ->first() ?? '—';

        // Compute current & longest daily reading streaks
        $distinctDates = $entries
            ->map(fn ($e) => $e->created_at ? Carbon::parse($e->created_at)->toDateString() : null)
            ->filter()
            ->unique()
            ->sort()
            ->values();

        $longestStreak = 0;
        $run = 0;
        $prev = null;
        foreach ($distinctDates as $dateStr) {
            $d = Carbon::parse($dateStr);
            if ($prev !== null && $prev->diffInDays($d) === 1) {
                $run++;
            } else {
                $run = 1;
            }
            $longestStreak = max($longestStreak, $run);
            $prev = $d;
        }

        $currentStreak = 0;
        if ($distinctDates->isNotEmpty()) {
            $desc = $distinctDates->reverse()->values();
            $expected = Carbon::today();
            foreach ($desc as $idx => $dateStr) {
                $d = Carbon::parse($dateStr);
                if ($d->isSameDay($expected)) {
                    $currentStreak++;
                    $expected = $expected->copy()->subDay();
                } elseif ($idx === 0 && $d->isSameDay($expected->copy()->subDay())) {
                    $currentStreak++;
                    $expected = $d->copy()->subDay();
                } else {
                    break;
                }
            }
        }

        // Monthly breakdown for current year
        $year = now()->year;
        $monthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
        $countsByMonth = array_fill(1, 12, 0);
        foreach ($entries as $entry) {
            if ($entry->created_at) {
                $dt = Carbon::parse($entry->created_at);
                if ($dt->year === $year) {
                    $countsByMonth[$dt->month]++;
                }
            }
        }
        $monthlyReading = [];
        foreach ($monthNames as $idx => $label) {
            $monthlyReading[] = [
                'month' => $label,
                'chapters' => $countsByMonth[$idx + 1],
            ];
        }

        return [
            'logged_in' => true,
            'chapters_read' => $chaptersRead,
            'verses_read' => $versesReadEstimate,
            'total_reading_time_minutes' => $totalDurationMinutes,
            'current_streak' => $currentStreak,
            'longest_streak' => $longestStreak,
            'favorite_book' => $favoriteBook,
            'monthly_reading' => $monthlyReading,
        ];
    }

    private function getAnnotationStats(Request $request): array
    {
        $user = $request->user();
        if (!$user) {
            return ['logged_in' => false];
        }

        $totalBookmarks = Bookmark::where('user_id', $user->id)->where('is_deleted', false)->count();
        $totalNotes = Note::where('user_id', $user->id)->where('is_deleted', false)->count();
        $highlights = Highlight::where('user_id', $user->id)->where('is_deleted', false)->get(['color']);

        $colorCounts = $highlights
            ->groupBy(fn ($h) => is_object($h->color) ? $h->color->value : (string) $h->color)
            ->map(fn ($group, $color) => ['color' => $color, 'count' => $group->count()])
            ->sortByDesc('count')
            ->values()
            ->all();

        return [
            'logged_in' => true,
            'total_bookmarks' => $totalBookmarks,
            'total_notes' => $totalNotes,
            'total_highlights' => $highlights->count(),
            'highlight_colors' => $colorCounts,
        ];
    }
}
