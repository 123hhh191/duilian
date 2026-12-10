package com.coupletstudio.creation;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** 从项目内的韵书资源加载读音和韵部，为平水韵和中华新韵提供查询。 */
@Component
public class RhymeLexicon {
    public static final String VERSION = "pingshui-ff0e9c13+new-rhyme-pinyin-0.16.0";
    private static final Pattern INITIAL = Pattern.compile("^(zh|ch|sh|[bpmfdtnlgkhjqxrzcs])");
    private static final Set<String> APICAL_I = Set.of("zhi", "chi", "shi", "ri", "zi", "ci", "si");
    private static final Map<String, String> FINALS = buildFinals();
    private final Map<Integer, List<Reading>> old = new HashMap<>();
    private final Map<Integer, List<Reading>> modern = new HashMap<>();

    public RhymeLexicon(ObjectMapper json) throws IOException {
        int groups = 0;
        try (var input = new ClassPathResource("rhyme/pingshui.json").getInputStream()) {
            for (var categories = json.readTree(input).fields(); categories.hasNext();) {
                var category = categories.next();
                for (var rhymes = category.getValue().fields(); rhymes.hasNext();) {
                    var rhyme = rhymes.next();
                    groups++;
                    var label = category.getKey() + "/" + rhyme.getKey();
                    var reading = new Reading(label, label, category.getKey().contains("平声"));
                    for (var entry : rhyme.getValue()) {
                        String character = entry.asText();
                        if (character.codePointCount(0, character.length()) == 1) add(old, character.codePointAt(0), reading);
                    }
                }
            }
        }
        // 上游数据只有 105 组，按资源说明补齐缺失的上声三讲。
        if (groups != 105) throw new IOException("Unexpected Pingshui source group count: " + groups);
        String third = "上声部/三讲";
        "讲講港棒蚌项項缿玤傋耩".codePoints().forEach(codePoint -> add(old, codePoint, new Reading(third, third, false)));

        try (var input = new BufferedReader(new InputStreamReader(
                new ClassPathResource("rhyme/kTGHZ2013.txt").getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null) {
                if (!line.startsWith("U+")) continue;
                int colon = line.indexOf(':');
                int codePoint = Integer.parseInt(line.substring(2, colon), 16);
                String readings = line.substring(colon + 1).split("#", 2)[0].strip();
                for (String value : readings.split(",")) {
                    var reading = modernReading(value.strip());
                    if (reading != null) add(modern, codePoint, reading);
                }
            }
        }
        old.replaceAll((codePoint, readings) -> List.copyOf(readings));
        modern.replaceAll((codePoint, readings) -> List.copyOf(readings));
    }

    public List<Reading> readings(String standard, int codePoint) {
        return ("PINGSHUI".equals(standard) ? old : modern).getOrDefault(codePoint, List.of());
    }

    public Map<String, List<String>> continuationEndings(String standard, int upperLast) {
        boolean pingshui = "PINGSHUI".equals(standard);
        Map<String, List<String>> result = new java.util.LinkedHashMap<>();
        // 优先把同韵部的常用字提供给模型，最终韵脚仍由格律校验确认。
        String common = "东风红公宫童桐霜香芳阳光梁江窗寒兰山安川船烟明春云门来开花霞沙家书鱼湖流秋舟洲游歌河波多生声清情天年烟圆园渊前连梅飞归薇微晖辉新邻林松峰浓钟冬江涛高遥桥潮";
        for (Reading top : readings(standard, upperLast)) {
            if (!pingshui && top.level()) continue;
            List<String> suggested = common.codePoints().distinct().filter(codePoint -> codePoint != upperLast)
                    .filter(codePoint -> readings(standard, codePoint).stream()
                            .anyMatch(reading -> top.group().equals(reading.group()) && (pingshui || reading.level())))
                    .mapToObj(Character::toString).limit(12).toList();
            result.put(top.label(), suggested);
        }
        return result;
    }

    private static void add(Map<Integer, List<Reading>> entries, int codePoint, Reading value) {
        var readings = entries.computeIfAbsent(codePoint, ignored -> new ArrayList<>());
        if (!readings.contains(value)) readings.add(value);
    }

    private static Reading modernReading(String spelling) {
        String decomposed = Normalizer.normalize(spelling, Normalizer.Form.NFD).replace("u\u0308", "v")
                .replace("e\u0302", "ê");
        boolean level = decomposed.indexOf('\u0304') >= 0 || decomposed.indexOf('\u0301') >= 0;
        if (!level && decomposed.indexOf('\u030c') < 0 && decomposed.indexOf('\u0300') < 0) return null;
        String plain = decomposed.replaceAll("[\\u0300\\u0301\\u0304\\u030c]", "");
        String rhyme = FINALS.get(finalSound(plain));
        return rhyme == null ? null : new Reading(spelling, rhyme, level);
    }

    private static String finalSound(String plain) {
        if (APICAL_I.contains(plain)) return "-i";
        if (plain.startsWith("yu")) return "v" + plain.substring(2);
        if (plain.startsWith("yi")) return plain.substring(1);
        if (plain.startsWith("y")) return "i" + plain.substring(1);
        if (plain.startsWith("wu")) return plain.substring(1);
        if (plain.startsWith("w")) return "u" + plain.substring(1);
        String sound = INITIAL.matcher(plain).replaceFirst("");
        if (plain.matches("[jqx]u.*")) return "v" + sound.substring(1);
        return sound;
    }

    private static Map<String, String> buildFinals() {
        String[] groups = {"一麻 a ia ua", "二波 o e uo", "三皆 ie ve ê", "四开 ai uai", "五微 ei ui uei",
                "六豪 ao iao", "七尤 ou iu iou", "八寒 an ian uan van", "九文 en in un uen vn",
                "十唐 ang iang uang", "十一庚 eng ing ong iong ueng", "十二齐 i er v", "十三支 -i", "十四姑 u"};
        Map<String, String> finals = new HashMap<>();
        for (String group : groups) {
            String[] parts = group.split(" ");
            for (int index = 1; index < parts.length; index++) finals.put(parts[index], parts[0]);
        }
        return Map.copyOf(finals);
    }

    public record Reading(String label, String group, boolean level) {}
}
