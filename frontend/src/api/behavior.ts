import { http } from './http'
import type {
  BehaviorEventAccept,
  BehaviorEventItem,
  RecommendationResult,
  RealtimeSnapshot,
  UserFeature
} from '@/types/behavior'

export interface DashboardWebSocketTicket {
  ticket: string
  expiresIn: number
  path: string
}

export const behaviorApi = {
  report(events: BehaviorEventItem[]) {
    return http.post<BehaviorEventAccept>('/behavior/events', { events })
  },
  myFeatures() {
    return http.get<UserFeature[]>('/behavior/features/me')
  },
  recommendJobs(limit = 10) {
    return http.get<RecommendationResult>('/recommendations/jobs', {
      params: { limit }
    })
  },
  realtimeSnapshot() {
    return http.get<RealtimeSnapshot>('/dashboard/realtime/snapshot')
  },
  dashboardWsTicket() {
    return http.post<DashboardWebSocketTicket>('/dashboard/ws-ticket')
  }
}
