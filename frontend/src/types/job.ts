export type JobStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED'

export type ApplicationStatus =
  | 'PENDING'
  | 'REVIEWING'
  | 'INTERVIEW'
  | 'OFFERED'
  | 'REJECTED'
  | 'WITHDRAWN'

export interface JobPostItem {
  id: number
  companyId: number
  companyName: string | null
  publisherId: number
  jobName: string
  jobType: string | null
  city: string | null
  educationRequirement: string | null
  salaryMin: number | null
  salaryMax: number | null
  jobDescription: string | null
  requirements: string | null
  deadline: string | null
  status: JobStatus
  createdAt: string
  updatedAt: string | null
  applied: boolean
  matchScore: number | null
}

export interface JobMatchResult {
  jobId: number
  jobName: string
  companyName: string | null
  resumeId: number | null
  resumeTitle: string | null
  resumeVersionId: number | null
  resumeVersionNo: number | null
  matchScore: number
  skillMatch: string
  educationMatch: string
  intentionMatch: string
  matchReasons: string[]
  improvementSuggestions: string[]
  sourceType: 'AI' | 'RULE' | 'HYBRID'
  modelName: string
  createdAt: string | null
  disclaimer: string
}

export interface JobApplicationItem {
  id: number
  jobId: number
  jobName: string
  companyName: string | null
  studentId: number
  studentName: string | null
  studentNo: string | null
  resumeId: number | null
  resumeVersionId: number | null
  status: ApplicationStatus
  appliedAt: string
  updatedAt: string | null
}

export interface CompanyOption {
  id: number
  companyName: string
}

export interface JobPostPayload {
  companyId: number | null
  jobName: string
  jobType: string | null
  city: string | null
  educationRequirement: string | null
  salaryMin: number | null
  salaryMax: number | null
  jobDescription: string | null
  requirements: string | null
  deadline: string | null
  status: JobStatus
}

export interface JobQueryParams {
  keyword?: string
  city?: string
  jobType?: string
  status?: string
  mine?: boolean
  page?: number
  size?: number
}

export interface JobApplicationQuery {
  status?: string
  jobId?: number
  page?: number
  size?: number
}

export const JOB_STATUS_OPTIONS: Record<JobStatus, { label: string; type: 'info' | 'success' | 'warning' }> = {
  DRAFT: { label: '草稿', type: 'info' },
  PUBLISHED: { label: '已发布', type: 'success' },
  CLOSED: { label: '已关闭', type: 'warning' }
}

export const APPLICATION_STATUS_OPTIONS: Record<
  ApplicationStatus,
  { label: string; type: 'info' | 'success' | 'warning' | 'danger' }
> = {
  PENDING: { label: '待处理', type: 'info' },
  REVIEWING: { label: '筛选中', type: 'warning' },
  INTERVIEW: { label: '面试中', type: 'warning' },
  OFFERED: { label: '已录用', type: 'success' },
  REJECTED: { label: '未通过', type: 'danger' },
  WITHDRAWN: { label: '已撤回', type: 'info' }
}
