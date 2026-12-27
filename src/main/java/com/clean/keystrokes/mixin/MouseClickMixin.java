package com.clean.keystrokes.mixin;

import com.clean.keystrokes.display.hud.KeystrokeHud;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyBinding.class)
public class MouseClickMixin {

    @Inject(method = "setKeyPressed", at = @At("HEAD"))
    private static void onSetKeyPressed(InputUtil.Key key, boolean pressed, CallbackInfo ci) {
        if (pressed) {
            MinecraftClient client = MinecraftClient.getInstance();

            // Check if the key being pressed is the one bound to Attack (LMB)
            if (!client.options.attackKey.isPressed() && key.equals(KeyBindingHelper.getBoundKeyOf(client.options.attackKey))) {
                KeystrokeHud.lmbCps.registerClick();
            }

            // Check if the key being pressed is the one bound to Use (RMB)
            if (!client.options.useKey.isPressed() && key.equals(KeyBindingHelper.getBoundKeyOf(client.options.useKey))) {
                KeystrokeHud.rmbCps.registerClick();
            }
        }
    }
}