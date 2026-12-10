<?php

namespace App\Services\Sword\Filters;

/**
 * Converts ThML (Theological Markup Language) to HTML (CrossWire JSword `THMLFilter` parity).
 */
class ThmlFilter implements FilterInterface
{
    public function getName(): string
    {
        return 'ThML';
    }

    public function toHtml(string $text, array $options = []): string
    {
        $showStrongs = $options['strongs'] ?? false;
        $showMorph = $options['morph'] ?? false;
        $showFootnotes = $options['footnotes'] ?? true;

        $html = $text;

        // Scripture references: support passage=, parsed=, version=
        $html = preg_replace_callback('/<scripRef\s+([^>]*)>(.*?)<\/scripRef>/is', function ($m) {
            $attrs = $m[1];
            $inner = $m[2];
            $ref = '';
            if (preg_match('/(?:passage|parsed)=["\']([^"\']+)["\']/i', $attrs, $rm)) {
                $ref = $rm[1];
            }
            $ver = preg_match('/version=["\']([^"\']+)["\']/i', $attrs, $vm) ? $vm[1] : '';
            $dataVer = $ver !== '' ? ' data-version="' . htmlspecialchars($ver, ENT_QUOTES, 'UTF-8') . '"' : '';
            return '<a class="scripture-ref" data-ref="' . htmlspecialchars($ref ?: strip_tags($inner), ENT_QUOTES, 'UTF-8') . '"' . $dataVer . '>' . $inner . '</a>';
        }, $html);
        $html = preg_replace('/<scripRef>(.*?)<\/scripRef>/is', '<a class="scripture-ref">$1</a>', $html);

        // <sync> markers (attribute-order-independent: Strongs [HGT]?\d+, morph, lemma, Dict)
        $html = preg_replace_callback('/<sync\s+([^>]*)\/?>/i', function ($m) use ($showStrongs, $showMorph) {
            $attrs = $m[1];
            $type = preg_match('/type=["\']([^"\']+)["\']/i', $attrs, $tm) ? strtolower($tm[1]) : '';
            $val = preg_match('/value=["\']([^"\']+)["\']/i', $attrs, $vm) ? $vm[1] : '';
            if ($val === '') {
                return '';
            }
            if ($type === 'strongs') {
                if (!$showStrongs) {
                    return '';
                }
                $safe = htmlspecialchars($val, ENT_QUOTES, 'UTF-8');
                return '<sup class="strongs-number"><a class="strongs-link" data-strongs="' . $safe . '">' . $safe . '</a></sup>';
            }
            if ($type === 'morph') {
                if (!$showMorph) {
                    return '';
                }
                $safe = htmlspecialchars($val, ENT_QUOTES, 'UTF-8');
                return '<sup class="morph-code" data-morph="' . $safe . '">' . $safe . '</sup>';
            }
            if ($type === 'dict') {
                $safe = htmlspecialchars($val, ENT_QUOTES, 'UTF-8');
                return '<a class="dict-ref" data-dict="' . $safe . '">' . $safe . '</a>';
            }
            return '';
        }, $html);

        // Notes
        if ($showFootnotes) {
            $html = preg_replace_callback(
                '/<note[^>]*>(.*?)<\/note>/is',
                fn ($m) => '<sup class="footnote" data-footnote="' . htmlspecialchars(trim(strip_tags($m[1])), ENT_QUOTES, 'UTF-8') . '" title="' . htmlspecialchars(trim(strip_tags($m[1])), ENT_QUOTES, 'UTF-8') . '">[*]</sup>',
                $html
            );
        } else {
            $html = preg_replace('/<note[^>]*>.*?<\/note>/is', '', $html);
        }

        // ThML structural & semantic tags
        $html = preg_replace('/<div[1-6](?:\s[^>]*)?>/i', '<section class="thml-section">', $html);
        $html = preg_replace('/<\/div[1-6]>/i', '</section>', $html);
        $html = preg_replace('/<lg[^>]*>/i', '<div class="poetry">', $html);
        $html = preg_replace('/<\/lg>/i', '</div>', $html);
        $html = preg_replace('/<l[^>]*>/i', '<div class="poetry-line">', $html);
        $html = preg_replace('/<\/l>/i', '</div>', $html);
        $html = preg_replace('/<verse[^>]*>/i', '<div class="poetry-line">', $html);
        $html = preg_replace('/<\/verse>/i', '</div>', $html);
        $html = preg_replace('/<argument[^>]*>/i', '<div class="thml-argument">', $html);
        $html = preg_replace('/<\/argument>/i', '</div>', $html);
        $html = preg_replace('/<added>(.*?)<\/added>/is', '<em class="added-word">$1</em>', $html);
        $html = preg_replace('/<scripture[^>]*>(.*?)<\/scripture>/is', '<blockquote class="scripture-quote">$1</blockquote>', $html);
        $html = preg_replace('/<term[^>]*>(.*?)<\/term>/is', '<strong class="term">$1</strong>', $html);
        $html = preg_replace('/<foreign[^>]*>(.*?)<\/foreign>/is', '<em class="foreign">$1</em>', $html);
        $html = preg_replace('/<citation[^>]*>(.*?)<\/citation>/is', '<cite>$1</cite>', $html);
        $html = preg_replace('/<pb[^>]*\/?>/i', '<hr class="page-break" />', $html);

        // Divine name & Red letter
        $html = preg_replace('/<span\s+class=["\']divineName["\'][^>]*>(.*?)<\/span>/is', '<span class="divine-name">$1</span>', $html);
        $html = preg_replace('/<font\s+color=["\']red["\'][^>]*>(.*?)<\/font>/is', '<span class="red-letter">$1</span>', $html);
        $html = preg_replace('/<\/?font[^>]*>/i', '', $html);

        // Clean up ThML container tags, empty paragraphs, and leading orphan <br>
        $html = preg_replace('/<\/?ThML(?:\.body)?[^>]*>/i', '', $html);
        $html = preg_replace('/<p(?:\s[^>]*)?>\s*<\/p>/i', '', $html);
        $html = preg_replace('/^\s*(?:<br\s*\/?>\s*)+/i', '', $html);

        // If the entry has no HTML block/break markup but uses raw blank-line paragraphs, wrap them
        if (!preg_match('/<(?:p|br|div|section|h[1-6]|ul|ol|table|blockquote)\b/i', $html) && str_contains($html, "\n")) {
            $normalized = str_replace(["\r\n", "\r"], "\n", trim($html));
            if (preg_match('/\n\s*\n/', $normalized)) {
                $paras = preg_split('/\n\s*\n+/', $normalized) ?: [$normalized];
                $html = implode('', array_map(fn ($p) => '<p>' . nl2br(trim($p)) . '</p>', array_filter($paras, fn ($p) => trim($p) !== '')));
            } else {
                $html = nl2br($normalized);
            }
        }

        return trim($html);
    }

    public function toPlainText(string $text): string
    {
        // Strip note bodies before stripping remaining tags (JS.8)
        $text = preg_replace('/<note[^>]*>.*?<\/note>/is', '', $text) ?? $text;
        // Preserve word/sentence boundaries across block & line-break tags before stripping tags
        $text = preg_replace('/<br\s*\/?>|<\/?(?:p|div\d*|h[1-6]|li|tr|td|th|blockquote|l|lg|verse|argument|pb)\b[^>]*>/i', ' ', $text) ?? $text;
        $text = preg_replace('/<[^>]+>/', '', $text) ?? $text;
        $text = html_entity_decode($text, ENT_QUOTES | ENT_XML1, 'UTF-8');
        $text = preg_replace('/\s+/', ' ', $text) ?? $text;

        return trim($text);
    }
}
