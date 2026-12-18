export interface SearchPageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
  /** 最后一条命中的排序值数组，下一页作为 searchAfter 回传；为 null 表示已到末页 */
  lastSort: unknown[] | null
}

export type HighlightMap = Record<string, string[]> | null

export interface JobSearchHitView {
  id: number
  jobName: string
  jobType: string | null
  city: string | null
  educationRequirement: string | null
  salaryMin: number | null
  salaryMax: number | null
  companyName: string | null
  deadline: number | null
  createdAt: number | null
  score: number | null
  highlight: HighlightMap
}

export interface PolicySearchHitView {
  id: number
  title: string
  issuingDepartment: string | null
  publishDate: number | null
  sourceUrl: string | null
  status: string | null
  categoryId: number | null
  createdAt: number | null
  score: number | null
  highlight: HighlightMap
}

export interface IndexStatusView {
  index: string
  exists: boolean
  documentCount: number
}

export interface JobSearchParams {
  keyword?: string
  city?: string
  jobType?: string
  status?: string
  page?: number
  size?: number
  searchAfter?: string
}

export interface PolicySearchParams {
  keyword?: string
  categoryId?: number
  status?: string
  page?: number
  size?: number
  searchAfter?: string
}
