import { test, expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';

const WEB_SHOT_DIR = path.resolve(process.cwd(), '../docs/screenshots/web');
const DESKTOP_SHOT_DIR = path.resolve(process.cwd(), '../docs/screenshots/desktop');

fs.mkdirSync(WEB_SHOT_DIR, { recursive: true });
fs.mkdirSync(DESKTOP_SHOT_DIR, { recursive: true });

async function snap(page: Page, dir: string, filename: string) {
    await page.waitForLoadState('networkidle', { timeout: 2000 }).catch(() => {});
    await page.waitForTimeout(300);
    await page.screenshot({ path: path.join(dir, filename), fullPage: false });
}

test.describe('HisWord Autonomous Visual & Functional E2E Suite', () => {
    test.setTimeout(90000);

    test('Web Happy Paths — Home, Reader, Quick-Jump, Studio 8 Tabs & Study+ (Desktop 1440x900)', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        await page.setViewportSize({ width: 1440, height: 900 });

        // 1. Home
        await page.goto('/');
        await expect(page).toHaveTitle(/HisWord/);
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '01_web_home_desktop.png');

        // 2. Reader (KJV)
        await page.goto('/read');
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '04_web_reader_kjv.png');
        // Also capture primary NativePHP desktop window size (1360x860)
        await page.setViewportSize({ width: 1360, height: 860 });
        await snap(page, DESKTOP_SHOT_DIR, '03_desktop_main_1360x860.png');
        await page.setViewportSize({ width: 1440, height: 900 });

        // 3. Quick-Jump parser (jn 3:16) + edge case (invalid input)
        const quickJump = page.locator('input[placeholder*="Jump"]');
        await expect(quickJump).toBeVisible();
        await quickJump.fill('xyz999invalid');
        await quickJump.press('Enter');
        await page.waitForTimeout(200);
        await expect(page.locator('main')).toBeVisible();

        await quickJump.fill('jn 3:16');
        await quickJump.press('Enter');
        await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '05_web_reader_john3.png');

        // 4. Xiphos & BibleTime Studio 8-Tab Drawer
        await page.getByRole('button', { name: /Studio/i }).click();
        await expect(page.getByText(/Xiphos & BibleTime Study Studio/i)).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '06_web_studio_drawer.png');

        for (const tabName of [
            'Verse List',
            'Export / Ctrl+R',
            'Prayer & Journals',
            'Personal Com',
            'Search Analysis',
            'Display & MDI',
            'Shortcuts & HowTo',
        ]) {
            const tabBtn = page.getByRole('button', { name: tabName, exact: true });
            await expect(tabBtn).toBeVisible();
            await tabBtn.click();
            await page.waitForTimeout(150);
            if (tabName === 'Export / Ctrl+R') {
                await snap(page, WEB_SHOT_DIR, '07_web_studio_export_latex.png');
            } else if (tabName === 'Prayer & Journals') {
                await snap(page, WEB_SHOT_DIR, '08_web_studio_prayer.png');
            }
        }
        await page.getByRole('button', { name: /Close/i }).first().click();

        // 5. Bishop & Ezra Study+ Drawer
        const studyPlusBtn = page.getByRole('button', { name: /Study\+/i });
        if (await studyPlusBtn.isVisible()) {
            await studyPlusBtn.click();
            await page.waitForTimeout(300);
            await snap(page, WEB_SHOT_DIR, '09_web_study_plus_drawer.png');
        }

        expect(pageErrors).toEqual([]);
    });

    test('Web Happy Paths — Search, Modules, Settings 40 Locales/RTL & Supplemental Pages', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        await page.setViewportSize({ width: 1440, height: 900 });

        // Search happy path + no-match edge case
        await page.goto('/search');
        const searchInput = page.locator('input[type="text"], input[type="search"]').first();
        await expect(searchInput).toBeVisible();
        await searchInput.fill('grace');
        await searchInput.press('Enter');
        await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
        await snap(page, WEB_SHOT_DIR, '10_web_search_results.png');

        await searchInput.fill('zzzzqqqq9999');
        await searchInput.press('Enter');
        await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
        await expect(page.locator('main')).toBeVisible();

        // Modules & BibleTime Bookshelf Grouping
        await page.goto('/modules');
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '11_web_modules_catalog.png');

        // Settings 40 Locales & Book-Name Language
        await page.goto('/settings');
        await expect(page.getByText(/Book-Name Language/i)).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '12_web_settings_locales.png');

        // RTL Arabic Locale check
        const rtlResp = await page.goto('/read?lang=ar');
        expect(rtlResp?.headers()['content-language']).toBe('ar');
        await snap(page, WEB_SHOT_DIR, '13_web_reader_rtl_arabic.png');
        // Restore English session locale
        await page.goto('/?lang=en');

        // Supplemental study pages
        const supplemental: Array<[string, string | null]> = [
            ['/devotionals', '14_web_devotionals.png'],
            ['/songs', '15_web_songs.png'],
            ['/parallel-passages', '16_web_parallel_passages.png'],
            ['/plans', null],
            ['/dictionaries', null],
            ['/books', null],
            ['/cross-references', null],
            ['/memorize', null],
            ['/statistics', null],
            ['/about', null],
        ];
        for (const [route, shot] of supplemental) {
            const resp = await page.goto(route);
            expect(resp?.status(), `HTTP status for ${route}`).toBeLessThan(400);
            await expect(page.locator('main').first()).toBeVisible();
            if (shot) await snap(page, WEB_SHOT_DIR, shot);
        }

        expect(pageErrors).toEqual([]);
    });

    test('Web Auth Lifecycle, Edge Cases & Protected Study Pages', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));
        await page.setViewportSize({ width: 1440, height: 900 });

        // Edge case: unauthenticated /history redirects to /login
        await page.goto('/history');
        await expect(page.url()).toMatch(/\/login/);
        await snap(page, WEB_SHOT_DIR, '02_web_auth_login.png');

        // Edge case: invalid login shows validation error
        await page.fill('input[name="email"]', 'nobody@example.com');
        await page.fill('input[name="password"]', 'wrongpass123');
        await page.getByRole('button', { name: /sign in|log in/i }).click();
        await page.waitForLoadState('networkidle', { timeout: 3000 }).catch(() => {});
        await expect(page.locator('.text-red-500, .text-red-600, [class*="error"]').first()).toBeVisible();

        // Register fresh user for authenticated pages
        const email = `qa-${Date.now()}@hisword.test`;
        await page.goto('/register');
        await page.fill('input[name="name"]', 'QA Autonomous Tester');
        await page.fill('input[name="email"]', email);
        await page.fill('input[name="password"]', 'HisWordQa!2026');
        await page.fill('input[name="password_confirmation"]', 'HisWordQa!2026');
        await page.getByRole('button', { name: /create account|register/i }).click();
        await expect(page).not.toHaveURL(/\/register/, { timeout: 10000 });

        // Authenticated study & data transfer routes
        const authedRoutes: Array<[string, string | null]> = [
            ['/bookmarks', '03_web_bookmarks_authed.png'],
            ['/highlights', null],
            ['/notes', null],
            ['/pins', null],
            ['/tags', null],
            ['/study-pad', null],
            ['/history', null],
            ['/data-transfer', '17_web_data_transfer.png'],
            ['/export', '18_web_export.png'],
        ];
        for (const [route, shot] of authedRoutes) {
            const resp = await page.goto(route);
            expect(resp?.status(), `Authenticated route ${route}`).toBeLessThan(400);
            await expect(page.locator('main').first()).toBeVisible();
            if (shot) await snap(page, WEB_SHOT_DIR, shot);
        }

        expect(pageErrors).toEqual([]);
    });

    test('Web Responsive Matrix (Tablet 768x1024 & Mobile 393x851)', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        // Tablet
        await page.setViewportSize({ width: 768, height: 1024 });
        await page.goto('/read');
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '19_web_reader_tablet.png');

        // Mobile Phone
        await page.setViewportSize({ width: 393, height: 851 });
        await page.goto('/read');
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '20_web_reader_mobile.png');

        // Verify Studio button is cleanly clickable on 393px phone (regression guard)
        await page.getByRole('button', { name: /Studio/i }).click();
        await expect(page.getByText(/Xiphos & BibleTime Study Studio/i)).toBeVisible();

        await page.goto('/');
        await expect(page.locator('main')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '21_web_home_mobile.png');

        expect(pageErrors).toEqual([]);
    });

    test('NativePHP Desktop Tray, Detached Parallel Window, Status API & Dialog Guards', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        // Status JSON
        const statusResp = await page.request.get('/desktop/status');
        expect(statusResp.status()).toBe(200);
        const statusJson = await statusResp.json();
        expect(statusJson.app_id).toBe('com.adventdigital.hisword');
        expect(statusJson.deeplink_scheme).toBe('hisword');

        // Tray Popover at exact NativePHP MenuBar dimensions (360x440)
        await page.setViewportSize({ width: 360, height: 440 });
        await page.goto('/desktop/tray');
        await expect(page.getByText(/HisWord Desktop/i)).toBeVisible();
        await expect(page.getByText(/Verse of the Day/i)).toBeVisible();
        await snap(page, DESKTOP_SHOT_DIR, '01_desktop_tray_360x440.png');

        // Detached Parallel Window at exact NativePHP secondary window dimensions (960x780)
        await page.setViewportSize({ width: 960, height: 780 });
        await page.goto('/read?detached=1&module=KJV&book=John&chapter=3');
        await expect(page.locator('main')).toBeVisible();
        await snap(page, DESKTOP_SHOT_DIR, '02_desktop_parallel_960x780.png');

        // Verify web-mode guard on native file dialogs
        const csrfMeta = await page.locator('meta[name="csrf-token"]').getAttribute('content');
        const headers: Record<string, string> = { Accept: 'application/json' };
        if (csrfMeta) headers['X-CSRF-TOKEN'] = csrfMeta;

        const parallelResp = await page.request.post('/desktop/window/parallel', {
            headers,
            data: { module: 'KJV', book: 'John', chapter: 3 },
        });
        expect(parallelResp.status()).toBe(200);
        expect((await parallelResp.json()).mode).toBe('web');

        const swordDialogResp = await page.request.post('/desktop/dialog/import-sword', { headers });
        expect(swordDialogResp.status()).toBe(400);

        const bmDialogResp = await page.request.post('/desktop/dialog/import-bookmarks', { headers });
        expect(bmDialogResp.status()).toBe(400);

        expect(pageErrors).toEqual([]);
    });

    test('Web & Desktop End-to-End TTS Audio Playback & Editorial Paper Theme Switching', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        // Instrument Web Speech API so headless & headed Chromium both verify exact TTS utterance lifecycle
        await page.addInitScript(() => {
            const log: Array<{ action: string; text?: string; rate?: number }> = [];
            (window as unknown as { __ttsLog: typeof log }).__ttsLog = log;
            const fakeVoices = [
                { voiceURI: 'en-US-Editorial', name: 'English Sanctuary (US)', lang: 'en-US', localService: true, default: true },
                { voiceURI: 'en-GB-Classic', name: 'English Classic (UK)', lang: 'en-GB', localService: true, default: false },
            ];
            let currentUtt: SpeechSynthesisUtterance | null = null;
            const synthProxy = {
                speaking: false,
                paused: false,
                pending: false,
                onvoiceschanged: null as (() => void) | null,
                getVoices: () => fakeVoices,
                speak(utt: SpeechSynthesisUtterance) {
                    currentUtt = utt;
                    this.speaking = true;
                    this.paused = false;
                    log.push({ action: 'speak', text: utt.text, rate: utt.rate });
                },
                pause() {
                    this.paused = true;
                    log.push({ action: 'pause' });
                },
                resume() {
                    this.paused = false;
                    log.push({ action: 'resume' });
                },
                cancel() {
                    currentUtt = null;
                    this.speaking = false;
                    this.paused = false;
                    log.push({ action: 'cancel' });
                },
                addEventListener() {},
                removeEventListener() {},
                dispatchEvent: () => true,
            };
            Object.defineProperty(window, 'speechSynthesis', {
                value: synthProxy,
                configurable: true,
                writable: true,
            });
            // Keep reference alive for debugging
            (window as unknown as { __getCurrentUtt?: () => SpeechSynthesisUtterance | null }).__getCurrentUtt = () => currentUtt;
        });

        await page.setViewportSize({ width: 1440, height: 900 });
        await page.goto('/read/KJV/John/3');
        await expect(page.locator('main')).toBeVisible();
        await expect(page.locator('[data-verse="16"]')).toBeVisible();

        // 1. Switch Reading Paper Theme to Warm Sepia & capture screenshot
        await page.getByRole('button', { name: /^Aa$/ }).click();
        await page.getByRole('button', { name: 'Sepia' }).click();
        await expect(page.locator('.reader-theme-sepia')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '23_web_reader_sepia_theme.png');
        // Switch back to Ivory Paper and close Aa panel
        await page.getByRole('button', { name: 'Ivory' }).click();
        await page.getByRole('button', { name: /^Aa$/ }).click();

        // 2. Open Floating Editorial TTS Player
        const openTtsBtn = page.getByTestId('tts-open-btn');
        await expect(openTtsBtn).toBeVisible();
        await openTtsBtn.click();
        await expect(page.getByTestId('tts-bar')).toBeVisible();

        // 3. Play -> verifies verse 1 speech utterance & .tts-active-verse highlight
        await page.getByTestId('tts-play-btn').click();
        await expect(page.getByTestId('tts-play-btn')).toContainText('Pause');
        await expect(page.getByTestId('tts-verse-indicator')).toContainText('John 3:1');
        await expect(page.locator('[data-verse="1"]')).toHaveClass(/tts-active-verse/);
        await snap(page, WEB_SHOT_DIR, '22_web_tts_player_active.png');

        // 4. Skip Next -> advances to verse 2
        await page.getByTestId('tts-next-btn').click();
        await expect(page.getByTestId('tts-verse-indicator')).toContainText('John 3:2');
        await expect(page.locator('[data-verse="2"]')).toHaveClass(/tts-active-verse/);

        // 5. Speed & Loop & Sleep controls
        await page.getByTestId('tts-speed-select').selectOption('1.5');
        await page.getByTestId('tts-loop-btn').click();
        await page.getByTestId('tts-sleep-select').selectOption('15');
        await page.getByTestId('tts-next-btn').click();
        await expect(page.getByTestId('tts-verse-indicator')).toContainText('John 3:3');

        // 6. Pause -> Resume -> Stop lifecycle
        await page.getByTestId('tts-play-btn').click();
        await expect(page.getByTestId('tts-play-btn')).toContainText('Resume');
        await page.getByTestId('tts-play-btn').click();
        await expect(page.getByTestId('tts-play-btn')).toContainText('Pause');
        await page.getByTestId('tts-stop-btn').click();
        await expect(page.getByTestId('tts-play-btn')).toContainText('Play');
        await expect(page.locator('[data-verse="3"]')).not.toHaveClass(/tts-active-verse/);

        // 7. Assert exact Web SpeechSynthesis API invocations
        const ttsLog = await page.evaluate(() => (window as unknown as { __ttsLog: Array<{ action: string; text?: string; rate?: number }> }).__ttsLog);
        const speakEvents = ttsLog.filter((e) => e.action === 'speak');
        expect(speakEvents.length).toBeGreaterThanOrEqual(3);
        expect(speakEvents[0].text?.toLowerCase()).toContain('pharisees');
        expect(speakEvents[speakEvents.length - 1].rate).toBe(1.5);
        expect(ttsLog.some((e) => e.action === 'pause')).toBe(true);
        expect(ttsLog.some((e) => e.action === 'resume')).toBe(true);
        expect(ttsLog.some((e) => e.action === 'cancel')).toBe(true);

        expect(pageErrors).toEqual([]);
    });

    test('Web & Desktop Full/Partial Highlights, Topics, Bookmarks & Notes (Guest & Sync Ready)', async ({ page }) => {
        const pageErrors: string[] = [];
        page.on('pageerror', (err) => pageErrors.push(err.message));

        await page.setViewportSize({ width: 1440, height: 900 });
        await page.goto('/read/KJV/John/3');
        await expect(page.locator('[data-verse="16"]')).toBeVisible();

        // 1. Click Verse 16 -> Instant 1-Click Full-Verse Highlight (Yellow)
        await page.locator('[data-verse="16"]').click({ position: { x: 18, y: 18 } });
        await expect(page.getByTestId('verse-action-popover')).toBeVisible();
        await page.getByTestId('highlight-swatch-yellow').click();
        await expect(page.locator('[data-verse="16"]')).toHaveClass(/bg-yellow-200/);

        // 2. Click Verse 17 -> Partial-Verse Word Range Highlight
        await page.locator('[data-verse="17"]').click({ position: { x: 18, y: 18 } });
        await page.getByTestId('popover-partial-btn').click();
        await page.getByTestId('partial-word-0').click();
        await page.getByTestId('partial-word-4').click();
        await page.getByTestId('partial-apply-btn').click();
        await expect(page.locator('[data-verse="17"] mark').first()).toBeVisible();

        // 3. Click Verse 16 -> Add Topic ("Salvation")
        await page.locator('[data-verse="16"]').click({ position: { x: 18, y: 18 } });
        await page.getByTestId('popover-topics-btn').click();
        await page.getByTestId('topic-new-input').fill('Salvation');
        await page.getByTestId('topic-create-btn').click();
        await expect(page.locator('[data-verse="16"]')).toContainText('#Salvation');

        // 4. Click Verse 16 -> Add Bookmark + Study Note
        await page.locator('[data-verse="16"]').click({ position: { x: 18, y: 18 } });
        await page.getByTestId('popover-bookmark-btn').click();
        await page.getByTestId('bookmark-save-btn').click();
        await expect(page.locator('[data-verse="16"]')).toContainText('Bookmarked');

        await page.locator('[data-verse="16"]').click({ position: { x: 18, y: 18 } });
        await page.getByTestId('popover-note-btn').click();
        await page.getByTestId('note-title-input').fill('Gospel Core');
        await page.getByTestId('note-content-input').fill('God so loved the world.');
        await page.getByTestId('note-save-btn').click();
        await expect(page.locator('[data-verse="16"]')).toContainText('Note: Gospel Core');

        // 5. Open popover on Verse 18 for visual screenshot showing all live badges + popover
        await page.locator('[data-verse="18"]').click({ position: { x: 18, y: 18 } });
        await expect(page.getByTestId('verse-action-popover')).toBeVisible();
        await snap(page, WEB_SHOT_DIR, '24_web_highlights_topics_notes.png');

        expect(pageErrors).toEqual([]);
    });
});
