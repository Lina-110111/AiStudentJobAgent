import { mkdirSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import type { Page } from '@playwright/test'

const currentDir = dirname(fileURLToPath(import.meta.url))
const shotDir = join(currentDir, '..', '..', 'results', 'screenshots')

/**
 * 演示用截图：只在 E2E_SHOTS=1 时生成，便于向老师展示“测了哪些步骤”，
 * 平时跑用例不产生多余文件。
 */
export async function shot(page: Page, name: string): Promise<void> {
  if (process.env.E2E_SHOTS !== '1') {
    return
  }
  mkdirSync(shotDir, { recursive: true })
  await page.screenshot({ path: join(shotDir, `${name}.png`), fullPage: true })
}