# HisWord — Comprehensive SWORD Module Verification Matrix (Phases 1–7)

> **Verified Date:** 2026-12-09  
> **Scope:** Module-by-module end-to-end verification across **ALL 12 SWORD Binary Drivers** (`zCom`, `zCom4`, `RawCom`, `RawCom4`, `RawFiles`, `zLD`, `RawLD`, `RawLD4`, `RawGenBook`, `zText`, `zText4`, `RawText`), **Built-in Hymnal / SongBooks**, **Sapphire II Cipher**, **4 Markup Filters** (`OSIS`, `ThML`, `GBF`, `TEI`), **Multiple Encodings** (`UTF-8`, `Latin-1`/CP1252), **Non-KJV Versifications** (`Catholic`, `Leningrad`, `Synodal`, `Vulg`, Deuterocanon), **RTL Scripts** (`hbo` Hebrew, `ar` Arabic), **Polytonic Greek**, and **Cyrillic**.  
> **Engines Verified:** Backend PHP SWORD Engine (`backend/app/Services/Sword/`), Web & Desktop UI (React 19 / Inertia / Playwright), and Mobile Kotlin KMP SWORD Engine (`mobile/.../data/sword/` via `RealSwordModulesIntegrationTest` + live Android Emulator `emulator-5554`).

---

## Summary Scorecard

| Phase | Category | Drivers Covered | Modules Verified | PHP Engine | Web / HTTP / Playwright | Mobile Kotlin KMP | Live Android Emulator |
|---|---|---|---|---|---|---|---|
| **Phase 1** | Commentaries | `zCom`, `zCom4`, `RawCom`, `RawCom4`, `RawFiles` | **5** (`MHCC`, `JFB`, `DTN`, `Augustin`, `Personal`) | **5 / 5 PASS** | **5 / 5 PASS** | **5 / 5 PASS** | Verified (`MHCC`, `JFB`) |
| **Phase 2** | Dictionaries, Lexicons & Glossaries | `zLD`, `RawLD`, `RawLD4` | **9** (`StrongsRealGreek`, `StrongsRealHebrew`, `Robinson`, `StrongsGreek`, `StrongsHebrew`, `Smith`, `BereanStrongsGreek`, `AbbottSmith`, `la_en`) | **9 / 9 PASS** | **9 / 9 PASS** | **9 / 9 PASS** | Verified (`Smith`, `Robinson`, `StrongsReal*`) |
| **Phase 3** | Daily Devotionals (`MM.DD`) | `zLD`, `RawLD` | **3** (`SME`, `Daily`, `MCheyne`) | **3 / 3 PASS** | **3 / 3 PASS** | **3 / 3 PASS** | Verified (`Daily`, `SME`) |
| **Phase 4** | General Books & Essays (3-file TreeKey) | `RawGenBook` | **6** (`BaptistConfession1689`, `AWPSovereignty`, `DidacheEnglish`, `ABS_Essay_GoodSam_SWB`, `Pilgrim`, `Westminster`) | **6 / 6 PASS** | **6 / 6 PASS** | **6 / 6 PASS** | Verified (`BaptistConfession1689`, `DidacheEnglish`) |
| **Phase 5** | Hymnals & SongBooks | `RawGenBook` + Built-in DB (`HymnalSeeder`) | **2** (`OpenHymnal` 346 hymns + `Classic Christian Hymns` 8 hymns) | **2 / 2 PASS** | **2 / 2 PASS** | **2 / 2 PASS** | Verified (`OpenHymnal` + `Songs`) |
| **Phase 6** | Advanced Bible Edge Drivers & Languages | `RawText`, `zText4`, `zText`, Sapphire II | **7 + Cipher** (`BSBdraft`, `KtuVB` + `Tob 1`, `WLC`, `AraSVD`, `SBLGNT`, `RusSynodal`, `KJV`, `SapphireCipher`) | **7 / 7 + Cipher PASS** | **7 / 7 PASS** | **7 / 7 PASS** | Verified (`KJV`, RTL/v11n engine) |
| **Total** | **All SWORD Categories** | **All 12 Drivers + Hymnal + Cipher** | **32 Real Modules + Built-in Hymnal** | **100% PASS** | **100% PASS** | **100% PASS** | **Verified Live** |

---

## Detailed Module-by-Module Verification Table

### Phase 1 — Commentaries (All 5 Drivers)

| Module Key | Name | Driver | Markup / Enc | Source Repo | PHP Engine Test | HTTP / Web Result | Mobile Kotlin KMP | Evidence / Notes |
|---|---|---|---|---|---|---|---|---|
| `MHCC` | Matthew Henry's Concise Commentary | `zCom` | OSIS / UTF-8 | Bundled / CrossWire | John 3: 24 entries, 0 mojibake — **PASS** | `/commentary/MHCC/John/3` HTTP 200 — **PASS** | `entries=24` — **PASS** | Empty `v.0` filtered cleanly |
| `JFB` | Jamieson-Fausset-Brown Commentary | `zCom4` | OSIS / UTF-8 | CrossWire | John 3: 37 entries, 0 mojibake — **PASS** | `/commentary/JFB/John/3` HTTP 200 — **PASS** | `entries=36` — **PASS** | 4-byte `.vss` entry offsets verified |
| `DTN` | Darby Translation Notes | `RawCom` | GBF / Latin-1 | CrossWire | John 3: 11 entries, GBF `<FI>`→`<em>`, 0 mojibake — **PASS** | `/commentary/DTN/John/3` HTTP 200 — **PASS** | `entries=11` — **PASS** | CP1252/Latin-1 + GBF filter clean |
| `Augustin` | Augustine's Lectures on John / Psalms | `RawCom4` | OSIS / UTF-8 | AndBible Extra | John 3: 37 entries (33,638-char tractate), 0 mojibake — **PASS** | `/commentary/Augustin/John/3` HTTP 200 — **PASS** | `entries=37` — **PASS** | Caught & fixed `BUG-13` (AndBible `/zip/` URL) & `BUG-14` (OOM during full-book DB indexing) |
| `Personal` | Personal Writable Commentary | `RawFiles` | Plain / UTF-8 | CrossWire | Write→Read John 3:16 round-trip — **PASS** | `/commentary/Personal/John/3` HTTP 200 — **PASS** | Write→Read round-trip — **PASS** | Live disk read priority fixed (`BUG-15`) |

---

### Phase 2 — Dictionaries, Lexicons & Glossaries (`zLD`, `RawLD`, `RawLD4`)

| Module Key | Name | Driver | Markup | Keys | Probe Lookups Verified | PHP Engine | Web / HTTP | Mobile Kotlin KMP |
|---|---|---|---|---|---|---|---|---|
| `StrongsRealGreek` | Strong's Greek (Bundled) | `RawLD4` | ThML | 5,624 | `G00026`, `G26` (`ἀγάπη`) | **PASS** | **PASS** | **PASS** |
| `StrongsRealHebrew` | Strong's Hebrew (Bundled) | `RawLD4` | ThML | 8,674 | `H00430`, `H430` (`אלהים`) | **PASS** | **PASS** | **PASS** |
| `Robinson` | Robinson's Morphological Analysis | `zLD` | TEI | 1,526 | `N-NSM`, `V-AAI-3S` | **PASS** | **PASS** | **PASS** *(fixed `BUG-19`)* |
| `StrongsGreek` | CrossWire Strong's Greek | `zLD` | TEI | 5,624 | `00026`, `G26` | **PASS** | **PASS** | **PASS** *(fixed `BUG-19`)* |
| `StrongsHebrew` | CrossWire Strong's Hebrew | `zLD` | TEI | 8,674 | `00430`, `H430` | **PASS** | **PASS** | **PASS** *(fixed `BUG-19`)* |
| `Smith` | Smith's Bible Dictionary | `RawLD` | ThML | 4,561 | `AARON`, `JERUSALEM`, 0 unresolved `@LINK`s | **PASS** | **PASS** *(fixed `BUG-20`)* | **PASS** |
| `BereanStrongsGreek` | Berean Strong's Greek Lexicon | `RawLD4` | ThML | 5,349 | `G26`, `00026` | **PASS** | **PASS** | **PASS** |
| `AbbottSmith` | Abbott-Smith Manual Greek Lexicon | `zLD` | TEI | 5,886 | `ἈΓΆΠΗ`, `ἀγάπη` (UTF-8 case-folded!), `Α` | **PASS** *(fixed `BUG-16`)* | **PASS** | **PASS** *(fixed `BUG-19`)* |
| `la_en` | Latin to English Glossary | `RawLD` | ThML | 4,548 | `DEUS`, `AMOR` | **PASS** | **PASS** | **PASS** |

---

### Phase 3 — Daily Devotionals (`zLD` & `RawLD`, `MM.DD` Keys)

| Module Key | Name | Driver | Markup | Keys | Dates Verified | Clickable Refs | PHP Engine | Web / HTTP | Mobile Kotlin KMP |
|---|---|---|---|---|---|---|---|---|---|
| `SME` | Spurgeon's *Morning and Evening* | `zLD` | OSIS | 366 | `12.09`, `01.01`, `02.29` (leap day!), `12.25` | Yes (`Isaiah 30:18`, etc.) | **PASS** | **PASS** (`04_web_devotional_sme.png`) | **PASS** *(fixed `BUG-19`)* |
| `Daily` | Bagster's *Daily Light on the Daily Path* | `RawLD` | ThML | 366 | `12.09`, `01.01`, `02.29`, `12.25` | Yes | **PASS** | **PASS** (`05_web_devotional_daily.png`) | **PASS** (`16_android_devotions_sme.png`, fixed `BUG-22`) |
| `MCheyne` | M'Cheyne's Bible Reading Calendar | `RawLD` | ThML | 365 | `12.09`, `01.01`, `12.25` (`02.29` absent as expected) | Yes | **PASS** | **PASS** | **PASS** |

---

### Phase 4 — General Books & Essays (`RawGenBook` 3-File TreeKey)

| Module Key | Name | Driver | Markup | TreeKey Sections | Sample Section Verified | PHP Engine | Web / HTTP | Mobile Kotlin KMP |
|---|---|---|---|---|---|---|---|---|
| `BaptistConfession1689` | Baptist Confession of Faith of 1689 | `RawGenBook` | OSIS | 35 | `/Content`, `/Foreword`, `/Chapter 1` | **PASS** | **PASS** (`07_web_genbook_baptist1689.png`) | **PASS** (`17` & `18_android_genbook_*.png`) |
| `AWPSovereignty` | *The Sovereignty of God* (A.W. Pink) | `RawGenBook` | OSIS | 24 | `/SovereigntyOfGod`, `/Foreword` | **PASS** | **PASS** | **PASS** |
| `DidacheEnglish` | *The Teaching Of The Twelve Apostles* | `RawGenBook` | ThML | 22 | `/Introduction`, `/The Teaching Of The Twelve Apostles/Chapter 1` | **PASS** *(fixed `BUG-17`)* | **PASS** (`08_web_genbook_didache.png`) | **PASS** |
| `ABS_Essay_GoodSam_SWB` | *Essays on The Good Samaritan* (ABS) | `RawGenBook` | OSIS | 4 | `/About`, `/Level 1` | **PASS** | **PASS** | **PASS** |
| `Pilgrim` | *The Pilgrim's Progress* (John Bunyan) | `RawGenBook` | ThML | 28 | `/SOURCE`, `/TITLE`, `/PART I` | **PASS** | **PASS** | **PASS** |
| `Westminster` | Westminster Confession & Catechisms | `RawGenBook` | OSIS | 40 | `/WCF/Chapter I`, `/WCF/Chapter II` | **PASS** | **PASS** | **PASS** |

---

### Phase 5 — Hymnals & SongBooks

| Module / Feature | Type | Driver / Source | Entries | Verification Details | PHP / API | Web / Playwright | Mobile Kotlin KMP |
|---|---|---|---|---|---|---|---|
| `OpenHymnal` | SWORD GenBook Hymnal | `RawGenBook` (ThML) | **346** nested TreeKey hymns | `/Title_Page`, `/Hymns/Alphabetical_A/A_Great_And_Mighty_Wonder`; auto-listed on `/songs` & `/books` | **PASS** | **PASS** (`09_web_sword_openhymnal.png`, `10_web_songs_hymnal.png`) | **PASS** |
| `Classic Christian Hymns` | Built-in Hymnal (`HymnalSeeder`) | SQLite `song_books` / `songs` | **8** classic hymns | *Amazing Grace*, *Holy, Holy, Holy!*, *It Is Well with My Soul*, metadata (author, tune, key, meter, Scripture ref), search | **PASS** | **PASS** (`10_web_songs_hymnal.png`, `11_web_song_amazing_grace.png`) | **PASS** |

---

### Phase 6 — Advanced Bible Edge Drivers, Languages, Versifications & Cipher

| Module Key | Name | Driver | Versification | Dir / Script | Verification Details | PHP Engine | Web / Playwright | Mobile Kotlin KMP |
|---|---|---|---|---|---|---|---|---|
| `BSBdraft` | Berean Study Bible | `RawText` | `KJV` | LtoR / English | Uncompressed `.vss` John 3:16 | **PASS** | **PASS** | **PASS** |
| `KtuVB` | Masonama ya Santu | `zText4` | `Catholic` | LtoR / Kituba | 4-byte `zText4` + **Deuterocanon `Tob 1` (22 verses)** | **PASS** | **PASS** *(fixed `BUG-18`)* (`15_web_bible_ktuvb_ztext4_deuterocanon.png`) | **PASS** (both `John 3:16` & `Tob 1:1`) |
| `WLC` | Westminster Leningrad Codex | `zText` | `Leningrad` | **RtoL / `hbo` Hebrew** | Gen 1:1 full niqqud + cantillation + `stripHebrewVowelPoints`/`stripHebrewCantillation` verified | **PASS** | **PASS** *(fixed `BUG-21`)* (`12_web_bible_wlc_hebrew_rtl.png`) | **PASS** |
| `AraSVD` | Smith & Van Dyke Arabic Bible | `zText` | `KJV` | **RtoL / `ar` Arabic** | John 3:16 full tashkeel diacritics + RTL layout | **PASS** | **PASS** (`13_web_bible_arasvd_arabic_rtl.png`) | **PASS** |
| `SBLGNT` | SBL Greek New Testament | `zText` | `KJV` | LtoR / `grc` Greek | John 3:16 polytonic Greek + `stripGreekAccents` verified | **PASS** | **PASS** (`14_web_bible_sblgnt_greek.png`) | **PASS** |
| `RusSynodal` | Russian Synodal Translation | `zText` | `Synodal` | LtoR / `ru` Cyrillic | John 3:16 UTF-8 Cyrillic + Synodal v11n | **PASS** | **PASS** | **PASS** |
| `SapphireCipher` | Sapphire II Encryption | Crypto | N/A | Binary | Encrypt/decrypt round-trip verified across PHP & Kotlin | **PASS** | N/A | **PASS** |
| `BDBT` / `kristityn_vaellus` | AndBible non-SWORD catalog entries | `MyBibleDictionary` / `EpubBook` | N/A | Catalog | Reclassified from `bible` → `dictionary` / `genbook` in `ConfParser.php` & `SwordRepoCatalogParser.kt` | **FIXED** | **FIXED** | **FIXED** |

---

## Real Defects Caught & Fixed During SWORD Verification (`BUG-13` – `BUG-28`)

| ID | Platform | Defect Discovered | Root Cause & Fix |
|---|---|---|---|
| `BUG-13` | Backend | `Augustin` (and all `AndBible` / `AndBible Extra` / `AndBible Beta` modules) failed download with `HTTP 404` | `ModuleInstaller::resolveDownloadUrl()` used `/packages/` for `andbible.github.io` instead of `/zip/`; fixed to `/zip/` and added `ztext4`/`rawtext4`/`zcom4`/`rawcom4`/`rawfiles`/`rawld4` patterns |
| `BUG-14` | Backend | Installing large linked `RawCom4` commentaries (`Augustin`) hit PHP 128MB OOM fatal error | `ModuleInstaller::indexTextModule()` buffered all chapters of a book in RAM and duplicated huge commentary blocks into `verses` table; refactored to stream chapter-by-chapter with 512KB batch flushes, pass module `versification` + `encoding`, and read commentaries directly from SWORD binary files |
| `BUG-15` | Backend | `SupplementaryController::commentary()` returned blank `v.0` entry on `MHCC`/`JFB` and checked DB before live `RawFiles` binary data | Swapped to binary-first lookup matching `CommentaryController` and filtered empty tag-only entries |
| `BUG-16` | Backend | Lowercase Unicode Greek lookup (`ἀγάπη`) missed uppercase keys (`ἈΓΆΠΗ`) in `AbbottSmith` | `ZLDReader.php` & `RawLDReader.php` used ASCII-only `strcasecmp()`; added `mb_strtolower(..., 'UTF-8')` case-folding |
| `BUG-17` | Backend | `DidacheEnglish` (`RawGenBook`) returned 0 keys despite valid `.idx`/`.dat`/`.bdt` files on disk | `SwordManager::findDataDirectory()` only looked for `{moduleKey}.idx` (`didacheenglish.idx`), missing `didacheen.idx`; updated `resolveInstalledDataPath()` to read `conf_data['DataPath']` first + fallback to any `.bdt`/`.zdx`/`.idx` |
| `BUG-18` | Backend/Web | Navigating to Catholic Deuterocanonical book `/read/KtuVB/Tob/1` fell back to `Genesis 1` | `ReaderController::booksFromVersification()` used hardcoded `KjvVersification`; switched to `VersificationRegistry::get($moduleModel->versification)` |
| `BUG-19` | **Android & iOS** | **ALL `zLD` compressed dictionaries & devotionals (`Robinson`, `StrongsGreek`, `StrongsHebrew`, `AbbottSmith`, `SME`) returned empty text on Mobile!** | `ZlibDecompressor.android.kt` & `ZlibDecompressor.ios.kt` allocated `ByteArray(0)` / returned empty when `uncompressedSize <= 0` (`zLD` `.zdx` stores compressed block size only); implemented dynamic streaming inflate on both Android & iOS! |
| `BUG-20` | Web | `/dictionaries/Smith` displayed literal `[object Object]` for every dictionary entry (spotted via screenshot inspection!) | `DictionaryController::show()` passed `readDictionaryEntry()`'s `['raw','html']` array directly to Inertia instead of extracting `$entry['html']` |
| `BUG-21` | Web | `WLC` Biblical Hebrew (`lang="hbo"`) rendered left-aligned instead of RTL (`dir="rtl"`) (spotted via screenshot inspection!) | `Reader.tsx` `RTL_LANGS` set omitted ISO 639-3 `'hbo'` (Biblical Hebrew) and `'arc'` (Aramaic); added full RTL ISO code set |
| `BUG-22` | Android/iOS | `DevotionsScreen` heading had low contrast when Dark Mode was active with light reading paper (spotted via live Android screenshot!) | Set devotional title & author/date colors explicitly to `readerPrefs.effectiveTextColor` in `DevotionsScreen.kt` |
| `BUG-23` | Backend/Mobile | AndBible catalog entries `BDBT` (`MyBibleDictionary`) & `kristityn_vaellus` (`EpubBook`) misclassified as `type='bible'` | Updated `ConfParser::resolveModuleType()` and `SwordRepoCatalogParser.kt` to classify `MyBibleDictionary`→`dictionary`, `EpubBook`/Generic Books→`genbook`, `RawFiles`→`commentary`, `Daily Devotional`→`devotional` |
| `BUG-24` | Web & Desktop | Tailwind v4 Preflight stripped all `<p>`, `<h1>`–`<h4>`, `<ul>`, `<blockquote>`, `<table>` margins because `.prose` had no CSS rules — paragraphs & headings collapsed across GenBooks, Devotionals, Dictionaries, Hymnals & Commentaries | Added full Editorial Sanctuary `.prose` typography & dark-mode CSS in `backend/resources/css/app.css` + `EzraToolPanel.tsx` |
| `BUG-25` | Backend (PHP) | OSIS milestoned `<div type="paragraph|x-p"/>` stripped (`Augustin`, `MHCC`, `JFB`); `<p><title>` broke `<p>` nesting (`BaptistConfession1689`) | Updated `OsisFilter.php` to preserve milestoned paragraph divs, hoist `<title>` before `<p>`, handle `<titlePage>`/`<milestone type="line"/>`, and separate block tags in `toPlainText()` & footnotes |
| `BUG-26` | Backend (PHP) | ThML `<div1..6>`/`<l>`/`<lg>` & `<br>` word-gluing (`Pilgrim`, `MCheyne`); GBF raw `\n\n` (`DTN`); TEI `<hi type="italic">` (`Robinson`), `<sense n="1.">` double-dot (`AbbottSmith`), inline `<form>`/`<etym>`/`<def>` | Fixed `ThmlFilter.php`, `GbfFilter.php`, `TeiFilter.php`, `PlainFilter.php` + added `SwordFormattingParityTest.php` |
| `BUG-27` | Android & iOS | All 4 Kotlin SWORD filters (`OsisTextFilter`, `ThmlTextFilter`, `GbfTextFilter`, `TeiTextFilter`) collapsed all newlines to spaces (`\s+` → `" "`), smashing every GenBook, Devotional, Hymnal, Dictionary & Commentary into one wall of text | Added `preserveLineBreaks: Boolean = false` across all 4 Kotlin filters + `SwordManager.kt` (`preserveLineBreaks = true` for GenBooks, Commentaries, Dictionaries, Devotionals) |
| `BUG-28` | Android & iOS | `GenBookScreen`, `DevotionsScreen`, `DictionaryScreen` rendered single flat `Text()` without paragraph rhythm | Upgraded Compose screens to render `\n\n`-split structured paragraphs, bold heading/Morning/Evening styling, generous `lineHeight`, and `SelectionContainer` |

---

## Visual Evidence Screenshots (`docs/screenshots/sword/`)

- Web (15 PNGs via `backend/tests/e2e/sword_modules_verification.spec.ts`):
  `01_web_commentaries_john3.png`, `02_web_dictionaries_index.png`, `03_web_dictionary_smith_aaron.png`, `04_web_devotional_sme.png`, `05_web_devotional_daily.png`, `06_web_genbooks_index.png`, `07_web_genbook_baptist1689.png`, `08_web_genbook_didache.png`, `09_web_sword_openhymnal.png`, `10_web_songs_hymnal.png`, `11_web_song_amazing_grace.png`, `12_web_bible_wlc_hebrew_rtl.png`, `13_web_bible_arasvd_arabic_rtl.png`, `14_web_bible_sblgnt_greek.png`, `15_web_bible_ktuvb_ztext4_deuterocanon.png`
- Android Live Emulator (`emulator-5554`):
  `16_android_devotions_sme.png`, `17_android_genbooks_list.png`, `18_android_genbook_content.png`, `19_android_dictionary_live.png`, `20_android_songs_hymnal.png`
