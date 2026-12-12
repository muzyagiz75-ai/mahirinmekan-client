package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** PvP efekt paneli açıkken sağ üstteki vanilla efekt ikonlarını gizler. Hedef bulunamazsa sessizce devre dışı. */
@Mixin(InGameHud.class)
public abstract class StatusEffectHudMixin {
	@Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$hideEffects(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
		Config c = Config.get();
		if (c.pvpEnabled && c.pvpEffects) {
			ci.cancel();
		}
	}
}
