/**
 * 【AI 面试训练模块】面试训练前端类型定义
 * 功能：集中定义场次、题目、评分、报告等接口结构与场景/状态的中文标签、下拉选项。
 * 逻辑：页面与 api 层共用，字段名与后端 VO 保持一致，避免各处重复声明。
 */

export type InterviewSceneType = 'TECH' | 'MANAGEMENT' | 'COMPREHENSIVE'

export type InterviewStatus = 'IN_PROGRESS' | 'FINISHED' | 'ABORTED'

export type EvaluationSourceType = 'AI' | 'RULE' | 'HYBRID'

export interface InterviewSession {
  id: number
  sceneType: InterviewSceneType
  jobId: number | null
  jobName: string | null
  position: string | null
  status: InterviewStatus
  questionCount: number
  startedAt: string | null
  finishedAt: string | null
  createdAt: string | null
}

export interface InterviewQuestion {
  id: number
  questionOrder: number
  questionContent: string
  answered: boolean
  answerContent: string | null
}

export interface InterviewAnswer {
  id: number
  questionId: number
  answerContent: string
  createdAt: string | null
}

export interface InterviewEvaluation {
  evaluationId: number
  answerId: number
  logicScore: number
  completenessScore: number
  expressionScore: number
  totalScore: number
  evaluation: string | null
  suggestions: string | null
  sourceType: EvaluationSourceType
  modelName: string | null
}

export interface QuestionReportItem {
  questionId: number
  questionOrder: number
  questionContent: string
  answerContent: string | null
  logicScore: number | null
  completenessScore: number | null
  expressionScore: number | null
  totalScore: number | null
  evaluation: string | null
  suggestions: string | null
  sourceType: string | null
}

export interface InterviewReport {
  sessionId: number
  sceneType: InterviewSceneType
  position: string | null
  status: InterviewStatus
  questionCount: number
  answeredCount: number
  evaluatedCount: number
  logicScore: number | null
  completenessScore: number | null
  expressionScore: number | null
  totalScore: number | null
  suggestions: string[]
  questions: QuestionReportItem[]
  startedAt: string | null
  finishedAt: string | null
}

export interface InterviewSessionListItem {
  id: number
  sceneType: InterviewSceneType
  position: string | null
  status: InterviewStatus
  questionCount: number
  totalScore: number | null
  createdAt: string | null
  finishedAt: string | null
}

export interface CreateInterviewPayload {
  sceneType: InterviewSceneType
  position: string | null
  questionCount: number
  jobId: number | null
}

export interface InterviewQueryParams {
  page?: number
  size?: number
  status?: string
  sceneType?: string
}

export const INTERVIEW_SCENE_OPTIONS: Array<{
  value: InterviewSceneType
  label: string
  description: string
}> = [
  { value: 'TECH', label: '技术岗', description: '考察专业知识、项目经验与技术问题解决能力' },
  { value: 'MANAGEMENT', label: '管理岗', description: '考察团队协作、组织协调与管理能力' },
  { value: 'COMPREHENSIVE', label: '综合素质', description: '考察自我介绍、沟通表达与应变能力' }
]

export const INTERVIEW_SCENE_LABELS: Record<InterviewSceneType, string> = {
  TECH: '技术岗',
  MANAGEMENT: '管理岗',
  COMPREHENSIVE: '综合素质'
}

export const INTERVIEW_STATUS_OPTIONS: Record<
  InterviewStatus,
  { label: string; type: 'success' | 'info' | 'warning' | 'danger' }
> = {
  IN_PROGRESS: { label: '进行中', type: 'warning' },
  FINISHED: { label: '已完成', type: 'success' },
  ABORTED: { label: '已终止', type: 'info' }
}
