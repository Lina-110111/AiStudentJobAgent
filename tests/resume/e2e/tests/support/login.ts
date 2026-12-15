import { expect, type Page } from '@playwright/test'

export const STUDENT = { account: 'student_demo', password: 'Student@123' }
export const COUNSELOR = { account: 'counselor_demo', password: 'Student@123' }

/** 从验证码 SVG 的 alt 文本里解出算术题答案，例如 "18 - 6 = ?" → "12" */
export async function solveMathCaptcha(page: Page): Promise<string> {
  const image = page.locator('.math-captcha img')
  await image.waitFor({ state: 'visible' })
  const alt = (await image.getAttribute('alt')) ?? ''
  const matched = alt.match(/(\d+)\s*([+-])\s*(\d+)/)
  if (!matched) {
    throw new Error(`无法解析验证码题面: ${alt}`)
  }
  const left = Number(matched[1])
  const right = Number(matched[3])
  return String(matched[2] === '+' ? left + right : left - right)
}

/** 通过登录页完成真实登录（含算术验证码） */
export async function login(page: Page, account: string, password: string): Promise<void> {
  await page.goto('/login')
  await page.getByPlaceholder('用户名或邮箱').fill(account)
  await page.getByPlaceholder('请输入密码').fill(password)
  const answer = await solveMathCaptcha(page)
  await page.getByPlaceholder('请输入计算结果').fill(answer)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page).not.toHaveURL(/\/login/, { timeout: 30_000 })
  await expect(page.getByText('登录成功').first()).toBeVisible()
}