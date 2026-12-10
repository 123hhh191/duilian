package com.coupletstudio.work;

/** 广场的主题分类，也是审核模型可返回的唯一标签集合。 */
public enum WorkCategory {
    节庆民俗, 山水四时, 日常人情, 读书修身, 咏物寄意, 其他;

    public static final String OPTIONS = String.join("、",
            java.util.Arrays.stream(values()).map(Enum::name).toList());

    public static WorkCategory parse(String value) {
        for (var category : values()) if (category.name().equals(value)) return category;
        return null;
    }
}
