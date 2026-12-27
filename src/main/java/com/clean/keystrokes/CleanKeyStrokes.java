package com.clean.keystrokes;

import com.clean.keystrokes.display.hud.KeystrokeHud;
import com.clean.keystrokes.display.config.KeystrokeConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CleanKeyStrokes implements ClientModInitializer {

	public static final String MOD_ID = "clean-keystrokes";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		KeystrokeHud hud = new KeystrokeHud();
		HudElementRegistry.addLast(
				Identifier.of(MOD_ID, "keystroke_hud"),
				hud::onHudRender
		);
		KeyBinding toggleHud = KeyBindingHelper.registerKeyBinding(createToggleKey());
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

	private static KeyBinding createToggleKey() {
		String name = "Toggle Clean Keystrokes HUD";
		int unbound = InputUtil.UNKNOWN_KEY.getCode();
		try {
			Class<?> category = Class.forName("net.minecraft.class_304$class_11900");
			return KeyBinding.class.getConstructor(String.class, int.class, category)
					.newInstance(name, unbound, category.getField("field_62556").get(null));
		} catch (ClassNotFoundException e) {
			return new KeyBinding(name, unbound, KeyBinding.MISC_CATEGORY);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Failed to create HUD keybind", e);
		}
	}
}
