<?php

namespace App\Services\Sword\Filters;

/**
 * Converts OSIS (Open Scripture Information Standard) XML to HTML.
 *
 * OSIS is the most common markup format for modern SWORD modules (KJV, ESV, etc.).
 *
 * Key OSIS tags handled:
 * - <w lemma="strong:H1234" morph="..."> - Words with Strong's/morphology
 * - <note type="x-footnote"> - Footnotes
 * - <note type="crossReference"> - Cross-references
 * - <title>, <title type="psalm"> - Headings
 * - <divineName> - LORD in small caps
 * - <transChange type="added"> - Translator-added words (italics)
 * - <q who="Jesus"> - Red letter words
 * - <milestone type="x-p" /> - Paragraph breaks
 * - <lb /> - Line breaks
 * - <lg>, <l> - Poetry/line groups
 */
class OsisFilter implements FilterInterface
{
    public function getName(): string
    {
        return 'OSIS';
    }

    public function toHtml(string $text, array $options = []): string
    {
        $showStrongs = $options['strongs'] ?? false;
        $showMorph = $options['morph'] ?? false;
        $showFootnotes = $options['footnotes'] ?? true;
        $showHeadings = $options['headings'] ?? true;
        $showRedLetters = $options['redLetters'] ?? true;
        $showCrossRefs = $options['crossRefs'] ?? true;
        $showGlosses = $options['glosses'] ?? false;
        $stripHvp = $options['stripHebrewVowelPoints'] ?? false;
        $stripCantillation = $options['stripHebrewCantillation'] ?? false;
        $stripGreekAccents = $options['stripGreekAccents'] ?? false;

        // Pre-process: ensure valid XML by wrapping in root
        $text = $this->preProcess($text);

        // Process OSIS tags to HTML
        $html = $text;

        // Divine name: <divineName>LORD</divineName> → small caps
        $html = preg_replace(
            '/<divineName>(.*?)<\/divineName>/s',
            '<span class="divine-name">$1</span>',
            $html
        );

        // Red letters: <q who="Jesus"> (who= may appear anywhere in attributes)
        if ($showRedLetters) {
            $html = preg_replace(
                '/<q\s+[^>]*who="Jesus"[^>]*>(.*?)<\/q>/s',
                '<span class="red-letter">$1</span>',
                $html
            );
            // Self-closing q markers
            $html = preg_replace('/<q\s+[^>]*who="Jesus"[^>]*sID="[^"]*"[^>]*\/>/', '<span class="red-letter">', $html);
            $html = preg_replace('/<q\s+[^>]*who="Jesus"[^>]*eID="[^"]*"[^>]*\/>/', '</span>', $html);
        }
        // Remove other q tags
        $html = preg_replace('/<\/?q[^>]*>/', '', $html);

        // TransChange (added words): italics
        $html = preg_replace(
            '/<transChange\s+type="added"\s*>(.*?)<\/transChange>/s',
            '<em class="added-word">$1</em>',
            $html
        );
        $html = preg_replace('/<\/?transChange[^>]*>/', '', $html);

        // Remove self-closing <w /> tags (empty article references with no English text)
        $html = preg_replace('/<w\s+[^>]*\/>/s', '', $html);

        // Words with Strong's numbers, morphology, and glosses
        $html = preg_replace_callback(
            '/<w\s+([^>]*)>(.*?)<\/w>/s',
            function ($m) use ($showStrongs, $showMorph, $showGlosses) {
                return $this->processWord($m[1], $m[2], $showStrongs, $showMorph, $showGlosses);
            },
            $html
        );

        // Titles/headings — ALWAYS preserve canonical Psalm titles even when headings are hidden
        $html = preg_replace(
            '/<title\s+[^>]*type="psalm"[^>]*>(.*?)<\/title>/s',
            '<h4 class="psalm-title canonical-title">$1</h4>',
            $html
        );
        $html = preg_replace(
            '/<title\s+[^>]*canonical="true"[^>]*>(.*?)<\/title>/s',
            '<h4 class="canonical-title">$1</h4>',
            $html
        );
        if ($showHeadings) {
            $html = preg_replace(
                '/<title[^>]*>(.*?)<\/title>/s',
                '<h4 class="section-title">$1</h4>',
                $html
            );
        } else {
            $html = preg_replace('/<title[^>]*>.*?<\/title>/s', '', $html);
        }

        // Footnotes (x-footnote, study, translation, explanation, or untyped notes)
        if ($showFootnotes) {
            $html = preg_replace_callback(
                '/<note(?:\s+(?!type="crossReference")[^>]*)?>(.*?)<\/note>/s',
                function ($m) {
                    $clean = trim(preg_replace('/\s+/', ' ', strip_tags($m[1])));
                    if ($clean === '') return '';
                    $attr = htmlspecialchars($clean, ENT_QUOTES | ENT_XML1, 'UTF-8');
                    return '<sup class="footnote cursor-pointer text-indigo-600 dark:text-indigo-400 font-semibold ml-0.5" data-footnote="' . $attr . '" title="' . $attr . '">[*]</sup>';
                },
                $html
            );
        }

        // Cross references
        if ($showCrossRefs) {
            $html = preg_replace_callback(
                '/<note\s+type="crossReference"[^>]*>(.*?)<\/note>/s',
                function ($m) {
                    $clean = trim(preg_replace('/\s+/', ' ', strip_tags($m[1])));
                    if ($clean === '') return '';
                    preg_match_all('/osisRef="([^"]+)"/', $m[1], $refs);
                    $osisRefs = implode(',', $refs[1] ?? []);
                    $attr = htmlspecialchars($clean, ENT_QUOTES | ENT_XML1, 'UTF-8');
                    $refsAttr = htmlspecialchars($osisRefs, ENT_QUOTES | ENT_XML1, 'UTF-8');
                    return '<sup class="cross-ref cursor-pointer text-emerald-600 dark:text-emerald-400 font-semibold ml-0.5" data-xref="' . $attr . '" data-osis-refs="' . $refsAttr . '" title="' . $attr . '">[+]</sup>';
                },
                $html
            );
        }

        // Remove remaining notes
        $html = preg_replace('/<note[^>]*>.*?<\/note>/s', '', $html);

        // Scripture references
        $html = preg_replace(
            '/<reference\s+osisRef="([^"]*)"[^>]*>(.*?)<\/reference>/s',
            '<a class="scripture-ref" data-ref="$1">$2</a>',
            $html
        );

        // Milestones (paragraph markers)
        $html = preg_replace('/<milestone\s+type="x-p"\s*\/>/', '<br class="paragraph-break" />', $html);
        $html = preg_replace('/<milestone[^>]*\/>/', '', $html);

        // Line breaks
        $html = preg_replace('/<lb\s*\/>/', '<br />', $html);

        // Verse/chapter/div markers (structural OSIS tags, strip before poetry conversion)
        $html = preg_replace('/<\/?verse[^>]*>/', '', $html);
        $html = preg_replace('/<\/?chapter[^>]*>/', '', $html);
        $html = preg_replace('/<\/?div[^>]*>/', '', $html);

        // Poetry: line groups and lines
        $html = preg_replace('/<lg[^>]*>/', '<div class="poetry">', $html);
        $html = str_replace('</lg>', '</div>', $html);
        $html = preg_replace('/<l\s+level="(\d+)"[^>]*>/', '<div class="poetry-line indent-$1">', $html);
        $html = preg_replace('/<l[^>]*>/', '<div class="poetry-line">', $html);
        $html = str_replace('</l>', '</div>', $html);

        // Selah
        $html = preg_replace(
            '/<selah>(.*?)<\/selah>/s',
            '<span class="selah">$1</span>',
            $html
        );

        // Foreign words
        $html = preg_replace(
            '/<foreign[^>]*>(.*?)<\/foreign>/s',
            '<em class="foreign">$1</em>',
            $html
        );

        // Clean up remaining XML tags
        $html = preg_replace('/<\/?(?:seg|rdg|reading|catchWord|hi)[^>]*>/', '', $html);
        $html = preg_replace('/<(?:xml|!)[^>]*>/', '', $html);

        // Optional Hebrew/Greek diacritic stripping (Classic PocketSword parity)
        if ($stripCantillation) {
            $html = preg_replace('/[\x{0591}-\x{05AF}]/u', '', $html) ?? $html;
        }
        if ($stripHvp) {
            $html = preg_replace('/[\x{05B0}-\x{05BC}\x{05BD}\x{05BF}\x{05C1}\x{05C2}\x{05C4}\x{05C5}\x{05C7}]/u', '', $html) ?? $html;
        }
        if ($stripGreekAccents && class_exists(\Normalizer::class)) {
            $decomposed = \Normalizer::normalize($html, \Normalizer::FORM_D);
            if ($decomposed !== false) {
                $html = preg_replace('/([\x{0370}-\x{03FF}])[\x{0300}-\x{036F}\x{1DC0}-\x{1DFF}]+/u', '$1', $decomposed) ?? $html;
            }
        }

        return trim($html);
    }

    public function toPlainText(string $text): string
    {
        // Remove all XML tags
        $text = preg_replace('/<[^>]+>/', '', $text);
        // Decode entities
        $text = html_entity_decode($text, ENT_QUOTES | ENT_XML1, 'UTF-8');
        // Collapse whitespace
        $text = preg_replace('/\s+/', ' ', $text);
        return trim($text);
    }

    /**
     * Extract structured Strong's/morphology data from OSIS XML.
     *
     * @return list<array{word: string, strongs: string[], morph: string|null}>
     */
    public function extractStrongs(string $text): array
    {
        $results = [];

        preg_match_all('/<w\s+([^>]*)>(.*?)<\/w>/s', $text, $matches, PREG_SET_ORDER);

        foreach ($matches as $m) {
            $attrs = $m[1];
            $word = strip_tags($m[2]);

            $strongs = [];
            if (preg_match('/lemma="([^"]*)"/', $attrs, $lm)) {
                preg_match_all('/strong:([HG]\d+)/', $lm[1], $sm);
                $strongs = $sm[1] ?? [];
            }

            if (empty($strongs)) {
                continue;
            }

            $morph = null;
            if (preg_match('/morph="([^"]*)"/', $attrs, $mm)) {
                $morph = $mm[1];
            }

            $results[] = [
                'word' => trim($word),
                'strongs' => $strongs,
                'morph' => $morph,
            ];
        }

        return $results;
    }

    /**
     * Extract structured footnotes from OSIS XML.
     *
     * @return list<array{type: string, text: string}>
     */
    public function extractFootnotes(string $text): array
    {
        $footnotes = [];
        preg_match_all('/<note(?:\s+([^>]*))?>(.*?)<\/note>/s', $text, $matches, PREG_SET_ORDER);

        foreach ($matches as $m) {
            $attrs = $m[1] ?? '';
            if (stripos($attrs, 'crossReference') !== false) {
                continue;
            }
            $type = 'footnote';
            if (preg_match('/type="([^"]+)"/', $attrs, $tm)) {
                $type = $tm[1];
            }
            $clean = trim(preg_replace('/\s+/', ' ', html_entity_decode(strip_tags($m[2]), ENT_QUOTES | ENT_XML1, 'UTF-8')));
            if ($clean !== '') {
                $footnotes[] = ['type' => $type, 'text' => $clean];
            }
        }

        return $footnotes;
    }

    /**
     * Extract structured cross-references from OSIS XML.
     *
     * @return list<array{text: string, refs: string[]}>
     */
    public function extractCrossRefs(string $text): array
    {
        $xrefs = [];
        preg_match_all('/<note\s+[^>]*type="crossReference"[^>]*>(.*?)<\/note>/s', $text, $matches, PREG_SET_ORDER);

        foreach ($matches as $m) {
            $inner = $m[1];
            preg_match_all('/osisRef="([^"]+)"/', $inner, $refMatches);
            $clean = trim(preg_replace('/\s+/', ' ', html_entity_decode(strip_tags($inner), ENT_QUOTES | ENT_XML1, 'UTF-8')));
            if ($clean !== '' || !empty($refMatches[1])) {
                $xrefs[] = [
                    'text' => $clean,
                    'refs' => $refMatches[1] ?? [],
                ];
            }
        }

        return $xrefs;
    }

    /**
     * Process a <w> (word) tag with Strong's numbers, morphology, and glosses/ruby.
     */
    private function processWord(string $attrs, string $content, bool $showStrongs, bool $showMorph, bool $showGlosses = false): string
    {
        $classes = ['sword-word'];
        $dataAttrs = '';
        $strongs = [];
        $morph = null;

        // Extract Strong's lemma
        if (preg_match('/lemma="([^"]*)"/', $attrs, $m)) {
            $lemma = $m[1];
            preg_match_all('/strong:([HG]\d+)/', $lemma, $sm);
            if (!empty($sm[1])) {
                $strongs = $sm[1];
                $dataAttrs .= ' data-strongs="' . implode(',', $strongs) . '"';
                $classes[] = 'has-strongs';
            }
        }

        // Extract morphology
        if (preg_match('/morph="([^"]*)"/', $attrs, $m)) {
            $morph = $m[1];
            $dataAttrs .= ' data-morph="' . htmlspecialchars($morph, ENT_QUOTES | ENT_XML1, 'UTF-8') . '"';
            $classes[] = 'has-morph';
        }

        // Extract gloss / ruby annotation
        $gloss = null;
        if (preg_match('/gloss="([^"]+)"/', $attrs, $gm)) {
            $gloss = htmlspecialchars($gm[1], ENT_QUOTES | ENT_XML1, 'UTF-8');
        }

        $body = $gloss !== null
            ? '<ruby>' . $content . '<rt class="gloss-rt">' . $gloss . '</rt></ruby>'
            : $content;

        $classStr = implode(' ', $classes);
        $html = '<span class="' . $classStr . '"' . $dataAttrs . '>' . $body;

        // Append Strong's indicators
        if ($showStrongs && !empty($strongs)) {
            $html .= '<sup class="strongs-number">';
            foreach ($strongs as $s) {
                $html .= '<a class="strongs-link" data-strongs="' . $s . '">' . $s . '</a>';
            }
            $html .= '</sup>';
        }

        // Append inline Morphology badge (toggled by CSS .hide-morph or $showMorph)
        if ($morph !== null) {
            $shortMorph = preg_replace('/^[a-zA-Z0-9_-]+:/', '', $morph) ?? $morph;
            $escapedMorph = htmlspecialchars($morph, ENT_QUOTES | ENT_XML1, 'UTF-8');
            $escapedShort = htmlspecialchars($shortMorph, ENT_QUOTES | ENT_XML1, 'UTF-8');
            $morphClass = $showMorph ? 'morph-number' : 'morph-number morph-optional';
            $html .= '<sup class="' . $morphClass . '"><a class="morph-link" data-morph="' . $escapedMorph . '">[' . $escapedShort . ']</a></sup>';
        }

        $html .= '</span>';

        return $html;
    }

    /**
     * Pre-process text: clean up common issues.
     */
    private function preProcess(string $text): string
    {
        // Remove XML declarations
        $text = preg_replace('/<\?xml[^>]*\?>/', '', $text);
        // Remove OSIS document-level wrappers if present
        $text = preg_replace('/<\/?osisText[^>]*>/', '', $text);
        $text = preg_replace('/<\/?osis[^>]*>/', '', $text);

        return trim($text);
    }
}
