<?php

namespace App\Services\Xiphos;

use App\Models\Module;
use App\Services\Sword\Passage\PassageParser;
use App\Services\Sword\SwordManager;

/**
 * Xiphos Passage Exporter (`XI.3`) & BibleTime Copy-by-References Multi-Work Exporter (`BT.6`):
 * Supports single & multi-module parallel export across arbitrary book/chapter/verse/range scopes
 * (capped at BibleTime's 2,700 verses) in HTML, Plain Text, Markdown, and LaTeX formats
 * with customizable citation options and module DistributionLicense copyright notices.
 */
final class PassageExportService
{
    public const MAX_VERSES = 2700;

    public function __construct(
        private readonly SwordManager $swordManager,
        private readonly PassageParser $passageParser,
    ) {}

    /**
     * @param list<Module> $modules
     * @param array{
     *   format?: string,
     *   verse_numbers?: bool,
     *   include_version?: bool,
     *   reference_last?: bool,
     *   verse_per_line?: bool,
     *   reference_only?: bool,
     *   include_strongs?: bool,
     *   include_footnotes?: bool,
     *   include_headings?: bool,
     *   red_letter?: bool
     * } $options
     * @return array{content: string, mime: string, extension: string, verse_count: int, copyrights: list<array{module: string, license: string, copyright: string}>}
     */
    public function export(array $modules, string $referenceExpr, array $options = []): array
    {
        $format = strtolower((string) ($options['format'] ?? 'plain'));
        $verseNumbers = (bool) ($options['verse_numbers'] ?? true);
        $includeVersion = (bool) ($options['include_version'] ?? true);
        $referenceLast = (bool) ($options['reference_last'] ?? false);
        $versePerLine = (bool) ($options['verse_per_line'] ?? true);
        $referenceOnly = (bool) ($options['reference_only'] ?? false);

        $primary = $modules[0] ?? null;
        $v11nName = $primary?->versification ?? 'KJV';
        $coords = $this->passageParser->expandToVerses($referenceExpr, $v11nName, self::MAX_VERSES);

        $copyrights = [];
        foreach ($modules as $mod) {
            $conf = is_array($mod->conf_data ?? null) ? $mod->conf_data : [];
            $copyrights[] = [
                'module' => $mod->key,
                'license' => (string) ($conf['DistributionLicense'] ?? 'Public Domain'),
                'copyright' => (string) ($conf['ShortCopyright'] ?? $conf['Copyright'] ?? ''),
            ];
        }

        // Collect verse texts for each requested module
        $rows = [];
        foreach ($coords as $c) {
            $row = [
                'ref' => "{$c['book']} {$c['chapter']}:{$c['verse']}",
                'osis' => "{$c['book']}.{$c['chapter']}.{$c['verse']}",
                'verse' => $c['verse'],
                'texts' => [],
            ];
            if (!$referenceOnly) {
                foreach ($modules as $mod) {
                    $text = '';
                    try {
                        if ($this->swordManager->hasDataFiles($mod)) {
                            $read = $this->swordManager->readVerse($mod, $c['book'], $c['chapter'], $c['verse']);
                            $text = ($format === 'html') ? (string) ($read['html'] ?? $read['plain'] ?? '') : (string) ($read['plain'] ?? '');
                        }
                    } catch (\Throwable) {
                    }
                    $row['texts'][$mod->key] = $text;
                }
            }
            $rows[] = $row;
        }

        $headerTitle = trim($referenceExpr);
        if ($includeVersion && !empty($modules)) {
            $modList = implode(' / ', array_map(fn (Module $m) => $m->key, $modules));
            $headerTitle = $referenceLast ? "({$modList}) {$headerTitle}" : "{$headerTitle} ({$modList})";
        }

        $content = match ($format) {
            'html' => $this->renderHtml($headerTitle, $modules, $rows, $verseNumbers, $referenceOnly, $referenceLast, $copyrights),
            'latex', 'tex' => $this->renderLatex($headerTitle, $modules, $rows, $verseNumbers, $referenceOnly, $copyrights),
            'markdown', 'md' => $this->renderMarkdown($headerTitle, $modules, $rows, $verseNumbers, $referenceOnly, $versePerLine, $copyrights),
            default => $this->renderPlain($headerTitle, $modules, $rows, $verseNumbers, $referenceOnly, $versePerLine, $referenceLast, $copyrights),
        };

        [$mime, $ext] = match ($format) {
            'html' => ['text/html; charset=UTF-8', 'html'],
            'latex', 'tex' => ['application/x-tex; charset=UTF-8', 'tex'],
            'markdown', 'md' => ['text/markdown; charset=UTF-8', 'md'],
            default => ['text/plain; charset=UTF-8', 'txt'],
        };

        return [
            'content' => $content,
            'mime' => $mime,
            'extension' => $ext,
            'verse_count' => count($rows),
            'copyrights' => $copyrights,
        ];
    }

    private function renderPlain(string $header, array $modules, array $rows, bool $vNums, bool $refOnly, bool $vpl, bool $refLast, array $copyrights): string
    {
        $lines = [];
        if (!$refLast) {
            $lines[] = $header;
            $lines[] = str_repeat('-', min(60, strlen($header)));
        }

        $sep = $vpl ? "\n" : ' ';
        $bodyParts = [];

        foreach ($rows as $r) {
            if ($refOnly) {
                $bodyParts[] = $r['ref'];
                continue;
            }
            if (count($modules) <= 1) {
                $modKey = $modules[0]->key ?? '';
                $prefix = $vNums ? "{$r['verse']} " : '';
                $bodyParts[] = $prefix . ($r['texts'][$modKey] ?? '');
            } else {
                $parts = [$r['ref']];
                foreach ($modules as $m) {
                    $parts[] = "  [{$m->key}] " . ($r['texts'][$m->key] ?? '');
                }
                $bodyParts[] = implode("\n", $parts);
            }
        }

        $lines[] = implode($sep, $bodyParts);
        if ($refLast) {
            $lines[] = '— ' . $header;
        }
        foreach ($copyrights as $cp) {
            if ($cp['copyright'] !== '') {
                $lines[] = '';
                $lines[] = "{$cp['module']}: {$cp['copyright']} ({$cp['license']})";
            }
        }

        return implode("\n", $lines);
    }

    private function renderMarkdown(string $header, array $modules, array $rows, bool $vNums, bool $refOnly, bool $vpl, array $copyrights): string
    {
        $lines = ["## {$header}", ''];
        if (count($modules) > 1 && !$refOnly) {
            $cols = array_merge(['Ref'], array_map(fn (Module $m) => $m->key, $modules));
            $lines[] = '| ' . implode(' | ', $cols) . ' |';
            $lines[] = '| ' . implode(' | ', array_fill(0, count($cols), '---')) . ' |';
            foreach ($rows as $r) {
                $cells = [$r['ref']];
                foreach ($modules as $m) {
                    $cells[] = str_replace('|', '\\|', $r['texts'][$m->key] ?? '');
                }
                $lines[] = '| ' . implode(' | ', $cells) . ' |';
            }
        } else {
            $modKey = $modules[0]->key ?? '';
            $parts = [];
            foreach ($rows as $r) {
                if ($refOnly) {
                    $parts[] = "- **{$r['ref']}**";
                } else {
                    $prefix = $vNums ? "**{$r['verse']}** " : '';
                    $parts[] = $prefix . ($r['texts'][$modKey] ?? '');
                }
            }
            $lines[] = implode($vpl ? "\n\n" : ' ', $parts);
        }

        foreach ($copyrights as $cp) {
            if ($cp['copyright'] !== '') {
                $lines[] = '';
                $lines[] = "> *{$cp['module']}: {$cp['copyright']}*";
            }
        }

        return implode("\n", $lines);
    }

    private function renderHtml(string $header, array $modules, array $rows, bool $vNums, bool $refOnly, bool $refLast, array $copyrights): string
    {
        $out = '<!DOCTYPE html><html><head><meta charset="utf-8"><title>' . htmlspecialchars($header, ENT_QUOTES, 'UTF-8') . '</title>'
            . '<style>body{font-family:Georgia,serif;max-width:860px;margin:2rem auto;line-height:1.6}table{width:100%;border-collapse:collapse}th,td{border:1px solid #d1d5db;padding:8px;vertical-align:top}sup.vn{color:#6b7280;margin-right:3px}</style></head><body>';
        if (!$refLast) {
            $out .= '<h2>' . htmlspecialchars($header, ENT_QUOTES, 'UTF-8') . '</h2>';
        }
        if (count($modules) > 1 && !$refOnly) {
            $out .= '<table><thead><tr><th>Reference</th>';
            foreach ($modules as $m) {
                $out .= '<th>' . htmlspecialchars($m->key, ENT_QUOTES, 'UTF-8') . '</th>';
            }
            $out .= '</tr></thead><tbody>';
            foreach ($rows as $r) {
                $out .= '<tr><td><strong>' . htmlspecialchars($r['ref'], ENT_QUOTES, 'UTF-8') . '</strong></td>';
                foreach ($modules as $m) {
                    $out .= '<td>' . ($r['texts'][$m->key] ?? '') . '</td>';
                }
                $out .= '</tr>';
            }
            $out .= '</tbody></table>';
        } else {
            $modKey = $modules[0]->key ?? '';
            foreach ($rows as $r) {
                if ($refOnly) {
                    $out .= '<p><strong>' . htmlspecialchars($r['ref'], ENT_QUOTES, 'UTF-8') . '</strong></p>';
                } else {
                    $vn = $vNums ? '<sup class="vn">' . $r['verse'] . '</sup>' : '';
                    $out .= '<p>' . $vn . ($r['texts'][$modKey] ?? '') . '</p>';
                }
            }
        }
        if ($refLast) {
            $out .= '<p><em>— ' . htmlspecialchars($header, ENT_QUOTES, 'UTF-8') . '</em></p>';
        }
        foreach ($copyrights as $cp) {
            if ($cp['copyright'] !== '') {
                $out .= '<footer style="margin-top:1rem;font-size:0.85em;color:#6b7280">' . htmlspecialchars("{$cp['module']}: {$cp['copyright']}", ENT_QUOTES, 'UTF-8') . '</footer>';
            }
        }
        $out .= '</body></html>';

        return $out;
    }

    private function renderLatex(string $header, array $modules, array $rows, bool $vNums, bool $refOnly, array $copyrights): string
    {
        $esc = static fn (string $s): string => strtr($s, [
            '\\' => '\\textbackslash{}', '{' => '\\{', '}' => '\\}',
            '&' => '\\&', '%' => '\\%', '$' => '\\$', '#' => '\\#',
            '_' => '\\_', '~' => '\\textasciitilde{}', '^' => '\\textasciicircum{}',
        ]);

        $lines = [
            '% Generated by HisWord (Xiphos Passage Exporter)',
            '\\subsection*{' . $esc($header) . '}',
            '',
        ];
        $modKey = $modules[0]->key ?? '';
        foreach ($rows as $r) {
            if ($refOnly) {
                $lines[] = '\\noindent\\textbf{' . $esc($r['ref']) . '}\\\\';
            } elseif (count($modules) <= 1) {
                $vn = $vNums ? '\\textsuperscript{' . $r['verse'] . '} ' : '';
                $lines[] = $vn . $esc(strip_tags($r['texts'][$modKey] ?? '')) . '\\\\';
            } else {
                $lines[] = '\\noindent\\textbf{' . $esc($r['ref']) . '}\\\\';
                foreach ($modules as $m) {
                    $lines[] = '\\textit{[' . $esc($m->key) . ']} ' . $esc(strip_tags($r['texts'][$m->key] ?? '')) . '\\\\';
                }
            }
        }
        foreach ($copyrights as $cp) {
            if ($cp['copyright'] !== '') {
                $lines[] = '';
                $lines[] = '\\footnote{' . $esc("{$cp['module']}: {$cp['copyright']}") . '}';
            }
        }

        return implode("\n", $lines);
    }
}
