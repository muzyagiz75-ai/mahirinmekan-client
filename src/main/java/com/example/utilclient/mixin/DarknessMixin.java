package com.example.utilclient.mixin;

import com.example.utilclient.CleanView;
import net.minecraft.client.render.fog.DarknessEffectFogModifier;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Temiz Görüş: Darkness efektinin karartma çarpanını etkisiz bırakır (gelen değer aynen döner). */
@Mixin(DarknessEffectFogModifier.class)
public abstract class DarknessMixin {
	@Inject(method = "applyDarknessModifier", at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$noDarkness(LivingEntity cameraEntity, float darkness, float tickProgress,
							   CallbackInfoReturnable<Float> cir) {
		if (CleanView.skipFog(false, false, false, true)) {
			cir.setReturnValue(darkness);
		}
	}
}
