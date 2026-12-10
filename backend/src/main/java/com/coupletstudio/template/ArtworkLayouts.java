package com.coupletstudio.template;

import org.springframework.stereotype.Component;

/** 模板上传时将版式参数存入版本，历史作品继续使用当时的字体尺寸和文字区。 */
@Component
public class ArtworkLayouts {
    public Layout template() {
        return vertical("vertical-v2", 0xfff0b8, 88);
    }

    public Layout defaultArtwork() {
        return vertical("vertical-v1", 0x321b12, 112);
    }

    private static Layout vertical(String version, int ink, int maximumFontSize) {
        return new Layout(version, 1800, 1500,
                new Region(360, 210, 288, 1080), new Region(1152, 210, 288, 1080),
                ink, 32, maximumFontSize);
    }

    public record Layout(String version, int width, int height, Region left, Region right,
                         int ink, int capacity, int maximumFontSize) {}

    public record Region(int x, int y, int width, int height) {}
}
