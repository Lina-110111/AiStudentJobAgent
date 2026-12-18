import { http } from './http'

import type {
  IndexStatusView,
  JobSearchHitView,
  JobSearchParams,
  PolicySearchHitView,
  PolicySearchParams,
  SearchPageResult
} from '@/types/search'

/**
 * 全文检索接口（成员3）：
 * GET  /api/v1/search/jobs         岗位中文全文检索
 * GET  /api/v1/search/policies     政策中文全文检索
 * GET  /api/v1/search/index/status 索引状态
 * POST /api/v1/search/index/jobs/rebuild     重建岗位索引
 * POST /api/v1/search/index/policies/rebuild 重建政策索引
 */
export const searchApi = {
  searchJobs(params: JobSearchParams) {
    return http.get<SearchPageResult<JobSearchHitView>>('/search/jobs', { params })
  },
  searchPolicies(params: PolicySearchParams) {
    return http.get<SearchPageResult<PolicySearchHitView>>('/search/policies', { params })
  },
  indexStatus() {
    return http.get<IndexStatusView[]>('/search/index/status')
  },
  rebuildJobs() {
    return http.post<IndexStatusView>('/search/index/jobs/rebuild')
  },
  rebuildPolicies() {
    return http.post<IndexStatusView>('/search/index/policies/rebuild')
  }
}
