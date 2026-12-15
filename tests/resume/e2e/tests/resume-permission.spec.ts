import { expect, test } from '@playwright/test'
import { apiLogin, createResumeByApi, deleteResumeByApi } from './support/api'
import { COUNSELOR, login, STUDENT } from './support/login'
import { shot } from './support/shots'

/**
 * 智能简历模块的权限端到端用例：
 * 辅导员只能只读查看数据范围内学生的简历，且不能上传、不能编辑、不能诊断。
 */
test.describe('智能简历模块 - 辅导员只读权限', () => {
  test('辅导员未指定学生时给出提示且不能上传', async ({ page }) => {
    await login(page, COUNSELOR.account, COUNSELOR.password)
    await page.goto('/resumes')

    await expect(page.getByText('学生简历').first()).toBeVisible()
    await expect(page.getByText('请先选择学生')).toBeVisible()
    await expect(page.getByRole('button', { name: '上传简历' })).toHaveCount(0)
    await shot(page, '11-辅导员未指定学生时的提示')
  })

  test('辅导员按 studentId 只读查看学生简历', async ({ page }) => {
    const student = await apiLogin(STUDENT.account, STUDENT.password)
    const resumeId = await createResumeByApi(student.token, 'E2E-辅导员只读校验简历')

    try {
      await login(page, COUNSELOR.account, COUNSELOR.password)
      await page.goto(`/resumes?studentId=${student.userId}`)
      await expect(page.getByText('E2E-辅导员只读校验简历').first()).toBeVisible()
      await expect(page.getByRole('button', { name: '上传简历' })).toHaveCount(0)

      await page.getByRole('button', { name: '详情' }).first().click()
      await expect(page).toHaveURL(new RegExp(`/resumes/${resumeId}$`))
      await expect(page.getByText('E2E-辅导员只读校验简历').first()).toBeVisible()
      // 只读角色看不到编辑与诊断入口
      await expect(page.getByRole('button', { name: '在线编辑' })).toHaveCount(0)
      await expect(page.getByRole('button', { name: '开始诊断' })).toHaveCount(0)
      await expect(page.getByRole('button', { name: '重新解析' })).toHaveCount(0)
      await shot(page, '12-辅导员只读详情页')
    } finally {
      await deleteResumeByApi(student.token, resumeId)
      await student.api.dispose()
    }
  })
})