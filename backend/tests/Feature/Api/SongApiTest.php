<?php

namespace Tests\Feature\Api;

use App\Models\SongBook;
use App\Models\User;
use Database\Seeders\HymnalSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class SongApiTest extends TestCase
{
    use RefreshDatabase;

    public function test_hymnal_seeder_and_song_api_endpoints(): void
    {
        $this->seed(HymnalSeeder::class);

        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $book = SongBook::where('slug', 'classic-hymns')->firstOrFail();

        $this->getJson('/api/v1/song-books')
            ->assertOk()
            ->assertJsonFragment(['slug' => 'classic-hymns']);

        $this->getJson("/api/v1/song-books/{$book->id}/songs")
            ->assertOk()
            ->assertJsonFragment(['title' => 'Amazing Grace']);

        $this->getJson('/api/v1/songs/search?q=Grace')
            ->assertOk()
            ->assertJsonFragment(['title' => 'Amazing Grace']);

        $this->get('/songs')->assertOk();
        $this->get('/songs/classic-hymns?number=1')->assertOk();
    }
}
