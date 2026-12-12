package com.example.utilclient.mixin;

import com.example.utilclient.Freelook;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Freelook açıkken kameranın dönüşünü oyuncunun bakışından ayırır. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private float mm$yaw(float yaw) {
		return Freelook.active ? Freelook.yaw : yaw;
	}

	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
	private float mm$pitch(float pitch) {
		return Freelook.active ? Freelook.pitch : pitch;
	}
}
