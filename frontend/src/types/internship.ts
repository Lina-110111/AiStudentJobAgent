export type InternshipStatus =
  | 'PENDING'
  | 'IN_REVIEW'
  | 'RETURNED'
  | 'PASSED'
  | 'REJECTED'
  | 'COMPLETED'

export type WorkflowStatus = 'RUNNING' | 'PASSED' | 'RETURNED' | 'REJECTED' | 'CANCELED'

export type ApprovalAction = 'SUBMIT' | 'RESUBMIT' | 'APPROVE' | 'RETURN' | 'REJECT'

export type EvaluationType = 'COMPANY' | 'SCHOOL' | 'STUDENT'

export interface InternshipListItem {
  id: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  className: string | null
  companyName: string
  positionName: string
  startDate: string | null
  endDate: string | null
  status: InternshipStatus
  currentNodeName: string | null
  createdAt: string | null
  companyId: number | null
  jobId: number | null
}

export interface WorkflowNodeInfo {
  nodeCode: string
  nodeName: string
  approverRole: string | null
}

export interface ApprovalRecordItem {
  nodeCode: string
  nodeName: string | null
  approverName: string | null
  action: ApprovalAction | null
  comment: string | null
  createdAt: string | null
}

export interface InternshipActions {
  canApprove: boolean
  canReturn: boolean
  canReject: boolean
  canEdit: boolean
  canResubmit: boolean
  canAddLog: boolean
  canEvaluate: boolean
  canComplete: boolean
}

export interface EvaluationItem {
  evaluatorType: EvaluationType | null
  evaluatorName: string | null
  score: number | null
  comment: string | null
  createdAt: string | null
}

export interface EvaluationSummary {
  evaluations: EvaluationItem[]
  weights: Record<string, number>
  weightedScore: number | null
  completed: boolean
  evaluatedCount: number
}

export interface InternshipDetail {
  id: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  collegeName: string | null
  className: string | null
  companyName: string
  positionName: string
  mentorName: string | null
  counselorName: string | null
  startDate: string | null
  endDate: string | null
  description: string | null
  status: InternshipStatus
  workflowStatus: WorkflowStatus | null
  currentNode: WorkflowNodeInfo | null
  timeline: ApprovalRecordItem[]
  actions: InternshipActions
  logCount: number
  evaluation: EvaluationSummary | null
  companyId: number | null
  jobId: number | null
}

export interface InternshipActionResult {
  id: number
  status: InternshipStatus
  currentNodeCode: string | null
  currentNodeName: string | null
  workflowStatus: WorkflowStatus | null
}

export interface InternshipLogItem {
  id: number
  internshipId: number
  studentName: string | null
  logDate: string
  content: string
  reviewComment: string | null
  reviewerName: string | null
  reviewedAt: string | null
  createdAt: string | null
}

export interface InternshipCompanyOption {
  id: number
  companyName: string
}

export interface InternshipApplyPayload {
  companyId: number | null
  jobId: number | null
  positionName: string
  mentorName: string | null
  startDate: string
  endDate: string
  description: string | null
}

export interface InternshipQueryParams {
  status?: string
  keyword?: string
  onlyMine?: boolean
  page?: number
  size?: number
}

export const INTERNSHIP_STATUS_OPTIONS: Record<
  InternshipStatus,
  { label: string; type: 'info' | 'success' | 'warning' | 'danger' }
> = {
  PENDING: { label: '待提交', type: 'info' },
  IN_REVIEW: { label: '审批中', type: 'warning' },
  RETURNED: { label: '已退回', type: 'danger' },
  PASSED: { label: '审批通过', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  COMPLETED: { label: '实习结束', type: 'info' }
}

export const APPROVAL_ACTION_LABELS: Record<ApprovalAction, string> = {
  SUBMIT: '提交申请',
  RESUBMIT: '重新提交',
  APPROVE: '审批通过',
  RETURN: '退回修改',
  REJECT: '驳回申请'
}

export const EVALUATION_TYPE_LABELS: Record<EvaluationType, string> = {
  COMPANY: '企业导师',
  SCHOOL: '校方（辅导员/院系）',
  STUDENT: '学生自评'
}

export const WORKFLOW_STATUS_LABELS: Record<WorkflowStatus, string> = {
  RUNNING: '审批中',
  PASSED: '审批通过',
  RETURNED: '已退回',
  REJECTED: '已驳回',
  CANCELED: '已取消'
}
