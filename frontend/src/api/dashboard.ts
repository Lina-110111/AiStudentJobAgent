import { http } from './http'

import type {
  ApplicationTrendData,
  DashboardOverview,
  DashboardQuery,
  EmploymentRateData,
  IndustryDistributionData,
  PersonalDashboard,
  SalaryAnalysisData
} from '@/types/dashboard'

export const dashboardApi = {
  overview(params: DashboardQuery) {
    return http.get<DashboardOverview>('/dashboard/overview', { params })
  },
  personal() {
    return http.get<PersonalDashboard>('/dashboard/personal')
  },
  employmentRate(params: DashboardQuery) {
    return http.get<EmploymentRateData>('/dashboard/employment-rate', { params })
  },
  industryDistribution(params: DashboardQuery) {
    return http.get<IndustryDistributionData>(
      '/dashboard/industry-distribution',
      { params }
    )
  },
  salaryAnalysis(params: DashboardQuery) {
    return http.get<SalaryAnalysisData>('/dashboard/salary-analysis', { params })
  },
  applicationTrend(params: DashboardQuery) {
    return http.get<ApplicationTrendData>('/dashboard/application-trend', {
      params
    })
  }
}
