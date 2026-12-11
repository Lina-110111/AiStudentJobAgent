package com.campus.jobagent.modules.policy.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolicyTextAnalyzerTest {

    private final PolicyTextAnalyzer analyzer = new PolicyTextAnalyzer();

    @Test
    void shouldExtractMeaningfulTermsFromPolicyQuestion() {
        List<String> terms = analyzer.extractTerms("求职创业补贴的申请条件和材料有哪些");

        assertTrue(terms.contains("求职创业"));
        assertTrue(terms.contains("补贴"));
        assertFalse(terms.contains("的申请"));
        assertTrue(terms.size() <= 14);
    }

    @Test
    void shouldExtractTermsFromShortQuestion() {
        List<String> terms = analyzer.extractTerms("试用期多久");

        assertTrue(terms.contains("试用期"));
    }

    @Test
    void shouldReturnEmptyTermsForBlankQuestion() {
        assertTrue(analyzer.extractTerms(" ").isEmpty());
        assertTrue(analyzer.extractTerms(null).isEmpty());
    }

    @Test
    void shouldKeepShortContentInSingleChunk() {
        String content = "第一段内容。第二段内容。";

        List<String> chunks = analyzer.splitIntoChunks(content);

        assertEquals(1, chunks.size());
        assertEquals(content, chunks.get(0));
    }

    @Test
    void shouldSplitLongContentWithoutLosingText() {
        String sentence = "高校毕业生到中小微企业就业可以按规定申请一次性就业补贴。";
        String content = sentence.repeat(20);

        List<String> chunks = analyzer.splitIntoChunks(content);

        assertTrue(chunks.size() > 1);
        chunks.forEach(chunk -> assertTrue(chunk.length() <= 260));
        assertEquals(content, String.join("", chunks));
    }

    @Test
    void shouldBuildSnippetAroundMatchedSentence() {
        String content = "第一句与问题无关。第二句说明求职创业补贴的申请条件。第三句补充说明。";

        String snippet = analyzer.snippet(content, List.of("求职创业"));

        assertTrue(snippet.contains("求职创业补贴"));
    }
}
