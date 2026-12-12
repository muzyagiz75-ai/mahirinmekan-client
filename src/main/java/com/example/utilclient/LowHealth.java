package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Düşük can göstergesi: can eşiğin altına inince ekran kenarlarında kırmızı, nabız gibi atan bir çerçeve. */
public final class LowHealth {
	private static double a;
	private static long last;

	private LowHealth() {
	}

	public static void render(DrawContext ctx, MinecraftClient mc, int sw, int sh, boolean show) {
		Config c = Config.get();
		long now = System.nanoTime();
		double dt = last == 0 ? 16.0 : Math.min(100.0, (now - last) / 1_000_000.0);
		last = now;
		double limit = c.lowHpHearts * 2.0;
		double hp = mc.player == null ? 20.0 : mc.player.getHealth();
		boolean low = c.lowHpEnabled && show && mc.player != null && mc.player.isAlive() && hp <= limit;
		a += ((low ? 1.0 : 0.0) - a) * (1.0 - Math.exp(-dt / 160.0));
		if (a < 0.01) {
			return;
		}
		double pulse = c.lowHpPulse ? 0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 260.0) : 1.0;
		double severity = 0.55 + 0.45 * (1.0 - Math.max(0.0, Math.min(1.0, hp / Math.max(1.0, limit))));
		double alpha = a * pulse * severity * 0.6;
		int edge = (int) (Math.min(sw, sh) * 0.22);
		int n = 14;
		for (int i = 0; i < n; i++) {
			double f = 1.0 - (double) i / n;
			int al = (int) Math.round(alpha * f * f * 255.0);
			if (al <= 0) {
				continue;
			}
			int col = (al << 24) | 0xD01010;
			int t0 = edge * i / n;
			int t1 = edge * (i + 1) / n;
			ctx.fill(0, t0, sw, t1, col);
			ctx.fill(0, sh - t1, sw, sh - t0, col);
			ctx.fill(t0, t1, t1, sh - t1, col);
			ctx.fill(sw - t1, t1, sw - t0, sh - t1, col);
		}
	}
}
