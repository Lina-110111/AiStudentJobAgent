package com.campus.jobagent.modules.job.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.job.dto.JobPostRequest;
import com.campus.jobagent.modules.job.mapper.CompanyRefMapper;
import com.campus.jobagent.modules.job.mapper.JobApplicationMapper;
import com.campus.jobagent.modules.job.mapper.JobMatchRecordMapper;
import com.campus.jobagent.modules.job.mapper.JobPostMapper;
import com.campus.jobagent.modules.user.mapper.StudentProfileMapper;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.DataScopeService;
import com.campus.jobagent.modules.user.vo.DataScopeSnapshot;
import com.campus.jobagent.security.JwtPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceImplTest {

    @Mock
    private JobPostMapper jobPostMapper;

    @Mock
    private JobApplicationMapper jobApplicationMapper;

    @Mock
    private JobMatchRecordMapper jobMatchRecordMapper;

    @Mock
    private CompanyRefMapper companyRefMapper;

    @Mock
    private StudentProfileMapper studentProfileMapper;

    @Mock
    private SysUserMapper sysUserMapper;

    @Mock
    private DataScopeService dataScopeService;

    @Mock
    private JobMatchService jobMatchService;

    @InjectMocks
    private JobServiceImpl jobService;

    @Test
    void shouldRejectHrWithoutCompanyBindingWhenCreatingJob() {
        JwtPrincipal principal = new JwtPrincipal(
                1002L, "hr01", "HR", List.of("HR"), "test-jti");
        when(dataScopeService.resolve(1002L)).thenReturn(new DataScopeSnapshot(
                1002L, Set.of("HR"), Set.of(1002L), Set.of(), Set.of(), Set.of()));
        JobPostRequest request = new JobPostRequest(
                1L, "Java 开发实习生", null, null, null,
                null, null, null, null, null, "DRAFT");

        BizException exception = assertThrows(
                BizException.class, () -> jobService.createJob(request, principal));

        assertEquals(ResultCode.FORBIDDEN, exception.getResultCode());
        assertTrue(exception.getMessage().contains("尚未绑定企业"));
        verifyNoInteractions(companyRefMapper, jobPostMapper);
    }
}
