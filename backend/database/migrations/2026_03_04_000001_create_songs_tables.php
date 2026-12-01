<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('song_books', function (Blueprint $table) {
            $table->id();
            $table->string('slug')->unique();
            $table->string('title');
            $table->text('description')->nullable();
            $table->string('language', 16)->default('en');
            $table->boolean('is_active')->default(true);
            $table->timestamps();
        });

        Schema::create('songs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('song_book_id')->constrained('song_books')->cascadeOnDelete();
            $table->unsignedInteger('number')->default(1);
            $table->string('title');
            $table->longText('lyrics');
            $table->string('author')->nullable();
            $table->string('tune')->nullable();
            $table->string('key', 32)->nullable();
            $table->string('meter', 32)->nullable();
            $table->string('scripture_ref', 100)->nullable();
            $table->timestamps();

            $table->index(['song_book_id', 'number']);
            $table->index('title');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('songs');
        Schema::dropIfExists('song_books');
    }
};
