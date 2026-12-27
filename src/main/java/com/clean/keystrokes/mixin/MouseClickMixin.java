package com.clean.keystrokes.mixin;

import com.clean.keystrokes.display.hud.KeystrokeHud;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public class MouseClickMixin {

    @Inject(method = "set", at = @At("HEAD"))
    private static void onSet(InputConstants.Key key, boolean pressed, CallbackInfo ci) {
        if (pressed) {
            Minecraft client = Minecraft.getInstance();

            if (!client.options.keyAttack.isDown() && key.equals(KeyMappingHelper.getBoundKeyOf(client.options.keyAttack))) {
                KeystrokeHud.lmbCps.registerClick();
            }

            if (!client.options.keyUse.isDown() && key.equals(KeyMappingHelper.getBoundKeyOf(client.options.keyUse))) {
                KeystrokeHud.rmbCps.registerClick();
            }
        }
    }
}
