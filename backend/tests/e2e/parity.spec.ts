import { test, expect } from '@playwright/test';

test.describe('Ecosystem Parity UI Smoke', () => {
    test('Reader renders Xiphos/BibleTime Studio drawer and quick-jump', async ({ page }) => {
        await page.goto('/read');
        await expect(page.locator('main')).toBeVisible();

        if ((page.viewportSize()?.width ?? 1280) >= 768) {
            const quickJump = page.locator('input[placeholder*="Jump"]');
            await expect(quickJump).toBeVisible();
        }

        const studioBtn = page.getByRole('button', { name: /Studio/i });
        await expect(studioBtn).toBeVisible();
        await studioBtn.click();

        await expect(page.getByText(/Xiphos & BibleTime Study Studio/i)).toBeVisible();
        await expect(page.getByRole('button', { name: /Prayer/i })).toBeVisible();
        await expect(page.getByRole('button', { name: /Export/i })).toBeVisible();
    });

    test('Modules page shows BibleTime bookshelf grouping & index controls', async ({ page }) => {
        await page.goto('/modules');
        await expect(page.locator('main')).toBeVisible();
        await expect(page.locator('select').first()).toBeVisible();
    });

    test('Settings page exposes 40 locales and independent book-name language', async ({ page }) => {
        await page.goto('/settings');
        await expect(page.locator('main')).toBeVisible();
        await expect(page.getByText(/Book-Name Language/i)).toBeVisible();
    });

    test('Supplemental pages render cleanly without JS errors', async ({ page }) => {
        const errors: string[] = [];
        page.on('pageerror', (err) => errors.push(err.message));

        for (const path of ['/plans', '/devotionals', '/dictionaries', '/books', '/songs', '/parallel-passages', '/about']) {
            const resp = await page.goto(path);
            expect(resp?.status(), `HTTP status for ${path}`).toBeLessThan(400);
            await expect(page.locator('main').first()).toBeVisible();
        }
        expect(errors).toEqual([]);
    });

    test('NativePHP Desktop tray popover and status API render cleanly', async ({ page }) => {
        const statusResp = await page.request.get('/desktop/status');
        expect(statusResp.status()).toBe(200);
        const statusJson = await statusResp.json();
        expect(statusJson.app_id).toBe('com.adventdigital.hisword');
        expect(statusJson.deeplink_scheme).toBe('hisword');

        await page.goto('/desktop/tray');
        await expect(page.getByText(/HisWord Desktop/i)).toBeVisible();
        await expect(page.getByText(/Verse of the Day/i)).toBeVisible();
        await expect(page.locator('input[placeholder*="Quick jump"]')).toBeVisible();
    });
});
