/*
 * 【AI 面试训练模块】面试题目 Mapper
 * 功能：题目表的基础增删改查。
 * 逻辑：按场次查询、统计题量等条件在 Service 中拼装。
 */
package com.campus.jobagent.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.interview.entity.InterviewQuestion;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InterviewQuestionMapper extends BaseMapper<InterviewQuestion> {
}
