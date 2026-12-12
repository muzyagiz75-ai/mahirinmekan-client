package com.example.utilclient.mixin;

import com.example.utilclient.Zoom;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zoom açıkken fare tekerleği zoom seviyesini değiştirir (hotbar kaymaz). */
@Mixin(Mouse.class)
public abstract class MouseScrollMixin {
	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		if (net.minecraft.client.MinecraftClient.getInstance().currentScreen == null && Zoom.scroll(vertical)) {
			ci.cancel();
		}
	}
}
