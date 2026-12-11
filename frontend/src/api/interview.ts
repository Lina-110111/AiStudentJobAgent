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
