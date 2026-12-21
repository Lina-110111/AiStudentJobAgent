/*
 * 【AI 面试训练模块】答题记录 Mapper
 * 功能：答题表的基础增删改查。
 * 逻辑：按场次/学生查询答案映射时在 Service 中拼装。
 */
package com.campus.jobagent.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.interview.entity.InterviewAnswer;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InterviewAnswerMapper extends BaseMapper<InterviewAnswer> {
}
