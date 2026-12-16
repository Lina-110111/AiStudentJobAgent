import { http } from './http'

import type {
  ApplicationStatus,
  CompanyOption,
  JobApplicationItem,
  JobApplicationQuery,
  JobMatchResult,
  JobPostItem,
  JobPostPayload,
  JobQueryParams
} from '@/types/job'
import type { PageResult } from '@/types/api'

export const jobApi = {
  pageJobs(params: JobQueryParams) {
    return http.get<PageResult<JobPostItem>>('/jobs/page', { params })
  },
  getJob(id: number) {
    return http.get<JobPostItem>(`/jobs/${id}`)
  },
  listCompanies() {
    return http.get<CompanyOption[]>('/jobs/companies')
  },
  createJob(payload: JobPostPayload) {
    return http.post<JobPostItem>('/jobs', payload)
  },
  updateJob(id: number, payload: JobPostPayload) {
    return http.put<JobPostItem>(`/jobs/${id}`, payload)
  },
  deleteJob(id: number) {
    return http.delete<void>(`/jobs/${id}`)
  },
  matchJob(id: number, resumeId?: number | null) {
    return http.post<JobMatchResult>(`/jobs/${id}/match`, { resumeId: resumeId ?? null })
  },
  applyJob(id: number, resumeId?: number | null) {
    return http.post<JobApplicationItem>(`/jobs/${id}/apply`, { resumeId: resumeId ?? null })
  },
  pageApplications(params: JobApplicationQuery) {
    return http.get<PageResult<JobApplicationItem>>('/jobs/applications', { params })
  },
  updateApplicationStatus(id: number, status: ApplicationStatus) {
    return http.put<JobApplicationItem>(`/jobs/applications/${id}/status`, { status })
  },
  withdrawApplication(id: number) {
    return http.post<JobApplicationItem>(`/jobs/applications/${id}/withdraw`)
  }
}
