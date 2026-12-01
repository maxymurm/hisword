<?php

namespace Tests\Feature\Api;

use App\Http\Controllers\Api\V1\GenBookController;
use App\Models\Module;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Http;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class GenBookAndLabelsApiTest extends TestCase
{
    use RefreshDatabase;

    public function test_genbook_build_tree_creates_nested_hierarchy(): void
    {
        $tree = GenBookController::buildTree([
            '/Part 1/Chapter 1',
            '/Part 1/Chapter 2',
            '/Part 2/Section A/Sub 1',
        ]);

        $this->assertCount(2, $tree);
        $this->assertSame('Part 1', $tree[0]['label']);
        $this->assertCount(2, $tree[0]['children']);
        $this->assertSame('/Part 1/Chapter 1', $tree[0]['children'][0]['key']);
        $this->assertTrue($tree[0]['children'][0]['hasEntry']);
        $this->assertSame('Sub 1', $tree[1]['children'][0]['children'][0]['label']);
    }

    public function test_genbook_api_lists_installed_genbooks(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        Module::create([
            'key'          => 'Pilgrim',
            'name'         => "Pilgrim's Progress",
            'type'         => 'genbook',
            'language'     => 'en',
            'mod_drv'      => 'RawGenBook',
            'is_installed' => true,
        ]);

        $response = $this->getJson('/api/v1/genbooks');
        $response->assertOk()
            ->assertJsonPath('data.0.key', 'Pilgrim');
    }

    public function test_labels_api_crud_flow(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $create = $this->postJson('/api/v1/labels', [
            'title' => 'Prophecy',
            'color' => '#10b981',
        ]);
        $create->assertStatus(201)
            ->assertJsonPath('data.name', 'Prophecy');

        $labelId = $create->json('data.id');

        $this->getJson('/api/v1/labels')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        $this->putJson("/api/v1/labels/{$labelId}", ['name' => 'Eschatology'])
            ->assertOk()
            ->assertJsonPath('data.name', 'Eschatology');

        $this->deleteJson("/api/v1/labels/{$labelId}")
            ->assertOk();

        $this->getJson('/api/v1/labels')
            ->assertOk()
            ->assertJsonCount(0, 'data');
    }

    public function test_social_auth_google_issues_sanctum_token(): void
    {
        Http::fake([
            'https://oauth2.googleapis.com/tokeninfo*' => Http::response([
                'email'          => 'believer@example.com',
                'email_verified' => 'true',
                'name'           => 'Grace Reader',
                'picture'        => 'https://example.com/avatar.png',
            ], 200),
        ]);

        $response = $this->postJson('/api/v1/auth/social', [
            'provider'    => 'google',
            'id_token'    => 'fake-google-id-token',
            'device_name' => 'android-test',
        ]);

        $response->assertOk()
            ->assertJsonPath('data.user.email', 'believer@example.com')
            ->assertJsonStructure(['data' => ['user', 'token']]);
    }

    public function test_profile_change_password_and_delete_account(): void
    {
        $user = User::factory()->create([
            'password' => Hash::make('OldPassword123!'),
        ]);
        Sanctum::actingAs($user);

        $this->getJson('/api/v1/auth/profile')
            ->assertOk()
            ->assertJsonPath('data.email', $user->email);

        $this->putJson('/api/v1/auth/profile', ['name' => 'Updated Name'])
            ->assertOk()
            ->assertJsonPath('data.name', 'Updated Name');

        $this->postJson('/api/v1/auth/change-password', [
            'current_password'      => 'OldPassword123!',
            'password'              => 'NewPassword456!',
            'password_confirmation' => 'NewPassword456!',
        ])->assertOk();

        $this->assertTrue(Hash::check('NewPassword456!', $user->fresh()->password));

        $this->deleteJson('/api/v1/auth/account')->assertOk();
        $this->assertDatabaseMissing('users', ['id' => $user->id]);
    }

    public function test_web_books_and_compare_verse_routes(): void
    {
        $this->get('/books')->assertOk();
        $this->getJson('/api/read/compare/Gen/1/1')
            ->assertOk()
            ->assertJsonStructure(['book', 'chapter', 'verse', 'comparisons']);
    }
}
