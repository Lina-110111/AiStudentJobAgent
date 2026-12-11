package com.campus.jobagent.modules.policy.service.rag;

import com.campus.jobagent.modules.policy.mapper.PolicyKnowledgeChunkMapper;
import com.campus.jobagent.modules.policy.mapper.projection.PolicyChunkSearchRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PolicyRetrievalServiceImpl implements PolicyRetrievalService {

    private static final int MAX_RESULTS = 5;

    private static final int MAX_CHUNKS_PER_POLICY = 2;

    private final PolicyKnowledgeChunkMapper chunkMapper;

    public PolicyRetrievalServiceImpl(PolicyKnowledgeChunkMapper chunkMapper) {
        this.chunkMapper = chunkMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PolicyChunkSearchRow> retrieve(List<String> terms) {
        if (terms == null || terms.isEmpty()) {
            return List.of();
        }
        List<PolicyChunkSearchRow> rows = chunkMapper.searchByTerms(terms);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }

        Map<Long, Integer> scored = new HashMap<>();
        for (PolicyChunkSearchRow row : rows) {
            scored.put(row.getChunkId(), score(row, terms));
        }
        List<PolicyChunkSearchRow> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator
                .comparingInt((PolicyChunkSearchRow row) -> scored.getOrDefault(row.getChunkId(), 0))
                .reversed()
                .thenComparing(PolicyChunkSearchRow::getPolicyId)
                .thenComparing(PolicyChunkSearchRow::getChunkNo));

        List<PolicyChunkSearchRow> selected = new ArrayList<>();
        Map<Long, Integer> policyHits = new HashMap<>();
        for (PolicyChunkSearchRow row : sorted) {
            if (scored.getOrDefault(row.getChunkId(), 0) <= 0) {
                continue;
            }
            int hits = policyHits.getOrDefault(row.getPolicyId(), 0);
            if (hits >= MAX_CHUNKS_PER_POLICY) {
                continue;
            }
            selected.add(row);
            policyHits.put(row.getPolicyId(), hits + 1);
            if (selected.size() >= MAX_RESULTS) {
                break;
            }
        }
        return selected;
    }

    private int score(PolicyChunkSearchRow row, List<String> terms) {
        String title = row.getTitle() == null ? "" : row.getTitle();
        String keywords = row.getKeywords() == null ? "" : row.getKeywords();
        String content = row.getContent() == null ? "" : row.getContent();
        int score = 0;
        for (String term : terms) {
            if (title.contains(term)) {
                score += 4;
            }
            if (keywords.contains(term)) {
                score += 2;
            }
            if (content.contains(term)) {
                score += 1;
            }
        }
        return score;
    }
}
