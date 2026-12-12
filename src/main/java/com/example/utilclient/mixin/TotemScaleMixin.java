package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** PvP: totem patlama animasyonunu küçültür (3B matrisi ölçekler). Hedef bulunamazsa sessizce devre dışı. */
@Mixin(InGameOverlayRenderer.class)
public abstract class TotemScaleMixin {
	@Unique
	private boolean mm$pushed;

	@Inject(method = "renderFloatingItem", at = @At("HEAD"), require = 0)
	private void mm$totemIn(MatrixStack matrices, float tickProgress, OrderedRenderCommandQueue queue, CallbackInfo ci) {
		Config c = Config.get();
		if (c.pvpEnabled && c.pvpTotemScale < 99.5) {
			float s = (float) (c.pvpTotemScale / 100.0);
			matrices.push();
			matrices.scale(s, s, s);
			mm$pushed = true;
		}
	}

	@Inject(method = "renderFloatingItem", at = @At("RETURN"), require = 0)
	private void mm$totemOut(MatrixStack matrices, float tickProgress, OrderedRenderCommandQueue queue, CallbackInfo ci) {
		if (mm$pushed) {
			mm$pushed = false;
			matrices.pop();
		}
	}
}
