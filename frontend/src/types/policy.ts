export interface PolicyCategory {
  id: number
  categoryName: string
  description?: string | null
  policyCount: number
}

export interface PolicyListItem {
  id: number
  title: string
  categoryId: number
  categoryName?: string | null
  issuingDepartment?: string | null
  publishDate?: string | null
  status: string
  dataSource: string
  summary?: string
  updatedAt?: string | null
}

export interface PolicyDetail extends PolicyListItem {
  content: string
  sourceUrl?: string | null
  chunkCount: number
}

export interface PolicyPageQuery {
  page: number
  size: number
  keyword?: string
  categoryId?: number
  status?: string
}

export interface PolicySavePayload {
  categoryId: number
  title: string
  issuingDepartment?: string
  publishDate?: string | null
  content: string
  sourceUrl?: string
  status?: string
}

export interface PolicyChunkRebuildResult {
  policyId: number
  chunkCount: number
  indexStatus: string
}

export interface PolicyCitation {
  policyId: number
  title: string
  issuingDepartment?: string | null
  publishDate?: string | null
  sourceUrl?: string | null
  chunkNo?: number | null
  snippet: string
}

export interface PolicyQaAnswer {
  qaRecordId: number
  conversationId: string
  question: string
  answer: string
  sourceType: string
  modelName?: string | null
  answered: boolean
  notice?: string | null
  citations: PolicyCitation[]
}

export interface PolicyQaRecord {
  id: number
  conversationId: string
  question: string
  answer: string
  sourceType: string
  modelName?: string | null
  createdAt: string
  citations: PolicyCitation[]
}

export interface PolicyQaPayload {
  question: string
  conversationId?: string
}
