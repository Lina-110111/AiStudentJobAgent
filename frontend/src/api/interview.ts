/**
 * 【AI 面试训练模块】面试训练接口封装
 * 功能：封装面试训练的创建、历史分页、详情、题目列表、提交答案、评分与报告接口。
 * 逻辑：统一走 http 实例（响应 code 非 200 会自动抛错），返回类型取自 types/interview，页面只依赖本文件完成联调。
 */

import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  CreateInterviewPayload,
  InterviewAnswer,
  InterviewEvaluation,
  InterviewQueryParams,
  InterviewQuestion,
  InterviewReport,
  InterviewSession,
  InterviewSessionListItem
} from '@/types/interview'

export const interviewApi = {
  create(payload: CreateInterviewPayload) {
    return http.post<InterviewSession>('/interviews/sessions', payload)
  },
  page(params: InterviewQueryParams) {
    return http.get<PageResult<InterviewSessionListItem>>('/interviews/sessions/page', { params })
  },
  detail(id: number) {
    return http.get<InterviewSession>(`/interviews/sessions/${id}`)
  },
  questions(id: number) {
    return http.get<InterviewQuestion[]>(`/interviews/sessions/${id}/questions`)
  },
  submitAnswer(id: number, payload: { questionId: number; answerContent: string }) {
    return http.post<InterviewAnswer>(`/interviews/sessions/${id}/answers`, payload)
  },
  evaluate(id: number, answerId: number) {
    return http.post<InterviewEvaluation>(`/interviews/sessions/${id}/evaluate`, { answerId })
  },
  report(id: number) {
    return http.get<InterviewReport>(`/interviews/sessions/${id}/report`)
  }
}
