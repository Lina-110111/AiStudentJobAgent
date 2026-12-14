export interface ResumeBasicInfo {
  name: string
  phone: string
  email: string
  city: string
  jobIntention: string
}

export interface ResumeEducationItem {
  school: string
  major: string
  degree: string
  startDate: string
  endDate: string
  description: string
}

export interface ResumeExperienceItem {
  company: string
  position: string
  startDate: string
  endDate: string
  description: string
}

export interface ResumeProjectItem {
  projectName: string
  role: string
  startDate: string
  endDate: string
  description: string
}

export interface ResumeContent {
  templateCode: string
  basic: ResumeBasicInfo | null
  education: ResumeEducationItem[]
  experience: ResumeExperienceItem[]
  project: ResumeProjectItem[]
  skills: string[]
  selfEvaluation: string | null
}

export interface ResumeDiagnosisDimension {
  name: string
  score: number
  comment: string
}

export interface ResumeDiagnosis {
  id: number
  resumeId: number
  targetPosition: string | null
  score: number
  advantages: string[]
  weaknesses: string[]
  suggestions: string[]
  summary: string | null
  dimensions: ResumeDiagnosisDimension[]
  sourceType: 'AI' | 'RULE' | 'HYBRID'
  modelName: string | null
  createdAt: string
  disclaimer: string | null
}

export interface ResumeListItem {
  id: number
  userId: number
  studentName: string | null
  title: string
  fileName: string
  fileType: string
  status: string
  templateCode: string
  parseStatus: string | null
  parseMessage: string | null
  latestScore: number | null
  latestVersionNo: number | null
  createdAt: string
  updatedAt: string | null
}

export interface ResumeDetail {
  id: number
  userId: number
  studentName: string | null
  title: string
  fileName: string
  fileType: string
  status: string
  templateCode: string
  content: ResumeContent
  latestVersionNo: number | null
  rawText: string | null
  parseStatus: string | null
  parseMessage: string | null
  parsedAt: string | null
  latestDiagnosis: ResumeDiagnosis | null
  canEdit: boolean
  downloadUrl: string | null
  createdAt: string
  updatedAt: string | null
}

export interface ResumeTemplate {
  code: string
  name: string
  description: string
  suitableFor: string
  accentColor: string
}

export interface ResumeVersionItem {
  versionNo: number
  templateCode: string
  createdAt: string
}

export interface ResumeContentPayload {
  title: string
  templateCode: string
  basic: ResumeBasicInfo
  education: ResumeEducationItem[]
  experience: ResumeExperienceItem[]
  project: ResumeProjectItem[]
  skills: string[]
  selfEvaluation: string
}

export interface ResumeQueryParams {
  keyword?: string
  studentId?: number
  page?: number
  size?: number
}

export const RESUME_STATUS_OPTIONS = {
  DRAFT: { label: '草稿', type: 'info' },
  READY: { label: '可投递', type: 'success' }
} as const

export const RESUME_PARSE_STATUS_OPTIONS = {
  PENDING: { label: '待解析', type: 'info' },
  PROCESSING: { label: '解析中', type: 'warning' },
  SUCCESS: { label: '解析成功', type: 'success' },
  FAILED: { label: '解析失败', type: 'danger' }
} as const

export const DIAGNOSIS_SOURCE_LABELS: Record<string, string> = {
  AI: '大模型诊断',
  RULE: '本地规则诊断',
  HYBRID: '混合诊断'
}

export function emptyBasicInfo(): ResumeBasicInfo {
  return { name: '', phone: '', email: '', city: '', jobIntention: '' }
}

export function emptyEducation(): ResumeEducationItem {
  return { school: '', major: '', degree: '', startDate: '', endDate: '', description: '' }
}

export function emptyExperience(): ResumeExperienceItem {
  return { company: '', position: '', startDate: '', endDate: '', description: '' }
}

export function emptyProject(): ResumeProjectItem {
  return { projectName: '', role: '', startDate: '', endDate: '', description: '' }
}