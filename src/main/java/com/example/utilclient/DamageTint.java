package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Hasar kızarması: hasar alınca ekran kısa süre kırmızıya döner ve yavaşça normale döner. */
public final class DamageTint {
	private DamageTint() {
	}

	public static void render(DrawContext ctx, MinecraftClient mc, int sw, int sh, boolean show) {
		Config c = Config.get();
		if (!c.damageTintEnabled || !show || mc.player == null || !mc.player.isAlive()) {
			return;
		}
		int hurt = mc.player.hurtTime;
		int max = Math.max(1, mc.player.maxHurtTime);
		if (hurt <= 0) {
			return;
		}
		double f = Math.min(1.0, (double) hurt / max);
		double alpha = f * (c.damageTintPower / 100.0) * 0.5;
		int al = (int) Math.round(alpha * 255.0);
		if (al <= 0) {
			return;
		}
		ctx.fill(0, 0, sw, sh, (al << 24) | 0xC01010);
	}
}
