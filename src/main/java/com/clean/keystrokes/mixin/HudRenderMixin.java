package com.clean.keystrokes.mixin;

import com.clean.keystrokes.display.hud.KeystrokeHud;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class HudRenderMixin {

    @Unique
    private final KeystrokeHud keystrokeHud = new KeystrokeHud();

    @Inject(method = {"render", "method_1753"}, at = @At("TAIL"), remap = false)
    private void onRender(CallbackInfo ci, @Local(argsOnly = true) DrawContext ctx) {
        keystrokeHud.onHudRender(ctx);
    }
}
