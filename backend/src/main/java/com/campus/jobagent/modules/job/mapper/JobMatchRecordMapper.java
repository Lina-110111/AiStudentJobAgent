package com.campus.jobagent.modules.job.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.job.entity.JobMatchRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface JobMatchRecordMapper extends BaseMapper<JobMatchRecord> {
}
