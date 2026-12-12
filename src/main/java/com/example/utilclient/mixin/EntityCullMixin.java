package com.example.utilclient.mixin;

import com.example.utilclient.Culling;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Akıllı Render: duvar arkasındaki canlıların çizilip çizilmeyeceğini belirleyen metodun sonucunu değiştirir. Hedef bulunamazsa sessizce devre dışı. */
@Mixin(Entity.class)
public abstract class EntityCullMixin {
	@Inject(method = "shouldRender(DDD)Z", at = @At("RETURN"), cancellable = true, require = 0)
	private void mm$cullXyz(double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		if (Boolean.TRUE.equals(cir.getReturnValue()) && Culling.isHidden(((Entity) (Object) this).getId())) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "shouldRender(D)Z", at = @At("RETURN"), cancellable = true, require = 0)
	private void mm$cullDist(double distance, CallbackInfoReturnable<Boolean> cir) {
		if (Boolean.TRUE.equals(cir.getReturnValue()) && Culling.isHidden(((Entity) (Object) this).getId())) {
			cir.setReturnValue(false);
		}
	}
}
