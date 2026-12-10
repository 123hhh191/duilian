package com.coupletstudio.review;

import com.coupletstudio.model.DeepSeekClient;
import com.coupletstudio.web.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextReviewTest {
    private final ObjectMapper json = new ObjectMapper();
    private final List<Audit> logs = new ArrayList<>();
    private List<TextReviewMapper.Keyword> words = List.of();
    private JsonNode output = json.createObjectNode().put("decision", "ALLOW").put("category", "SAFE");
    private int modelCalls;
    private boolean modelUnavailable;
    private final TextReview review = new TextReview(new TextReviewMapper() {
        public List<Keyword> enabledKeywords() { return words; }

        public void auditKeyword(long actor, Long work, String scope, long rule, String word) {
            assertEquals("test_word", word);
            logs.add(new Audit("BLOCK", "KEYWORD", rule));
        }

        public void audit(long actor, Long work, String scope, String decision, String category, Long rule) {
            logs.add(new Audit(decision, category, rule));
        }
    }, new DeepSeekClient("", json) {
        public JsonNode complete(String instructions, String input, int maxTokens) {
            modelCalls++;
            if (modelUnavailable) throw new ModelFailure(true, "fixture");
            return output;
        }
    }, json);

    @Test
    void normalizedKeywordIsBlockedBeforeTheModel() {
        words = List.of(new TextReviewMapper.Keyword(7, "test_word"));
        var error = assertThrows(ApiException.class, () -> inspect("ＴＥＳＴ＿\u200bＷＯＲＤ"));
        assertEquals("CONTENT_REJECTED", error.code());
        assertEquals(0, modelCalls);
        assertEquals(List.of(new Audit("BLOCK", "KEYWORD", 7L)), logs);
    }

    @Test
    void aKeywordMissStillRequiresAnExplicitModelPass() {
        inspect("春满人间千门喜");
        assertEquals(1, modelCalls);
        assertEquals(List.of(new Audit("ALLOW", "SAFE", null)), logs);
    }

    @Test
    void suspiciousModelResultsAreReturnedWithoutStoringModelText() {
        output = json.createObjectNode().put("decision", "REVIEW").put("category", "OTHER");
        var error = assertThrows(ApiException.class, () -> inspect("review-test"));
        assertEquals("CONTENT_REVIEW_REQUIRED", error.code());
        assertEquals(List.of(new Audit("REVIEW", "OTHER", null)), logs);
    }

    @Test
    void formatErrorsAndUnavailableModelsFailClosed() {
        output = json.createObjectNode().put("decision", "ALLOW").put("category", "SAFE").put("raw", "fixture");
        assertEquals("CONTENT_REVIEW_UNAVAILABLE", assertThrows(ApiException.class, () -> inspect("format-test")).code());
        modelUnavailable = true;
        assertEquals("CONTENT_REVIEW_UNAVAILABLE", assertThrows(ApiException.class, () -> inspect("offline-test")).code());
        assertEquals(List.of(new Audit("ERROR", "INVALID_OUTPUT", null), new Audit("ERROR", "SERVICE_ERROR", null)), logs);
    }

    @Test
    void workRequiresAnAllowedTagInTheSameReview() {
        output = json.createObjectNode().put("decision", "ALLOW").put("category", "SAFE").put("tag", "山水四时").put("animal","无").put("meaning","闲适寄情");
        assertEquals("山水四时", review.requirePass(1, null, TextReview.Scope.DRAFT, Map.of("upperLine", "山水")).topic().name());
        assertEquals(1, modelCalls);
        output = json.createObjectNode().put("decision", "ALLOW").put("category", "SAFE").put("tag", "随意标签");
        assertThrows(ApiException.class, () -> review.requirePass(1, null, TextReview.Scope.PUBLICATION, Map.of()));
    }

    private void inspect(String text) {
        review.requirePass(1, 2L, TextReview.Scope.COMMENT, Map.of("body", text));
    }

    private record Audit(String decision, String category, Long ruleId) {}
}
