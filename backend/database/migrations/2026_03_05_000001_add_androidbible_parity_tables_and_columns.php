<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            if (!Schema::hasColumn('users', 'bio')) {
                $table->text('bio')->nullable()->after('locale');
            }
            if (!Schema::hasColumn('users', 'last_login_at')) {
                $table->timestamp('last_login_at')->nullable()->after('bio');
            }
            if (!Schema::hasColumn('users', 'social_google_id')) {
                $table->string('social_google_id')->nullable()->index()->after('provider_id');
            }
            if (!Schema::hasColumn('users', 'social_apple_id')) {
                $table->string('social_apple_id')->nullable()->index()->after('social_google_id');
            }
        });

        Schema::table('devices', function (Blueprint $table) {
            if (!Schema::hasColumn('devices', 'os_version')) {
                $table->string('os_version', 64)->nullable()->after('app_version');
            }
            if (!Schema::hasColumn('devices', 'last_active_at')) {
                $table->timestamp('last_active_at')->nullable()->after('last_sync_at');
            }
        });

        Schema::table('modules', function (Blueprint $table) {
            if (!Schema::hasColumn('modules', 'download_count')) {
                $table->unsignedBigInteger('download_count')->default(0);
            }
            if (!Schema::hasColumn('modules', 'sort_order')) {
                $table->integer('sort_order')->default(0);
            }
        });

        Schema::table('highlights', function (Blueprint $table) {
            if (!Schema::hasColumn('highlights', 'verse_end')) {
                $table->unsignedSmallInteger('verse_end')->nullable()->after('verse_number');
            }
        });

        Schema::table('tags', function (Blueprint $table) {
            if (!Schema::hasColumn('tags', 'sort_order')) {
                $table->integer('sort_order')->default(0)->after('description');
            }
        });

        Schema::table('pins', function (Blueprint $table) {
            if (!Schema::hasColumn('pins', 'preset_id')) {
                $table->unsignedTinyInteger('preset_id')->nullable()->after('user_id');
            }
        });

        Schema::table('reading_plans', function (Blueprint $table) {
            if (!Schema::hasColumn('reading_plans', 'slug')) {
                $table->string('slug', 120)->nullable()->index()->after('name');
            }
            if (!Schema::hasColumn('reading_plans', 'language')) {
                $table->string('language', 16)->default('en')->after('slug');
            }
            if (!Schema::hasColumn('reading_plans', 'category')) {
                $table->string('category', 64)->default('general')->after('language');
            }
            if (!Schema::hasColumn('reading_plans', 'thumbnail')) {
                $table->string('thumbnail')->nullable()->after('category');
            }
            if (!Schema::hasColumn('reading_plans', 'is_active')) {
                $table->boolean('is_active')->default(true)->after('is_system');
            }
            if (!Schema::hasColumn('reading_plans', 'sort_order')) {
                $table->integer('sort_order')->default(0)->after('is_active');
            }
        });

        Schema::table('reading_plan_progress', function (Blueprint $table) {
            if (!Schema::hasColumn('reading_plan_progress', 'status')) {
                $table->string('status', 20)->default('active')->after('is_completed');
            }
            if (!Schema::hasColumn('reading_plan_progress', 'bible_version_slug')) {
                $table->string('bible_version_slug', 64)->nullable()->after('status');
            }
            if (!Schema::hasColumn('reading_plan_progress', 'completed_at')) {
                $table->timestamp('completed_at')->nullable()->after('bible_version_slug');
            }
        });

        if (Schema::hasTable('song_books')) {
            Schema::table('song_books', function (Blueprint $table) {
                if (!Schema::hasColumn('song_books', 'publisher')) {
                    $table->string('publisher')->nullable();
                }
                if (!Schema::hasColumn('song_books', 'sort_order')) {
                    $table->integer('sort_order')->default(0);
                }
            });
        }

        if (Schema::hasTable('songs')) {
            Schema::table('songs', function (Blueprint $table) {
                if (!Schema::hasColumn('songs', 'title_original')) {
                    $table->string('title_original')->nullable();
                }
                if (!Schema::hasColumn('songs', 'lyrics_formatted')) {
                    $table->longText('lyrics_formatted')->nullable();
                }
                if (!Schema::hasColumn('songs', 'ari_references')) {
                    $table->json('ari_references')->nullable();
                }
                if (!Schema::hasColumn('songs', 'audio_url')) {
                    $table->string('audio_url')->nullable();
                }
            });
        }

        if (!Schema::hasTable('user_modules')) {
            Schema::create('user_modules', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->foreignUuid('module_id')->constrained('modules')->cascadeOnDelete();
                $table->boolean('is_favorite')->default(false);
                $table->integer('sort_order')->default(0);
                $table->timestamp('last_read_at')->nullable();
                $table->timestamps();
                $table->unique(['user_id', 'module_id']);
            });
        }

        if (!Schema::hasTable('progress_mark_history')) {
            Schema::create('progress_mark_history', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->foreignUuid('pin_id')->constrained('pins')->cascadeOnDelete();
                $table->string('book_osis_id', 20);
                $table->unsignedSmallInteger('chapter_number');
                $table->unsignedSmallInteger('verse_number');
                $table->string('module_key', 50)->nullable();
                $table->timestamp('recorded_at');
                $table->timestamps();
                $table->index(['pin_id', 'recorded_at']);
            });
        }

        if (!Schema::hasTable('search_history')) {
            Schema::create('search_history', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->string('query', 255);
                $table->string('module_key', 50)->nullable();
                $table->unsignedInteger('results_count')->default(0);
                $table->timestamps();
                $table->index(['user_id', 'created_at']);
            });
        }

        if (!Schema::hasTable('editorial_devotionals')) {
            Schema::create('editorial_devotionals', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->string('slug', 140)->unique();
                $table->string('title', 255);
                $table->longText('body');
                $table->date('publish_date')->index();
                $table->string('author', 120)->nullable();
                $table->json('ari_references')->nullable();
                $table->string('language', 16)->default('en');
                $table->string('thumbnail')->nullable();
                $table->boolean('is_published')->default(true);
                $table->timestamps();
            });
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('editorial_devotionals');
        Schema::dropIfExists('search_history');
        Schema::dropIfExists('progress_mark_history');
        Schema::dropIfExists('user_modules');
    }
};
