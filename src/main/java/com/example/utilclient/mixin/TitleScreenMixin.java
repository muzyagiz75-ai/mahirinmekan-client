package com.example.utilclient.mixin;

import com.example.utilclient.TitleDecor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ana menü: panoramadan sonra, düğmelerden önce kendi arka plan ve logomuzu çizer. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
	@Inject(method = "renderBackground", at = @At("TAIL"), require = 0)
	private void mm$background(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
		TitleDecor.draw(context);
	}
}
