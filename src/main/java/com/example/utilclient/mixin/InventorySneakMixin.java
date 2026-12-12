package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inventory Sneak: envanter açıkken Shift'e basılı tutunca sol taraftaki karakter önizlemesi eğilir.
 * Sadece önizlemeyi etkiler. Hedef bulunamazsa sessizce devre dışı kalır.
 */
@Mixin(InventoryScreen.class)
public abstract class InventorySneakMixin {
	@Unique
	private static EntityPose mm$savedPose;

	@Inject(method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V",
		at = @At("HEAD"), require = 0)
	private static void mm$sneakIn(DrawContext ctx, int x1, int y1, int x2, int y2, int size, float scale,
								   float mouseX, float mouseY, LivingEntity entity, CallbackInfo ci) {
		mm$savedPose = null;
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (Config.get().invSneak && entity == mc.player && shift(mc)) {
				mm$savedPose = entity.getPose();
				entity.setPose(EntityPose.CROUCHING);
			}
		} catch (Throwable ignored) {
		}
	}

	@Inject(method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V",
		at = @At("RETURN"), require = 0)
	private static void mm$sneakOut(DrawContext ctx, int x1, int y1, int x2, int y2, int size, float scale,
									float mouseX, float mouseY, LivingEntity entity, CallbackInfo ci) {
		if (mm$savedPose != null) {
			try {
				entity.setPose(mm$savedPose);
			} catch (Throwable ignored) {
			}
			mm$savedPose = null;
		}
	}

	private static boolean shift(MinecraftClient mc) {
		long w = mc.getWindow().getHandle();
		return org.lwjgl.glfw.GLFW.glfwGetKey(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) == 1
			|| org.lwjgl.glfw.GLFW.glfwGetKey(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT) == 1;
	}
}
