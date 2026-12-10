package com.campus.jobagent.modules.policy.service.rag;

import com.campus.jobagent.modules.policy.entity.PolicyQaRecord;
import com.campus.jobagent.modules.policy.enums.AnswerSourceType;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyChunkSearchRow;
import com.campus.jobagent.modules.policy.service.PolicyTextAnalyzer;
import com.campus.jobagent.modules.policy.vo.PolicyGeneratedAnswer;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class PolicyAnswerGeneratorImpl implements PolicyAnswerGenerator {

    private static final String SYSTEM_PROMPT = """
            你是高校就业政策问答助手。只能依据用户提供的政策资料作答，
            不得编造政策条款、补贴金额、办理时限或发布部门。
            如果资料没有覆盖问题，必须明确说明资料不足，并建议咨询学校就业部门或主管部门。
            回答使用中文，分点表述，关键结论后标注引用编号，例如[1]。
            """;

    private static final int MAX_CONTEXT_COUNT = 3;

    private static final int MAX_HISTORY_COUNT = 3;

    private static final String NO_EVIDENCE_ANSWER =
            "暂未在政策知识库中检索到与该问题直接相关的内容，系统不会编造政策条款。"
                    + "建议补充关键词后重试，或咨询学校就业指导部门。";

    private final AiChatClient aiChatClient;

    private final PolicyTextAnalyzer policyTextAnalyzer;

    public PolicyAnswerGeneratorImpl(
            AiChatClient aiChatClient,
            PolicyTextAnalyzer policyTextAnalyzer) {
        this.aiChatClient = aiChatClient;
        this.policyTextAnalyzer = policyTextAnalyzer;
    }

    @Override
    public PolicyGeneratedAnswer generate(
            String question,
            List<String> terms,
            List<PolicyChunkSearchRow> contexts,
            List<PolicyQaRecord> history) {
        if (contexts == null || contexts.isEmpty()) {
            return new PolicyGeneratedAnswer(
                    NO_EVIDENCE_ANSWER, AnswerSourceType.RULE.name(), null);
        }

        List<Map<String, String>> messages = buildMessages(question, contexts, history);
        Optional<String> modelAnswer = aiChatClient.chat(messages);
        if (modelAnswer.isPresent()) {
            return new PolicyGeneratedAnswer(
                    modelAnswer.get(), AnswerSourceType.MODEL.name(), aiChatClient.modelName());
        }
        return new PolicyGeneratedAnswer(
                buildRuleAnswer(contexts, terms), AnswerSourceType.RULE.name(), null);
    }

    private List<Map<String, String>> buildMessages(
            String question,
            List<PolicyChunkSearchRow> contexts,
            List<PolicyQaRecord> history) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(message("system", SYSTEM_PROMPT));

        if (history != null && !history.isEmpty()) {
            List<PolicyQaRecord> ordered = new ArrayList<>(history);
            ordered.sort((left, right) -> Long.compare(left.getId(), right.getId()));
            int start = Math.max(0, ordered.size() - MAX_HISTORY_COUNT);
            for (PolicyQaRecord record : ordered.subList(start, ordered.size())) {
                messages.add(message("user", truncate(record.getQuestion(), 300)));
                messages.add(message("assistant", truncate(record.getAnswer(), 500)));
            }
        }

        messages.add(message("user", buildUserPrompt(question, contexts)));
        return messages;
    }

    private String buildUserPrompt(String question, List<PolicyChunkSearchRow> contexts) {
        StringBuilder builder = new StringBuilder("参考资料：\n");
        int index = 1;
        for (PolicyChunkSearchRow context : contexts) {
            if (index > MAX_CONTEXT_COUNT) {
                break;
            }
            builder.append('[').append(index).append("] 标题：")
                    .append(nullToEmpty(context.getTitle()))
                    .append("；发布部门：")
                    .append(nullToEmpty(context.getIssuingDepartment()))
                    .append("；发布日期：")
                    .append(context.getPublishDate() == null
                            ? "未标注" : context.getPublishDate().toString())
                    .append('\n').append("正文：")
                    .append(truncate(context.getContent(), 500))
                    .append('\n');
            index++;
        }
        builder.append("\n用户问题：").append(question);
        builder.append("\n请仅依据上述资料回答，并在结论后标注引用编号。");
        return builder.toString();
    }

    private String buildRuleAnswer(List<PolicyChunkSearchRow> contexts, List<String> terms) {
        StringBuilder builder = new StringBuilder("根据政策知识库检索到的内容，整理如下：\n");
        int index = 1;
        for (PolicyChunkSearchRow context : contexts) {
            if (index > MAX_CONTEXT_COUNT) {
                break;
            }
            builder.append(index).append(". 《")
                    .append(nullToEmpty(context.getTitle())).append("》（")
                    .append(StringUtils.hasText(context.getIssuingDepartment())
                            ? context.getIssuingDepartment() : "发布部门未标注")
                    .append('，')
                    .append(context.getPublishDate() == null
                            ? "发布日期未标注" : context.getPublishDate().toString())
                    .append("）：")
                    .append(policyTextAnalyzer.snippet(context.getContent(), terms))
                    .append('\n');
            index++;
        }
        builder.append("\n以上内容由系统从政策知识库中自动摘录整理，仅供参考；")
                .append("具体办理条件、金额和时限请以政策原文和主管部门答复为准。");
        return builder.toString();
    }

    private Map<String, String> message(String role, String content) {
        Map<String, String> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String truncate(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength
                ? trimmed
                : trimmed.substring(0, maxLength) + "...";
    }
}
