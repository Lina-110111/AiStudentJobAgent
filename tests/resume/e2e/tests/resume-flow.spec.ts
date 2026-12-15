import { expect, test } from '@playwright/test'
import { FIXTURE_RESUME } from './support/api'
import { login, STUDENT } from './support/login'
import { shot } from './support/shots'

/**
 * 智能简历模块（成员2）端到端主流程。
 * 覆盖：登录 → 我的简历 → 上传（自动解析）→ 详情 → AI 诊断 → 在线编辑保存新版本
 *       → 历史版本查看 → 重新解析 → 原文件预览 → 删除。
 */
test.describe('智能简历模块 - 学生端完整业务闭环', () => {
  test('上传→解析→诊断→编辑→版本→预览→删除', async ({ page }) => {
    // 每次运行用唯一标题，避免上一次残留的数据干扰断言
    const uploadTitle = `E2E-${Date.now()}-Java后端实习`
    const editedTitle = `${uploadTitle}-已编辑`

    await login(page, STUDENT.account, STUDENT.password)
    await shot(page, '01-学生登录成功')

    // 1. 进入我的简历
    await page.goto('/resumes')
    await expect(page.getByText('我的简历').first()).toBeVisible()
    await expect(page.getByRole('button', { name: '上传简历' })).toBeVisible()
    await shot(page, '02-我的简历列表')

    // 2. 上传简历（后端上传后自动解析，状态直接变为可投递）
    await page.getByRole('button', { name: '上传简历' }).click()
    const uploadDialog = page.locator('.el-dialog').filter({ hasText: '上传简历' }).first()
    await expect(uploadDialog).toBeVisible()
    await uploadDialog.locator('input[type="file"]').setInputFiles(FIXTURE_RESUME)
    await uploadDialog.getByPlaceholder('不填写则使用文件名').fill(uploadTitle)
    await shot(page, '03-上传简历弹窗')
    await uploadDialog.getByRole('button', { name: '上传并解析' }).click()

    // 3. 上传成功后自动跳转详情页
    await expect(page).toHaveURL(/\/resumes\/\d+$/, { timeout: 60_000 })
    await expect(page.getByText('可投递').first()).toBeVisible()
    await expect(page.getByText('解析成功').first()).toBeVisible()
    await expect(page.getByText(uploadTitle).first()).toBeVisible()
    await expect(page.getByText('结构化内容')).toBeVisible()
    await expect(page.getByText('黄艺艺').first()).toBeVisible()
    await shot(page, '04-详情页解析结果')

    // 4. AI 诊断
    await page.getByPlaceholder('目标岗位，例如：Java 后端开发实习生').fill('Java 后端开发实习生')
    await page.getByRole('button', { name: '开始诊断' }).click()
    await expect(page.getByText('综合得分', { exact: true })).toBeVisible()
    await expect(page.getByText('简历优势', { exact: true })).toBeVisible()
    await expect(page.getByText('待改进项', { exact: true })).toBeVisible()
    await expect(page.getByText('修改建议', { exact: true })).toBeVisible()
    await shot(page, '05-AI诊断报告')

    // 5. 在线编辑并保存为新版本
    await page.getByRole('button', { name: '在线编辑' }).click()
    await expect(page).toHaveURL(/\/resumes\/\d+\/edit$/)
    await expect(page.getByText('简历模板')).toBeVisible()
    await page
      .locator('.el-form-item')
      .filter({ hasText: '简历标题' })
      .first()
      .locator('input')
      .fill(editedTitle)
    await page.getByRole('button', { name: '保存为新版本' }).first().click()
    await expect(page.getByText('简历已保存为新版本').first()).toBeVisible()
    await expect(page).toHaveURL(/\/resumes\/\d+$/, { timeout: 30_000 })

    // 6. 历史版本：编辑后应出现 v2
    await expect(page.getByText(/v2 · 模板/)).toBeVisible()
    await shot(page, '06-编辑保存后出现v2')
    await page.getByRole('button', { name: '查看该版本' }).first().click()
    const versionDialog = page.locator('.el-dialog').filter({ hasText: '历史版本' }).first()
    await expect(versionDialog).toBeVisible()
    await expect(versionDialog.getByText(/姓名：/)).toBeVisible()
    await shot(page, '07-历史版本内容弹窗')
    await page.keyboard.press('Escape')

    // 7. 重新解析：追加新版本，出现 v3
    await page.getByRole('button', { name: '重新解析' }).click()
    await expect(page.getByText('简历已重新解析').first()).toBeVisible()
    await expect(page.getByText(/v3 · 模板/)).toBeVisible()
    await shot(page, '08-重新解析后出现v3')

    // 8. 预览原文件：新开 blob 标签页
    const popupPromise = page.waitForEvent('popup', { timeout: 20_000 })
    await page.getByRole('button', { name: '预览原文件' }).click()
    const popup = await popupPromise
    await expect(popup).toHaveURL(/^blob:/)
    await popup.close()

    // 9. 删除简历（同时清理测试数据）
    await page.goto('/resumes')
    await page.getByRole('button', { name: '删除' }).first().click()
    await shot(page, '09-删除二次确认')
    await page.getByRole('button', { name: '确认删除' }).click()
    await expect(page.getByText('简历已删除').first()).toBeVisible()
    await expect(page.getByText(editedTitle)).toHaveCount(0)
    await shot(page, '10-删除后列表不再出现')
  })
})