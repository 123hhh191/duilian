package com.coupletstudio.creation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoupletCheckTest {
    private static final String PINGSHUI = "PINGSHUI";
    private static final String MODERN = "ZHONGHUA_NEW";
    private static final String PINGSHUI_UPPER = "春风吹暖小桥东";
    private static final String PINGSHUI_LOWER = "夜雨敲寒画阁中";
    private static final String MODERN_UPPER = "春风梳柳岸";
    private static final String MODERN_LOWER = "暮雨洗青山";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static CoupletCheck check;

    @BeforeAll
    static void loadRhymes() throws Exception {
        check = new CoupletCheck(new RhymeLexicon(JSON));
    }

    @Test
    void pingshuiAllowsEqualToneAtTheWholeLineEnd() throws Exception {
        assertNull(validate("  " + PINGSHUI_UPPER + "， ", PINGSHUI_LOWER + "。", PINGSHUI, "NORMAL", oldReview()));
        rejects(PINGSHUI_UPPER, "夜雨敲寒画阁南", PINGSHUI, oldReview(), "不属于同一韵部");
    }

    @Test
    void pingshuiStillChecksKeyPointsAndEarlierClauseEnds() throws Exception {
        rejects(PINGSHUI_UPPER, "晚风敲寒画阁中", PINGSHUI, oldReview(), "第 2 字");
        var review = assessment("[[2,1],[2,2,2,1]]", true);
        review.withObject("lowerReadings").put("10", "上平声部/一东");
        rejects("春风至，" + PINGSHUI_UPPER, "暮雨落，" + PINGSHUI_LOWER, PINGSHUI, review, "第 3 字");
    }

    @Test
    void modernRhymeChecksToneAtTheWholeLineEnd() throws Exception {
        assertNull(validate(MODERN_UPPER, MODERN_LOWER, MODERN, "NORMAL", assessment("[[2,1,2]]", true)));
        rejects(MODERN_UPPER, "暮雨洗青涧", MODERN, assessment("[[2,1,2]]", true), "第 5 字");
    }

    @Test
    void ambiguousEndingsRequireAContextualReading() throws Exception {
        var unresolved = assessment("[[2,2,2,1]]", true);
        rejects(PINGSHUI_UPPER, PINGSHUI_LOWER, PINGSHUI, unresolved, "第 7 字缺少");
        unresolved.withObject("lowerReadings").put("7", "去声部/一送");
        rejects(PINGSHUI_UPPER, PINGSHUI_LOWER, PINGSHUI, unresolved, "不属于同一韵部");
    }

    @Test
    void wuqingRelaxesOnlySemanticAssociation() throws Exception {
        var review = assessment("[[2,1,2]]", false);
        rejects(MODERN_UPPER, MODERN_LOWER, MODERN, review, "内容关联");
        assertNull(validate(MODERN_UPPER, MODERN_LOWER, MODERN, "WUQING", review));
        assertTrue(validate(MODERN_UPPER, "暮雨洗青涧", MODERN, "WUQING", review).contains("第 5 字"));
    }

    @Test
    void relaxedGradesAlwaysRequireEqualHanCounts() throws Exception {
        var top = check.shape(MODERN_UPPER);
        var lower = check.shape(MODERN_LOWER);
        var review = assessment("[[2,1,2]]", true);
        assertEquals(CoupletCheck.Match.STRICT, check.grade(top, lower, MODERN, "NORMAL", review));
        assertEquals(CoupletCheck.Match.STRUCTURE, check.grade(top, check.shape("暮雨洗青涧"), MODERN, "NORMAL", review));
        assertEquals(CoupletCheck.Match.CLAUSES, check.grade(top, lower, MODERN, "NORMAL", null));
        assertEquals(CoupletCheck.Match.LENGTH, check.grade(top, check.shape("暮雨，洗青山"), MODERN, "NORMAL", null));
        assertNull(check.grade(top, check.shape("暮雨洗山"), MODERN, "NORMAL", review));
    }

    private static ObjectNode oldReview() throws Exception {
        var review = assessment("[[2,2,2,1]]", true);
        review.withObject("lowerReadings").put("7", "上平声部/一东");
        return review;
    }

    private static ObjectNode assessment(String rhythm, boolean related) throws Exception {
        var review = JSON.createObjectNode();
        review.set("upperRhythm", JSON.readTree(rhythm));
        review.set("lowerRhythm", JSON.readTree(rhythm));
        return review.put("wordClass", true).put("structure", true).put("related", related).put("weight", true);
    }

    private static String validate(String upper, String lower, String standard, String type, ObjectNode review) {
        return check.validate(check.shape(upper), check.shape(lower), standard, type, review);
    }

    private static void rejects(String upper, String lower, String standard, ObjectNode review, String expected) {
        String actual = validate(upper, lower, standard, "NORMAL", review);
        assertTrue(actual != null && actual.contains(expected), () -> "expected " + expected + ", received " + actual);
    }
}
