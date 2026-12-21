/*
 * 【AI 面试训练模块】训练状态枚举
 * 功能：定义 IN_PROGRESS 进行中、FINISHED 已完成、ABORTED 已中止。
 * 逻辑：只有进行中的场次允许继续作答，状态变化由业务动作驱动。
 */
package com.campus.jobagent.modules.interview.enums;

/**
 * 面试训练场次状态。
 */
public enum InterviewStatus {
    /** 训练进行中 */
    IN_PROGRESS,
    /** 训练已完成，可查看报告 */
    FINISHED,
    /** 训练已终止 */
    ABORTED
}
