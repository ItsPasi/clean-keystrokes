package com.clean.keystrokes.display.hud;

import com.clean.keystrokes.display.util.MouseTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public final class HudRenderer {

    private HudRenderer() {}

    private static final float TRAIL_FADE_MS = 300f;
    private static final int MAX_DRAWN_TRAIL_POINTS = 48;
    private static final int NUMBER_CACHE_MAX = 99;

    private static final Map<String, Component> TEXT_CACHE = new HashMap<>();
    private static final String[] NUMBER_STRINGS = new String[NUMBER_CACHE_MAX + 1];
    private static final Component[] NUMBER_COMPONENTS = new Component[NUMBER_CACHE_MAX + 1];

    static {
        for (int i = 0; i <= NUMBER_CACHE_MAX; i++) {
            String value = Integer.toString(i);
            NUMBER_STRINGS[i] = value;
            NUMBER_COMPONENTS[i] = Component.literal(value);
        }
    }

    public static void drawTexture(GuiGraphicsExtractor ctx, Identifier tex,
                                   int x, int y, int w, int h, int color) {
        ctx.blit(RenderPipelines.GUI_TEXTURED, tex,
                x, y, 0f, 0f, w, h, 1, 1, 1, 1, color);
    }

    public static void drawIconKey(GuiGraphicsExtractor ctx, int x, int y, int w, int h,
                                   Identifier background, Identifier icon, int bgColor, int fgColor,
                                   boolean shadow, int shadowColor, boolean customShadowColor) {
        drawTexture(ctx, background, x, y, w, h, bgColor);
        if (shadow) {
            int tint = customShadowColor ? shadowColor
                    : (((fgColor >>> 24) & 0xff) << 24)
                    | (((fgColor >>> 16) & 0xff) / 4 << 16)
                    | (((fgColor >>> 8) & 0xff) / 4 << 8)
                    | ((fgColor & 0xff) / 4);
            drawTexture(ctx, icon, x + 1, y + 1, w, h, tint);
        }
        drawTexture(ctx, icon, x, y, w, h, fgColor);
    }

    public static void drawLabelKey(GuiGraphicsExtractor ctx, int x, int y, int w, int h,
                                    String label, Identifier tex, int bgColor, int fgColor,
                                    boolean shadow, int shadowColor, boolean customShadowColor,
                                    double textScale) {
        drawTexture(ctx, tex, x, y, w, h, bgColor);
        var tr = Minecraft.getInstance().font;
        int textW = (int) Math.round(tr.width(label) * textScale);
        int textH = (int) Math.round(tr.lineHeight * textScale);
        drawText(ctx, cachedText(label),
                x + (w - textW + 1) / 2,
                y + (h - textH) / 2 + Math.max(1, (int) Math.round(textScale)),
                fgColor, shadow, shadowColor, customShadowColor, textScale);
    }

    public static void drawCenteredNumber(GuiGraphicsExtractor ctx, int value,
                                          int x, int y, int w, int h, int color,
                                          boolean shadow, int shadowColor,
                                          boolean customShadowColor, double textScale) {
        var tr = Minecraft.getInstance().font;

        String str;
        Component component;
        if (value >= 0 && value <= NUMBER_CACHE_MAX) {
            str = NUMBER_STRINGS[value];
            component = NUMBER_COMPONENTS[value];
        } else {
            str = Integer.toString(value);
            component = cachedText(str);
        }

        int textW = (int) Math.round(tr.width(str) * textScale);
        int textH = (int) Math.round(tr.lineHeight * textScale);
        drawText(ctx, component,
                x + (w - textW + 1) / 2,
                y + (h - textH) / 2 + Math.max(1, (int) Math.round(textScale)),
                color, shadow, shadowColor, customShadowColor, textScale);
    }

    private static Component cachedText(String text) {
        return TEXT_CACHE.computeIfAbsent(text, Component::literal);
    }

    private static void drawText(GuiGraphicsExtractor ctx, Component component,
                                 int x, int y, int color, boolean shadow,
                                 int shadowColor, boolean customShadowColor,
                                 double textScale) {
        var tr = Minecraft.getInstance().font;

        if (Math.abs(textScale - 1.0) < 0.001) {
            if (!shadow) {
                ctx.text(tr, component, x, y, color, false);
                return;
            }
            if (!customShadowColor) {
                ctx.text(tr, component, x, y, color, true);
                return;
            }

            ctx.text(tr, component, x + 1, y + 1, shadowColor, false);
            ctx.text(tr, component, x, y, color, false);
            return;
        }

        float s = (float) textScale;
        ctx.pose().translate(x, y);
        ctx.pose().scale(s, s);
        if (!shadow) {
            ctx.text(tr, component, 0, 0, color, false);
        } else if (!customShadowColor) {
            ctx.text(tr, component, 0, 0, color, true);
        } else {
            ctx.text(tr, component, 1, 1, shadowColor, false);
            ctx.text(tr, component, 0, 0, color, false);
        }
        ctx.pose().scale(1.0f / s, 1.0f / s);
        ctx.pose().translate(-x, -y);
    }

    public static void drawDotWithTrail(GuiGraphicsExtractor ctx, int dotSize, int fgColor,
                                        boolean shadow, int shadowColor,
                                        boolean customShadowColor, long now) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        int trailLen = MouseTracker.getTrailLength();

        int activeTrailPoints = 0;
        for (int i = 1; i < trailLen; i++) {
            if (now - MouseTracker.getTrailTimeMs(i) >= TRAIL_FADE_MS) break;
            activeTrailPoints++;
        }

        int pointsToDraw = Math.min(activeTrailPoints, MAX_DRAWN_TRAIL_POINTS);
        int trailCapacity = MouseTracker.getTrailCapacity();

        for (int bucket = pointsToDraw - 1; bucket >= 0; bucket--) {
            int first = 1 + bucket * activeTrailPoints / pointsToDraw;
            int last = (bucket + 1) * activeTrailPoints / pointsToDraw;
            int i = (first + last) / 2;
            int representedSamples = last - first + 1;

            long age = now - MouseTracker.getTrailTimeMs(i);
            float timeFrac = 1f - Math.min(age / TRAIL_FADE_MS, 1f);
            float posFrac = 1f - (float) i / trailCapacity;
            float frac = timeFrac * posFrac;
            if (frac <= 0) continue;

            float baseAlpha = frac * 0.1f;
            float compensatedAlpha = 1f - (float) Math.pow(1f - baseAlpha, representedSamples);
            int alpha = Math.clamp(Math.round(compensatedAlpha * 255f), 0, 255);
            if (alpha == 0) continue;

            int trailColor = (alpha << 24) | (fgColor & 0x00FFFFFF);
            drawDotAtWithShadow(ctx,
                    MouseTracker.getTrailPxX(i),
                    MouseTracker.getTrailPxY(i),
                    scale, dotSize, trailColor,
                    shadow, shadowColor, customShadowColor);
        }

        int centerColor = ((((fgColor >> 24) & 0xFF) / 2) << 24)
                | (fgColor & 0x00FFFFFF);
        drawDotAtWithShadow(ctx,
                MouseTracker.getCenterPxX(),
                MouseTracker.getCenterPxY(),
                scale, dotSize, centerColor,
                shadow, shadowColor, customShadowColor);

        drawDotAtWithShadow(ctx,
                MouseTracker.getRenderPxX(),
                MouseTracker.getRenderPxY(),
                scale, dotSize, fgColor,
                shadow, shadowColor, customShadowColor);
    }

    private static void drawDotAtWithShadow(GuiGraphicsExtractor ctx,
                                            double pxX, double pxY,
                                            double scale, int size, int color,
                                            boolean shadow, int shadowColor,
                                            boolean customShadowColor) {
        if (shadow) {
            int alpha = (color >>> 24) & 0xFF;
            int resolvedShadowColor = customShadowColor
                    ? withAlpha(shadowColor, multiplyAlpha(shadowColor, alpha))
                    : defaultShadowColor(color);
            drawDotAt(ctx, pxX + scale, pxY + scale, scale, size, resolvedShadowColor);
        }
        drawDotAt(ctx, pxX, pxY, scale, size, color);
    }

    private static int defaultShadowColor(int color) {
        int alpha = (color >>> 24) & 0xFF;
        int r = ((color >> 16) & 0xFF) / 4;
        int g = ((color >> 8) & 0xFF) / 4;
        int b = (color & 0xFF) / 4;
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static int multiplyAlpha(int color, int alpha) {
        int colorAlpha = (color >>> 24) & 0xFF;
        return colorAlpha * alpha / 255;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private static void drawDotAt(GuiGraphicsExtractor ctx, double pxX, double pxY,
                                  double scale, int size, int color) {
        double sx = Math.round(pxX - size * scale / 2.0 - 0.5) / scale;
        double sy = Math.round(pxY - size * scale / 2.0 - 0.5) / scale;
        int bx = (int) Math.floor(sx);
        int by = (int) Math.floor(sy);
        float fx = (float) (sx - bx);
        float fy = (float) (sy - by);

        ctx.pose().translate(fx, fy);
        ctx.blit(RenderPipelines.GUI_TEXTURED, HudTextures.DOT,
                bx, by, 0f, 0f, size, size, 1, 1, 1, 1, color);
        ctx.pose().translate(-fx, -fy);
    }
}
