<?php

namespace App\Services\Sword\Versification;

/**
 * Data-driven SWORD versification backed by the exact CrossWire JSword
 * System*.java tables (all 18 canonical versifications).
 */
class DataVersification extends AbstractVersification
{
    private const BOOK_NAMES = [
        'Gen' => 'Genesis', 'Exod' => 'Exodus', 'Lev' => 'Leviticus', 'Num' => 'Numbers', 'Deut' => 'Deuteronomy',
        'Josh' => 'Joshua', 'Judg' => 'Judges', 'Ruth' => 'Ruth', '1Sam' => '1 Samuel', '2Sam' => '2 Samuel',
        '1Kgs' => '1 Kings', '2Kgs' => '2 Kings', '1Chr' => '1 Chronicles', '2Chr' => '2 Chronicles',
        'Ezra' => 'Ezra', 'Neh' => 'Nehemiah', 'Esth' => 'Esther', 'Job' => 'Job', 'Ps' => 'Psalms',
        'Prov' => 'Proverbs', 'Eccl' => 'Ecclesiastes', 'Song' => 'Song of Solomon', 'Isa' => 'Isaiah',
        'Jer' => 'Jeremiah', 'Lam' => 'Lamentations', 'Ezek' => 'Ezekiel', 'Dan' => 'Daniel',
        'Hos' => 'Hosea', 'Joel' => 'Joel', 'Amos' => 'Amos', 'Obad' => 'Obadiah', 'Jonah' => 'Jonah',
        'Mic' => 'Micah', 'Nah' => 'Nahum', 'Hab' => 'Habakkuk', 'Zeph' => 'Zephaniah',
        'Hag' => 'Haggai', 'Zech' => 'Zechariah', 'Mal' => 'Malachi',
        'Matt' => 'Matthew', 'Mark' => 'Mark', 'Luke' => 'Luke', 'John' => 'John', 'Acts' => 'Acts',
        'Rom' => 'Romans', '1Cor' => '1 Corinthians', '2Cor' => '2 Corinthians', 'Gal' => 'Galatians',
        'Eph' => 'Ephesians', 'Phil' => 'Philippians', 'Col' => 'Colossians', '1Thess' => '1 Thessalonians',
        '2Thess' => '2 Thessalonians', '1Tim' => '1 Timothy', '2Tim' => '2 Timothy', 'Titus' => 'Titus',
        'Phlm' => 'Philemon', 'Heb' => 'Hebrews', 'Jas' => 'James', '1Pet' => '1 Peter', '2Pet' => '2 Peter',
        '1John' => '1 John', '2John' => '2 John', '3John' => '3 John', 'Jude' => 'Jude', 'Rev' => 'Revelation',
        // Deuterocanonical / Apocrypha
        'Tob' => 'Tobit', 'Jdt' => 'Judith', 'AddEsth' => 'Additions to Esther', 'EsthGr' => 'Esther (Greek)',
        'Wis' => 'Wisdom of Solomon', 'Sir' => 'Sirach', 'Bar' => 'Baruch', 'EpJer' => 'Letter of Jeremiah',
        'PrAzar' => 'Prayer of Azariah', 'Sus' => 'Susanna', 'Bel' => 'Bel and the Dragon',
        '1Macc' => '1 Maccabees', '2Macc' => '2 Maccabees', '3Macc' => '3 Maccabees', '4Macc' => '4 Maccabees',
        'PrMan' => 'Prayer of Manasseh', '1Esd' => '1 Esdras', '2Esd' => '2 Esdras',
        'AddPs' => 'Psalm 151', 'Odes' => 'Odes', 'PssSol' => 'Psalms of Solomon',
        'AddDan' => 'Additions to Daniel', 'DanGr' => 'Daniel (Greek)', 'EpLao' => 'Epistle to the Laodiceans',
        '1En' => '1 Enoch', 'Jub' => 'Jubilees', '4Bar' => '4 Baruch',
    ];

    /** @var string[] */
    private array $otBookList;
    /** @var string[] */
    private array $ntBookList;
    /** @var array<string, int[]> */
    private array $allVerseCounts;

    /**
     * @param array<string, int[]> $ot
     * @param array<string, int[]> $nt
     */
    public function __construct(
        private readonly string $v11nName,
        array $ot,
        array $nt,
    ) {
        $this->otBookList = array_keys($ot);
        $this->ntBookList = array_keys($nt);
        $this->allVerseCounts = array_merge($ot, $nt);
    }

    public function getName(): string
    {
        return $this->v11nName;
    }

    protected function otBooks(): array
    {
        return $this->otBookList;
    }

    protected function ntBooks(): array
    {
        return $this->ntBookList;
    }

    protected function verseCounts(): array
    {
        return $this->allVerseCounts;
    }

    protected function bookNames(): array
    {
        return self::BOOK_NAMES;
    }
}
