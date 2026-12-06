<?php

namespace App\Services\Xiphos;

use DOMDocument;
use DOMElement;

/**
 * Lossless CrossWire `<SwordBookmarks syntaxVersion="1.0">` XML codec (`XI.8` & `BT.5`):
 * Compatible with Xiphos (`bookmarks.xml`), BibleTime (`bookmarks.xml` / `*.btb`),
 * and SWORD desktop clients.
 */
final class SwordBookmarkXmlService
{
    /**
     * Serialize hierarchical bookmark folders & bookmarks to CrossWire `<SwordBookmarks>` XML.
     *
     * @param list<array{caption: string, bookmarks: list<array{key: string, modulename: string, description: string, moduledescription?: string, title?: string}>, folders?: list<mixed>}> $folders
     * @param list<array{key: string, modulename: string, description: string, moduledescription?: string, title?: string}> $rootBookmarks
     */
    public function exportXml(array $folders, array $rootBookmarks = []): string
    {
        $dom = new DOMDocument('1.0', 'UTF-8');
        $dom->formatOutput = true;

        $root = $dom->createElement('SwordBookmarks');
        $root->setAttribute('syntaxVersion', '1.0');
        $dom->appendChild($root);

        foreach ($rootBookmarks as $bm) {
            $root->appendChild($this->createBookmarkElement($dom, $bm));
        }

        foreach ($folders as $folder) {
            $root->appendChild($this->createFolderElement($dom, $folder));
        }

        return $dom->saveXML() ?: '';
    }

    /**
     * Parse CrossWire `<SwordBookmarks>` XML (Xiphos & BibleTime `.btb`) into a recursive folder/bookmark tree.
     *
     * @return array{folders: list<array<string, mixed>>, bookmarks: list<array{key: string, modulename: string, description: string, moduledescription: string, title: string}>}
     */
    public function importXml(string $xml): array
    {
        $xml = trim($xml);
        if ($xml === '') {
            return ['folders' => [], 'bookmarks' => []];
        }

        $dom = new DOMDocument();
        $prev = libxml_use_internal_errors(true);
        $ok = $dom->loadXML($xml, LIBXML_NONET | LIBXML_NOCDATA);
        libxml_clear_errors();
        libxml_use_internal_errors($prev);

        if (!$ok || !$dom->documentElement) {
            throw new \InvalidArgumentException('Invalid SwordBookmarks XML document.');
        }

        return $this->parseContainer($dom->documentElement);
    }

    /**
     * Export a bookmark list as clean HTML or Plain Text with optional resolved Scripture text.
     *
     * @param list<array{key: string, modulename: string, description: string, scripture?: string}> $items
     */
    public function exportFormatted(array $items, string $title = 'Bookmarks', string $format = 'html', bool $withScripture = true): string
    {
        if (strtolower($format) === 'plain') {
            $lines = [$title, str_repeat('=', strlen($title)), ''];
            foreach ($items as $item) {
                $line = $item['key'] . ' (' . ($item['modulename'] ?: 'KJV') . ')';
                if (!empty($item['description'])) {
                    $line .= ' — ' . $item['description'];
                }
                $lines[] = $line;
                if ($withScripture && !empty($item['scripture'])) {
                    $lines[] = '  ' . trim($item['scripture']);
                }
                $lines[] = '';
            }

            return implode("\n", $lines);
        }

        $html = '<!DOCTYPE html><html><head><meta charset="utf-8"><title>' . htmlspecialchars($title, ENT_QUOTES, 'UTF-8') . '</title></head><body>';
        $html .= '<h1>' . htmlspecialchars($title, ENT_QUOTES, 'UTF-8') . '</h1><ul>';
        foreach ($items as $item) {
            $html .= '<li><strong>' . htmlspecialchars($item['key'], ENT_QUOTES, 'UTF-8') . '</strong> ('
                . htmlspecialchars($item['modulename'] ?: 'KJV', ENT_QUOTES, 'UTF-8') . ')';
            if (!empty($item['description'])) {
                $html .= ' — ' . htmlspecialchars($item['description'], ENT_QUOTES, 'UTF-8');
            }
            if ($withScripture && !empty($item['scripture'])) {
                $html .= '<blockquote>' . htmlspecialchars($item['scripture'], ENT_QUOTES, 'UTF-8') . '</blockquote>';
            }
            $html .= '</li>';
        }
        $html .= '</ul></body></html>';

        return $html;
    }

    private function createFolderElement(DOMDocument $dom, array $folder): DOMElement
    {
        $el = $dom->createElement('Folder');
        $el->setAttribute('caption', (string) ($folder['caption'] ?? 'Folder'));

        foreach ($folder['folders'] ?? [] as $sub) {
            $el->appendChild($this->createFolderElement($dom, $sub));
        }
        foreach ($folder['bookmarks'] ?? [] as $bm) {
            $el->appendChild($this->createBookmarkElement($dom, $bm));
        }

        return $el;
    }

    private function createBookmarkElement(DOMDocument $dom, array $bm): DOMElement
    {
        $el = $dom->createElement('Bookmark');
        $el->setAttribute('modulename', (string) ($bm['modulename'] ?? 'KJV'));
        $el->setAttribute('key', (string) ($bm['key'] ?? ''));
        $el->setAttribute('moduledescription', (string) ($bm['moduledescription'] ?? ''));
        $el->setAttribute('description', (string) ($bm['description'] ?? ''));
        if (!empty($bm['title'])) {
            $el->setAttribute('title', (string) $bm['title']);
        }

        return $el;
    }

    /**
     * @return array{folders: list<array<string, mixed>>, bookmarks: list<array{key: string, modulename: string, description: string, moduledescription: string, title: string}>}
     */
    private function parseContainer(DOMElement $node): array
    {
        $folders = [];
        $bookmarks = [];

        foreach ($node->childNodes as $child) {
            if (!($child instanceof DOMElement)) {
                continue;
            }
            $tag = strtolower($child->tagName);
            if ($tag === 'folder') {
                $sub = $this->parseContainer($child);
                $folders[] = [
                    'caption' => $child->getAttribute('caption') ?: 'Folder',
                    'folders' => $sub['folders'],
                    'bookmarks' => $sub['bookmarks'],
                ];
            } elseif ($tag === 'bookmark') {
                $key = trim($child->getAttribute('key'));
                if ($key === '') {
                    continue;
                }
                $bookmarks[] = [
                    'key' => $key,
                    'modulename' => $child->getAttribute('modulename') ?: 'KJV',
                    'moduledescription' => $child->getAttribute('moduledescription'),
                    'description' => $child->getAttribute('description'),
                    'title' => $child->getAttribute('title'),
                ];
            }
        }

        return ['folders' => $folders, 'bookmarks' => $bookmarks];
    }
}
