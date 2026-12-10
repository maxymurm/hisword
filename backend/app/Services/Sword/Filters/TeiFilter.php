<?php

namespace App\Services\Sword\Filters;

/**
 * Converts TEI (Text Encoding Initiative) dictionary/lexicon markup to HTML
 * (CrossWire JSword parity: supports <entryFree>, <ref target="...">, tables, <lb/>, <usg>).
 */
class TeiFilter implements FilterInterface
{
    public function getName(): string
    {
        return 'TEI';
    }

    public function toHtml(string $text, array $options = []): string
    {
        $html = $text;

        // Entry & entryFree containers
        $html = preg_replace('/<entry(?:Free)?[^>]*>/', '<div class="dict-entry">', $html);
        $html = str_replace(['</entry>', '</entryFree>'], '</div>', $html);

        // Form / orthography (headword / transliteration)
        $html = preg_replace('/<orth\s+[^>]*type=["\']trans["\'][^>]*>(.*?)<\/orth>/is', '<em class="transliteration">$1</em>', $html);
        $html = preg_replace('/<orth[^>]*>(.*?)<\/orth>/s', '<strong class="headword">$1</strong>', $html);
        $html = preg_replace('/<form[^>]*>/', '<div class="dict-form">', $html);
        $html = str_replace('</form>', '</div>', $html);

        // Pronunciation & usage
        $html = preg_replace('/<pron[^>]*>(.*?)<\/pron>/s', '<span class="pronunciation">[$1]</span>', $html);
        $html = preg_replace('/<usg[^>]*>(.*?)<\/usg>/s', '<span class="usage">($1)</span>', $html);

        // Part of speech
        $html = preg_replace('/<gram\s+type=["\']pos["\'][^>]*>(.*?)<\/gram>/is', '<span class="part-of-speech">$1</span>', $html);
        $html = preg_replace('/<\/?gramGrp[^>]*>/', '', $html);
        $html = preg_replace('/<\/?gram[^>]*>/', '', $html);

        // Senses with numbering (avoid double dots when n already ends in "." or ")")
        $html = preg_replace_callback(
            '/<sense\s+n=["\']([^"\']*)["\'][^>]*>/s',
            function ($m) {
                $n = trim($m[1]);
                $suffix = ($n !== '' && !str_ends_with($n, '.') && !str_ends_with($n, ')')) ? '.' : '';
                return '<div class="dict-sense"><span class="sense-number">' . htmlspecialchars($n . $suffix, ENT_QUOTES, 'UTF-8') . '</span> ';
            },
            $html
        );
        $html = preg_replace('/<sense[^>]*>/', '<div class="dict-sense">', $html);
        $html = str_replace('</sense>', '</div>', $html);

        // Definitions & citations
        $html = preg_replace('/<def[^>]*>(.*?)<\/def>/s', '<div class="dict-def"><span class="definition">$1</span></div>', $html);
        $html = preg_replace('/<quote[^>]*>(.*?)<\/quote>/s', '<q class="citation">$1</q>', $html);
        $html = preg_replace('/<\/?cit[^>]*>/', '', $html);

        // References: osisRef="..." OR target="Strong:G26" / target="..."
        $html = preg_replace(
            '/<ref\s+[^>]*osisRef=["\']([^"\']*)["\'][^>]*>(.*?)<\/ref>/is',
            '<a class="scripture-ref" data-ref="$1">$2</a>',
            $html
        );
        $html = preg_replace_callback(
            '/<ref\s+[^>]*target=["\']([^"\']*)["\'][^>]*>(.*?)<\/ref>/is',
            function ($m) {
                $target = $m[1];
                $inner = $m[2];
                if (preg_match('/^(?:Strong:)?([HG]\d+)$/i', $target, $sm)) {
                    $sn = strtoupper($sm[1]);
                    return '<a class="strongs-link" data-strongs="' . $sn . '">' . $inner . '</a>';
                }
                return '<a class="dict-ref" data-target="' . htmlspecialchars($target, ENT_QUOTES, 'UTF-8') . '">' . $inner . '</a>';
            },
            $html
        );
        $html = preg_replace('/<ref[^>]*>(.*?)<\/ref>/s', '<a class="dict-ref">$1</a>', $html);

        // Cross-references, etymology, notes
        $html = preg_replace('/<xr[^>]*>(.*?)<\/xr>/s', '<div class="cross-ref">$1</div>', $html);
        $html = preg_replace('/<etym[^>]*>(.*?)<\/etym>/s', '<div class="dict-etym"><span class="etymology">[Etym: $1]</span></div>', $html);
        $html = preg_replace('/<note[^>]*>(.*?)<\/note>/s', '<span class="dict-note">($1)</span>', $html);

        // Highlighting (support BOTH rend="..." and type="..." e.g. Robinson morphology)
        $html = preg_replace('/<hi\s+(?:rend|type)=["\']bold["\'][^>]*>(.*?)<\/hi>/is', '<strong>$1</strong>', $html);
        $html = preg_replace('/<hi\s+(?:rend|type)=["\']italic["\'][^>]*>(.*?)<\/hi>/is', '<em>$1</em>', $html);
        $html = preg_replace('/<hi\s+(?:rend|type)=["\'](?:sup|super)["\'][^>]*>(.*?)<\/hi>/is', '<sup>$1</sup>', $html);
        $html = preg_replace('/<hi\s+(?:rend|type)=["\']sub["\'][^>]*>(.*?)<\/hi>/is', '<sub>$1</sub>', $html);
        $html = preg_replace('/<hi\s+(?:rend|type)=["\']underline["\'][^>]*>(.*?)<\/hi>/is', '<u>$1</u>', $html);
        $html = preg_replace('/<hi\s+(?:rend|type)=["\']small-caps["\'][^>]*>(.*?)<\/hi>/is', '<span class="small-caps">$1</span>', $html);
        $html = preg_replace('/<\/?hi[^>]*>/', '', $html);

        // Lists, tables, line breaks, paragraphs
        $html = preg_replace('/<list[^>]*>/', '<ul class="dict-list">', $html);
        $html = str_replace('</list>', '</ul>', $html);
        $html = preg_replace('/<item[^>]*>/', '<li>', $html);
        $html = str_replace('</item>', '</li>', $html);
        $html = preg_replace('/<table[^>]*>/', '<table class="dict-table">', $html);
        $html = preg_replace('/<row[^>]*>/', '<tr>', $html);
        $html = str_replace('</row>', '</tr>', $html);
        $html = preg_replace('/<cell[^>]*>/', '<td>', $html);
        $html = str_replace('</cell>', '</td>', $html);
        $html = preg_replace('/<lb[^>]*\/?>/i', '<br />', $html);
        $html = preg_replace('/<p[^>]*>/', '<p>', $html);

        // Clean up remaining TEI tags
        $html = preg_replace('/<\/?(?:teiHeader|body|text|div\d?|ab|seg|bibl|biblScope|persName|placeName|date|foreign|mentioned|soCalled|term|gloss)[^>]*>/', '', $html);

        return trim($html);
    }

    public function toPlainText(string $text): string
    {
        $text = preg_replace('/<lb[^>]*\/?>|<br[^>]*\/?>|<\/?(?:p|sense|item|row|form|etym|def|xr|entry|entryFree|div\d?)\b[^>]*>/i', ' ', $text) ?? $text;
        $text = preg_replace('/<[^>]+>/', '', $text) ?? $text;
        $text = html_entity_decode($text, ENT_QUOTES | ENT_XML1, 'UTF-8');
        $text = preg_replace('/\s+/', ' ', $text) ?? $text;

        return trim($text);
    }
}
