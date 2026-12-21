import { http } from './http'

import type {
  ResumeContent,
  ResumeContentPayload,
  ResumeDetail,
  ResumeDiagnosis,
  ResumeListItem,
  ResumeQueryParams,
  ResumeTemplate,
  ResumeVersionItem
} from '@/types/resume'
import type { PageResult } from '@/types/api'
import { getToken } from '@/utils/token'

const baseURL = import.meta.env.VITE_API_BASE_URL || '/api/v1'

export const resumeApi = {
  pageResumes(params: ResumeQueryParams) {
    return http.get<PageResult<ResumeListItem>>('/resumes/page', { params })
  },
  getResume(id: number) {
    return http.get<ResumeDetail>(`/resumes/${id}`)
  },
  uploadResume(file: File, title?: string) {
    const formData = new FormData()
    formData.append('file', file)
    if (title) {
      formData.append('title', title)
    }
    return http.post<ResumeDetail>('/resumes/upload', formData)
  },
  /**
   * 分片上传完成后，用文件中心的 fileId 创建简历（成员2 接入点）。
   * 浏览器只上传一次字节，简历入库时服务端从文件中心复制。
   */
  uploadResumeByFile(fileId: number, title?: string) {
    const params = new URLSearchParams({ fileId: String(fileId) })
    if (title) {
      params.append('title', title)
    }
    return http.post<ResumeDetail>(`/resumes/upload-by-file?${params.toString()}`)
  },
  parseResume(id: number) {
    return http.post<ResumeDetail>(`/resumes/${id}/parse`)
  },
  updateResume(id: number, payload: ResumeContentPayload) {
    return http.put<ResumeDetail>(`/resumes/${id}`, payload)
  },
  deleteResume(id: number) {
    return http.delete<void>(`/resumes/${id}`)
  },
  diagnoseResume(id: number, targetPosition?: string) {
    return http.post<ResumeDiagnosis>(`/resumes/${id}/diagnose`, {
      targetPosition: targetPosition || null
    })
  },
  getLatestDiagnosis(id: number) {
    return http.get<ResumeDiagnosis>(`/resumes/${id}/report`)
  },
  listTemplates() {
    return http.get<ResumeTemplate[]>('/resumes/templates')
  },
  listVersions(id: number) {
    return http.get<ResumeVersionItem[]>(`/resumes/${id}/versions`)
  },
  getVersionContent(id: number, versionNo: number) {
    return http.get<ResumeContent>(`/resumes/${id}/versions/${versionNo}`)
  }
}

/**
 * 预览或下载简历原文件。
 * 文件接口需要携带 JWT，因此先用 fetch 取回二进制再交给浏览器打开。
 */
export async function openResumeFile(id: number) {
  const token = getToken()
  const response = await fetch(`${baseURL}/resumes/${id}/file`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })
  if (!response.ok) {
    throw new Error('简历原文件获取失败，请稍后重试')
  }
  const contentType = response.headers.get('content-type') || ''
  // 文本类文件必须显式声明 UTF-8，否则浏览器（中文 Windows）会用本地 GBK 解码，预览出现乱码
  const blob = contentType.startsWith('text/plain')
    ? new Blob([await response.text()], { type: 'text/plain;charset=utf-8' })
    : await response.blob()
  const url = URL.createObjectURL(blob)
  window.open(url, '_blank')
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}