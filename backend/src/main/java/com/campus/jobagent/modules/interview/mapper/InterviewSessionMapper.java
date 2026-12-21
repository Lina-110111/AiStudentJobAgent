/*
 * 【AI 面试训练模块】训练场次 Mapper
 * 功能：场次表的基础增删改查。
 * 逻辑：复杂条件（学生、状态、场景）在 Service 中用 LambdaQueryWrapper 拼装。
 */
package com.campus.jobagent.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.interview.entity.InterviewSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InterviewSessionMapper extends BaseMapper<InterviewSession> {
}
