package com.example.utilclient.mixin;

import com.example.utilclient.SkyChanger;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sky Changer: ufuk / sis rengi (hem temizleme rengi hem sis tamponu buradan gelir). */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true, require = 0)
	private void mm$horizon(Camera camera, float tickProgress, ClientWorld world, int viewDistance, float skyDarkness,
							CallbackInfoReturnable<Vector4f> cir) {
		Vector4f v = SkyChanger.horizon(cir.getReturnValue());
		if (v != null) {
			cir.setReturnValue(v);
		}
	}
}
