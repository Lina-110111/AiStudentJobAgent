package com.campus.jobagent.modules.policy.service;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 政策文本处理：问题关键词抽取、正文分片、引用摘要。
 *
 * <p>第一阶段不引入分词组件和向量检索，通过中文停顿字过滤加 2-4 字窗口生成
 * 检索词，再由 MySQL LIKE 完成基础检索，避免虚构未接入的检索能力。</p>
 */
@Component
public class PolicyTextAnalyzer {

    private static final Pattern CJK_PATTERN = Pattern.compile("[\\u4e00-\\u9fa5]+");

    private static final Pattern LATIN_PATTERN = Pattern.compile("[A-Za-z0-9]{2,}");

    private static final Pattern SENTENCE_PATTERN =
            Pattern.compile("(?<=[。；;！!？?\\n])");

    private static final Set<Character> FILLER_CHARS = Set.of(
            '的', '了', '吗', '呢', '吧', '啊', '我', '你', '他', '她', '它',
            '是', '想', '要', '有', '在', '和', '与', '及', '怎', '么', '如',
            '何', '哪', '些', '什', '否', '需', '会', '就', '都', '还', '这',
            '那', '个', '们', '一', '名', '位', '能', '可', '以', '请', '问',
            '对', '于', '关', '把', '被', '从', '向', '给', '让', '很', '更', '最');

    private static final int MAX_TERMS = 14;

    private static final int MAX_FOUR_GRAM_TERMS = 6;

    private static final int MAX_THREE_GRAM_TERMS = 5;

    private static final int MAX_TWO_GRAM_TERMS = 5;

    private static final int DEFAULT_CHUNK_LENGTH = 260;

    private static final int DEFAULT_SNIPPET_LENGTH = 180;

    public List<String> extractTerms(String question) {
        if (!StringUtils.hasText(question)) {
            return List.of();
        }
        String text = question.trim();
        List<String> fourGrams = new ArrayList<>();
        List<String> threeGrams = new ArrayList<>();
        List<String> twoGrams = new ArrayList<>();

        Matcher cjkMatcher = CJK_PATTERN.matcher(text);
        while (cjkMatcher.find()) {
            String run = cjkMatcher.group();
            collectGrams(run, 4, MAX_FOUR_GRAM_TERMS, fourGrams);
            collectGrams(run, 3, MAX_THREE_GRAM_TERMS, threeGrams);
            collectGrams(run, 2, MAX_TWO_GRAM_TERMS, twoGrams);
        }

        Set<String> terms = new LinkedHashSet<>();
        addLimited(terms, fourGrams, MAX_FOUR_GRAM_TERMS);
        addLimited(terms, threeGrams, MAX_THREE_GRAM_TERMS);
        addLimited(terms, twoGrams, MAX_TWO_GRAM_TERMS);

        Matcher latinMatcher = LATIN_PATTERN.matcher(text);
        while (latinMatcher.find() && terms.size() < MAX_TERMS) {
            terms.add(latinMatcher.group().toLowerCase(Locale.ROOT));
        }

        return terms.stream().limit(MAX_TERMS).toList();
    }

    public List<String> splitIntoChunks(String content) {
        return splitIntoChunks(content, DEFAULT_CHUNK_LENGTH);
    }

    public List<String> splitIntoChunks(String content, int maxLength) {
        if (!StringUtils.hasText(content)) {
            return List.of();
        }
        int limit = Math.max(80, maxLength);
        List<String> sentences = new ArrayList<>();
        for (String part : SENTENCE_PATTERN.split(content.strip())) {
            String sentence = part.replace('\r', ' ').replace('\n', ' ').trim();
            if (sentence.isEmpty()) {
                continue;
            }
            if (sentence.length() <= limit) {
                sentences.add(sentence);
            } else {
                for (int start = 0; start < sentence.length(); start += limit) {
                    sentences.add(sentence.substring(start, Math.min(start + limit, sentence.length())));
                }
            }
        }

        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String sentence : sentences) {
            if (current.length() > 0 && current.length() + sentence.length() > limit) {
                chunks.add(current.toString());
                current.setLength(0);
            }
            current.append(sentence);
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
        return chunks;
    }

    public String snippet(String content, List<String> terms) {
        return snippet(content, terms, DEFAULT_SNIPPET_LENGTH);
    }

    public String snippet(String content, List<String> terms, int maxLength) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        int limit = Math.max(40, maxLength);
        String text = content.replace('\r', ' ').replace('\n', ' ').trim();
        String candidate = text;
        if (terms != null && !terms.isEmpty()) {
            for (String sentence : SENTENCE_PATTERN.split(text)) {
                String trimmed = sentence.trim();
                boolean matched = terms.stream().anyMatch(trimmed::contains);
                if (matched) {
                    candidate = trimmed;
                    break;
                }
            }
        }
        return candidate.length() <= limit ? candidate : candidate.substring(0, limit) + "...";
    }

    private void collectGrams(
            String run, int gramLength, int limit, List<String> target) {
        if (run.length() < gramLength || target.size() >= limit) {
            return;
        }
        for (int start = 0; start + gramLength <= run.length(); start++) {
            String term = run.substring(start, start + gramLength);
            if (containsFiller(term) || target.contains(term)) {
                continue;
            }
            target.add(term);
            if (target.size() >= limit) {
                return;
            }
        }
    }

    private boolean containsFiller(String term) {
        for (int index = 0; index < term.length(); index++) {
            if (FILLER_CHARS.contains(term.charAt(index))) {
                return true;
            }
        }
        return false;
    }

    private void addLimited(Set<String> target, List<String> source, int limit) {
        int count = 0;
        for (String term : source) {
            if (count >= limit || target.size() >= MAX_TERMS) {
                return;
            }
            if (target.add(term)) {
                count++;
            }
        }
    }
}
