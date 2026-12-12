package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** No Pumpkin Blur: kabak kafadayken ekranı kaplayan katmanın saydamlığını sıfırlar. Hedef bulunamazsa atlanır. */
@Mixin(targets = "net.minecraft.client.gui.hud.InGameHud")
public abstract class PumpkinOverlayMixin {
	@ModifyVariable(method = "renderOverlay", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private static float mm$noPumpkin(float opacity) {
		try {
			var p = MinecraftClient.getInstance().player;
			if (Config.get().noPumpkin && p != null && p.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.CARVED_PUMPKIN)) {
				return 0.0f;
			}
		} catch (Throwable ignored) {
		}
		return opacity;
	}
}
