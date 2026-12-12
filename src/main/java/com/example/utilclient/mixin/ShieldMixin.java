package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shield Raise / Side Shield: birinci şahıs görünümde kalkanın yüksekliğini ve yanlara uzaklığını ayarlar.
 * Sadece görüntü değişir, oyun mekaniği etkilenmez. Hedef bulunamazsa sessizce devre dışı kalır.
 */
@Mixin(HeldItemRenderer.class)
public abstract class ShieldMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
	private void mm$shield(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
						   float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
						   OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
		try {
			if (item == null || !item.isOf(Items.SHIELD)) {
				return;
			}
			Config c = Config.get();
			boolean blocking = player.isBlocking();
			float x = 0.0f;
			float y = 0.0f;
			if (c.shieldRaiseEnabled) {
				y = (float) ((blocking ? c.shieldRaiseUp : c.shieldRaiseDown) / 100.0 * 0.5);
			}
			if (c.sideShieldEnabled && !blocking) {
				// Sağ el sağa, sol el sola kayar: negatif değer merkeze yaklaştırır.
				float side = (float) (c.sideShieldDist / 100.0 * 0.5);
				boolean right = (hand == Hand.MAIN_HAND) == (player.getMainArm() == net.minecraft.util.Arm.RIGHT);
				x = right ? side : -side;
			}
			if (x != 0.0f || y != 0.0f) {
				matrices.translate(x, y, 0.0f);
			}
		} catch (Throwable ignored) {
		}
	}
}
