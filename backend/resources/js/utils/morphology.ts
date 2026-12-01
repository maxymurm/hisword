/**
 * Robinson's Greek NT & OSHM Hebrew Morphology Code Decoder.
 */

export interface MorphParse {
    code: string;
    language: 'Greek' | 'Hebrew' | 'Unknown';
    partOfSpeech: string;
    details: string[];
    summary: string;
}

const GREEK_POS: Record<string, string> = {
    N: 'Noun',
    V: 'Verb',
    A: 'Adjective',
    D: 'Adverb',
    P: 'Personal Pronoun',
    R: 'Relative Pronoun',
    C: 'Reciprocal Pronoun',
    F: 'Reflexive Pronoun',
    S: 'Possessive Pronoun',
    X: 'Indefinite Pronoun',
    I: 'Interrogative Pronoun',
    T: 'Definite Article',
    PREP: 'Preposition',
    CONJ: 'Conjunction',
    PRT: 'Particle',
    INJ: 'Interjection',
    COND: 'Conditional',
    ADV: 'Adverb',
};

const GREEK_TENSE: Record<string, string> = {
    P: 'Present',
    I: 'Imperfect',
    F: 'Future',
    A: 'Aorist',
    R: 'Perfect',
    L: 'Pluperfect',
    '2A': 'Second Aorist',
    '2F': 'Second Future',
    '2R': 'Second Perfect',
};

const GREEK_VOICE: Record<string, string> = {
    A: 'Active',
    M: 'Middle',
    P: 'Passive',
    E: 'Middle or Passive',
    D: 'Middle Deponent',
    O: 'Passive Deponent',
    N: 'Middle/Passive Deponent',
};

const GREEK_MOOD: Record<string, string> = {
    I: 'Indicative',
    S: 'Subjunctive',
    O: 'Optative',
    M: 'Imperative',
    N: 'Infinitive',
    P: 'Participle',
};

const GREEK_CASE: Record<string, string> = {
    N: 'Nominative',
    G: 'Genitive',
    D: 'Dative',
    A: 'Accusative',
    V: 'Vocative',
};

const GREEK_NUMBER: Record<string, string> = {
    S: 'Singular',
    P: 'Plural',
};

const GREEK_GENDER: Record<string, string> = {
    M: 'Masculine',
    F: 'Feminine',
    N: 'Neuter',
};

const HEBREW_POS: Record<string, string> = {
    A: 'Adjective',
    C: 'Conjunction',
    D: 'Adverb',
    N: 'Noun',
    P: 'Pronoun',
    R: 'Preposition',
    S: 'Suffix',
    T: 'Particle',
    V: 'Verb',
};

export function parseMorphCode(rawCode: string): MorphParse {
    const cleaned = rawCode.replace(/^(robinson|oshm|strongMorph|packard):/i, '').trim();
    if (!cleaned) {
        return { code: rawCode, language: 'Unknown', partOfSpeech: 'Unknown', details: [], summary: rawCode };
    }

    // OSHM Hebrew codes begin with H or A (Aramaic) followed by POS letters (e.g., HR/Ncfsa, HVqp3ms)
    if (/^[HA][A-Z]/.test(cleaned) && !cleaned.includes('-')) {
        const segments = cleaned.slice(1).split('/');
        const parts: string[] = [];
        for (const seg of segments) {
            const pos = HEBREW_POS[seg[0]] ?? seg[0];
            const sub: string[] = [pos];
            if (seg.includes('m')) sub.push('Masculine');
            if (seg.includes('f')) sub.push('Feminine');
            if (seg.includes('s')) sub.push('Singular');
            if (seg.includes('p')) sub.push('Plural');
            if (seg.includes('d')) sub.push('Dual');
            if (seg.endsWith('a')) sub.push('Absolute');
            if (seg.endsWith('c')) sub.push('Construct');
            parts.push(sub.join(' '));
        }
        return {
            code: cleaned,
            language: 'Hebrew',
            partOfSpeech: HEBREW_POS[segments[0]?.[0] ?? ''] ?? 'Hebrew Form',
            details: parts,
            summary: parts.join(' + '),
        };
    }

    // Robinson's Greek NT codes (e.g., V-AAI-3S, N-NSM, A-GSM, T-NSM, PREP)
    const upper = cleaned.toUpperCase();
    const tokens = upper.split('-');
    const posCode = tokens[0];
    const pos = GREEK_POS[posCode] ?? posCode;
    const details: string[] = [];

    if (posCode === 'V' && tokens[1]) {
        const tvm = tokens[1];
        let idx = 0;
        if (tvm[0] === '2' && tvm.length >= 2) {
            details.push(GREEK_TENSE[tvm.slice(0, 2)] ?? tvm.slice(0, 2));
            idx = 2;
        } else {
            details.push(GREEK_TENSE[tvm[0]] ?? tvm[0]);
            idx = 1;
        }
        if (tvm[idx]) details.push(GREEK_VOICE[tvm[idx]] ?? tvm[idx]);
        if (tvm[idx + 1]) details.push(GREEK_MOOD[tvm[idx + 1]] ?? tvm[idx + 1]);

        if (tokens[2]) {
            const pgn = tokens[2];
            if (/^[123][SP]$/.test(pgn)) {
                const person = pgn[0] === '1' ? '1st Person' : pgn[0] === '2' ? '2nd Person' : '3rd Person';
                details.push(person, GREEK_NUMBER[pgn[1]] ?? pgn[1]);
            } else {
                // Participle Case-Number-Gender
                if (pgn[0]) details.push(GREEK_CASE[pgn[0]] ?? pgn[0]);
                if (pgn[1]) details.push(GREEK_NUMBER[pgn[1]] ?? pgn[1]);
                if (pgn[2]) details.push(GREEK_GENDER[pgn[2]] ?? pgn[2]);
            }
        }
    } else if (tokens[1]) {
        const cng = tokens[1];
        if (cng[0] && GREEK_CASE[cng[0]]) details.push(GREEK_CASE[cng[0]]);
        if (cng[1] && GREEK_NUMBER[cng[1]]) details.push(GREEK_NUMBER[cng[1]]);
        if (cng[2] && GREEK_GENDER[cng[2]]) details.push(GREEK_GENDER[cng[2]]);
    }

    return {
        code: cleaned,
        language: 'Greek',
        partOfSpeech: pos,
        details,
        summary: details.length > 0 ? `${pos} · ${details.join(' ')}` : pos,
    };
}
