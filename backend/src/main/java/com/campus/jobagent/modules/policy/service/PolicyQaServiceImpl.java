package com.campus.jobagent.modules.policy.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.jobagent.common.page.PageResult;
import com.campus.jobagent.modules.policy.dto.PolicyQaHistoryQuery;
import com.campus.jobagent.modules.policy.dto.PolicyQaRequest;
import com.campus.jobagent.modules.policy.entity.PolicyQaCitation;
import com.campus.jobagent.modules.policy.entity.PolicyQaRecord;
import com.campus.jobagent.modules.policy.enums.PolicyDataSource;
import com.campus.jobagent.modules.policy.mapper.PolicyQaCitationMapper;
import com.campus.jobagent.modules.policy.mapper.PolicyQaRecordMapper;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyChunkSearchRow;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyCitationRow;
import com.campus.jobagent.modules.policy.service.rag.PolicyAnswerGenerator;
import com.campus.jobagent.modules.policy.service.rag.PolicyRetrievalService;
import com.campus.jobagent.modules.policy.vo.PolicyCitationView;
import com.campus.jobagent.modules.policy.vo.PolicyGeneratedAnswer;
import com.campus.jobagent.modules.policy.vo.PolicyQaAnswerView;
import com.campus.jobagent.modules.policy.vo.PolicyQaRecordView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PolicyQaServiceImpl implements PolicyQaService {

    private static final int MAX_CITATION_COUNT = 3;

    private static final int HISTORY_CONTEXT_COUNT = 3;

    private static final String DISCLAIMER =
            "回答由系统结合政策知识库检索结果生成，仅供就业参考，具体办理以政策原文和主管部门答复为准。";

    private static final String DEMO_NOTICE =
            "当前知识库包含标记为演示数据（dataSource=DEMO）的政策条目，不代表官方文件原文。";

    private final PolicyTextAnalyzer policyTextAnalyzer;

    private final PolicyRetrievalService policyRetrievalService;

    private final PolicyAnswerGenerator policyAnswerGenerator;

    private final PolicyQaRecordMapper qaRecordMapper;

    private final PolicyQaCitationMapper qaCitationMapper;

    public PolicyQaServiceImpl(
            PolicyTextAnalyzer policyTextAnalyzer,
            PolicyRetrievalService policyRetrievalService,
            PolicyAnswerGenerator policyAnswerGenerator,
            PolicyQaRecordMapper qaRecordMapper,
            PolicyQaCitationMapper qaCitationMapper) {
        this.policyTextAnalyzer = policyTextAnalyzer;
        this.policyRetrievalService = policyRetrievalService;
        this.policyAnswerGenerator = policyAnswerGenerator;
        this.qaRecordMapper = qaRecordMapper;
        this.qaCitationMapper = qaCitationMapper;
    }

    @Override
    @Transactional
    public PolicyQaAnswerView ask(Long userId, PolicyQaRequest request) {
        String question = request.question().trim();
        String conversationId = StringUtils.hasText(request.conversationId())
                ? request.conversationId().trim()
                : UUID.randomUUID().toString();

        List<String> terms = policyTextAnalyzer.extractTerms(question);
        List<PolicyChunkSearchRow> contexts = policyRetrievalService.retrieve(terms);
        List<PolicyQaRecord> history = qaRecordMapper.selectRecentByConversation(
                userId, conversationId, HISTORY_CONTEXT_COUNT);

        PolicyGeneratedAnswer generated = policyAnswerGenerator.generate(
                question, terms, contexts, history);

        PolicyQaRecord record = new PolicyQaRecord();
        record.setUserId(userId);
        record.setConversationId(conversationId);
        record.setQuestion(question);
        record.setAnswer(generated.answer());
        record.setSourceType(generated.sourceType());
        record.setModelName(generated.modelName());
        qaRecordMapper.insert(record);

        List<PolicyChunkSearchRow> cited = contexts.stream()
                .limit(MAX_CITATION_COUNT)
                .toList();
        List<PolicyCitationView> citations = new ArrayList<>();
        int order = 1;
        for (PolicyChunkSearchRow context : cited) {
            PolicyQaCitation citation = new PolicyQaCitation();
            citation.setQaRecordId(record.getId());
            citation.setPolicyId(context.getPolicyId());
            citation.setChunkId(context.getChunkId());
            citation.setCitationOrder(order);
            qaCitationMapper.insert(citation);
            citations.add(toCitationView(context, terms));
            order++;
        }

        return new PolicyQaAnswerView(
                record.getId(),
                conversationId,
                question,
                generated.answer(),
                generated.sourceType(),
                generated.modelName(),
                !contexts.isEmpty(),
                buildNotice(contexts),
                citations);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<PolicyQaRecordView> history(Long userId, PolicyQaHistoryQuery query) {
        long page = query.page() == null ? 1 : query.page();
        long size = query.size() == null ? 10 : query.size();
        LambdaQueryWrapper<PolicyQaRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PolicyQaRecord::getUserId, userId);
        if (StringUtils.hasText(query.conversationId())) {
            wrapper.eq(PolicyQaRecord::getConversationId, query.conversationId().trim());
        }
        wrapper.orderByDesc(PolicyQaRecord::getId);

        Page<PolicyQaRecord> result = qaRecordMapper.selectPage(new Page<>(page, size), wrapper);
        List<Long> recordIds = result.getRecords().stream()
                .map(PolicyQaRecord::getId)
                .toList();
        Map<Long, List<PolicyCitationView>> citationMap = new HashMap<>();
        if (!recordIds.isEmpty()) {
            for (PolicyCitationRow row : qaCitationMapper.selectByQaRecordIds(recordIds)) {
                citationMap.computeIfAbsent(row.getQaRecordId(), key -> new ArrayList<>())
                        .add(new PolicyCitationView(
                                row.getPolicyId(),
                                row.getTitle(),
                                row.getIssuingDepartment(),
                                row.getPublishDate(),
                                row.getSourceUrl(),
                                row.getChunkNo(),
                                policyTextAnalyzer.snippet(row.getContent(), List.of())));
            }
        }

        List<PolicyQaRecordView> records = result.getRecords().stream()
                .map(record -> new PolicyQaRecordView(
                        record.getId(),
                        record.getConversationId(),
                        record.getQuestion(),
                        record.getAnswer(),
                        record.getSourceType(),
                        record.getModelName(),
                        record.getCreatedAt(),
                        citationMap.getOrDefault(record.getId(), List.of())))
                .toList();
        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    private PolicyCitationView toCitationView(
            PolicyChunkSearchRow context, List<String> terms) {
        return new PolicyCitationView(
                context.getPolicyId(),
                context.getTitle(),
                context.getIssuingDepartment(),
                context.getPublishDate(),
                context.getSourceUrl(),
                context.getChunkNo(),
                policyTextAnalyzer.snippet(context.getContent(), terms));
    }

    private String buildNotice(List<PolicyChunkSearchRow> contexts) {
        if (contexts.isEmpty()) {
            return "未检索到可靠政策依据，系统不会编造政策条款。请补充关键词后重试。";
        }
        boolean hasDemo = contexts.stream()
                .anyMatch(context -> PolicyDataSource.DEMO.name()
                        .equals(context.getDataSource()));
        return hasDemo ? DISCLAIMER + " " + DEMO_NOTICE : DISCLAIMER;
    }
}
