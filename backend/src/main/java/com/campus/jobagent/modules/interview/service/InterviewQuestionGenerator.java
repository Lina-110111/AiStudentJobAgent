/*
 * 【AI 面试训练模块】面试题目生成器
 * 功能：按场景从固定题库取题，并把岗位名拼进题干。
 * 逻辑：使用固定题库而非随机生成，保证同一场景下的训练内容稳定、可复现、便于演示。
 */
package com.campus.jobagent.modules.interview.service;

import com.campus.jobagent.modules.interview.enums.InterviewSceneType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 按面试场景生成结构化问题。题目为固定题库，保证同一场景下训练内容稳定、可复现。
 */
@Component
public class InterviewQuestionGenerator {

    /** 未指定岗位时使用的占位词 */
    private static final String DEFAULT_POSITION = "目标";

    /**
     * 按场景取题。
     *
     * @param sceneType 场景：TECH 技术岗 / MANAGEMENT 管理岗 / COMPREHENSIVE 综合素质
     * @param position  岗位名，会拼进题干；为空时使用「目标」
     * @param count     需要的题目数量，超过题库规模时按题库实际数量返回
     * @return 题目文本列表，顺序固定，题号由调用方编排
     */
    public List<String> generate(InterviewSceneType sceneType, String position, int count) {
        String target = position == null || position.isBlank() ? DEFAULT_POSITION : position.trim();
        List<String> pool = switch (sceneType) {
            case TECH -> techQuestions(target);
            case MANAGEMENT -> managementQuestions(target);
            case COMPREHENSIVE -> comprehensiveQuestions(target);
        };
        List<String> result = new ArrayList<>(count);
        for (int i = 0; i < count && i < pool.size(); i++) {
            result.add(pool.get(i));
        }
        return result;
    }

    /** 技术岗题库：项目经历、技术难点、质量管理、协作分歧、学习能力等 */
    private List<String> techQuestions(String position) {
        return List.of(
                "请用两分钟做一个自我介绍，并说明你为什么适合" + position + "岗位。",
                "请介绍一个你参与过的项目，说明你的职责、遇到的技术难点以及解决方式。",
                "在" + position + "相关的工作中，你如何保证方案或代码的质量？请结合具体做法说明。",
                "当你和团队成员在技术方案上产生分歧时，你会怎么处理？",
                "如果让你在两周内学习一项陌生技术并落地，你会如何规划？",
                "请谈谈你对" + position + "岗位未来发展趋势的理解。",
                "请描述一次失败经历，你从中总结了什么。",
                "如果线上出现紧急故障，你的排查思路是什么？"
        );
    }

    /** 管理岗题库：组织协调、人员管理、优先级、绩效反馈、向上沟通等 */
    private List<String> managementQuestions(String position) {
        return List.of(
                "请用两分钟做一个自我介绍，并说明你为什么适合" + position + "方向的管理工作。",
                "请描述一次你组织协调多人共同完成任务的经历，你在其中承担什么角色。",
                "团队中有人长期消极怠工，你会如何处理？",
                "在资源有限的情况下，你如何为团队排定任务优先级？",
                "你如何给团队成员做绩效反馈？请举例说明。",
                "当你和上级的意见不一致时，你会怎么做？",
                "你如何衡量一个团队的工作成果？",
                "请描述一次你的决策失误，以及你后续的改进措施。"
        );
    }

    /** 综合素质题库：自我认知、抗压、时间管理、合作、职业规划等 */
    private List<String> comprehensiveQuestions(String position) {
        return List.of(
                "请用两分钟做一个自我介绍。",
                "你最大的优点和缺点分别是什么？请结合" + position + "岗位说明。",
                "请描述一次压力很大的经历，你是如何应对的？",
                "你如何安排自己的学习和工作？",
                "与陌生同事合作时，你如何快速建立信任？",
                "你如何看待加班？",
                "请谈谈你未来三年的职业规划。",
                "请描述一次被批评或被拒绝的经历，你从中收获了什么。"
        );
    }
}
