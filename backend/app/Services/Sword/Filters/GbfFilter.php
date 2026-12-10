<?php

namespace App\Services\Sword\Filters;

/**
 * Converts GBF (General Bible Format) to HTML (CrossWire JSword `GBFFilter` parity).
 */
class GbfFilter implements FilterInterface
{
    public function getName(): string
    {
        return 'GBF';
    }

    public function toHtml(string $text, array $options = []): string
    {
        $showStrongs = $options['strongs'] ?? false;
        $showMorph = $options['morph'] ?? false;
        $showFootnotes = $options['footnotes'] ?? true;

        $html = $text;

        // Character escapes: <CG> -> >, <CT> -> <
        $html = str_replace(['<CG>', '<CT>'], ['&gt;', '&lt;'], $html);

        // Footnotes: <RF>...<Rf> (optional anchor <RB>)
        $html = str_replace('<RB>', '', $html);
        if ($showFootnotes) {
            $html = preg_replace_callback(
                '/<RF>(.*?)<Rf>/s',
                fn ($m) => '<sup class="footnote" data-footnote="' . htmlspecialchars(trim(strip_tags($m[1])), ENT_QUOTES, 'UTF-8') . '" title="' . htmlspecialchars(trim(strip_tags($m[1])), ENT_QUOTES, 'UTF-8') . '">[*]</sup>',
                $html
            );
        } else {
            $html = preg_replace('/<RF>.*?<Rf>/s', '', $html);
        }

        // Formatting pairs
        $html = preg_replace('/<FI>(.*?)<Fi>/s', '<em>$1</em>', $html);
        $html = preg_replace('/<FB>(.*?)<Fb>/s', '<strong>$1</strong>', $html);
        $html = preg_replace('/<FR>(.*?)<Fr>/s', '<span class="red-letter">$1</span>', $html);
        $html = preg_replace('/<FO>(.*?)<Fo>/s', '<span class="ot-quote">$1</span>', $html);
        $html = preg_replace('/<FS>(.*?)<Fs>/s', '<sup>$1</sup>', $html);
        $html = preg_replace('/<FU>(.*?)<Fu>/s', '<u>$1</u>', $html);
        $html = preg_replace('/<PP>(.*?)<Pp>/s', '<div class="poetry-line">$1</div>', $html);
        $html = preg_replace('/<JR>(.*?)<Jr>/s', '<div class="text-right">$1</div>', $html);
        $html = str_replace(['<FN>', '<Fn>', '<JR>', '<Jr>'], '', $html);

        // Filter out GBF verse-boundary Strong's markers (JSword GBFTagBuilders.java:78)
        $html = preg_replace('/<WT?[GH]\s*\d+[-:][0-9a-zA-Z-]+>/', '', $html);

        // Strong's numbers (optional space allowed after H/G)
        if ($showStrongs) {
            $html = preg_replace_callback(
                '/<W([HG])\s*(\d+)>/',
                fn ($m) => '<sup class="strongs-number"><a class="strongs-link" data-strongs="' . $m[1] . $m[2] . '">' . $m[1] . $m[2] . '</a></sup>',
                $html
            );
        } else {
            $html = preg_replace('/<W[HG]\s*\d+>/', '', $html);
        }

        // Morphology <WT...>
        if ($showMorph) {
            $html = preg_replace_callback(
                '/<WT([^>]+)>/',
                fn ($m) => '<sup class="morph-code" data-morph="' . htmlspecialchars(trim($m[1]), ENT_QUOTES, 'UTF-8') . '">' . htmlspecialchars(trim($m[1]), ENT_QUOTES, 'UTF-8') . '</sup>',
                $html
            );
        } else {
            $html = preg_replace('/<WT[^>]*>/', '', $html);
        }

        // Paired cross references <RX ...>...<Rx> and single <RX ...>
        $html = preg_replace(
            '/<RX\s*([^>]*)>(.*?)<Rx>/s',
            '<a class="cross-ref" data-ref="$1">$2</a>',
            $html
        );
        $html = preg_replace(
            '/<RX\s*([^>]*)>/s',
            '<a class="cross-ref" data-ref="$1">[+]</a>',
            $html
        );

        // Paragraph, line break, indent
        $html = str_replace('<CM>', '<br class="paragraph-break" /><br />', $html);
        $html = str_replace('<CL>', '<br />', $html);
        $html = str_replace('<CI>', '&nbsp;&nbsp;', $html);

        // Titles: section <TS>, book <TT>, header <TH>, psalm <TP>
        $html = preg_replace('/<TS>(.*?)<Ts>/s', '<h4 class="section-title">$1</h4>', $html);
        $html = preg_replace('/<TT>(.*?)<Tt>/s', '<h3 class="book-title">$1</h3>', $html);
        $html = preg_replace('/<TH>(.*?)<Th>/s', '<h4 class="section-title">$1</h4>', $html);
        $html = preg_replace('/<TP>(.*?)<Tp>/s', '<h4 class="psalm-title canonical-title">$1</h4>', $html);

        // Clean up any remaining GBF tags
        $html = preg_replace('/<[A-Z][A-Za-z0-9]*>/', '', $html);

        // Preserve raw blank-line paragraphs in GBF commentaries/books (e.g. DTN)
        $html = str_replace(["\r\n", "\r"], "\n", trim($html));
        if (str_contains($html, "\n\n")) {
            $paras = preg_split('/\n\s*\n+/', $html) ?: [$html];
            $html = implode('', array_map(fn ($p) => '<p>' . nl2br(trim($p)) . '</p>', array_filter($paras, fn ($p) => trim($p) !== '')));
        } elseif (str_contains($html, "\n") && !preg_match('/<(?:p|br|div|h[1-6])\b/i', $html)) {
            $html = nl2br($html);
        }

        return trim($html);
    }

    public function toPlainText(string $text): string
    {
        // Strip footnote bodies and GBF tags FIRST, then decode <CG>/<CT> to literal > / <
        $text = preg_replace('/<RF>.*?<Rf>/s', '', $text) ?? $text;
        $text = str_replace(['<CG>', '<CT>'], ["\x01GT\x01", "\x01LT\x01"], $text);
        $text = str_replace(['<CM>', '<CL>', '<CI>', '<Ts>', '<Tt>', '<Th>', '<Tp>', '<Pp>'], ' ', $text);
        $text = preg_replace('/<[^>]+>/', '', $text) ?? $text;
        $text = str_replace(["\x01GT\x01", "\x01LT\x01"], ['>', '<'], $text);
        $text = preg_replace('/\s+/', ' ', $text) ?? $text;

        return trim($text);
    }
}
