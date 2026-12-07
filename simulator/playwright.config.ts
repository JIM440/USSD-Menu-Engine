import {defineConfig} from '@playwright/test';
export default defineConfig({
 testDir:'./tests',
 use:{channel:process.env.PLAYWRIGHT_CHANNEL||undefined},
 webServer:{command:'npm run start',url:process.env.UI_BASE_URL||'http://localhost:3000',reuseExistingServer:!process.env.CI},
});
