package com.example.utilclient.mixin;

import com.example.utilclient.Zoom;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: dönen FOV değerini yumuşak çarpanla küçültür. Float/Double dönüş türünün ikisini de destekler. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
	private void mm$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		com.example.utilclient.Config c = com.example.utilclient.Config.get();
		float factor = Zoom.factor();
		boolean fov = c.fovEnabled;
		if (factor == 1.0f && !fov) {
			return;
		}
		float base = cir.getReturnValue();
		cir.setReturnValue((float) ((fov ? c.fovValue : base) * factor));
	}
}
