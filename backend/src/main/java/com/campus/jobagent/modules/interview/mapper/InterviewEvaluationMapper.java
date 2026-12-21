/*
 * 【AI 面试训练模块】评分记录 Mapper
 * 功能：评分表的基础增删改查。
 * 逻辑：报告与历史列表中的平均分统计在 Service 中按场次聚合。
 */
package com.campus.jobagent.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.jobagent.modules.interview.entity.InterviewEvaluation;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InterviewEvaluationMapper extends BaseMapper<InterviewEvaluation> {
}
