package com.coupletstudio.work;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Arrays;

/** 题材回答“写什么”，内涵回答“表达什么”；联式由原文计算。 */
public record WorkTags(WorkCategory topic, Meaning meaning, Animal animal, Form form) {
    public enum Meaning { 祈福纳吉, 团圆思亲, 明志自勉, 赞美颂扬, 闲适寄情, 哲理感悟, 诙谐讽喻, 其他 }
    public enum Animal {
        鼠("RAT"), 牛("OX"), 虎("TIGER"), 兔("RABBIT"), 龙("DRAGON"), 蛇("SNAKE"),
        马("HORSE"), 羊("GOAT"), 猴("MONKEY"), 鸡("ROOSTER"), 狗("DOG"), 猪("PIG"), 无("");
        final String templateCode;
        Animal(String code) { this.templateCode = code; }
    }
    public enum Form { 四言, 五言, 六言, 七言, 其他单句, 多分句 }

    public static String instructions() {
        return "额外输出三个字符串：tag 从" + WorkCategory.OPTIONS + "选题材；meaning 从" +
                Arrays.toString(Meaning.values()) + "选主要表达意图；animal 从" + Arrays.toString(Animal.values()) +
                "选明确点题的生肖，无明确生肖选无。不要把普通动物意象或同音字推断为生肖。节日场景与祝福寓意分别判断。";
    }

    public static WorkTags parse(JsonNode json, String upper, String lower) {
        try {
            var topic = WorkCategory.valueOf(json.path("tag").asText(""));
            var meaning = Meaning.valueOf(json.path("meaning").asText(""));
            var animal = Animal.valueOf(json.path("animal").asText(""));
            return new WorkTags(topic, meaning, animal, classifyForm(upper, lower));
        } catch (IllegalArgumentException invalid) { return null; }
    }

    static Form classifyForm(String upper, String lower) {
        if (clauses(upper) > 1 || clauses(lower) > 1) return Form.多分句;
        int size = hanLength(upper);
        if (size != hanLength(lower)) return Form.其他单句;
        return switch (size) {
            case 4 -> Form.四言;
            case 5 -> Form.五言;
            case 6 -> Form.六言;
            case 7 -> Form.七言;
            default -> Form.其他单句;
        };
    }

    private static long clauses(String line) {
        return Arrays.stream(line.split("[，,；;。！？!?：:\n]+")).filter(clause -> hanLength(clause) > 0).count();
    }

    private static int hanLength(String line) {
        return (int) line.codePoints().filter(ch -> Character.UnicodeScript.of(ch) == Character.UnicodeScript.HAN).count();
    }
}
