package com.vtfilestorage.ai;

import org.springframework.stereotype.Component;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

@Component
public class LocalDocumentAnalyzer implements DocumentAnalyzer {

    private static final int SUMMARY_MAX_CHARS = 320;
    private static final int TAG_LIMIT = 6;
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-zA-Z][a-zA-Z0-9_-]{2,}");
    private static final Set<String> STOP_WORDS = Set.of(
            "and", "are", "but", "can", "for", "from", "has", "have", "into", "not",
            "that", "the", "their", "this", "through", "using", "while", "with", "without",
            "you", "your", "file", "files", "text", "data", "will"
    );

    private final AiProperties properties;

    public LocalDocumentAnalyzer(AiProperties properties) {
        this.properties = properties;
    }

    @Override
    public DocumentAnalysis analyze(String text) {
        String normalized = normalize(text);
        return new DocumentAnalysis(summarize(normalized), tags(normalized), embed(normalized));
    }

    @Override
    public double[] embed(String text) {
        double[] vector = new double[properties.embeddingDimensions()];
        for (String token : tokens(text)) {
            int hash = token.hashCode();
            int index = Math.floorMod(hash, vector.length);
            vector[index] += (hash & 1) == 0 ? 1.0 : -1.0;
        }
        normalizeVector(vector);
        return vector;
    }

    private String summarize(String text) {
        if (text.length() <= SUMMARY_MAX_CHARS) {
            return text;
        }

        BreakIterator iterator = BreakIterator.getSentenceInstance(Locale.US);
        iterator.setText(text);
        StringBuilder summary = new StringBuilder();
        int start = iterator.first();
        for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
            String sentence = text.substring(start, end).trim();
            if (sentence.isEmpty()) {
                continue;
            }
            if (!summary.isEmpty() && summary.length() + sentence.length() + 1 > SUMMARY_MAX_CHARS) {
                break;
            }
            if (!summary.isEmpty()) {
                summary.append(' ');
            }
            summary.append(sentence);
        }

        if (summary.isEmpty()) {
            return text.substring(0, SUMMARY_MAX_CHARS - 3) + "...";
        }
        return summary.toString();
    }

    private List<String> tags(String text) {
        Map<String, Integer> counts = new HashMap<>();
        for (String token : tokens(text)) {
            counts.merge(token, 1, Integer::sum);
        }

        return counts.entrySet().stream()
                .sorted(Comparator
                        .<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(TAG_LIMIT)
                .map(Map.Entry::getKey)
                .toList();
    }

    private List<String> tokens(String text) {
        List<String> result = new ArrayList<>();
        TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT))
                .results()
                .map(MatchResult::group)
                .filter(token -> token.length() > 2)
                .filter(token -> !STOP_WORDS.contains(token))
                .forEach(result::add);
        return result;
    }

    private String normalize(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    private void normalizeVector(double[] vector) {
        double sum = 0.0;
        for (double value : vector) {
            sum += value * value;
        }
        if (sum == 0.0) {
            return;
        }
        double length = Math.sqrt(sum);
        for (int i = 0; i < vector.length; i++) {
            vector[i] = vector[i] / length;
        }
    }
}
