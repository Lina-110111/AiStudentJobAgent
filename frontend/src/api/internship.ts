import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  EvaluationSummary,
  InternshipActionResult,
  InternshipApplyPayload,
  InternshipCompanyOption,
  InternshipDetail,
  InternshipListItem,
  InternshipLogItem,
  InternshipQueryParams
} from '@/types/internship'

export const internshipApi = {
  listCompanies() {
    return http.get<InternshipCompanyOption[]>('/internships/companies')
  },
  page(params: InternshipQueryParams) {
    return http.get<PageResult<InternshipListItem>>('/internships/page', { params })
  },
  detail(id: number) {
    return http.get<InternshipDetail>(`/internships/${id}`)
  },
  create(payload: InternshipApplyPayload) {
    return http.post<InternshipActionResult>('/internships', payload)
  },
  update(id: number, payload: InternshipApplyPayload) {
    return http.put<InternshipActionResult>(`/internships/${id}`, payload)
  },
  resubmit(id: number) {
    return http.post<InternshipActionResult>(`/internships/${id}/resubmit`)
  },
  approve(id: number, comment?: string) {
    return http.post<InternshipActionResult>(`/internships/${id}/approve`, { comment: comment ?? null })
  },
  returnBack(id: number, comment: string) {
    return http.post<InternshipActionResult>(`/internships/${id}/return`, { comment })
  },
  reject(id: number, comment: string) {
    return http.post<InternshipActionResult>(`/internships/${id}/reject`, { comment })
  },
  complete(id: number) {
    return http.post<InternshipActionResult>(`/internships/${id}/complete`)
  },
  addLog(id: number, payload: { logDate: string; content: string }) {
    return http.post<InternshipLogItem>(`/internships/${id}/logs`, payload)
  },
  pageLogs(id: number, params: { page?: number; size?: number }) {
    return http.get<PageResult<InternshipLogItem>>(`/internships/${id}/logs`, { params })
  },
  reviewLog(logId: number, reviewComment: string) {
    return http.post<InternshipLogItem>(`/internships/logs/${logId}/review`, { reviewComment })
  },
  submitEvaluation(id: number, payload: { score: number; comment: string | null }) {
    return http.post<EvaluationSummary>(`/internships/${id}/evaluations`, payload)
  },
  summary(id: number) {
    return http.get<EvaluationSummary>(`/internships/${id}/summary`)
  }
}
