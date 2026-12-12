package com.example.utilclient.mixin;

import com.example.utilclient.HitboxColors;
import net.minecraft.client.render.entity.state.EntityHitbox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hitbox çizgilerinin rengini (F3+B ile açılanlar) renk okunurken değiştirir.
 * Alanlar yerine okuma metotları (comp_3858/59/60 = kırmızı/yeşil/mavi) yakalanır; bu hem kurucu hem çizim yoluyla çalışır.
 */
@Mixin(EntityHitbox.class)
public abstract class EntityHitboxMixin {
	@Shadow
	private float comp_3858;
	@Shadow
	private float comp_3859;
	@Shadow
	private float comp_3860;

	@Inject(method = "comp_3858", at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$r(CallbackInfoReturnable<Float> cir) {
		float[] n = HitboxColors.recolor(comp_3858, comp_3859, comp_3860);
		if (n != null) {
			cir.setReturnValue(n[0]);
		}
	}

	@Inject(method = "comp_3859", at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$g(CallbackInfoReturnable<Float> cir) {
		float[] n = HitboxColors.recolor(comp_3858, comp_3859, comp_3860);
		if (n != null) {
			cir.setReturnValue(n[1]);
		}
	}

	@Inject(method = "comp_3860", at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$b(CallbackInfoReturnable<Float> cir) {
		float[] n = HitboxColors.recolor(comp_3858, comp_3859, comp_3860);
		if (n != null) {
			cir.setReturnValue(n[2]);
		}
	}
}
