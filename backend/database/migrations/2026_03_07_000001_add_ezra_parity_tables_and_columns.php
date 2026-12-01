<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('note_files', function (Blueprint $table) {
            $table->uuid('id')->primary();
            $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
            $table->string('title', 160);
            $table->boolean('is_deleted')->default(false);
            $table->json('vector_clock')->nullable();
            $table->timestamps();

            $table->index(['user_id', 'is_deleted']);
        });

        Schema::create('tag_groups', function (Blueprint $table) {
            $table->uuid('id')->primary();
            $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
            $table->string('title', 160);
            $table->integer('sort_order')->default(0);
            $table->boolean('is_deleted')->default(false);
            $table->json('vector_clock')->nullable();
            $table->timestamps();

            $table->index(['user_id', 'is_deleted']);
        });

        Schema::create('tag_group_members', function (Blueprint $table) {
            $table->id();
            $table->foreignUuid('tag_group_id')->constrained('tag_groups')->cascadeOnDelete();
            $table->foreignUuid('tag_id')->constrained('tags')->cascadeOnDelete();
            $table->timestamps();

            $table->unique(['tag_group_id', 'tag_id']);
        });

        Schema::create('verse_tags', function (Blueprint $table) {
            $table->uuid('id')->primary();
            $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
            $table->foreignUuid('tag_id')->constrained('tags')->cascadeOnDelete();
            $table->string('book_osis_id', 20);
            $table->unsignedSmallInteger('chapter_number');
            $table->unsignedSmallInteger('verse_number');
            $table->unsignedInteger('abs_verse_eng')->nullable();
            $table->unsignedInteger('abs_verse_heb')->nullable();
            $table->boolean('is_deleted')->default(false);
            $table->json('vector_clock')->nullable();
            $table->timestamps();

            $table->unique(['user_id', 'tag_id', 'book_osis_id', 'chapter_number', 'verse_number'], 'verse_tags_unique_ref');
            $table->index(['user_id', 'book_osis_id', 'chapter_number']);
            $table->index(['user_id', 'tag_id', 'is_deleted']);
        });

        Schema::create('tag_notes', function (Blueprint $table) {
            $table->uuid('id')->primary();
            $table->foreignUuid('user_id')->constrained()->cascadeOnDelete();
            $table->foreignUuid('tag_id')->constrained('tags')->cascadeOnDelete();
            $table->longText('introduction')->nullable();
            $table->longText('conclusion')->nullable();
            $table->timestamp('introduction_updated_at')->nullable();
            $table->timestamp('conclusion_updated_at')->nullable();
            $table->boolean('is_deleted')->default(false);
            $table->json('vector_clock')->nullable();
            $table->timestamps();

            $table->unique(['user_id', 'tag_id']);
        });

        Schema::table('tags', function (Blueprint $table) {
            $table->foreignUuid('note_file_id')->nullable()->after('custom_icon');
            $table->timestamp('last_used_at')->nullable()->after('note_file_id');
        });

        Schema::table('notes', function (Blueprint $table) {
            $table->foreignUuid('note_file_id')->nullable()->after('is_public');
            $table->index(['user_id', 'note_file_id', 'book_osis_id']);
        });
    }

    public function down(): void
    {
        Schema::table('notes', function (Blueprint $table) {
            $table->dropIndex(['user_id', 'note_file_id', 'book_osis_id']);
            $table->dropColumn('note_file_id');
        });

        Schema::table('tags', function (Blueprint $table) {
            $table->dropColumn(['note_file_id', 'last_used_at']);
        });

        Schema::dropIfExists('tag_notes');
        Schema::dropIfExists('verse_tags');
        Schema::dropIfExists('tag_group_members');
        Schema::dropIfExists('tag_groups');
        Schema::dropIfExists('note_files');
    }
};
