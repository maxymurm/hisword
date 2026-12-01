<?php

namespace App\Filament\Resources;

use App\Models\ModuleSource;
use Filament\Forms;
use Filament\Forms\Form;
use Filament\Resources\Resource;
use Filament\Tables;
use Filament\Tables\Table;

class ModuleSourceResource extends Resource
{
    protected static ?string $model = ModuleSource::class;

    protected static ?string $navigationIcon = 'heroicon-o-globe-alt';

    protected static ?string $navigationGroup = 'SWORD';

    protected static ?int $navigationSort = 2;

    protected static ?string $recordTitleAttribute = 'caption';

    public static function form(Form $form): Form
    {
        return $form->schema([
            Forms\Components\TextInput::make('caption')->required()->maxLength(255),
            Forms\Components\Select::make('type')->options(['FTP' => 'FTP', 'HTTP' => 'HTTP', 'HTTPS' => 'HTTPS'])->default('HTTPS'),
            Forms\Components\TextInput::make('server')->required()->maxLength(255),
            Forms\Components\TextInput::make('directory')->required()->maxLength(255),
            Forms\Components\Toggle::make('is_active')->default(true),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table->columns([
            Tables\Columns\TextColumn::make('caption')->searchable()->sortable(),
            Tables\Columns\TextColumn::make('type')->badge(),
            Tables\Columns\TextColumn::make('server')->searchable(),
            Tables\Columns\IconColumn::make('is_active')->boolean(),
        ]);
    }
}
