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
        $variants = strtolower((string) ($options['variants'] ?? 'primary')); // primary | secondary | all
        $sigla = (array) ($options['sigla'] ?? []);
        $osisQToTick = (bool) ($options['osisQToTick'] ?? true);
        $morphSegmentation = (bool) ($options['morphSegmentation'] ?? false);
        $showImages = (bool) ($options['showImages'] ?? true);
        $transliterate = strtolower((string) ($options['transliterate'] ?? 'off'));
        $stripHvp = $options['stripHebrewVowelPoints'] ?? false;
        $stripCantillation = $options['stripHebrewCantillation'] ?? false;
        $stripGreekAccents = $options['stripGreekAccents'] ?? false;

        // Pre-process: ensure valid XML by wrapping in root
        $text = $this->preProcess($text);

        // Process OSIS tags to HTML
        $html = $text;

        // 1. Textual variants: <seg type="x-variant" subType="x-1">...</seg>
        $html = preg_replace_callback(
            '/<seg\s+([^>]*type=["\']x-variant["\'][^>]*)>(.*?)<\/seg>/is',
            function ($m) use ($variants, $sigla) {
                $attrs = $m[1];
                $inner = $m[2];
                $subType = '';
                if (preg_match('/subType=["\']x-(\d+)["\']/i', $attrs, $sm)) {
                    $subType = $sm[1];
                }
                if ($variants === 'primary') {
                    return ($subType === '' || $subType === '1') ? $inner : '';
                }
                if ($variants === 'secondary') {
                    return $subType === '2' ? $inner : '';
                }
                // all readings
                $idx = max(1, (int) ($subType ?: 1));
                $label = $sigla[$idx - 1] ?? (string) $idx;
                return '<span class="textual-variant" data-variant="' . $idx . '">[' . htmlspecialchars($label, ENT_QUOTES, 'UTF-8') . ': ' . $inner . ']</span> ';
            },
            $html
        );

        // Morpheme segmentation: <seg type="morph">...</seg>
        $html = preg_replace_callback(
            '/<seg\s+[^>]*type=["\']morph["\'][^>]*>(.*?)<\/seg>/is',
            fn ($m) => $morphSegmentation ? '<span class="morph-seg">' . $m[1] . '</span>' : $m[1],
            $html
        );

        // Abbreviations: <abbr expansion="...">...</abbr> (BibleTime BT.2)
        $html = preg_replace_callback(
            '/<abbr(?:\s+[^>]*expansion=["\']([^"\']*)["\'][^>]*)?>(.*?)<\/abbr>/is',
            function ($m) {
                $exp = htmlspecialchars($m[1] ?? '', ENT_QUOTES | ENT_XML1, 'UTF-8');
                return '<abbr class="abbreviation" data-expansion="' . $exp . '" title="' . $exp . '">' . $m[2] . '</abbr>';
            },
            $html
        );

        // Divine name: <divineName>LORD</divineName> → small caps
        $html = preg_replace(
            '/<divineName[^>]*>(.*?)<\/divineName>/s',
            '<span class="divine-name">$1</span>',
            $html
        );

        // Quotations & Red letters: preserve marker="..." & OSISqToTick (JSword OSISUtil)
        $html = preg_replace_callback(
            '/<q\s+([^>]*?)\s*\/>/s',
            function ($m) use ($showRedLetters, $osisQToTick) {
                $attrs = $m[1];
                $isJesus = (bool) preg_match('/who=["\']Jesus["\']/i', $attrs);
                $isStart = (bool) preg_match('/\bsID=/i', $attrs);
                $isEnd = (bool) preg_match('/\beID=/i', $attrs);
                $hasMarker = preg_match('/marker=["\']([^"\']*)["\']/i', $attrs, $mm);
                $marker = $hasMarker ? $mm[1] : ($osisQToTick ? '"' : '');
                $markerHtml = $marker !== '' ? htmlspecialchars($marker, ENT_QUOTES, 'UTF-8') : '';

                if ($isStart) {
                    return ($showRedLetters && $isJesus ? '<span class="red-letter">' : '') . $markerHtml;
                }
                if ($isEnd) {
                    return $markerHtml . ($showRedLetters && $isJesus ? '</span>' : '');
                }
                return $markerHtml;
            },
            $html
        );
        $html = preg_replace_callback(
            '/<q(?:\s+([^>]*))?>(.*?)<\/q>/s',
            function ($m) use ($showRedLetters, $osisQToTick) {
                $attrs = $m[1] ?? '';
                $inner = $m[2];
                $isJesus = (bool) preg_match('/who=["\']Jesus["\']/i', $attrs);
                $hasMarker = preg_match('/marker=["\']([^"\']*)["\']/i', $attrs, $mm);
                $marker = $hasMarker ? $mm[1] : ($osisQToTick ? '"' : '');
                $markerHtml = $marker !== '' ? htmlspecialchars($marker, ENT_QUOTES, 'UTF-8') : '';
                $body = $markerHtml . $inner . $markerHtml;
                return ($showRedLetters && $isJesus) ? '<span class="red-letter">' . $body . '</span>' : $body;
            },
            $html
        );
        $html = preg_replace('/<\/?q[^>]*>/', '', $html);

        // TransChange (added, tenseChange, amplified, changed, deleted, implied, moved)
        $html = preg_replace_callback(
            '/<transChange(?:\s+[^>]*type=["\']([^"\']+)["\'][^>]*)?>(.*?)<\/transChange>/is',
            function ($m) {
                $type = htmlspecialchars($m[1] ?: 'added', ENT_QUOTES, 'UTF-8');
                return '<em class="added-word trans-change" data-trans-change="' . $type . '" title="Translator ' . $type . '">' . $m[2] . '</em>';
            },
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
                    $spaced = preg_replace('/<\/(?:p|div|l|item|row)>|<lb[^>]*\/?>|<br[^>]*\/?>/i', ' ', $m[1]);
                    $clean = trim(preg_replace('/\s+/', ' ', strip_tags($spaced ?? $m[1])));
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
                    $spaced = preg_replace('/<\/(?:p|div|l|item|row)>|<lb[^>]*\/?>|<br[^>]*\/?>/i', ' ', $m[1]);
                    $clean = trim(preg_replace('/\s+/', ' ', strip_tags($spaced ?? $m[1])));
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

        // Milestones (paragraph markers & line markers)
        $html = preg_replace_callback('/<milestone\s+([^>]*)\/>/i', function ($m) {
            $attrs = $m[1];
            if (preg_match('/type=["\']x-p["\']/i', $attrs)) {
                $marker = preg_match('/marker=["\']([^"\']*)["\']/i', $attrs, $mm) ? $mm[1] : '';
                return '<br class="paragraph-break" />' . ($marker !== '' ? '<span class="pilcrow">' . htmlspecialchars($marker, ENT_QUOTES, 'UTF-8') . '</span> ' : '');
            }
            if (preg_match('/type=["\']line["\']/i', $attrs)) {
                return '<br />';
            }
            return '';
        }, $html);

        // Line breaks & milestoned paragraphs (<p sID/eID/> and <div sID/eID type="paragraph|x-p"/>)
        $html = preg_replace('/<lb[^>]*\/>/i', '<br />', $html);
        $html = preg_replace('/<p\s+[^>]*sID=[^>]*\/>/i', '<p>', $html);
        $html = preg_replace('/<p\s+[^>]*eID=[^>]*\/>/i', '</p>', $html);
        $html = preg_replace('/<div\s+(?=[^>]*type=["\'](?:paragraph|x-p)["\'])(?=[^>]*sID=)[^>]*\/>/i', '<p>', $html);
        $html = preg_replace('/<div\s+(?=[^>]*type=["\'](?:paragraph|x-p)["\'])(?=[^>]*eID=)[^>]*\/>/i', '</p>', $html);
        // Strip empty spacer paragraph pairs (e.g. MHCC <div sID type="x-p"/><div eID type="x-p"/>)
        $html = preg_replace('/<p>\s*<\/p>/i', '', $html);
        // Hoist heading tags out of <p> (e.g. BaptistConfession1689 <p><title>Paragraph 1</title> text</p>)
        // so browsers never implicitly close <p> before <h4> and strip paragraph spacing from body text
        $html = preg_replace('/<p(\s[^>]*)?>\s*(<h[1-6][^>]*>.*?<\/h[1-6]>)\s*/is', '$2<p$1>', $html);

        // TitlePage container (e.g. BaptistConfession1689)
        $html = preg_replace('/<titlePage[^>]*>/i', '<section class="title-page">', $html);
        $html = preg_replace('/<\/titlePage>/i', '</section>', $html);

        // Verse/chapter/structural div markers (strip remaining non-paragraph OSIS divs before poetry conversion)
        $html = preg_replace('/<\/?verse[^>]*>/', '', $html);
        $html = preg_replace('/<\/?chapter[^>]*>/', '', $html);
        $html = preg_replace('/<\/?div[^>]*>/', '', $html);

        // Poetry: handle BOTH milestoned (<l sID/eID/>, <lg sID/eID/>) and container elements cleanly!
        $html = preg_replace('/<lg\s+[^>]*sID=[^>]*\/>/i', '<div class="poetry">', $html);
        $html = preg_replace('/<lg\s+[^>]*eID=[^>]*\/>/i', '</div>', $html);
        $html = preg_replace('/<lg[^>]*>/', '<div class="poetry">', $html);
        $html = str_replace('</lg>', '</div>', $html);

        $html = preg_replace('/<l\s+[^>]*sID=[^>]*level=["\'](\d+)["\'][^>]*\/>/i', '<div class="poetry-line indent-$1">', $html);
        $html = preg_replace('/<l\s+[^>]*level=["\'](\d+)["\'][^>]*sID=[^>]*\/>/i', '<div class="poetry-line indent-$1">', $html);
        $html = preg_replace('/<l\s+[^>]*sID=[^>]*\/>/i', '<div class="poetry-line">', $html);
        $html = preg_replace('/<l\s+[^>]*eID=[^>]*\/>/i', '</div>', $html);
        $html = preg_replace('/<l\s+[^>]*level=["\'](\d+)["\'][^>]*>/i', '<div class="poetry-line indent-$1">', $html);
        $html = preg_replace('/<l[^>]*>/', '<div class="poetry-line">', $html);
        $html = str_replace('</l>', '</div>', $html);

        // Highlighting (<hi type="...">)
        $html = preg_replace_callback('/<hi\s+[^>]*type=["\']([^"\']+)["\'][^>]*>(.*?)<\/hi>/is', function ($m) {
            $t = strtolower($m[1]);
            $inner = $m[2];
            return match ($t) {
                'bold' => '<strong>' . $inner . '</strong>',
                'italic', 'emphasis' => '<em>' . $inner . '</em>',
                'underline' => '<u>' . $inner . '</u>',
                'line-through' => '<s>' . $inner . '</s>',
                'sub' => '<sub>' . $inner . '</sub>',
                'super' => '<sup>' . $inner . '</sup>',
                'small-caps' => '<span class="small-caps">' . $inner . '</span>',
                'acrostic', 'illuminated' => '<strong class="acrostic">' . $inner . '</strong>',
                default => '<span class="hi-' . htmlspecialchars($t, ENT_QUOTES, 'UTF-8') . '">' . $inner . '</span>',
            };
        }, $html);

        // Speaker, catchWord, rdg, inscription, mentioned, list/item, table/row/cell, figure
        $html = preg_replace('/<speaker[^>]*>(.*?)<\/speaker>/is', '<span class="speaker font-semibold">$1</span>', $html);
        $html = preg_replace('/<catchWord[^>]*>(.*?)<\/catchWord>/is', '<em class="catchword">$1</em>', $html);
        $html = preg_replace('/<rdg[^>]*>(.*?)<\/rdg>/is', '<span class="alt-reading">$1</span>', $html);
        $html = preg_replace('/<inscription[^>]*>(.*?)<\/inscription>/is', '<span class="small-caps">$1</span>', $html);
        $html = preg_replace('/<mentioned[^>]*>(.*?)<\/mentioned>/is', '<em>$1</em>', $html);
        $html = preg_replace('/<list[^>]*>/', '<ul class="osis-list">', $html);
        $html = str_replace('</list>', '</ul>', $html);
        $html = preg_replace('/<item[^>]*>/', '<li>', $html);
        $html = str_replace('</item>', '</li>', $html);
        $html = preg_replace('/<table[^>]*>/', '<table class="osis-table">', $html);
        $html = preg_replace('/<row[^>]*>/', '<tr>', $html);
        $html = str_replace('</row>', '</tr>', $html);
        $html = preg_replace('/<cell[^>]*>/', '<td>', $html);
        $html = str_replace('</cell>', '</td>', $html);
        if ($showImages) {
            $html = preg_replace('/<figure\s+[^>]*src=["\']([^"\']+)["\'][^>]*\/?>(?:<\/figure>)?/i', '<img class="osis-figure" src="$1" alt="" loading="lazy" />', $html);
        } else {
            $html = preg_replace('/<figure[^>]*>.*?<\/figure>/is', '', $html);
            $html = preg_replace('/<figure[^>]*\/>/i', '', $html);
        }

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

        // Optional Transliteration (Xiphos XI.7: Latin / Basic Latin via PHP ICU Transliterator)
        if ($transliterate !== '' && $transliterate !== 'off' && class_exists(\Transliterator::class)) {
            $rule = $transliterate === 'basic-latin' ? 'Any-Latin; Latin-ASCII' : 'Any-Latin';
            $tr = \Transliterator::create($rule);
            if ($tr !== null) {
                // Only transliterate text nodes outside HTML tags
                $html = preg_replace_callback('/(>|^)([^<]+)(<|$)/u', fn ($m) => $m[1] . ($tr->transliterate($m[2]) ?: $m[2]) . $m[3], $html) ?? $html;
            }
        }

        return trim($html);
    }

    public function toPlainText(string $text): string
    {
        // JSword JS.8 fix: strip note bodies, non-canonical titles, and secondary variants BEFORE stripping tags!
        $text = preg_replace('/<note[^>]*>.*?<\/note>/is', '', $text) ?? $text;
        $text = preg_replace('/<title(?![^>]*(?:type=["\']psalm["\']|canonical=["\']true["\']))[^>]*>.*?<\/title>/is', ' ', $text) ?? $text;
        $text = preg_replace('/<seg\s+[^>]*type=["\']x-variant["\'][^>]*subType=["\']x-[2-9]["\'][^>]*>.*?<\/seg>/is', '', $text) ?? $text;
        // Preserve word/sentence boundaries across block & line-break tags before stripping remaining tags
        $text = preg_replace('/<\/?(?:p|div|title|l|lg|item|row|cell|tr|td|th|h[1-6]|blockquote)\b[^>]*>|<lb[^>]*\/?>|<br[^>]*\/?>|<milestone[^>]*\/?>/i', ' ', $text) ?? $text;
        // Remove all remaining XML tags
        $text = preg_replace('/<[^>]+>/', '', $text) ?? $text;
        // Decode entities
        $text = html_entity_decode($text, ENT_QUOTES | ENT_XML1, 'UTF-8');
        // Collapse whitespace
        $text = preg_replace('/\s+/', ' ', $text) ?? $text;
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
