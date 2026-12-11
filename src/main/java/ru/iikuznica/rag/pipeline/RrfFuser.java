package ru.iikuznica.rag.pipeline;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Собственная реализация Reciprocal Rank Fusion (ТЗ 3.1).
 * score(d) = sum over sources [ weight_s / (k + rank_s) ].
 * Юнит-тест обязателен (RrfFuserTest).
 */
@Component
public class RrfFuser {

    public List<String> fuse(List<SearchCandidate> bm25,
                             List<SearchCandidate> fuzzy,
                             List<SearchCandidate> dense,
                             int k,
                             int limit) {
        Map<String, Double> scores = new LinkedHashMap<>();
        accumulate(scores, bm25, k);
        accumulate(scores, fuzzy, k);
        accumulate(scores, dense, k);
        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private void accumulate(Map<String, Double> scores, List<SearchCandidate> ranked, int k) {
        if (ranked == null) {
            return;
        }
        for (int i = 0; i < ranked.size(); i++) {
            SearchCandidate c = ranked.get(i);
            scores.merge(c.sku(), c.weight() / (k + i + 1.0), Double::sum);
        }
    }
}
