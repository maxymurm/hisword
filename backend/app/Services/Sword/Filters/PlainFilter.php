<?php

namespace App\Services\Sword\Filters;

/**
 * Plain text filter - pass-through with minimal processing.
 * Used for modules with SourceType=Plain or unknown source types.
 */
class PlainFilter implements FilterInterface
{
    public function getName(): string
    {
        return 'Plain';
    }

    public function toHtml(string $text, array $options = []): string
    {
        $normalized = str_replace(["\r\n", "\r"], "\n", trim($text));
        if ($normalized === '') {
            return '';
        }
        if (str_contains($normalized, "\n\n")) {
            $paras = preg_split('/\n\s*\n+/', $normalized) ?: [$normalized];
            return implode('', array_map(
                fn ($p) => '<p>' . nl2br(htmlspecialchars(trim($p), ENT_QUOTES, 'UTF-8')) . '</p>',
                array_filter($paras, fn ($p) => trim($p) !== '')
            ));
        }

        return nl2br(htmlspecialchars($normalized, ENT_QUOTES, 'UTF-8'));
    }

    public function toPlainText(string $text): string
    {
        return trim($text);
    }
}
