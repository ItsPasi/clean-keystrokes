package com.clean.keystrokes;

import com.clean.keystrokes.display.hud.KeystrokeHud;
import com.clean.keystrokes.display.config.KeystrokeConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CleanKeyStrokes implements ClientModInitializer {

	public static final String MOD_ID = "clean-keystrokes";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		KeystrokeHud hud = new KeystrokeHud();
		HudElementRegistry.attachElementAfter(
				Identifier.fromNamespaceAndPath("minecraft", "misc_overlays"),
				Identifier.fromNamespaceAndPath(MOD_ID, "keystroke_hud"),
				hud::onHudRender
		);
		KeyMapping toggleHud = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"Toggle Clean Keystrokes HUD",
				InputConstants.Type.KEYBOARD,
				InputConstants.UNKNOWN.getValue(),
				KeyMapping.Category.MISC
		));
		ClientTickEvents.END_CLIENT_TICK.register(_ -> {
			boolean pressed = false;
			while (toggleHud.consumeClick()) {
				pressed = true;
			}
			if (pressed && !KeyMappingHelper.getBoundKeyOf(toggleHud).equals(InputConstants.UNKNOWN)) {
				KeystrokeConfig cfg = KeystrokeConfig.get();
				cfg.hudVisible = !cfg.hudVisible;
				cfg.save();
			}
		});
		LOGGER.info("Registered CleanKeystrokes HUD and optional visibility keybind.");
	}
}