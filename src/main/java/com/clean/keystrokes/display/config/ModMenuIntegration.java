package com.clean.keystrokes.display.config;

import com.clean.keystrokes.CleanKeyStrokes;
import com.mojang.blaze3d.systems.RenderSystem;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public class ModMenuIntegration implements ModMenuApi {

    private static final Identifier PRESET_PREVIEW = new Identifier(
            CleanKeyStrokes.MOD_ID,
            "textures/gui/presets/preset_overview.png"
    );
    private static final Identifier PRESET_PREVIEW_WEBP = new Identifier(
            CleanKeyStrokes.MOD_ID,
            "textures/gui/presets/preset_overview.webp"
    );
    private static final int PRESET_PREVIEW_WIDTH = 1422;
    private static final int PRESET_PREVIEW_HEIGHT = 2142;

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return this::buildScreen;
    }

    private static java.awt.Color intToColor(int argb) {
        return new java.awt.Color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >> 24) & 0xFF);
    }

    private static int colorToInt(java.awt.Color color) {
        return (color.getAlpha() << 24) | (color.getRed() << 16) | (color.getGreen() << 8) | color.getBlue();
    }

    private static OptionDescription createPresetPreviewDescription() {
        OptionDescription.Builder builder = OptionDescription.createBuilder();

        try {
            if (tryAddBuiltInPresetPreview(builder)) {
                return builder.build();
            }

            Class<?> imageRendererClass = Class.forName("dev.isxander.yacl3.gui.image.ImageRenderer");
            Method previewMethod = findPresetPreviewMethod(builder.getClass(), imageRendererClass);

            if (previewMethod != null) {
                previewMethod.invoke(builder, createPresetPreviewRenderer(imageRendererClass));
            }
        } catch (Throwable ignored) {
            // Older YACL builds do not have every preview-image description API.
            // In that case, keep the config screen usable and simply skip the preview.
        }

        return builder.build();
    }

    private static boolean tryAddBuiltInPresetPreview(OptionDescription.Builder builder) {
        for (String methodName : new String[] {"webpImage", "image"}) {
            if (tryInvokeIdentifierPreviewMethod(builder, methodName, PRESET_PREVIEW_WEBP)) {
                return true;
            }
            if (tryInvokeIdentifierPreviewMethod(builder, methodName, PRESET_PREVIEW)) {
                return true;
            }
        }

        return false;
    }

    private static boolean tryInvokeIdentifierPreviewMethod(OptionDescription.Builder builder, String methodName, Identifier previewId) {
        try {
            Method method = builder.getClass().getMethod(methodName, Identifier.class);
            method.invoke(builder, previewId);
            return true;
        } catch (Throwable ignored) {
        }

        try {
            Method method = builder.getClass().getMethod(methodName, Identifier.class, int.class, int.class);
            method.invoke(builder, previewId, PRESET_PREVIEW_WIDTH, PRESET_PREVIEW_HEIGHT);
            return true;
        } catch (Throwable ignored) {
        }

        return false;
    }

    private static Method findPresetPreviewMethod(Class<?> builderClass, Class<?> imageRendererClass) {
        for (String methodName : new String[] {"customImage", "customMessage"}) {
            try {
                return builderClass.getMethod(methodName, imageRendererClass);
            } catch (NoSuchMethodException ignored) {
            }
        }

        return null;
    }

    private static Object createPresetPreviewRenderer(Class<?> imageRendererClass) {
        return Proxy.newProxyInstance(
                ModMenuIntegration.class.getClassLoader(),
                new Class<?>[] {imageRendererClass},
                (proxy, method, args) -> {
                    String methodName = method.getName();

                    if ("render".equals(methodName) && args != null && args.length >= 4 && args[0] instanceof DrawContext context) {
                        return renderPresetPreviewImage(
                                context,
                                ((Number) args[1]).intValue(),
                                ((Number) args[2]).intValue(),
                                ((Number) args[3]).intValue()
                        );
                    }

                    return switch (methodName) {
                        case "close" -> null;
                        case "toString" -> "Clean Keystrokes Preset Preview";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> args != null && args.length == 1 && proxy == args[0];
                        default -> defaultValue(method.getReturnType());
                    };

                }
        );
    }

    private static int renderPresetPreviewImage(DrawContext ctx, int x, int y, int renderWidth) {
        float ratio = renderWidth / (float) PRESET_PREVIEW_WIDTH;
        int targetHeight = Math.round(PRESET_PREVIEW_HEIGHT * ratio);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        ctx.getMatrices().push();
        ctx.getMatrices().translate((float) x, (float) y, 0.0f);
        ctx.getMatrices().scale(ratio, ratio, 1.0f);
        ctx.drawTexture(PRESET_PREVIEW, 0, 0, PRESET_PREVIEW_WIDTH, PRESET_PREVIEW_HEIGHT, 0f, 0f, PRESET_PREVIEW_WIDTH, PRESET_PREVIEW_HEIGHT, PRESET_PREVIEW_WIDTH, PRESET_PREVIEW_HEIGHT);
        ctx.getMatrices().pop();

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        return targetHeight;
    }

    private static Object defaultValue(Class<?> returnType) {
        if (!returnType.isPrimitive()) {
            return null;
        }

        if (returnType == boolean.class) {
            return false;
        }
        if (returnType == char.class) {
            return '\0';
        }
        if (returnType == byte.class) {
            return (byte) 0;
        }
        if (returnType == short.class) {
            return (short) 0;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        if (returnType == float.class) {
            return 0.0f;
        }
        if (returnType == double.class) {
            return 0.0d;
        }

        return null;
    }

    private Screen buildScreen(Screen parent) {
        KeystrokeConfig cfg = KeystrokeConfig.get();
        final KeystrokeConfig.ColorPreset[] selectedPreset = {cfg.colorPreset};

        class PresetSelectionState {
            boolean applyingPreset;
            Option<KeystrokeConfig.ColorPreset> presetOption;

            void markCustom() {
                if (applyingPreset) {
                    return;
                }
                cfg.markCustomPreset();
                selectedPreset[0] = KeystrokeConfig.ColorPreset.CUSTOM;
                if (presetOption != null) {
                    presetOption.requestSet(KeystrokeConfig.ColorPreset.CUSTOM);
                }
            }
        }

        PresetSelectionState presetSelectionState = new PresetSelectionState();

        class ShadowOptionAvailability {
            Option<Boolean> customShadowColorsOption;
            Option<java.awt.Color> keyTextShadowColorOption;
            Option<java.awt.Color> keyPressedTextShadowColorOption;
            Option<Boolean> rainbowKeyTextShadowOption;
            Option<Boolean> rainbowKeyPressedTextShadowOption;

            void update() {
                boolean anyShadowEnabled = cfg.keyTextShadow || cfg.keyPressedTextShadow;

                if (!anyShadowEnabled) {
                    cfg.useCustomTextShadowColor = false;
                }

                if (!cfg.keyTextShadow) {
                    cfg.rainbowKeyTextShadow = false;
                    if (rainbowKeyTextShadowOption != null) {
                        rainbowKeyTextShadowOption.requestSet(false);
                    }
                }

                if (!cfg.keyPressedTextShadow) {
                    cfg.rainbowKeyPressedTextShadow = false;
                    if (rainbowKeyPressedTextShadowOption != null) {
                        rainbowKeyPressedTextShadowOption.requestSet(false);
                    }
                }

                if (customShadowColorsOption != null) {
                    customShadowColorsOption.setAvailable(anyShadowEnabled);
                }

                boolean shadowColorOptionsEnabled = anyShadowEnabled && cfg.useCustomTextShadowColor;
                if (keyTextShadowColorOption != null) {
                    keyTextShadowColorOption.setAvailable(shadowColorOptionsEnabled);
                }
                if (keyPressedTextShadowColorOption != null) {
                    keyPressedTextShadowColorOption.setAvailable(shadowColorOptionsEnabled);
                }

                if (rainbowKeyTextShadowOption != null) {
                    rainbowKeyTextShadowOption.setAvailable(cfg.keyTextShadow);
                }
                if (rainbowKeyPressedTextShadowOption != null) {
                    rainbowKeyPressedTextShadowOption.setAvailable(cfg.keyPressedTextShadow);
                }
            }
        }

        ShadowOptionAvailability shadowOptionAvailability = new ShadowOptionAvailability();
        boolean anyShadowEnabled = cfg.keyTextShadow || cfg.keyPressedTextShadow;
        boolean shadowColorOptionsEnabled = anyShadowEnabled && cfg.useCustomTextShadowColor;

        Option<java.awt.Color> keyTextShadowColorOption = Option.<java.awt.Color>createBuilder()
                .name(Text.literal("Key Text Shadow Color"))
                .binding(intToColor(0xFF000000), () -> intToColor(cfg.keyTextShadowColor), v -> {
                    cfg.keyTextShadowColor = colorToInt(v);
                    presetSelectionState.markCustom();
                })
                .available(shadowColorOptionsEnabled)
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(true))
                .build();
        shadowOptionAvailability.keyTextShadowColorOption = keyTextShadowColorOption;

        Option<java.awt.Color> keyPressedTextShadowColorOption = Option.<java.awt.Color>createBuilder()
                .name(Text.literal("Pressed Key Text Shadow Color"))
                .binding(intToColor(0xFF000000), () -> intToColor(cfg.keyPressedTextShadowColor), v -> {
                    cfg.keyPressedTextShadowColor = colorToInt(v);
                    presetSelectionState.markCustom();
                })
                .available(shadowColorOptionsEnabled)
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(true))
                .build();
        shadowOptionAvailability.keyPressedTextShadowColorOption = keyPressedTextShadowColorOption;

        Option<Boolean> customShadowColorsOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Custom Shadow Colors"))
                .binding(false, () -> cfg.useCustomTextShadowColor, v -> {
                    cfg.useCustomTextShadowColor = v;
                    presetSelectionState.markCustom();
                    shadowOptionAvailability.update();
                })
                .available(anyShadowEnabled)
                .controller(opt -> BooleanControllerBuilder.create(opt).coloured(true))
                .build();
        shadowOptionAvailability.customShadowColorsOption = customShadowColorsOption;

        Option<Boolean> keyTextShadowOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Key Text Shadow"))
                .binding(false, () -> cfg.keyTextShadow, v -> {
                    cfg.keyTextShadow = v;
                    presetSelectionState.markCustom();
                    shadowOptionAvailability.update();
                })
                .controller(opt -> BooleanControllerBuilder.create(opt).coloured(true))
                .build();

        Option<Boolean> keyPressedTextShadowOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Pressed Key Text Shadow"))
                .binding(false, () -> cfg.keyPressedTextShadow, v -> {
                    cfg.keyPressedTextShadow = v;
                    presetSelectionState.markCustom();
                    shadowOptionAvailability.update();
                })
                .controller(opt -> BooleanControllerBuilder.create(opt).coloured(true))
                .build();

        Option<Boolean> rainbowKeyTextShadowOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Rainbow Key Text Shadow"))
                .binding(false, () -> cfg.rainbowKeyTextShadow, v -> {
                    cfg.rainbowKeyTextShadow = v;
                    presetSelectionState.markCustom();
                })
                .available(cfg.keyTextShadow)
                .controller(TickBoxControllerBuilder::create)
                .build();
        shadowOptionAvailability.rainbowKeyTextShadowOption = rainbowKeyTextShadowOption;

        Option<Boolean> rainbowKeyPressedTextShadowOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Rainbow Pressed Key Text Shadow"))
                .binding(false, () -> cfg.rainbowKeyPressedTextShadow, v -> {
                    cfg.rainbowKeyPressedTextShadow = v;
                    presetSelectionState.markCustom();
                })
                .available(cfg.keyPressedTextShadow)
                .controller(TickBoxControllerBuilder::create)
                .build();
        shadowOptionAvailability.rainbowKeyPressedTextShadowOption = rainbowKeyPressedTextShadowOption;

        boolean customPositionSelected = cfg.position == KeystrokeConfig.CornerPosition.CUSTOM;

        Option<Double> customPositionXOption = Option.<Double>createBuilder()
                .name(Text.literal("Horizontal Position (%)"))
                .binding(50.0, () -> cfg.customPositionXPercent, v -> cfg.customPositionXPercent = v)
                .available(customPositionSelected)
                .controller(opt -> DoubleSliderControllerBuilder.create(opt).range(0.0, 100.0).step(0.5).formatValue(v -> Text.literal(String.format("%.1f%%", v))))
                .build();

        Option<Double> customPositionYOption = Option.<Double>createBuilder()
                .name(Text.literal("Vertical Position (%)"))
                .binding(50.0, () -> cfg.customPositionYPercent, v -> cfg.customPositionYPercent = v)
                .available(customPositionSelected)
                .controller(opt -> DoubleSliderControllerBuilder.create(opt).range(0.0, 100.0).step(0.5).formatValue(v -> Text.literal(String.format("%.1f%%", v))))
                .build();


        Option<Double> hudScaleOption = Option.<Double>createBuilder()
                .name(Text.literal("Scale"))
                .binding(1.0, () -> cfg.hudScale, v -> cfg.hudScale = v)
                .controller(opt -> DoubleSliderControllerBuilder.create(opt)
                        .range(0.5, 2.0)
                        .step(0.05)
                        .formatValue(v -> Text.literal(String.format("%.2fx", v))))
                .build();

        Option<KeystrokeConfig.CornerPosition> positionOption = Option.<KeystrokeConfig.CornerPosition>createBuilder()
                .name(Text.literal("Position"))
                .binding(KeystrokeConfig.CornerPosition.TOP_RIGHT,
                        () -> cfg.position,
                        v -> {
                            cfg.position = v;
                            boolean custom = v == KeystrokeConfig.CornerPosition.CUSTOM;
                            customPositionXOption.setAvailable(custom);
                            customPositionYOption.setAvailable(custom);
                        })
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(KeystrokeConfig.CornerPosition.class))
                .build();

        Option<java.awt.Color> keyTextColorOption = Option.<java.awt.Color>createBuilder()
                .name(Text.literal("Key Text Color"))
                .binding(intToColor(0xFFFFFFFF), () -> intToColor(cfg.keyColor), v -> {
                    cfg.keyColor = colorToInt(v);
                    presetSelectionState.markCustom();
                })
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(true))
                .build();

        Option<java.awt.Color> keyPressedTextColorOption = Option.<java.awt.Color>createBuilder()
                .name(Text.literal("Pressed Key Text Color"))
                .binding(intToColor(0xFF000000), () -> intToColor(cfg.keyPressedColor), v -> {
                    cfg.keyPressedColor = colorToInt(v);
                    presetSelectionState.markCustom();
                })
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(true))
                .build();

        Option<java.awt.Color> keyBackgroundColorOption = Option.<java.awt.Color>createBuilder()
                .name(Text.literal("Key Background Color"))
                .binding(intToColor(0xAA000000), () -> intToColor(cfg.keyBackgroundColor), v -> {
                    cfg.keyBackgroundColor = colorToInt(v);
                    presetSelectionState.markCustom();
                })
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(true))
                .build();

        Option<java.awt.Color> keyPressedBackgroundColorOption = Option.<java.awt.Color>createBuilder()
                .name(Text.literal("Pressed Key Background Color"))
                .binding(intToColor(0xAAFFFFFF), () -> intToColor(cfg.keyPressedBackgroundColor), v -> {
                    cfg.keyPressedBackgroundColor = colorToInt(v);
                    presetSelectionState.markCustom();
                })
                .controller(opt -> ColorControllerBuilder.create(opt).allowAlpha(true))
                .build();

        Option<Boolean> rainbowKeyTextOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Rainbow Key Text"))
                .binding(false, () -> cfg.rainbowKeyNormal, v -> {
                    cfg.rainbowKeyNormal = v;
                    presetSelectionState.markCustom();
                })
                .controller(TickBoxControllerBuilder::create)
                .build();

        Option<Boolean> rainbowPressedKeyTextOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Rainbow Pressed Key Text"))
                .binding(false, () -> cfg.rainbowKeyPressed, v -> {
                    cfg.rainbowKeyPressed = v;
                    presetSelectionState.markCustom();
                })
                .controller(TickBoxControllerBuilder::create)
                .build();

        Option<Boolean> rainbowBackgroundOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Rainbow Background"))
                .binding(false, () -> cfg.rainbowBackgroundNormal, v -> {
                    cfg.rainbowBackgroundNormal = v;
                    presetSelectionState.markCustom();
                })
                .controller(TickBoxControllerBuilder::create)
                .build();

        Option<Boolean> rainbowPressedBackgroundOption = Option.<Boolean>createBuilder()
                .name(Text.literal("Rainbow Pressed Background"))
                .binding(false, () -> cfg.rainbowBackgroundPressed, v -> {
                    cfg.rainbowBackgroundPressed = v;
                    presetSelectionState.markCustom();
                })
                .controller(TickBoxControllerBuilder::create)
                .build();

        Option<KeystrokeConfig.ColorPreset> presetOption = Option.<KeystrokeConfig.ColorPreset>createBuilder()
                .name(Text.literal("Presets"))
                .description(createPresetPreviewDescription())
                .binding(KeystrokeConfig.ColorPreset.CLASSIC,
                        () -> selectedPreset[0],
                        v -> {
                            selectedPreset[0] = v;
                            if (!v.isCustom()) {
                                presetSelectionState.applyingPreset = true;
                                try {
                                    cfg.applyPreset(v);
                                    keyTextColorOption.requestSet(intToColor(cfg.keyColor));
                                    keyPressedTextColorOption.requestSet(intToColor(cfg.keyPressedColor));
                                    keyBackgroundColorOption.requestSet(intToColor(cfg.keyBackgroundColor));
                                    keyPressedBackgroundColorOption.requestSet(intToColor(cfg.keyPressedBackgroundColor));
                                    keyTextShadowOption.requestSet(cfg.keyTextShadow);
                                    keyPressedTextShadowOption.requestSet(cfg.keyPressedTextShadow);
                                    customShadowColorsOption.requestSet(cfg.useCustomTextShadowColor);
                                    rainbowKeyTextShadowOption.requestSet(cfg.rainbowKeyTextShadow);
                                    rainbowKeyPressedTextShadowOption.requestSet(cfg.rainbowKeyPressedTextShadow);
                                    keyTextShadowColorOption.requestSet(intToColor(cfg.keyTextShadowColor));
                                    keyPressedTextShadowColorOption.requestSet(intToColor(cfg.keyPressedTextShadowColor));
                                    rainbowKeyTextOption.requestSet(cfg.rainbowKeyNormal);
                                    rainbowPressedKeyTextOption.requestSet(cfg.rainbowKeyPressed);
                                    rainbowBackgroundOption.requestSet(cfg.rainbowBackgroundNormal);
                                    rainbowPressedBackgroundOption.requestSet(cfg.rainbowBackgroundPressed);
                                    shadowOptionAvailability.update();
                                } finally {
                                    presetSelectionState.applyingPreset = false;
                                }
                            }
                        })
                .controller(opt -> EnumControllerBuilder.create(opt)
                        .enumClass(KeystrokeConfig.ColorPreset.class))
                .build();
        presetSelectionState.presetOption = presetOption;

        return YetAnotherConfigLib.createBuilder()
                .title(Text.literal("Clean Keystroke Settings"))
                .category(ConfigCategory.createBuilder()
                        .name(Text.literal("General"))
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("HUD Visible"))
                                .binding(true, () -> cfg.hudVisible, v -> cfg.hudVisible = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(positionOption)
                        .option(customPositionXOption)
                        .option(customPositionYOption)
                        .option(hudScaleOption)
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("Show Sneak/Sprint Row"))
                                .binding(true, () -> cfg.showSneakSprintRow, v -> cfg.showSneakSprintRow = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("WASD Icons"))
                                .binding(false, () -> cfg.useWasdIcons, v -> cfg.useWasdIcons = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(Option.<KeystrokeConfig.SpacebarAppearance>createBuilder()
                                .name(Text.literal("Spacebar Appearance"))
                                .binding(KeystrokeConfig.SpacebarAppearance.SYMBOL,
                                        () -> cfg.spacebarAppearance == null ? KeystrokeConfig.SpacebarAppearance.SYMBOL : cfg.spacebarAppearance,
                                        v -> cfg.spacebarAppearance = v)
                                .controller(opt -> EnumControllerBuilder.create(opt)
                                        .enumClass(KeystrokeConfig.SpacebarAppearance.class))
                                .build())
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("Shift / Sprint Icons"))
                                .binding(false, () -> cfg.useShiftSprintIcons, v -> cfg.useShiftSprintIcons = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("Mouse Button Icons"))
                                .binding(false, () -> cfg.useMouseButtonIcons, v -> cfg.useMouseButtonIcons = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(Option.<KeystrokeConfig.CpsDisplay>createBuilder()
                                .name(Text.literal("Mouse Click Counter (CPS)"))
                                .binding(KeystrokeConfig.CpsDisplay.WHILE_CLICKING,
                                        () -> cfg.cpsDisplay == null ? KeystrokeConfig.CpsDisplay.WHILE_CLICKING : cfg.cpsDisplay,
                                        v -> cfg.cpsDisplay = v)
                                .controller(opt -> EnumControllerBuilder.create(opt)
                                        .enumClass(KeystrokeConfig.CpsDisplay.class))
                                .build())
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("Press Animation"))
                                .binding(true, () -> cfg.pressAnimation, v -> cfg.pressAnimation = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(Option.<Boolean>createBuilder()
                                .name(Text.literal("Tick Synced Key Presses"))
                                .binding(false, () -> cfg.tickSyncedKeyPresses, v -> cfg.tickSyncedKeyPresses = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .build())
                .category(ConfigCategory.createBuilder()
                        .name(Text.literal("Appearance"))
                        .option(presetOption)
                        .option(keyTextColorOption)
                        .option(keyPressedTextColorOption)
                        .option(keyBackgroundColorOption)
                        .option(keyPressedBackgroundColorOption)
                        .option(keyTextShadowOption)
                        .option(keyPressedTextShadowOption)
                        .option(customShadowColorsOption)
                        .option(keyTextShadowColorOption)
                        .option(keyPressedTextShadowColorOption)
                        .option(rainbowKeyTextShadowOption)
                        .option(rainbowKeyPressedTextShadowOption)
                        .option(rainbowKeyTextOption)
                        .option(rainbowPressedKeyTextOption)
                        .option(rainbowBackgroundOption)
                        .option(rainbowPressedBackgroundOption)
                        .option(Option.<Double>createBuilder()
                                .name(Text.literal("Rainbow Speed"))
                                .binding(1.0, () -> cfg.rainbowSpeed, v -> {
                                            cfg.rainbowSpeed = v;
                                            presetSelectionState.markCustom();
                                        })
                                .controller(opt -> DoubleSliderControllerBuilder.create(opt)
                                        .range(0.1, 20.0)
                                        .step(0.1)
                                        .formatValue(v -> Text.literal(String.format("%.1fx", v))))
                                .build())
                        .build())
                .save(() -> {
                    if (selectedPreset[0] == null) {
                        selectedPreset[0] = cfg.colorPreset == null
                                ? KeystrokeConfig.ColorPreset.CUSTOM
                                : cfg.colorPreset;
                    }

                    if (!selectedPreset[0].isCustom()) {
                        cfg.applyPreset(selectedPreset[0]);
                    } else {
                        cfg.markCustomPreset();
                    }

                    cfg.save();
                })
                .build()
                .generateScreen(parent);
    }
}