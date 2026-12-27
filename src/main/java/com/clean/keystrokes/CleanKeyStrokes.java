package com.clean.keystrokes;

import com.clean.keystrokes.display.hud.KeystrokeHud;
import com.clean.keystrokes.display.config.KeystrokeConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CleanKeyStrokes implements ClientModInitializer {

	public static final String MOD_ID = "clean-keystrokes";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        KeystrokeHud hud = new KeystrokeHud();
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> hud.onHudRender(ctx));
        KeyBinding toggleHud = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Toggle Clean Keystrokes HUD",
                InputUtil.Type.KEYSYM,
                InputUtil.UNKNOWN_KEY.getCode(),
                KeyBinding.MISC_CATEGORY
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean pressed = false;
            while (toggleHud.wasPressed()) {
                pressed = true;
            }
            if (pressed && !KeyBindingHelper.getBoundKeyOf(toggleHud).equals(InputUtil.UNKNOWN_KEY)) {
                KeystrokeConfig cfg = KeystrokeConfig.get();
                cfg.hudVisible = !cfg.hudVisible;
                cfg.save();
            }
        });
        LOGGER.info("Registered CleanKeystrokes HUD and optional visibility keybind.");
    }
}