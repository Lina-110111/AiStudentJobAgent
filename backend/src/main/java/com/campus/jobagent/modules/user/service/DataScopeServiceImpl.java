package com.campus.jobagent.modules.user.service;

import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.CompanyUserMapper;
import com.campus.jobagent.modules.user.mapper.OrgClassMapper;
import com.campus.jobagent.modules.user.mapper.OrgCounselorClassMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserCollegeScopeMapper;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据范围服务：RBAC 之外的第二层授权，解决「同角色能调同一接口，但不能看同一份数据」。
 *
 * <p>接口权限（@PreAuthorize）只判断能否调用，本服务判断目标数据是否属于当前用户的管辖范围，
 * 防止通过修改请求中的 ID 越权访问他人简历、实习记录等。</p>
 *
 * <p>各角色的数据来源：</p>
 * <ul>
 *   <li>所有人：默认只能访问自己；</li>
 *   <li>辅导员：org_counselor_class 中分配的班级，以及这些班级里的学生；</li>
 *   <li>院系管理员：sys_user_college_scope 配置的院系，覆盖该院系的学生、班级与辅导员；</li>
 *   <li>企业 HR：company_user 关联的企业及同企业账号。</li>
 * </ul>
 */
@Service
public class DataScopeServiceImpl implements DataScopeService {

    private final RolePermissionQueryService rolePermissionQueryService;
    private final OrgClassMapper orgClassMapper;
    private final OrgCounselorClassMapper counselorClassMapper;
    private final StudentProfileMapper studentProfileMapper;
    private final CompanyUserMapper companyUserMapper;
    private final SysUserCollegeScopeMapper userCollegeScopeMapper;

    public DataScopeServiceImpl(
            RolePermissionQueryService rolePermissionQueryService,
            OrgClassMapper orgClassMapper,
            OrgCounselorClassMapper counselorClassMapper,
            StudentProfileMapper studentProfileMapper,
            CompanyUserMapper companyUserMapper,
            SysUserCollegeScopeMapper userCollegeScopeMapper) {
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.orgClassMapper = orgClassMapper;
        this.counselorClassMapper = counselorClassMapper;
        this.studentProfileMapper = studentProfileMapper;
        this.companyUserMapper = companyUserMapper;
        this.userCollegeScopeMapper = userCollegeScopeMapper;
    }

    /**
     * 计算某个用户的完整数据范围快照。
     *
     * <p>按角色分别累加可见的用户、班级、院系、企业集合；多角色时范围取并集。</p>
     *
     * @param userId 当前登录用户 ID
     * @return 数据范围快照；ID 非法时返回仅含空集合的快照
     */
    @Override
    @Transactional(readOnly = true)
    public DataScopeSnapshot resolve(Long userId) {
        if (userId == null || userId <= 0) {
            return new DataScopeSnapshot(
                    null, Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
        }

        Set<String> roles = new LinkedHashSet<>(
                rolePermissionQueryService.findRoleCodesByUserId(userId));
        Set<Long> accessibleUserIds = new LinkedHashSet<>();
        Set<Long> managedClassIds = new LinkedHashSet<>();
        Set<Long> managedCollegeIds = new LinkedHashSet<>();
        Set<Long> companyIds = new LinkedHashSet<>();
        // 任何角色都至少能访问自己的数据
        accessibleUserIds.add(userId);

        if (roles.contains(RoleCode.COUNSELOR.name())) {
            // 辅导员：先查自己带哪些班，再把这些班的学生并入可见范围
            managedClassIds.addAll(
                    counselorClassMapper.selectManagedClassIds(userId));
            addStudentUsersByClasses(accessibleUserIds, managedClassIds);
        }

        if (roles.contains(RoleCode.COLLEGE_ADMIN.name())) {
            // 院系管理员：院系下的学生、同范围账号、全部班级，以及这些班的辅导员
            managedCollegeIds.addAll(
                    userCollegeScopeMapper.selectCollegeIdsByUserId(userId));
            List<Long> collegeIds = List.copyOf(managedCollegeIds);
            if (!collegeIds.isEmpty()) {
                accessibleUserIds.addAll(
                        studentProfileMapper.selectUserIdsByCollegeIds(collegeIds));
                accessibleUserIds.addAll(
                        userCollegeScopeMapper.selectUserIdsByCollegeIds(collegeIds));
                List<Long> collegeClassIds =
                        orgClassMapper.selectEnabledIdsByCollegeIds(collegeIds);
                managedClassIds.addAll(collegeClassIds);
                addStudentUsersByClasses(accessibleUserIds, managedClassIds);
                if (!collegeClassIds.isEmpty()) {
                    accessibleUserIds.addAll(
                            counselorClassMapper.selectCounselorIdsByClassIds(
                                    collegeClassIds));
                }
            }
        }

        if (roles.contains(RoleCode.HR.name())) {
            // 企业 HR：可见范围限定在自己所属企业及同企业账号
            companyIds.addAll(companyUserMapper.selectCompanyIdsByUserId(userId));
            List<Long> companyIdList = List.copyOf(companyIds);
            if (!companyIdList.isEmpty()) {
                accessibleUserIds.addAll(
                        companyUserMapper.selectUserIdsByCompanyIds(companyIdList));
            }
        }

        return new DataScopeSnapshot(
                userId,
                roles,
                accessibleUserIds,
                managedClassIds,
                managedCollegeIds,
                companyIds);
    }

    /**
     * 获取当前用户可访问的全部用户 ID 集合。
     *
     * @param userId 当前用户 ID
     * @return 可见用户 ID 集合，至少包含自己
     */
    @Override
    @Transactional(readOnly = true)
    public Set<Long> getAccessibleUserIds(Long userId) {
        return resolve(userId).accessibleUserIds();
    }

    /**
     * 判断能否访问某个用户的数据，是越权校验的通用入口。
     *
     * @param actorUserId  操作者 ID
     * @param targetUserId 目标用户 ID（通常来自请求参数，必须视为不可信输入）
     * @return 目标在操作者可见范围内返回 true
     */
    @Override
    @Transactional(readOnly = true)
    public boolean canAccessUser(Long actorUserId, Long targetUserId) {
        return targetUserId != null
                && getAccessibleUserIds(actorUserId).contains(targetUserId);
    }

    /**
     * 判断能否访问某位学生的数据，实习审批、简历查看等场景使用。
     *
     * @param actorUserId        操作者 ID
     * @param targetStudentUserId 目标学生用户 ID
     * @return 有权限返回 true
     */
    @Override
    @Transactional(readOnly = true)
    public boolean canAccessStudent(Long actorUserId, Long targetStudentUserId) {
        return canAccessUser(actorUserId, targetStudentUserId);
    }

    /**
     * 判断能否操作某家企业的数据，HR 岗位管理场景使用。
     *
     * @param actorUserId 操作者 ID
     * @param companyId   目标企业 ID
     * @return 属于操作者所属企业时返回 true
     */
    @Override
    @Transactional(readOnly = true)
    public boolean canAccessCompany(Long actorUserId, Long companyId) {
        return companyId != null && resolve(actorUserId).companyIds().contains(companyId);
    }

    /**
     * 判断能否管理某个院系的数据。
     *
     * @param actorUserId 操作者 ID
     * @param collegeId   目标院系 ID
     * @return 院系在操作者管辖范围内返回 true
     */
    @Override
    @Transactional(readOnly = true)
    public boolean canAccessCollege(Long actorUserId, Long collegeId) {
        return collegeId != null
                && resolve(actorUserId).managedCollegeIds().contains(collegeId);
    }

    /** 把指定班级集合里的学生并入可见用户范围 */
    private void addStudentUsersByClasses(
            Set<Long> accessibleUserIds,
            Set<Long> managedClassIds) {
        if (!managedClassIds.isEmpty()) {
            accessibleUserIds.addAll(studentProfileMapper.selectUserIdsByClassIds(
                    List.copyOf(managedClassIds)));
        }
    }
}
