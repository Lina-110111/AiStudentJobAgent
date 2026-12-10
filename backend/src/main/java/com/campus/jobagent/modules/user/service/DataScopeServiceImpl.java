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
        accessibleUserIds.add(userId);

        if (roles.contains(RoleCode.COUNSELOR.name())) {
            managedClassIds.addAll(
                    counselorClassMapper.selectManagedClassIds(userId));
            addStudentUsersByClasses(accessibleUserIds, managedClassIds);
        }

        if (roles.contains(RoleCode.COLLEGE_ADMIN.name())) {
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

    @Override
    @Transactional(readOnly = true)
    public Set<Long> getAccessibleUserIds(Long userId) {
        return resolve(userId).accessibleUserIds();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccessUser(Long actorUserId, Long targetUserId) {
        return targetUserId != null
                && getAccessibleUserIds(actorUserId).contains(targetUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccessStudent(Long actorUserId, Long targetStudentUserId) {
        return canAccessUser(actorUserId, targetStudentUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccessCompany(Long actorUserId, Long companyId) {
        return companyId != null && resolve(actorUserId).companyIds().contains(companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccessCollege(Long actorUserId, Long collegeId) {
        return collegeId != null
                && resolve(actorUserId).managedCollegeIds().contains(collegeId);
    }

    private void addStudentUsersByClasses(
            Set<Long> accessibleUserIds,
            Set<Long> managedClassIds) {
        if (!managedClassIds.isEmpty()) {
            accessibleUserIds.addAll(studentProfileMapper.selectUserIdsByClassIds(
                    List.copyOf(managedClassIds)));
        }
    }
}
