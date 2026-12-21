import { expect, test, type Page } from '@playwright/test'

/**
 * 政策问答与就业数据模块 · 端到端测试
 * 覆盖：登录（含算术验证码）、政策中心、政策智能问答、政策管理、就业数据看板、菜单权限
 */
const ADMIN = { account: process.env.E2E_ADMIN_ACCOUNT ?? 'admin_demo' }
const STUDENT = { account: process.env.E2E_STUDENT_ACCOUNT ?? 'student_demo' }

/**
 * TEST ONLY：演示口令不得写死在仓库中，运行时通过环境变量注入。
 * 示例：$env:E2E_ADMIN_PASSWORD="<本机演示口令>" 后执行 npm run test:e2e
 */
function demoPassword(envKey: 'E2E_ADMIN_PASSWORD' | 'E2E_STUDENT_PASSWORD'): string {
  const value = process.env[envKey]
  if (!value) {
    throw new Error(`缺少环境变量 ${envKey}，请通过环境变量提供演示口令（TEST ONLY）。`)
  }
  return value
}

/** 解析算术验证码，例如 "7 + 2 = ?" → 9 */
function solveCaptcha(prompt: string): number {
  const m = prompt.match(/(\d+)\s*([+\-*])\s*(\d+)/)
  if (!m) throw new Error(`无法解析验证码题目: ${prompt}`)
  const a = Number(m[1])
  const b = Number(m[3])
  return m[2] === '+' ? a + b : m[2] === '-' ? a - b : a * b
}

async function login(page: Page, account: string, password: string) {
  await page.goto('/login')

  const captchaImg = page.locator('.math-captcha img')
  await expect(captchaImg).toBeVisible()
  const prompt = (await captchaImg.getAttribute('alt')) ?? ''

  await page.getByPlaceholder('用户名或邮箱').fill(account)
  await page.getByPlaceholder('请输入密码').fill(password)
  await page.getByPlaceholder('请输入计算结果').fill(String(solveCaptcha(prompt)))
  await page.getByRole('button', { name: '登录', exact: true }).click()

  await expect(page).not.toHaveURL(/\/login/, { timeout: 30_000 })
}

test.describe('管理员：政策问答与就业数据模块', () => {
  test('登录后可访问 4 个功能页面', async ({ page }) => {
    await login(page, ADMIN.account, demoPassword('E2E_ADMIN_PASSWORD'))

    // 1. 政策中心
    await page.goto('/policies')
    await expect(page.getByText('就业政策中心').first()).toBeVisible()
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()

    // 2. 政策智能问答（真实调用 RAG，可能较慢）
    await page.goto('/policies/qa')
    await page
      .getByPlaceholder('请输入就业政策问题，例如：求职创业补贴怎么申请？')
      .fill('大学生创业有哪些税收优惠？')
    await page.getByRole('button', { name: /发送问题/ }).click()
    await expect(page.getByText('政策来源')).toBeVisible({ timeout: 90_000 })

    // 3. 政策知识库管理（管理员）
    await page.goto('/policies/manage')
    await expect(page.getByText('政策知识库管理').first()).toBeVisible()
    await expect(page.locator('.el-table__body tr').first()).toBeVisible()

    // 4. 就业数据看板（含图表）
    await page.goto('/dashboard/employment')
    await expect(page.getByText('就业数据看板').first()).toBeVisible()
    await expect(page.locator('canvas').first()).toBeVisible({ timeout: 30_000 })
  })
})

test.describe('学生：菜单与接口权限', () => {
  test('学生看不到政策管理入口，直接访问被拦截到 403', async ({ page }) => {
    await login(page, STUDENT.account, demoPassword('E2E_STUDENT_PASSWORD'))

    // 侧边栏不应出现管理入口
    await expect(page.getByText('政策知识库管理')).toHaveCount(0)

    // 直接访问管理页 → 被路由守卫拦到 /403
    await page.goto('/policies/manage')
    await expect(page).toHaveURL(/\/403/)
  })
})
