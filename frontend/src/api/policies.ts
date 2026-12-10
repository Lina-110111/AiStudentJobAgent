import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  PolicyCategory,
  PolicyChunkRebuildResult,
  PolicyDetail,
  PolicyListItem,
  PolicyPageQuery,
  PolicyQaAnswer,
  PolicyQaPayload,
  PolicyQaRecord,
  PolicySavePayload
} from '@/types/policy'

export const policiesApi = {
  categories() {
    return http.get<PolicyCategory[]>('/policies/categories')
  },
  page(params: PolicyPageQuery) {
    return http.get<PageResult<PolicyListItem>>('/policies/page', { params })
  },
  search(keyword: string, limit = 10) {
    return http.get<PolicyListItem[]>('/policies/search', {
      params: { keyword, limit }
    })
  },
  detail(policyId: number) {
    return http.get<PolicyDetail>(`/policies/${policyId}`)
  },
  ask(payload: PolicyQaPayload) {
    return http.post<PolicyQaAnswer>('/policies/qa', payload)
  },
  history(page: number, size: number, conversationId?: string) {
    return http.get<PageResult<PolicyQaRecord>>('/policies/qa/history', {
      params: { page, size, conversationId }
    })
  },
  create(payload: PolicySavePayload) {
    return http.post<PolicyDetail>('/policies', payload)
  },
  update(policyId: number, payload: PolicySavePayload) {
    return http.put<PolicyDetail>(`/policies/${policyId}`, payload)
  },
  updateStatus(policyId: number, status: string) {
    return http.put<PolicyChunkRebuildResult>(`/policies/${policyId}/status`, {
      status
    })
  },
  rebuildChunks(policyId: number) {
    return http.post<PolicyChunkRebuildResult>(
      `/policies/${policyId}/chunks/rebuild`
    )
  }
}
