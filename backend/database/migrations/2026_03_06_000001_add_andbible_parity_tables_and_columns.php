<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (Schema::hasTable('tags')) {
            Schema::table('tags', function (Blueprint $table) {
                if (!Schema::hasColumn('tags', 'favourite')) {
                    $table->boolean('favourite')->default(false)->after('sort_order');
                }
                if (!Schema::hasColumn('tags', 'custom_icon')) {
                    $table->string('custom_icon', 64)->nullable()->after('favourite');
                }
                if (!Schema::hasColumn('tags', 'marker_style')) {
                    $table->boolean('marker_style')->default(false);
                    $table->boolean('marker_style_whole_verse')->default(false);
                    $table->boolean('underline_style')->default(false);
                    $table->boolean('underline_style_whole_verse')->default(false);
                    $table->boolean('hide_style')->default(false);
                    $table->boolean('hide_style_whole_verse')->default(false);
                }
            });
        }

        if (Schema::hasTable('bookmarks')) {
            Schema::table('bookmarks', function (Blueprint $table) {
                if (!Schema::hasColumn('bookmarks', 'primary_label_id')) {
                    $table->uuid('primary_label_id')->nullable();
                    $table->boolean('whole_verse')->default(true);
                    $table->string('custom_icon', 64)->nullable();
                    $table->json('edit_action')->nullable();
                }
            });
        }

        if (!Schema::hasTable('generic_bookmarks')) {
            Schema::create('generic_bookmarks', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->string('module_key', 64)->index();
                $table->string('entry_key', 255)->index();
                $table->integer('ordinal_start')->default(0);
                $table->integer('ordinal_end')->default(0);
                $table->integer('start_offset')->nullable();
                $table->integer('end_offset')->nullable();
                $table->string('caption', 500)->default('');
                $table->text('notes')->nullable();
                $table->uuid('primary_label_id')->nullable();
                $table->string('custom_icon', 64)->nullable();
                $table->boolean('is_deleted')->default(false);
                $table->json('vector_clock')->nullable();
                $table->timestamps();
                $table->index(['user_id', 'module_key', 'entry_key']);
            });
        }

        if (!Schema::hasTable('workspaces')) {
            Schema::create('workspaces', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->string('name', 120);
                $table->integer('order_number')->default(0);
                $table->string('workspace_color', 20)->nullable();
                $table->string('contents_summary', 500)->nullable();
                $table->json('settings_json')->nullable();
                $table->json('windows_json')->nullable();
                $table->json('label_overrides_json')->nullable();
                $table->boolean('is_deleted')->default(false);
                $table->timestamps();
                $table->index(['user_id', 'order_number']);
            });
        }

        if (!Schema::hasTable('study_pad_entries')) {
            Schema::create('study_pad_entries', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->uuid('tag_id')->index();
                $table->string('entry_type', 32)->default('text'); // text | bible_bookmark | generic_bookmark
                $table->uuid('reference_id')->nullable();
                $table->longText('content')->nullable();
                $table->integer('order_number')->default(0);
                $table->unsignedTinyInteger('indent_level')->default(0);
                $table->boolean('expand_content')->default(true);
                $table->boolean('is_deleted')->default(false);
                $table->timestamps();
                $table->index(['user_id', 'tag_id', 'order_number']);
            });
        }

        if (!Schema::hasTable('user_documents')) {
            Schema::create('user_documents', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->string('slug', 120);
                $table->string('title', 200);
                $table->text('description')->nullable();
                $table->string('format', 24)->default('markdown'); // markdown | html | osis
                $table->json('pages_json')->nullable();
                $table->boolean('is_deleted')->default(false);
                $table->timestamps();
                $table->unique(['user_id', 'slug']);
            });
        }

        if (!Schema::hasTable('ai_study_prompts')) {
            Schema::create('ai_study_prompts', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->string('name', 120);
                $table->text('system_prompt')->nullable();
                $table->text('user_prompt_template');
                $table->boolean('is_built_in')->default(false);
                $table->integer('order_number')->default(0);
                $table->timestamps();
            });
        }

        if (!Schema::hasTable('ai_study_cache')) {
            Schema::create('ai_study_cache', function (Blueprint $table) {
                $table->uuid('id')->primary();
                $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
                $table->uuid('prompt_id')->nullable();
                $table->string('passage_ref', 120)->index();
                $table->string('module_key', 64)->default('KJV');
                $table->string('provider', 40)->default('custom');
                $table->string('model', 100)->default('');
                $table->longText('response_markdown');
                $table->timestamps();
            });
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('ai_study_cache');
        Schema::dropIfExists('ai_study_prompts');
        Schema::dropIfExists('user_documents');
        Schema::dropIfExists('study_pad_entries');
        Schema::dropIfExists('workspaces');
        Schema::dropIfExists('generic_bookmarks');
    }
};
