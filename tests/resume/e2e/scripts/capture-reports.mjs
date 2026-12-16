import { chromium } from '@playwright/test'
import { mkdirSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

/**
 * 把 HTML 测试报告截成图片，方便直接贴给老师或放进文档。
 * 用法：node scripts/capture-reports.mjs <报告html路径> <输出png路径> [...]
 */
const here = dirname(fileURLToPath(import.meta.url))
const pairs = process.argv.slice(2)
if (pairs.length === 0 || pairs.length % 2 !== 0) {
  console.error('用法: node scripts/capture-reports.mjs <html> <png> [<html> <png> ...]')
  process.exit(1)
}

const browser = await chromium.launch({ channel: process.env.E2E_CHANNEL ?? 'msedge' })

for (let index = 0; index < pairs.length; index += 2) {
  const source = resolve(here, '..', pairs[index])
  const target = resolve(here, '..', pairs[index + 1])
  mkdirSync(dirname(target), { recursive: true })

  const page = await browser.newPage({ viewport: { width: 1500, height: 1000 } })
  await page.goto(pathToFileURL(source).href)
  await page.waitForTimeout(2000)
  await page.screenshot({ path: target, fullPage: true })
  console.log(`已截图 ${source} -> ${target}`)
  await page.close()
}

await browser.close()