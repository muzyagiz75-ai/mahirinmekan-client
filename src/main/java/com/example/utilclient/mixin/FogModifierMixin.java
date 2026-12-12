package com.example.utilclient.mixin;

import com.example.utilclient.CleanView;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.DarknessEffectFogModifier;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.LavaFogModifier;
import net.minecraft.client.render.fog.PowderSnowFogModifier;
import net.minecraft.client.render.fog.WaterFogModifier;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Temiz Görüş: su / lav / toz kar / darkness sisi kendi işini yapar, sonra sis mesafeleri normal arazi sisine
 * (render mesafesi) geri çekilir. Modifier'ı devre dışı bırakmak yerine mesafeyi uzatmak oyunu çökertmez.
 */
@Mixin({WaterFogModifier.class, LavaFogModifier.class, PowderSnowFogModifier.class, DarknessEffectFogModifier.class})
public abstract class FogModifierMixin {
	@Inject(method = "applyStartEndModifier", at = @At("TAIL"), require = 0)
	private void mm$cleanFog(FogData data, Camera camera, ClientWorld world,
							 float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
		Object self = this;
		if (CleanView.skipFog(self instanceof WaterFogModifier, self instanceof LavaFogModifier,
			self instanceof PowderSnowFogModifier, self instanceof DarknessEffectFogModifier)) {
			data.environmentalStart = 1.0E6f;
			data.environmentalEnd = 2.0E6f;
			data.renderDistanceStart = Math.max(data.renderDistanceStart, viewDistance * 0.75f);
			data.renderDistanceEnd = Math.max(data.renderDistanceEnd, viewDistance);
			data.skyEnd = Math.max(data.skyEnd, viewDistance);
			data.cloudEnd = Math.max(data.cloudEnd, viewDistance);
		}
	}
}
