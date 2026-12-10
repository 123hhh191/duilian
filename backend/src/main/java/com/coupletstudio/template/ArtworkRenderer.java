package com.coupletstudio.template;

import com.coupletstudio.persistence.entity.TemplateVersion;
import com.coupletstudio.template.ArtworkLayouts.Region;
import com.coupletstudio.web.ApiException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** 预览与下载使用同一版式和字体。预览在完整图渲染后缩小。 */
@Service
public class ArtworkRenderer {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private static final Set<String> SUPPORTED_LAYOUTS = Set.of("vertical-v1", "vertical-v2");
    private final Semaphore renderSlots = new Semaphore(2, true);
    private final TemplateAssets assets;
    private final ArtworkLayouts layouts;
    private final ObjectMapper json;
    private final List<Font> fonts;

    public ArtworkRenderer(TemplateAssets assets, ArtworkLayouts layouts, ObjectMapper json,
                           @Value("${COUPLET_RENDER_FONT_PATH:}") String fontPath) {
        this.assets = assets;
        this.layouts = layouts;
        this.json = json;
        fonts = loadFonts(fontPath);
    }

    public byte[] png(String title, String upperLine, String lowerLine, TemplateVersion version, boolean preview) {
        var layout = layout(version);
        var upper = characters(upperLine, layout.capacity());
        var lower = characters(lowerLine, layout.capacity());
        try {
            if (!renderSlots.tryAcquire(10, TimeUnit.SECONDS)) {
                throw unavailable("RENDER_BUSY", "图片正在生成，请稍后重试。");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable("RENDER_BUSY", "图片生成已中断，请重试。");
        }
        try {
            var canvas = new BufferedImage(layout.width(), layout.height(), BufferedImage.TYPE_INT_ARGB);
            var graphics = canvas.createGraphics();
            try {
                if (version == null) defaultBackground(graphics, canvas.getWidth(), canvas.getHeight());
                else graphics.drawImage(assets.open(version.assetKey(), version.assetSha256(), layout.width(), layout.height()), 0, 0, null);
                graphics.setColor(new Color(layout.ink()));
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                drawTitle(graphics, title, layout);
                int count = Math.max(upper.size(), lower.size());
                int cell = Math.min(Math.min(layout.left().height(), layout.right().height()) / count,
                        Math.min(layout.left().width(), layout.right().width()));
                int fontSize = Math.min(layout.maximumFontSize(), (int) (cell * 0.84));
                int spacing = Math.min(cell, (fontSize * 5 + 3) / 4);
                drawLine(graphics, upper, layout.right(), count, spacing, fontSize);
                drawLine(graphics, lower, layout.left(), count, spacing, fontSize);
            } finally {
                graphics.dispose();
            }
            return encode(preview ? halfSize(canvas) : canvas);
        } finally {
            renderSlots.release();
        }
    }

    private ArtworkLayouts.Layout layout(TemplateVersion version) {
        if (version == null) return layouts.defaultArtwork();
        try {
            var layout = json.readValue(version.layoutJson(), ArtworkLayouts.Layout.class);
            if (layout != null && layout.version() != null && SUPPORTED_LAYOUTS.contains(layout.version())
                    && layout.version().equals(version.layoutVersion())
                    && layout.width() == version.canvasWidth() && layout.height() == version.canvasHeight()
                    && layout.width() > 0 && layout.height() > 0 && (long) layout.width() * layout.height() <= 4_000_000
                    && layout.capacity() > 0 && layout.capacity() <= 32 && layout.maximumFontSize() > 0
                    && validRegion(layout.left(), layout) && validRegion(layout.right(), layout)) return layout;
        } catch (JsonProcessingException | IllegalArgumentException ignored) {
            // 存储的布局损坏时返回业务错误，避免使用错误的版式绘制历史作品。
        }
        throw unavailable("TEMPLATE_ASSET_UNAVAILABLE", "模板版式暂时无法读取。");
    }

    private static boolean validRegion(Region region, ArtworkLayouts.Layout layout) {
        return region != null && region.x() >= 0 && region.y() >= 0 && region.width() >= 32
                && region.height() >= layout.capacity() * 32 && region.width() <= layout.width() - region.x()
                && region.height() <= layout.height() - region.y();
    }

    private static List<String> characters(String line, int capacity) {
        var parts = new ArrayList<String>();
        var matcher = GRAPHEME.matcher(line.strip());
        while (matcher.find()) {
            String part = matcher.group();
            if (part.codePoints().anyMatch(Character::isISOControl)) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "LINE_LAYOUT_OVERFLOW", "上下联各使用一列，请移除换行或控制字符。");
            }
            if (parts.size() == capacity) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "LINE_LAYOUT_OVERFLOW",
                        "上下联各最多 " + capacity + " 字，标点计入字数。");
            }
            parts.add(part);
        }
        if (parts.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "请输入上下联。");
        return parts;
    }

    /** 按字形实际边界居中标题；超过标题区宽度时等比例缩小，绘制后释放独立的图形上下文。 */
    private void drawTitle(Graphics2D graphics, String title, ArtworkLayouts.Layout layout) {
        if (title == null || title.isBlank()) return;
        String text = title.strip().replaceAll("\\s+", " ");
        Font face = fonts.stream().filter(font -> font.canDisplayUpTo(text) == -1).findFirst()
                .orElse(new Font(Font.SERIF, Font.PLAIN, 1));
        var context = graphics.getFontRenderContext();
        var heading = new java.awt.font.TextLayout(text, face.deriveFont(layout.height() * 0.048f), context);
        var bounds = heading.getBounds();
        if (bounds.isEmpty()) return;
        double scale = Math.min(1, layout.width() * 0.205 / bounds.getWidth());
        var centered = (Graphics2D) graphics.create();
        try {
            centered.translate(layout.width() / 2.0, layout.height() * 0.082);
            centered.scale(scale, scale);
            heading.draw(centered, (float) -bounds.getCenterX(), (float) -bounds.getCenterY());
        } finally {
            centered.dispose();
        }
    }

    private void drawLine(Graphics2D graphics, List<String> parts, Region region, int rows, int spacing, int fontSize) {
        double centerX = region.x() + region.width() / 2.0;
        double centerY = region.y() + (region.height() - rows * spacing + spacing) / 2.0;
        for (String part : parts) {
            if (!part.isBlank()) {
                Font font = fonts.stream().filter(candidate -> candidate.canDisplayUpTo(part) == -1).findFirst()
                        .orElseThrow(() -> unavailable("RENDER_FONT_UNAVAILABLE", "当前渲染字体缺少作品所用的字符。"));
                var context = graphics.getFontRenderContext();
                var glyph = font.deriveFont((float) fontSize).layoutGlyphVector(context, part.toCharArray(), 0, part.length(), Font.LAYOUT_LEFT_TO_RIGHT);
                var bounds = glyph.getVisualBounds();
                double longestSide = Math.max(bounds.getWidth(), bounds.getHeight());
                if (longestSide > spacing * 0.91) {
                    float fitted = (float) (fontSize * spacing * 0.91 / longestSide);
                    glyph = font.deriveFont(fitted).layoutGlyphVector(context, part.toCharArray(), 0, part.length(), Font.LAYOUT_LEFT_TO_RIGHT);
                    bounds = glyph.getVisualBounds();
                }
                graphics.drawGlyphVector(glyph, (float) (centerX - bounds.getCenterX()), (float) (centerY - bounds.getCenterY()));
            }
            centerY += spacing;
        }
    }

    private static void defaultBackground(Graphics2D graphics, int width, int height) {
        graphics.setColor(new Color(0xfff0d5));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(new Color(0x9e3227));
        graphics.setStroke(new BasicStroke(9));
        graphics.drawRect(40, 40, width - 80, height - 80);
        graphics.setStroke(new BasicStroke(2));
        graphics.drawRect(60, 60, width - 120, height - 120);
    }

    private static BufferedImage halfSize(BufferedImage canvas) {
        var preview = new BufferedImage(canvas.getWidth() / 2, canvas.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
        var graphics = preview.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(canvas, 0, 0, preview.getWidth(), preview.getHeight(), null);
        } finally {
            graphics.dispose();
        }
        return preview;
    }

    private static byte[] encode(BufferedImage image) {
        try (var output = new ByteArrayOutputStream()) {
            if (ImageIO.write(image, "PNG", output)) return output.toByteArray();
        } catch (IOException ignored) {
            // 对客户端统一返回可重试的渲染错误。
        }
        throw unavailable("RENDER_UNAVAILABLE", "暂时无法生成 PNG 图片。");
    }

    private static List<Font> loadFonts(String path) {
        var fonts = new ArrayList<Font>();
        if (!path.isBlank()) {
            try {
                fonts.addAll(List.of(Font.createFonts(new File(path))));
            } catch (FontFormatException | IOException error) {
                throw new IllegalArgumentException("无法读取 COUPLET_RENDER_FONT_PATH 配置的字体文件", error);
            }
        }
        for (String family : List.of("SimSun", "Microsoft YaHei", "Noto Serif CJK SC", "Noto Sans CJK SC", "Serif")) {
            Font font = new Font(family, Font.PLAIN, 1);
            if (family.equalsIgnoreCase(font.getFamily())) fonts.add(font);
        }
        return List.copyOf(fonts);
    }

    private static ApiException unavailable(String code, String message) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
