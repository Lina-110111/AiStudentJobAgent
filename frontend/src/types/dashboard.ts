export interface DashboardQuery {
  startDate?: string
  endDate?: string
}

export interface DistributionItem {
  name: string
  value: number
}

export interface DashboardOverview {
  totalRecords: number
  employedCount: number
  employmentTotal: number
  furtherStudyCount: number
  flexibleCount: number
  entrepreneurCount: number
  unemployedCount: number
  verifiedCount: number
  employmentRate: number
  averageSalary?: number | null
  rateDefinition: string
  scopeDescription: string
  dataMode: string
  demoData: boolean
  notice?: string | null
}

export interface EmploymentRateData {
  totalRecords: number
  employmentTotal: number
  employmentRate: number
  rateDefinition: string
  distribution: DistributionItem[]
  dataMode: string
  demoData: boolean
}

export interface IndustryDistributionData {
  items: DistributionItem[]
  dataMode: string
  demoData: boolean
}

export interface IndustrySalaryItem {
  industry: string
  averageSalary: number
  total: number
}

export interface SalaryAnalysisData {
  averageSalary?: number | null
  salaryRanges: DistributionItem[]
  industrySalaries: IndustrySalaryItem[]
  dataMode: string
  demoData: boolean
}

export interface TrendPoint {
  month: string
  total: number
}

export interface ApplicationTrendData {
  metric: string
  points: TrendPoint[]
  dataMode: string
  demoData: boolean
  notice?: string | null
}
