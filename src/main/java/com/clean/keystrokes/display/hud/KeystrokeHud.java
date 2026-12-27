package com.clean.keystrokes.display.hud;

import com.clean.keystrokes.display.config.KeystrokeConfig;
import com.clean.keystrokes.display.util.CpsCounter;
import com.clean.keystrokes.display.util.KeyPressAnimator;
import com.clean.keystrokes.display.util.MouseTracker;
import com.clean.keystrokes.display.util.RainbowColor;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.IdentityHashMap;

public class KeystrokeHud {

    public static final CpsCounter lmbCps = new CpsCounter();
    public static final CpsCounter rmbCps = new CpsCounter();

    private long lastSyncedKeyPressTick = Long.MIN_VALUE;
    private boolean tickForwardPressed;
    private boolean tickLeftPressed;
    private boolean tickBackPressed;
    private boolean tickRightPressed;
    private boolean tickJumpPressed;
    private boolean tickSneakPressed;
    private boolean tickSprintPressed;

    private final IdentityHashMap<KeyBinding, KeyInfo> keyInfoCache = new IdentityHashMap<>();
    private long lastRenderNanos = -1L;

    private boolean hideOverlayOnDebugScreen(MinecraftClient client) {
        return isDebugHudShown(client);
    }

    private boolean isDebugHudShown(MinecraftClient client) {
        // Minecraft 1.20.x moved the debug HUD access around in mappings.
        // Use reflection so the mod can still load when one of these names is missing.
        try {
            Object debugHud = invokeNoArg(client, "getDebugHud", "method_53526");
            if (debugHud != null) {
                Object shown = invokeNoArg(debugHud, "shouldShowDebugHud", "method_53536");
                if (shown instanceof Boolean) {
                    return (Boolean) shown;
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            Object shown = readField(client.options);
            if (shown instanceof Boolean) {
                return (Boolean) shown;
            }
        } catch (Throwable ignored) {
        }

        return false;
    }

    private Object invokeNoArg(Object target, String... names) {
        Class<?> type = target.getClass();
        for (String name : names) {
            try {
                java.lang.reflect.Method method = type.getMethod(name);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private Object readField(Object target) {
        Class<?> type = target.getClass();
        for (String name : new String[]{"debugEnabled", "field_1866"}) {
            try {
                java.lang.reflect.Field field = type.getField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    public void onHudRender(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || hideOverlayOnDebugScreen(client)) return;

        if (client.options.hudHidden) return;

        long win = client.getWindow().getHandle();

        long frameNow       = System.currentTimeMillis();
        KeystrokeConfig cfg  = KeystrokeConfig.get();
        if (!cfg.hudVisible) return;
        HudLayout lay        = new HudLayout(cfg);
        int kS               = lay.keySize;
        int hH               = lay.halfHeight;
        float delta          = getFrameDeltaTicks();
        boolean anim         = cfg.pressAnimation;
        boolean showInputs   = client.currentScreen == null || client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen;
        boolean showClicks   = client.currentScreen == null;

        int rainbowRgbNormal = (cfg.rainbowKeyNormal || cfg.rainbowBackgroundPressed)
                ? RainbowColor.getRgbShifted(frameNow, 0.0f, cfg.rainbowSpeed) : 0;
        int rainbowRgbOpposite = (cfg.rainbowKeyPressed || cfg.rainbowBackgroundNormal)
                ? RainbowColor.getRgbShifted(frameNow, 0.5f, cfg.rainbowSpeed) : 0;
        int rainbowRgbShadowIdle = cfg.rainbowKeyTextShadow
                ? RainbowColor.getRgbShifted(frameNow, 0.25f, cfg.rainbowSpeed) : 0;
        int rainbowRgbShadowPressed = cfg.rainbowKeyPressedTextShadow
                ? RainbowColor.getRgbShifted(frameNow, 0.75f, cfg.rainbowSpeed) : 0;

        int rainbowFgIdle = cfg.rainbowKeyNormal
                ? RainbowColor.withAlpha(rainbowRgbNormal, (cfg.keyColor >>> 24) & 0xFF) : 0;
        int rainbowFgPressed = cfg.rainbowKeyPressed
                ? RainbowColor.withAlpha(rainbowRgbOpposite, (cfg.keyPressedColor >>> 24) & 0xFF) : 0;
        int rainbowBgIdle = cfg.rainbowBackgroundNormal
                ? RainbowColor.withAlpha(rainbowRgbOpposite, (cfg.keyBackgroundColor >>> 24) & 0xFF) : 0;
        int rainbowBgPressed = cfg.rainbowBackgroundPressed
                ? RainbowColor.withAlpha(rainbowRgbNormal, (cfg.keyPressedBackgroundColor >>> 24) & 0xFF) : 0;
        int rainbowShadowIdle = cfg.rainbowKeyTextShadow
                ? RainbowColor.withAlpha(rainbowRgbShadowIdle, (cfg.keyTextShadowColor >>> 24) & 0xFF) : 0;
        int rainbowShadowPressed = cfg.rainbowKeyPressedTextShadow
                ? RainbowColor.withAlpha(rainbowRgbShadowPressed, (cfg.keyPressedTextShadowColor >>> 24) & 0xFF) : 0;

        if (cfg.tickSyncedKeyPresses) {
            syncTickSyncedKeyStates(client);
        }

        MouseTracker.tick(delta);
        MouseTracker.updateRenderPos(lay.stripCenterX, lay.rowMouse, lay.stripCenterW, hH, lay.dotSize, delta, frameNow);

        // WASD
        drawMovementKey(ctx, cfg, lay.col1, lay.rowW, kS, kS, client.options.forwardKey, HudTextures.KEY_W, KeyPressAnimator.W, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
        drawMovementKey(ctx, cfg, lay.col0, lay.rowASD, kS, kS, client.options.leftKey, HudTextures.KEY_A, KeyPressAnimator.A, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
        drawMovementKey(ctx, cfg, lay.col1, lay.rowASD, kS, kS, client.options.backKey, HudTextures.KEY_S, KeyPressAnimator.S, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
        drawMovementKey(ctx, cfg, lay.col2, lay.rowASD, kS, kS, client.options.rightKey, HudTextures.KEY_D, KeyPressAnimator.D, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
        KeystrokeConfig.SpacebarAppearance spaceAppearance = cfg.spacebarAppearance == null
                ? KeystrokeConfig.SpacebarAppearance.SYMBOL : cfg.spacebarAppearance;
        String spaceLabel = spaceAppearance == KeystrokeConfig.SpacebarAppearance.ASSIGNED_KEY
                ? client.options.jumpKey.getBoundKeyLocalizedText().getString().toUpperCase(java.util.Locale.ROOT)
                : "—";
        drawKey(ctx, cfg, lay.spaceX, lay.rowSpace, lay.spaceW, hH, spaceLabel, HudTextures.KEY_SPACE, KeyPressAnimator.SPACE, client.options.jumpKey, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
        if (cfg.showSneakSprintRow) {
            drawKey(ctx, cfg, lay.sneakX, lay.rowSneakSprint, lay.sneakW, hH, "SNK", HudTextures.KEY_SNK, KeyPressAnimator.SNEAK, client.options.sneakKey, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
            drawKey(ctx, cfg, lay.sprintX, lay.rowSneakSprint, lay.sprintW, hH, "SPR", HudTextures.KEY_SPR, KeyPressAnimator.SPRINT, client.options.sprintKey, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
        }

        // Mouse Row
        boolean lmbDown = showClicks && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT)  == GLFW.GLFW_PRESS;
        boolean rmbDown = showClicks && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;

        float lmbT = anim ? KeyPressAnimator.update(KeyPressAnimator.LMB, lmbDown, delta) : (lmbDown ? 1f : 0f);
        float rmbT = anim ? KeyPressAnimator.update(KeyPressAnimator.RMB, rmbDown, delta) : (rmbDown ? 1f : 0f);

        int lmbBg = resolveBg(cfg, lmbT, rainbowBgIdle, rainbowBgPressed);
        int lmbFg = resolveFg(cfg, lmbT, rainbowFgIdle, rainbowFgPressed);
        boolean lmbShadow = resolveTextShadow(cfg, lmbT);
        int lmbShadowColor = lmbShadow
                ? resolveTextShadowColor(cfg, lmbT, rainbowShadowIdle, rainbowShadowPressed)
                : 0;
        boolean lmbCustomShadowColor = lmbShadow && resolveTextShadowUsesCustomColor(cfg, lmbT);

        int rmbBg = resolveBg(cfg, rmbT, rainbowBgIdle, rainbowBgPressed);
        int rmbFg = resolveFg(cfg, rmbT, rainbowFgIdle, rainbowFgPressed);
        boolean rmbShadow = resolveTextShadow(cfg, rmbT);
        int rmbShadowColor = rmbShadow
                ? resolveTextShadowColor(cfg, rmbT, rainbowShadowIdle, rainbowShadowPressed)
                : 0;
        boolean rmbCustomShadowColor = rmbShadow && resolveTextShadowUsesCustomColor(cfg, rmbT);

        boolean idleShadow = cfg.keyTextShadow;
        int idleShadowColor = idleShadow
                ? (cfg.rainbowKeyTextShadow ? rainbowShadowIdle : cfg.keyTextShadowColor)
                : 0;
        boolean idleCustomShadowColor = idleShadow
                && (cfg.useCustomTextShadowColor || cfg.rainbowKeyTextShadow);

        drawMouseButton(ctx, cfg, lay.stripLmbX, lay.rowMouse, lay.stripLmbW, hH,
                HudTextures.KEY_LMB, HudTextures.ICON_LMB, "L",
                showClicks ? lmbCps.getCps(frameNow) : 0,
                lmbBg, lmbFg, lmbShadow, lmbShadowColor, lmbCustomShadowColor, lay.scale);
        HudRenderer.drawTexture(ctx, HudTextures.KEY_MOUSE_CENTER, lay.stripCenterX, lay.rowMouse, lay.stripCenterW, hH, resolveIdleBg(cfg, rainbowBgIdle));
        HudRenderer.drawDotWithTrail(ctx, lay.dotSize, resolveIdleFg(cfg, rainbowFgIdle), idleShadow, idleShadowColor, idleCustomShadowColor, frameNow);
        drawMouseButton(ctx, cfg, lay.stripRmbX, lay.rowMouse, lay.stripRmbW, hH,
                HudTextures.KEY_RMB, HudTextures.ICON_RMB, "R",
                showClicks ? rmbCps.getCps(frameNow) : 0,
                rmbBg, rmbFg, rmbShadow, rmbShadowColor, rmbCustomShadowColor, lay.scale);
    }

    private float getFrameDeltaTicks() {
        long now = System.nanoTime();
        if (lastRenderNanos < 0L) {
            lastRenderNanos = now;
            return 0.0f;
        }

        float deltaTicks = (now - lastRenderNanos) / 1_000_000_000.0f * 20.0f;
        lastRenderNanos = now;
        return Math.min(deltaTicks, 1.0f);
    }

    private void drawMouseButton(DrawContext ctx, KeystrokeConfig cfg,
                                 int x, int y, int w, int h,
                                 net.minecraft.util.Identifier background,
                                 net.minecraft.util.Identifier icon,
                                 String idleLabel, int cps,
                                 int bg, int fg, boolean shadow,
                                 int shadowColor, boolean customShadowColor, double scale) {
        if (cfg.cpsDisplay == KeystrokeConfig.CpsDisplay.ALWAYS_SHOW
                || (cfg.cpsDisplay == KeystrokeConfig.CpsDisplay.WHILE_CLICKING && cps > 0)) {
            HudRenderer.drawTexture(ctx, background, x, y, w, h, bg);
            HudRenderer.drawCenteredNumber(ctx, cps, x, y, w, h,
                    fg, shadow, shadowColor, customShadowColor, scale);
        } else if (cfg.useMouseButtonIcons) {
            HudRenderer.drawIconKey(ctx, x, y, w, h, background, icon,
                    bg, fg, shadow, shadowColor, customShadowColor);
        } else {
            HudRenderer.drawLabelKey(ctx, x, y, w, h, idleLabel, background,
                    bg, fg, shadow, shadowColor, customShadowColor, scale);
        }
    }

    private void drawKey(DrawContext ctx, KeystrokeConfig cfg,
                         int x, int y, int w, int h,
                         String label, net.minecraft.util.Identifier tex,
                         int animKey, KeyBinding key,
                         boolean anim, float delta,
                         int rainbowFgIdle, int rainbowFgPressed,
                         int rainbowBgIdle, int rainbowBgPressed,
                         int rainbowShadowIdle, int rainbowShadowPressed,
                         boolean showInputs) {
        boolean pressed = showInputs && isKeyDown(key, cfg);
        float t = anim ? KeyPressAnimator.update(animKey, pressed, delta) : (pressed ? 1f : 0f);

        int bg = resolveBg(cfg, t, rainbowBgIdle, rainbowBgPressed);
        int fg = resolveFg(cfg, t, rainbowFgIdle, rainbowFgPressed);
        boolean textShadow = resolveTextShadow(cfg, t);
        int textShadowColor = textShadow
                ? resolveTextShadowColor(cfg, t, rainbowShadowIdle, rainbowShadowPressed)
                : 0;
        boolean customTextShadowColor = textShadow && resolveTextShadowUsesCustomColor(cfg, t);

        net.minecraft.util.Identifier icon = null;
        if (cfg.useWasdIcons) {
            if (tex.equals(HudTextures.KEY_W)) icon = HudTextures.ICON_W;
            else if (tex.equals(HudTextures.KEY_A)) icon = HudTextures.ICON_A;
            else if (tex.equals(HudTextures.KEY_S)) icon = HudTextures.ICON_S;
            else if (tex.equals(HudTextures.KEY_D)) icon = HudTextures.ICON_D;
        }
        if (tex.equals(HudTextures.KEY_SPACE)
                && cfg.spacebarAppearance == KeystrokeConfig.SpacebarAppearance.ICON) icon = HudTextures.ICON_SPACE;
        if (cfg.useShiftSprintIcons) {
            if (tex.equals(HudTextures.KEY_SNK)) icon = HudTextures.ICON_SNEAK;
            else if (tex.equals(HudTextures.KEY_SPR)) icon = HudTextures.ICON_SPRINT;
        }
        if (icon != null) {
            HudRenderer.drawIconKey(ctx, x, y, w, h, tex, icon, bg, fg,
                    textShadow, textShadowColor, customTextShadowColor);
            return;
        }

        HudRenderer.drawLabelKey(ctx, x, y, w, h, label, tex, bg, fg, textShadow, textShadowColor, customTextShadowColor, cfg.hudScale);
    }

    private void drawMovementKey(DrawContext ctx, KeystrokeConfig cfg,
                                 int x, int y, int w, int h,
                                 KeyBinding key, net.minecraft.util.Identifier tex, int animKey,
                                 boolean anim, float delta,
                                 int rainbowFgIdle, int rainbowFgPressed,
                                 int rainbowBgIdle, int rainbowBgPressed,
                                 int rainbowShadowIdle, int rainbowShadowPressed,
                                 boolean showInputs) {
        String label = getKeyLabel(key);
        drawKey(ctx, cfg, x, y, w, h, label, tex, animKey, key, anim, delta, rainbowFgIdle, rainbowFgPressed, rainbowBgIdle, rainbowBgPressed, rainbowShadowIdle, rainbowShadowPressed, showInputs);
    }

    // Rainbow Colors
    private int resolveFg(KeystrokeConfig cfg, float t, int rainbowIdle, int rainbowPressed) {
        int idleColor = cfg.rainbowKeyNormal ? rainbowIdle : cfg.keyColor;
        if (t <= 0f) return idleColor;
        int pressedColor = cfg.rainbowKeyPressed ? rainbowPressed : cfg.keyPressedColor;
        if (t >= 1f) return pressedColor;
        return KeyPressAnimator.blendColor(idleColor, pressedColor, t);
    }
    private int resolveBg(KeystrokeConfig cfg, float t, int rainbowIdle, int rainbowPressed) {
        int idleColor = cfg.rainbowBackgroundNormal ? rainbowIdle : cfg.keyBackgroundColor;
        if (t <= 0f) return idleColor;
        int pressedColor = cfg.rainbowBackgroundPressed ? rainbowPressed : cfg.keyPressedBackgroundColor;
        if (t >= 1f) return pressedColor;
        return KeyPressAnimator.blendColor(idleColor, pressedColor, t);
    }
    private int resolveIdleFg(KeystrokeConfig cfg, int rainbowColor) {
        return cfg.rainbowKeyNormal ? rainbowColor : cfg.keyColor;
    }
    private int resolveIdleBg(KeystrokeConfig cfg, int rainbowBackgroundColor) {
        return cfg.rainbowBackgroundNormal ? rainbowBackgroundColor : cfg.keyBackgroundColor;
    }
    // Text Shadow
    private boolean resolveTextShadow(KeystrokeConfig cfg, float t) {
        return t >= 0.5f ? cfg.keyPressedTextShadow : cfg.keyTextShadow;
    }
    private int resolveTextShadowColor(KeystrokeConfig cfg, float t, int rainbowIdle, int rainbowPressed) {
        int idleColor = cfg.rainbowKeyTextShadow ? rainbowIdle : cfg.keyTextShadowColor;
        if (t <= 0f) return idleColor;
        int pressedColor = cfg.rainbowKeyPressedTextShadow ? rainbowPressed : cfg.keyPressedTextShadowColor;
        if (t >= 1f) return pressedColor;
        return KeyPressAnimator.blendColor(idleColor, pressedColor, t);
    }

    private boolean resolveTextShadowUsesCustomColor(KeystrokeConfig cfg, float t) {
        return cfg.useCustomTextShadowColor || (t >= 0.5f ? cfg.rainbowKeyPressedTextShadow : cfg.rainbowKeyTextShadow);
    }

    private String getKeyLabel(KeyBinding key) {
        return getKeyInfo(key).label();
    }

    private KeyInfo getKeyInfo(KeyBinding key) {
        String translationKey = key.getBoundKeyTranslationKey();
        KeyInfo cached = keyInfoCache.get(key);
        if (cached != null && cached.translationKey().equals(translationKey)) {
            return cached;
        }

        int code = InputUtil.fromTranslationKey(translationKey).getCode();
        String label = switch (code) {
            case GLFW.GLFW_KEY_SPACE -> "SPC";
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> "SNK";
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> "CTL";
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> "ALT";
            case GLFW.GLFW_KEY_UP -> "UP";
            case GLFW.GLFW_KEY_DOWN -> "DN";
            case GLFW.GLFW_KEY_LEFT -> "LFT";
            case GLFW.GLFW_KEY_RIGHT -> "RGT";
            default -> {
                String name = translationKey.startsWith("key.mouse") ? null : GLFW.glfwGetKeyName(code, 0);
                yield (name != null && !name.isEmpty()) ? name.toUpperCase() : "?";
            }
        };

        KeyInfo updated = new KeyInfo(translationKey, code, label);
        keyInfoCache.put(key, updated);
        return updated;
    }

    private void syncTickSyncedKeyStates(MinecraftClient client) {
        long gameTime = client.world == null ? 0L : client.world.getLevelProperties().getTime();
        if (lastSyncedKeyPressTick == gameTime) {
            return;
        }

        lastSyncedKeyPressTick = gameTime;
        tickForwardPressed = client.options.forwardKey.isPressed();
        tickLeftPressed = client.options.leftKey.isPressed();
        tickBackPressed = client.options.backKey.isPressed();
        tickRightPressed = client.options.rightKey.isPressed();
        tickJumpPressed = client.options.jumpKey.isPressed();
        tickSneakPressed = client.options.sneakKey.isPressed();
        tickSprintPressed = client.options.sprintKey.isPressed();
    }

    private boolean isKeyDown(KeyBinding key, KeystrokeConfig cfg) {
        if (cfg.tickSyncedKeyPresses) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (key == client.options.forwardKey) return tickForwardPressed;
            if (key == client.options.leftKey) return tickLeftPressed;
            if (key == client.options.backKey) return tickBackPressed;
            if (key == client.options.rightKey) return tickRightPressed;
            if (key == client.options.jumpKey) return tickJumpPressed;
            if (key == client.options.sneakKey) return tickSneakPressed;
            if (key == client.options.sprintKey) return tickSprintPressed;
            return key.isPressed();
        }

        boolean physicallyDown = isPhysicalKeyDown(key);
        if (physicallyDown) {
            return true;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (key == client.options.sneakKey || key == client.options.sprintKey) {
            return key.isPressed();
        }

        return false;
    }

    private boolean isPhysicalKeyDown(KeyBinding key) {
        if (key.getBoundKeyTranslationKey().startsWith("key.mouse")) return key.isPressed();
        int code = getKeyInfo(key).code();
        if (code < 0) return false;
        long win = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(win, code) == GLFW.GLFW_PRESS;
    }

    private record KeyInfo(String translationKey, int code, String label) {}
}