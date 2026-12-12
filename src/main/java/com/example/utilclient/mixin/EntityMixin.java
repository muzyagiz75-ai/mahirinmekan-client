package com.example.utilclient.mixin;

import com.example.utilclient.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Freelook açıkken fare hareketi oyuncuyu değil kamerayı döndürür. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private double mm$mouseX(double dx) {
		if (Freelook.active && (Object) this == MinecraftClient.getInstance().player) {
			return Freelook.onMouseX(dx);
		}
		return dx;
	}

	@ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
	private double mm$mouseY(double dy) {
		if (Freelook.active && (Object) this == MinecraftClient.getInstance().player) {
			return Freelook.onMouseY(dy);
		}
		return dy;
	}
}
