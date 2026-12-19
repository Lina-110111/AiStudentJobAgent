export interface BehaviorEventItem {
  eventId?: string
  eventType: string
  targetType?: string
  targetId?: string
  keyword?: string
  city?: string
  jobType?: string
  source?: string
  sessionId?: string
  metadata?: string
}

export interface BehaviorEventAccept {
  received: number
  accepted: number
  duplicated: number
}

export interface UserFeature {
  dim: string
  value: string
  weight: number
  eventCount: number
  lastEventTime: string
}

export interface JobRecommendation {
  jobId: number
  jobName: string
  companyName?: string | null
  city?: string | null
  jobType?: string | null
  educationRequirement?: string | null
  salaryMin?: number | null
  salaryMax?: number | null
  score: number
  strategy: string
  reasons: string[]
}

export interface RecommendationResult {
  strategy: 'PERSONALIZED' | 'POPULAR' | string
  batchNo: string
  generatedAt: string
  featureDimensions: number
  topInterests: string[]
  items: JobRecommendation[]
}

export interface RealtimeTrendPoint {
  time: string
  count: number
}

export interface RealtimeNameValue {
  name: string
  value: number
}

export interface RealtimeFunnel {
  viewJob: number
  clickJob: number
  searchJob: number
  applyJob: number
}

export interface RealtimeHotJob {
  jobId: string
  jobName: string
  companyName?: string | null
  eventCount: number
  userCount: number
}

export interface RecommendationStats {
  impressions: number
  clicks: number
  applies: number
  clickThroughRate: number
}

export interface RealtimeSnapshot {
  scopeType: string
  scopeDescription: string
  generatedAt: string
  todayEvents: number
  eventsLast30Minutes: number
  activeUsersToday: number
  activeUsersLast30Minutes: number
  demoData: boolean
  dataMode: string
  notice?: string | null
  minuteTrend: RealtimeTrendPoint[]
  eventTypeDistribution: RealtimeNameValue[]
  funnel: RealtimeFunnel
  hotJobs: RealtimeHotJob[]
  hotKeywords: RealtimeNameValue[]
  recommendation: RecommendationStats
}
