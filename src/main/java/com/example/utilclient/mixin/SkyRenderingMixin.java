package com.example.utilclient.mixin;

import com.example.utilclient.SkyChanger;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sky Changer: gökyüzü zirve rengi ve gün batımı ışıması. */
@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
	@ModifyVariable(method = "renderTopSky", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int mm$zenith(int color) {
		return SkyChanger.zenith(color);
	}

	@ModifyVariable(method = "renderGlowingSky", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int mm$glow(int color) {
		return SkyChanger.glow(color);
	}
}
