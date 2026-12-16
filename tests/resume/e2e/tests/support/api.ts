import { request, type APIRequestContext } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, join } from 'node:path'

const API_BASE = process.env.E2E_API_BASE ?? 'http://localhost:8080'
const currentDir = dirname(fileURLToPath(import.meta.url))
export const FIXTURE_RESUME = join(currentDir, '..', 'fixtures', 'sample-resume.txt')

/** 通过后端接口登录，返回 token 与用户 ID（供造数据 / 清理使用） */
export async function apiLogin(account: string, password: string) {
  const api = await request.newContext({ baseURL: API_BASE })
  const captchaResponse = await api.post('/api/v1/auth/captcha', { data: { type: 'MATH', scene: 'LOGIN' } })
  const captcha = await captchaResponse.json()
  const prompt: string = captcha.data.prompt
  const matched = prompt.match(/(\d+)\s*([+-])\s*(\d+)/)
  if (!matched) {
    throw new Error(`无法解析验证码题面: ${prompt}`)
  }
  const answer = matched[2] === '+' ? Number(matched[1]) + Number(matched[3]) : Number(matched[1]) - Number(matched[3])
  const loginResponse = await api.post('/api/v1/auth/login', {
    data: {
      account,
      password,
      captchaChallengeId: captcha.data.challengeId,
      captchaAnswer: String(answer)
    }
  })
  const login = await loginResponse.json()
  if (login.code !== 200) {
    throw new Error(`接口登录失败: ${login.message}`)
  }
  return {
    api,
    token: login.data.accessToken as string,
    userId: login.data.user.userId as number
  }
}

/** 用接口直接造一份已解析（READY）的简历，供只读角色用例使用 */
export async function createResumeByApi(token: string, title: string) {
  const api = await request.newContext({ baseURL: API_BASE })
  const response = await api.post('/api/v1/resumes/upload', {
    headers: { Authorization: `Bearer ${token}` },
    multipart: {
      file: {
        name: 'sample-resume.txt',
        mimeType: 'text/plain',
        buffer: readFileSync(FIXTURE_RESUME)
      },
      title
    }
  })
  const body = await response.json()
  if (body.code !== 200) {
    throw new Error(`构造简历失败: ${body.message}`)
  }
  await api.dispose()
  return body.data.id as number
}

/** 清理接口造出来的简历 */
export async function deleteResumeByApi(token: string, resumeId: number) {
  const api = await request.newContext({ baseURL: API_BASE })
  await api.delete(`/api/v1/resumes/${resumeId}`, { headers: { Authorization: `Bearer ${token}` } })
  await api.dispose()
}