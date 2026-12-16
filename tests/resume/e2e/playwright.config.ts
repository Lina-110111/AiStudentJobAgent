import { defineConfig } from '@playwright/test'

/**
 * 智能简历模块端到端测试配置。
 * 默认使用本机已安装的 Edge（channel=msedge），无需额外下载浏览器内核；
 * 如需改用 Chrome 或 Playwright 自带内核，设置环境变量 E2E_CHANNEL=chrome / chromium。
 */
export default defineConfig({
  testDir: './tests',
  timeout: Number(process.env.E2E_TIMEOUT ?? 120_000),
  expect: { timeout: 20_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [
    ['list'],
    ['html', { outputFolder: 'playwright-report', open: 'never' }],
    ['json', { outputFile: 'results/playwright-results.json' }]
  ],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:5173',
    channel: process.env.E2E_CHANNEL ?? 'msedge',
    viewport: { width: 1440, height: 900 },
    locale: 'zh-CN',
    headless: process.env.E2E_HEADED ? false : true,
    launchOptions: { slowMo: Number(process.env.E2E_SLOWMO ?? 0) },
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
    video: process.env.E2E_VIDEO === '1' ? 'on' : 'off'
  }
})