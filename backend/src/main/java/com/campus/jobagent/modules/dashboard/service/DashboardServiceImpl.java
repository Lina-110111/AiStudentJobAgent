package com.campus.jobagent.modules.dashboard.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.dashboard.dto.DashboardQuery;
import com.campus.jobagent.modules.dashboard.mapper.DashboardMapper;
import com.campus.jobagent.modules.dashboard.mapper.projection.EmploymentStatusRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.EmploymentSummaryRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.IndustryStatRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.MonthlyCountRow;
import com.campus.jobagent.modules.dashboard.mapper.projection.SalaryRangeRow;
import com.campus.jobagent.modules.dashboard.vo.ApplicationTrendView;
import com.campus.jobagent.modules.dashboard.vo.DashboardOverviewView;
import com.campus.jobagent.modules.dashboard.vo.DistributionItemView;
import com.campus.jobagent.modules.dashboard.vo.EmploymentRateView;
import com.campus.jobagent.modules.dashboard.vo.IndustryDistributionView;
import com.campus.jobagent.modules.dashboard.vo.IndustrySalaryItemView;
import com.campus.jobagent.modules.dashboard.vo.PersonalDashboardView;
import com.campus.jobagent.modules.dashboard.vo.PersonalEmploymentView;
import com.campus.jobagent.modules.dashboard.vo.PersonalModuleStatView;
import com.campus.jobagent.modules.dashboard.vo.SalaryAnalysisView;
import com.campus.jobagent.modules.dashboard.vo.TrendPointView;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardServiceImpl.class);

    private static final String DATA_MODE_REAL = "REAL";

    private static final String DATA_MODE_DEMO = "DEMO";

    private static final String SCOPE_SELF = "SELF";

    private static final String SCOPE_COUNSELOR = "COUNSELOR";

    private static final String SCOPE_COLLEGE_ADMIN = "COLLEGE_ADMIN";

    private static final String RATE_DEFINITION =
            "就业率 =（已就业 + 灵活就业 + 自主创业）/ 纳入统计的就业记录数";

    private static final String DEMO_NOTICE =
            "未获取到数据权限范围内的真实就业记录，当前展示标记为 is_demo=1 的演示数据，不代表真实就业统计。";

    private static final Map<String, String> STATUS_LABELS = buildStatusLabels();

    private static final DateTimeFormatter MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM");

    private final DashboardMapper dashboardMapper;

    private final DataScopeService dataScopeService;

    public DashboardServiceImpl(
            DashboardMapper dashboardMapper,
            DataScopeService dataScopeService) {
        this.dashboardMapper = dashboardMapper;
        this.dataScopeService = dataScopeService;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardOverviewView overview(Long userId, DashboardQuery query) {
        LocalDate[] range = resolveRange(query);
        Dataset dataset = resolveDataset(userId, range[0], range[1]);
        EmploymentSummaryRow summary = loadSummary(dataset, range[0], range[1]);

        long total = valueOf(summary.getTotal());
        long employed = valueOf(summary.getEmployedCount());
        long furtherStudy = valueOf(summary.getFurtherStudyCount());
        long flexible = valueOf(summary.getFlexibleCount());
        long entrepreneur = valueOf(summary.getEntrepreneurCount());
        long unemployed = valueOf(summary.getUnemployedCount());
        long verified = valueOf(summary.getVerifiedCount());
        long employmentTotal = employed + flexible + entrepreneur;

        return new DashboardOverviewView(
                total,
                employed,
                employmentTotal,
                furtherStudy,
                flexible,
                entrepreneur,
                unemployed,
                verified,
                rate(employmentTotal, total),
                summary.getAverageSalary(),
                RATE_DEFINITION,
                scopeDescription(dataset, range, total),
                dataset.demoOnly() ? DATA_MODE_DEMO : DATA_MODE_REAL,
                dataset.demoOnly(),
                dataset.demoOnly() ? DEMO_NOTICE : null);
    }

    @Override
    @Transactional(readOnly = true)
    public EmploymentRateView employmentRate(Long userId, DashboardQuery query) {
        LocalDate[] range = resolveRange(query);
        Dataset dataset = resolveDataset(userId, range[0], range[1]);
        EmploymentSummaryRow summary = loadSummary(dataset, range[0], range[1]);
        long total = valueOf(summary.getTotal());
        long employmentTotal = valueOf(summary.getEmployedCount())
                + valueOf(summary.getFlexibleCount())
                + valueOf(summary.getEntrepreneurCount());

        List<DistributionItemView> distribution = new ArrayList<>();
        for (EmploymentStatusRow row : dashboardMapper.selectStatusDistribution(
                dataset.userIds(), dataset.demoOnly(), range[0], range[1])) {
            distribution.add(new DistributionItemView(
                    STATUS_LABELS.getOrDefault(row.getEmploymentStatus(),
                            row.getEmploymentStatus()),
                    valueOf(row.getTotal())));
        }

        return new EmploymentRateView(
                total,
                employmentTotal,
                rate(employmentTotal, total),
                RATE_DEFINITION,
                distribution,
                dataset.demoOnly() ? DATA_MODE_DEMO : DATA_MODE_REAL,
                dataset.demoOnly());
    }

    @Override
    @Transactional(readOnly = true)
    public IndustryDistributionView industryDistribution(Long userId, DashboardQuery query) {
        LocalDate[] range = resolveRange(query);
        Dataset dataset = resolveDataset(userId, range[0], range[1]);
        List<DistributionItemView> items = new ArrayList<>();
        for (IndustryStatRow row : dashboardMapper.selectIndustryDistribution(
                dataset.userIds(), dataset.demoOnly(), range[0], range[1])) {
            items.add(new DistributionItemView(row.getIndustry(), valueOf(row.getTotal())));
        }
        return new IndustryDistributionView(
                items,
                dataset.demoOnly() ? DATA_MODE_DEMO : DATA_MODE_REAL,
                dataset.demoOnly());
    }

    @Override
    @Transactional(readOnly = true)
    public SalaryAnalysisView salaryAnalysis(Long userId, DashboardQuery query) {
        LocalDate[] range = resolveRange(query);
        Dataset dataset = resolveDataset(userId, range[0], range[1]);
        EmploymentSummaryRow summary = loadSummary(dataset, range[0], range[1]);

        List<DistributionItemView> ranges = new ArrayList<>();
        for (SalaryRangeRow row : dashboardMapper.selectSalaryRanges(
                dataset.userIds(), dataset.demoOnly(), range[0], range[1])) {
            ranges.add(new DistributionItemView(row.getRangeLabel(), valueOf(row.getTotal())));
        }
        List<IndustrySalaryItemView> industries = new ArrayList<>();
        for (IndustryStatRow row : dashboardMapper.selectIndustrySalary(
                dataset.userIds(), dataset.demoOnly(), range[0], range[1])) {
            industries.add(new IndustrySalaryItemView(
                    row.getIndustry(),
                    row.getAverageSalary() == null ? BigDecimal.ZERO : row.getAverageSalary(),
                    valueOf(row.getTotal())));
        }
        return new SalaryAnalysisView(
                summary.getAverageSalary(),
                ranges,
                industries,
                dataset.demoOnly() ? DATA_MODE_DEMO : DATA_MODE_REAL,
                dataset.demoOnly());
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationTrendView applicationTrend(Long userId, DashboardQuery query) {
        LocalDate[] range = resolveRange(query);
        Dataset dataset = resolveDataset(userId, range[0], range[1]);
        boolean jobApplicationReady = dashboardMapper.countJobApplicationTable() > 0;

        if (jobApplicationReady) {
            try {
                List<MonthlyCountRow> rows = dashboardMapper.selectJobApplicationTrend(
                        dataset.userIds(), dataset.demoOnly(), range[0], range[1]);
                if (!rows.isEmpty() || !dataset.demoOnly()) {
                    return new ApplicationTrendView(
                            "岗位申请数",
                            fillMonths(range[0], range[1], rows),
                            dataset.demoOnly() ? DATA_MODE_DEMO : DATA_MODE_REAL,
                            dataset.demoOnly(),
                            dataset.demoOnly() ? DEMO_NOTICE : null);
                }
            } catch (DataAccessException exception) {
                LOGGER.warn("岗位申请趋势查询失败，回退演示数据: {}", exception.getMessage());
            }
        }

        List<MonthlyCountRow> demoRows =
                dashboardMapper.selectDemoMonthlyTrend(range[0], range[1]);
        return new ApplicationTrendView(
                "演示就业记录登记数",
                fillMonths(range[0], range[1], demoRows),
                DATA_MODE_DEMO,
                true,
                "岗位匹配模块的 job_application 数据尚不可用，当前展示演示就业记录的月度登记分布，仅用于图表演示。");
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalDashboardView personal(Long userId, DashboardQuery query) {
        LocalDate[] range = resolveRange(query);
        DataScopeSnapshot scope = dataScopeService.resolve(userId);
        String scopeType = resolveScopeType(scope.roleCodes());
        List<Long> userIds = List.copyOf(scope.accessibleUserIds());

        EmploymentSummaryRow summary = userIds.isEmpty()
                ? new EmploymentSummaryRow()
                : dashboardMapper.selectSummary(userIds, false, range[0], range[1]);
        if (summary == null) {
            summary = new EmploymentSummaryRow();
        }

        long recordCount = valueOf(summary.getTotal());
        long employedCount = valueOf(summary.getEmployedCount())
                + valueOf(summary.getFlexibleCount())
                + valueOf(summary.getEntrepreneurCount());
        boolean selfScope = SCOPE_SELF.equals(scopeType);
        long studentCount = selfScope
                ? 1
                : (userIds.isEmpty() ? 0 : dashboardMapper.countStudentsByUserIds(userIds));

        PersonalEmploymentView employment = new PersonalEmploymentView(
                recordCount,
                employedCount,
                rate(employedCount, recordCount),
                summary.getAverageSalary(),
                RATE_DEFINITION);

        return new PersonalDashboardView(
                scopeType,
                personalScopeDescription(scopeType, scope, userIds.size(), studentCount),
                studentCount,
                employment,
                personalModules(userIds),
                DATA_MODE_REAL,
                recordCount > 0 ? null : "当前数据范围内暂无就业记录，本接口只返回真实数据，不回退全校演示数据。");
    }

    private List<PersonalModuleStatView> personalModules(List<Long> userIds) {
        List<PersonalModuleStatView> modules = new ArrayList<>();
        modules.add(moduleStat("resume", "简历", "resume",
                () -> userIds.isEmpty() ? 0L : dashboardMapper.countResumeByUserIds(userIds)));
        modules.add(moduleStat("jobApplication", "岗位申请", "job_application",
                () -> userIds.isEmpty() ? 0L : dashboardMapper.countJobApplicationByUserIds(userIds)));
        modules.add(moduleStat("interview", "AI 面试", "interview_session",
                () -> userIds.isEmpty() ? 0L : dashboardMapper.countInterviewByUserIds(userIds)));
        modules.add(moduleStat("internship", "实习申请", "internship_application",
                () -> userIds.isEmpty() ? 0L : dashboardMapper.countInternshipByUserIds(userIds)));
        return modules;
    }

    private PersonalModuleStatView moduleStat(
            String key,
            String label,
            String tableName,
            LongSupplier counter) {
        if (dashboardMapper.countTable(tableName) <= 0) {
            return new PersonalModuleStatView(
                    key, label, null, false, "对应模块数据表尚未接入，暂不展示统计");
        }
        try {
            return new PersonalModuleStatView(key, label, counter.getAsLong(), true, null);
        } catch (DataAccessException exception) {
            LOGGER.warn("个人看板模块 {} 统计失败: {}", key, exception.getMessage());
            return new PersonalModuleStatView(key, label, null, false, "数据表结构暂不兼容，统计不可用");
        }
    }

    private String resolveScopeType(Set<String> roleCodes) {
        if (roleCodes.contains(RoleCode.COLLEGE_ADMIN.name())) {
            return SCOPE_COLLEGE_ADMIN;
        }
        if (roleCodes.contains(RoleCode.COUNSELOR.name())) {
            return SCOPE_COUNSELOR;
        }
        if (roleCodes.contains(RoleCode.STUDENT.name())) {
            return SCOPE_SELF;
        }
        throw new BizException(ResultCode.FORBIDDEN, "仅学生、辅导员和院系管理员可访问个人数据统计");
    }

    private String personalScopeDescription(
            String scopeType, DataScopeSnapshot scope, int accessibleUserCount, long studentCount) {
        return switch (scopeType) {
            case SCOPE_COLLEGE_ADMIN -> "数据范围：授权院系（"
                    + scope.managedCollegeIds().size() + " 个院系）下的 "
                    + studentCount + " 名学生";
            case SCOPE_COUNSELOR -> "数据范围：所带班级（"
                    + scope.managedClassIds().size() + " 个班级）下的 "
                    + studentCount + " 名学生";
            default -> accessibleUserCount <= 1
                    ? "数据范围：本人简历、岗位申请、面试与实习数据"
                    : "数据范围：本人及关联的 " + accessibleUserCount + " 个账号数据";
        };
    }

    private Dataset resolveDataset(Long userId, LocalDate startDate, LocalDate endDate) {
        Set<Long> accessibleUserIds = dataScopeService.getAccessibleUserIds(userId);
        if (!accessibleUserIds.isEmpty()) {
            List<Long> userIds = List.copyOf(accessibleUserIds);
            EmploymentSummaryRow summary =
                    dashboardMapper.selectSummary(userIds, false, startDate, endDate);
            if (summary != null && valueOf(summary.getTotal()) > 0) {
                return new Dataset(userIds, false);
            }
        }
        return new Dataset(List.of(), true);
    }

    private EmploymentSummaryRow loadSummary(
            Dataset dataset, LocalDate startDate, LocalDate endDate) {
        EmploymentSummaryRow summary = dashboardMapper.selectSummary(
                dataset.userIds(), dataset.demoOnly(), startDate, endDate);
        return summary == null ? new EmploymentSummaryRow() : summary;
    }

    private LocalDate[] resolveRange(DashboardQuery query) {
        LocalDate endDate = query == null || query.endDate() == null
                ? LocalDate.now() : query.endDate();
        LocalDate startDate = query == null || query.startDate() == null
                ? endDate.withDayOfMonth(1).minusMonths(5) : query.startDate();
        if (startDate.isAfter(endDate)) {
            throw new BizException(ResultCode.PARAM_INVALID, "开始日期不能晚于结束日期");
        }
        return new LocalDate[]{startDate, endDate};
    }

    private List<TrendPointView> fillMonths(
            LocalDate startDate, LocalDate endDate, List<MonthlyCountRow> rows) {
        Map<String, Long> counts = new HashMap<>();
        if (rows != null) {
            for (MonthlyCountRow row : rows) {
                counts.merge(row.getMonthLabel(), valueOf(row.getTotal()), Long::sum);
            }
        }
        List<TrendPointView> points = new ArrayList<>();
        YearMonth current = YearMonth.from(startDate);
        YearMonth last = YearMonth.from(endDate);
        int guard = 0;
        while (!current.isAfter(last) && guard < 36) {
            String label = current.format(MONTH_FORMATTER);
            points.add(new TrendPointView(label, counts.getOrDefault(label, 0L)));
            current = current.plusMonths(1);
            guard++;
        }
        return points;
    }

    private String scopeDescription(
            Dataset dataset, LocalDate[] range, long total) {
        String period = range[0] + " 至 " + range[1];
        if (dataset.demoOnly()) {
            return "统计范围：演示数据 " + total + " 条；统计时间：" + period;
        }
        return "统计范围：当前账号数据权限内的 " + total + " 条学生就业记录；统计时间：" + period;
    }

    private double rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return Math.round(numerator * 10000.0 / denominator) / 100.0;
    }

    private long valueOf(Long value) {
        return value == null ? 0L : value;
    }

    private static Map<String, String> buildStatusLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("EMPLOYED", "已就业");
        labels.put("FURTHER_STUDY", "升学");
        labels.put("FLEXIBLE", "灵活就业");
        labels.put("ENTREPRENEUR", "自主创业");
        labels.put("UNEMPLOYED", "未就业");
        return labels;
    }

    private record Dataset(List<Long> userIds, boolean demoOnly) {
    }
}
