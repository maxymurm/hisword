import { test, expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';

const SWORD_SHOT_DIR = path.resolve(process.cwd(), '../docs/screenshots/sword');
fs.mkdirSync(SWORD_SHOT_DIR, { recursive: true });

async function snap(page: Page, filename: string) {
    await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
    await page.waitForTimeout(350);
    await page.screenshot({ path: path.join(SWORD_SHOT_DIR, filename), fullPage: false });
}

test.describe('SWORD Module Category Visual & Functional Verification (Phases 1-6)', () => {
    test.setTimeout(120000);

    test('Commentaries, Dictionaries, Devotionals, GenBooks, Hymnals & Edge Bibles render cleanly', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        await page.setViewportSize({ width: 1440, height: 900 });

        // Phase 1: Commentaries (MHCC / JFB / DTN / Augustin / Personal) inside Reader commentary panel
        await page.goto('/read/KJV/John/3');
        await expect(page.locator('main')).toBeVisible();
        await expect(page.locator('body')).toContainText('Nicodemus');
        // Open commentary drawer/button if present
        const comBtn = page.locator('button[title*="Commentary"], button:has-text("Commentary")').first();
        if (await comBtn.isVisible().catch(() => false)) {
            await comBtn.click();
            await page.waitForTimeout(700);
        }
        await snap(page, '01_web_commentaries_john3.png');

        // Phase 2: Dictionaries, Lexicons & Glossaries (Smith, StrongsGreek, AbbottSmith)
        await page.goto('/dictionaries');
        await expect(page.locator('body')).toContainText(/Smith|Strong|Robinson/i);
        await snap(page, '02_web_dictionaries_index.png');

        await page.goto('/dictionaries/Smith?q=AARON&key=AARON');
        await expect(page.locator('body')).toContainText(/Amram|Jochebed|Moses/i);
        await expect(page.locator('body')).not.toContainText('[object Object]');
        await snap(page, '03_web_dictionary_smith_aaron.png');

        // Phase 3: Daily Devotionals (SME Spurgeon Morning & Evening + Daily + MCheyne)
        await page.goto('/devotionals/SME');
        await expect(page.locator('body')).toContainText(/Spurgeon|Morning/i);
        await snap(page, '04_web_devotional_sme.png');

        await page.goto('/devotionals/Daily');
        await expect(page.locator('body')).toContainText(/Morning|Daily/i);
        await snap(page, '05_web_devotional_daily.png');

        // Phase 4: General Books & Essays (BaptistConfession1689 & DidacheEnglish)
        await page.goto('/books');
        await expect(page.locator('body')).toContainText(/Baptist|Didache|Westminster|Pilgrim/i);
        await snap(page, '06_web_genbooks_index.png');

        await page.goto('/books/BaptistConfession1689?key=/Chapter%201');
        await expect(page.locator('body')).toContainText(/Baptist Confession|OF THE HOLY SCRIPTURES/i);
        await snap(page, '07_web_genbook_baptist1689.png');

        await page.goto('/books/DidacheEnglish?key=/The%20Teaching%20Of%20The%20Twelve%20Apostles/Chapter%201');
        await expect(page.locator('body')).toContainText(/TWO WAYS|Twelve Apostles/i);
        await snap(page, '08_web_genbook_didache.png');

        // Phase 5: Hymnals & SongBooks (SWORD OpenHymnal + Built-in Songs)
        await page.goto('/books/OpenHymnal?key=/Hymns/Alphabetical_A/A_Great_And_Mighty_Wonder');
        await expect(page.locator('body')).toContainText(/A Great and Mighty Wonder/i);
        await snap(page, '09_web_sword_openhymnal.png');

        await page.goto('/songs');
        await expect(page.locator('body')).toContainText(/Classic Christian Hymns|Open Hymnal/i);
        await snap(page, '10_web_songs_hymnal.png');

        await page.goto('/songs/1');
        await expect(page.locator('body')).toContainText(/Amazing Grace/i);
        await snap(page, '11_web_song_amazing_grace.png');

        // Phase 6: Edge Bibles — RTL Hebrew (WLC), RTL Arabic (AraSVD), Polytonic Greek (SBLGNT), Catholic Deuterocanon zText4 (KtuVB Tobit 1)
        await page.goto('/read/WLC/Gen/1');
        await expect(page.locator('body')).toContainText('בְּרֵאשִׁ֖ית');
        await expect(page.locator('[dir="rtl"]').first()).toBeVisible();
        await snap(page, '12_web_bible_wlc_hebrew_rtl.png');

        await page.goto('/read/AraSVD/John/3');
        await expect(page.locator('body')).toContainText('أَحَبَّ');
        await snap(page, '13_web_bible_arasvd_arabic_rtl.png');

        await page.goto('/read/SBLGNT/John/3');
        await expect(page.locator('body')).toContainText('ἠγάπησεν');
        await snap(page, '14_web_bible_sblgnt_greek.png');

        await page.goto('/read/KtuVB/Tob/1');
        await expect(page.locator('body')).toContainText('Tobit');
        await snap(page, '15_web_bible_ktuvb_ztext4_deuterocanon.png');

        expect(pageErrors, `Unexpected JS page errors: ${pageErrors.join(' | ')}`).toEqual([]);
    });
});
