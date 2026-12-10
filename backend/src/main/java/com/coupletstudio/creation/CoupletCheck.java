package com.coupletstudio.creation;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 解析联文分句并校验字数，结合韵书及审校结果评定候选联的匹配等级。 */
@Component
public class CoupletCheck {
    public static final String VERSION = "couplet-graded-v2";
    private final RhymeLexicon lexicon;

    public CoupletCheck(RhymeLexicon lexicon) { this.lexicon = lexicon; }

    // 保留分句边界，按 Unicode 码点统计汉字，标点和空白不计入字数。
    public Verse shape(String text) {
        var clauses = new ArrayList<int[]>();
        for (String clause : text.strip().split("[\\p{P}\\r\\n]+")) {
            int[] characters = clause.codePoints().filter(codePoint -> !Character.isWhitespace(codePoint)).toArray();
            if (characters.length == 0) continue;
            if (characters.length > 120) return null;
            for (int character : characters) {
                if (Character.UnicodeScript.of(character) != Character.UnicodeScript.HAN) return null;
            }
            clauses.add(characters);
        }
        return clauses.isEmpty() ? null : new Verse(clauses);
    }

    public boolean balanced(Verse upper, Verse lower) {
        if (upper == null || lower == null || upper.clauses().size() != lower.clauses().size()) return false;
        for (int index = 0; index < upper.clauses().size(); index++) {
            if (upper.clauses().get(index).length != lower.clauses().get(index).length) return false;
        }
        return true;
    }

    public Map<String, List<String>> ambiguous(Verse verse, String standard) {
        var result = new LinkedHashMap<String, List<String>>();
        int position = 0;
        for (int[] clause : verse.clauses()) {
            for (int character : clause) {
                position++;
                var options = lexicon.readings(standard, character);
                if (options.size() > 1) result.put(Integer.toString(position), options.stream().map(RhymeLexicon.Reading::label).toList());
            }
        }
        return result;
    }

    enum Match { STRICT, STRUCTURE, CLAUSES, LENGTH }

    // 返回可证明的最高等级。没有审校结果时只依赖本地汉字计数和分句边界。
    Match grade(Verse upper, Verse lower, String standard, String type, JsonNode review) {
        if (upper == null || lower == null || upper.length() != lower.length()) return null;
        if (!balanced(upper, lower)) return Match.LENGTH;
        if (review == null) return Match.CLAUSES;
        if (validate(upper, lower, standard, type, review) == null) return Match.STRICT;
        if (isTrue(review, "wordClass") && isTrue(review, "structure")
                && ("WUQING".equals(type) || isTrue(review, "related"))) return Match.STRUCTURE;
        return Match.CLAUSES;
    }

    public String validate(Verse upper, Verse lower, String standard, String type, JsonNode review) {
        if (!balanced(upper, lower)) return "上下联字数、句数或分句长度不一致。";
        var upperRhythm = review.path("upperRhythm");
        var lowerRhythm = review.path("lowerRhythm");
        if (!upperRhythm.equals(lowerRhythm) || !upperRhythm.isArray() || upperRhythm.size() != upper.clauses().size()) {
            return "上下联节奏不一致或缺少节奏评估。";
        }
        String phonology = checkSounds(upper, lower, standard, upperRhythm, review.path("upperReadings"), review.path("lowerReadings"));
        if (phonology != null) return phonology;
        if (!isTrue(review, "wordClass")) return "对应词语的词性不相当。";
        if (!isTrue(review, "structure")) return "上下联的句法结构不相当。";
        if (!"WUQING".equals(type) && !isTrue(review, "related")) return "上下联内容关联不足。";
        if (!isTrue(review, "weight")) return "下联的意象或气势未达到要求。";
        return null;
    }

    private String checkSounds(Verse upper, Verse lower, String standard, JsonNode rhythm, JsonNode upperReadings,
                               JsonNode lowerReadings) {
        boolean oldRhyme = "PINGSHUI".equals(standard);
        int offset = 0;
        for (int clause = 0; clause < upper.clauses().size(); clause++) {
            int[] top = upper.clauses().get(clause);
            int[] bottom = lower.clauses().get(clause);
            var beats = rhythm.path(clause);
            if (!beats.isArray() || beats.isEmpty()) return "缺少可验证的节奏分组。";
            int position = 0;
            for (var beat : beats) {
                if (!beat.isIntegralNumber() || !beat.canConvertToInt() || beat.intValue() < 1 || beat.intValue() > top.length - position) {
                    return "节奏分组位置无效。";
                }
                position += beat.intValue();
                boolean terminal = clause == upper.clauses().size() - 1 && position == top.length;
                String key = Integer.toString(offset + position);
                var topReading = resolve(standard, top[position - 1], upperReadings.path(key).asText(""), terminal);
                var bottomReading = resolve(standard, bottom[position - 1], lowerReadings.path(key).asText(""), terminal);
                if (topReading == null || bottomReading == null) return "第 " + key + " 字缺少可确定的音韵记录。";
                if (terminal && !topReading.group().equals(bottomReading.group())) return "上下联末字不属于同一韵部。";
                // 平水韵只豁免整联最后一个字的平仄限制，中间分句的末字仍按节奏点检查。
                if ((!terminal || !oldRhyme) && topReading.level() == bottomReading.level()) {
                    return "第 " + key + " 字位于关键节奏点，平仄应相对。";
                }
                if (terminal && !oldRhyme && topReading.level()) return "中华新韵整联末字须上仄下平。";
            }
            if (position != top.length) return "节奏分组未覆盖分句全部联文。";
            offset += top.length;
        }
        return null;
    }

    private RhymeLexicon.Reading resolve(String standard, int character, String label, boolean needsGroup) {
        var candidates = lexicon.readings(standard, character);
        if (candidates.isEmpty()) return null;
        var first = candidates.getFirst();
        if (candidates.stream().allMatch(reading -> reading.level() == first.level()
                && (!needsGroup || reading.group().equals(first.group())))) return first;
        // 多个读音会影响判定时，只接受审校按语境选出的词典条目。
        return candidates.stream().filter(reading -> reading.label().equals(label)).findFirst().orElse(null);
    }

    private static boolean isTrue(JsonNode review, String property) {
        var value = review.path(property);
        return value.isBoolean() && value.booleanValue();
    }

    public record Verse(List<int[]> clauses) {
        public int length() { return clauses.stream().mapToInt(clause -> clause.length).sum(); }

        public int lastCharacter() {
            var lastClause = clauses.getLast();
            return lastClause[lastClause.length - 1];
        }
    }
}
