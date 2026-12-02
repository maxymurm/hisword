export interface ParsedSwordUrl {
    raw: string;
    moduleKey: string | null;
    targetKey: string;
    kind: 'strongs' | 'dictionary' | 'scripture';
}

/**
 * Universal Ezra/Bishop `sword://Module/Key`, `sword:///Key`, and `passagestudy.jsp?key=...` URI parser.
 */
export function parseSwordUrl(href: string): ParsedSwordUrl | null {
    if (!href) return null;
    if (href.toLowerCase().includes('passagestudy.jsp')) {
        const qIdx = href.indexOf('?');
        if (qIdx >= 0) {
            const params = new URLSearchParams(href.slice(qIdx + 1));
            const key = (params.get('key') || '').trim();
            const mod = (params.get('mod') || '').trim() || null;
            if (key) {
                return { raw: href, moduleKey: mod, targetKey: key, kind: 'scripture' };
            }
        }
    }
    if (!href.toLowerCase().startsWith('sword://')) {
        return null;
    }
    const stripped = href.slice('sword://'.length);
    const slashIdx = stripped.indexOf('/');
    const moduleKey = slashIdx > 0 ? decodeURIComponent(stripped.slice(0, slashIdx)) : null;
    const targetKey = decodeURIComponent(slashIdx >= 0 ? stripped.slice(slashIdx + 1) : stripped).trim();
    if (!targetKey) return null;

    if (/^[HG]0?\d{1,5}$/i.test(targetKey) || (moduleKey && /strongs/i.test(moduleKey))) {
        return { raw: href, moduleKey, targetKey: targetKey.toUpperCase(), kind: 'strongs' };
    }
    if (!moduleKey || /^[1-3]?[A-Za-z]+[\.\s]+\d+[:.]\d+/.test(targetKey)) {
        return { raw: href, moduleKey, targetKey, kind: 'scripture' };
    }
    return { raw: href, moduleKey, targetKey, kind: 'dictionary' };
}

/**
 * Ezra-style dual Plain-Text + Sanitized Rich HTML clipboard copy with contiguous range grouping
 * and `copyVerseReferenceBeforeText` preference support.
 */
export async function copyFormattedVerses(params: {
    verses: Array<{ number: number; text: string; html?: string }>;
    bookName: string;
    chapter: number;
    moduleKey: string;
    referenceBeforeText?: boolean;
}): Promise<string> {
    const { verses, bookName, chapter, moduleKey, referenceBeforeText = false } = params;
    const sorted = [...verses].sort((a, b) => a.number - b.number);
    if (sorted.length === 0) return '';

    // Check whether verses are contiguous
    let contiguous = true;
    for (let i = 1; i < sorted.length; i++) {
        if (sorted[i].number !== sorted[i - 1].number + 1) {
            contiguous = false;
            break;
        }
    }

    let plain = '';
    let html = '';

    if (contiguous) {
        const ref = sorted.length === 1
            ? `${bookName} ${chapter}:${sorted[0].number} (${moduleKey})`
            : `${bookName} ${chapter}:${sorted[0].number}-${sorted[sorted.length - 1].number} (${moduleKey})`;

        const plainBody = sorted
            .map(v => (sorted.length > 1 ? `${v.number} ${v.text}` : v.text))
            .join(' ');
        const htmlBody = sorted
            .map(v => (sorted.length > 1 ? `<sup>${v.number}</sup> ${escapeHtml(v.text)}` : escapeHtml(v.text)))
            .join(' ');

        plain = referenceBeforeText ? `${ref}\n${plainBody}` : `${plainBody}\n— ${ref}`;
        html = referenceBeforeText
            ? `<p><strong>${escapeHtml(ref)}</strong><br/>${htmlBody}</p>`
            : `<p>${htmlBody}<br/><em>— ${escapeHtml(ref)}</em></p>`;
    } else {
        plain = sorted
            .map(v => {
                const ref = `${bookName} ${chapter}:${v.number} (${moduleKey})`;
                return referenceBeforeText ? `${ref}: ${v.text}` : `${v.text} — ${ref}`;
            })
            .join('\n');
        html = sorted
            .map(v => {
                const ref = `${bookName} ${chapter}:${v.number} (${moduleKey})`;
                return referenceBeforeText
                    ? `<p><strong>${escapeHtml(ref)}</strong>: ${escapeHtml(v.text)}</p>`
                    : `<p>${escapeHtml(v.text)} <em>— ${escapeHtml(ref)}</em></p>`;
            })
            .join('');
    }

    try {
        if (typeof ClipboardItem !== 'undefined' && navigator.clipboard?.write) {
            const item = new ClipboardItem({
                'text/plain': new Blob([plain], { type: 'text/plain' }),
                'text/html': new Blob([html], { type: 'text/html' }),
            });
            await navigator.clipboard.write([item]);
            return plain;
        }
    } catch {
        // fallback to writeText
    }

    await navigator.clipboard?.writeText(plain);
    return plain;
}

function escapeHtml(s: string): string {
    return s
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
