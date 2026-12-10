package com.campus.jobagent.modules.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuthOperationLogMapper extends BaseMapper<AuthOperationLog> {
}
