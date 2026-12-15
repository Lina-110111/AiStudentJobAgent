package com.campus.jobagent.modules.dashboard.service;

import com.campus.jobagent.modules.dashboard.dto.DashboardQuery;
import com.campus.jobagent.modules.dashboard.vo.ApplicationTrendView;
import com.campus.jobagent.modules.dashboard.vo.DashboardOverviewView;
import com.campus.jobagent.modules.dashboard.vo.EmploymentRateView;
import com.campus.jobagent.modules.dashboard.vo.IndustryDistributionView;
import com.campus.jobagent.modules.dashboard.vo.PersonalDashboardView;
import com.campus.jobagent.modules.dashboard.vo.SalaryAnalysisView;

public interface DashboardService {

    DashboardOverviewView overview(Long userId, DashboardQuery query);

    PersonalDashboardView personal(Long userId, DashboardQuery query);

    EmploymentRateView employmentRate(Long userId, DashboardQuery query);

    IndustryDistributionView industryDistribution(Long userId, DashboardQuery query);

    SalaryAnalysisView salaryAnalysis(Long userId, DashboardQuery query);

    ApplicationTrendView applicationTrend(Long userId, DashboardQuery query);
}
