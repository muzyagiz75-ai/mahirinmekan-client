package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Ana menü süsü: koyu karartma katmanı + sol üstte logo. Oyun açılınca yumuşakça belirir. */
public final class TitleDecor {
	private static final Identifier LOGO = Identifier.of(UtilClient.MOD_ID, "textures/gui/logo.png");
	private static long start;

	private TitleDecor() {
	}

	private static void fill(DrawContext ctx, int x, int y, int w, int h, int rgb, double a) {
		if (a > 0.004) {
			ctx.fill(x, y, x + w, y + h, Hud.argb(rgb, a));
		}
	}

	public static void draw(DrawContext ctx) {
		if (!Config.get().titleCustom) {
			return;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		long now = System.currentTimeMillis();
		if (start == 0L) {
			start = now;
		}
		double t = Math.max(0.0, Math.min(1.0, (now - start) / 1500.0));
		t = 1.0 - Math.pow(1.0 - t, 5.0);

		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();

		// Karartma: okunabilirlik için; alt kısım biraz daha koyu
		fill(ctx, 0, 0, sw, sh, 0x0B0E15, 0.25 * t);
		fill(ctx, 0, sh * 3 / 5, sw, sh - sh * 3 / 5, 0x000000, 0.22 * t);

		// Logo + isim
		int slide = (int) Math.round((1.0 - t) * 24.0);
		int ls = 36;
		int lx = 10;
		int ly = 10 - slide;
		if (t > 0.04) {
			ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, lx, ly, 0.0f, 0.0f, ls, ls, 128, 128, 128, 128,
				Hud.argb(0xFFFFFF, t));
			TextRenderer tr = mc.textRenderer;
			ctx.drawTextWithShadow(tr, "MAHİR'İN", lx + ls + 6, ly + 8, Hud.argb(0xFFFFFF, t));
			ctx.drawTextWithShadow(tr, "MEKAN CLIENT", lx + ls + 6, ly + 18, Hud.argb(Hud.ACCENT, t));
		}
	}
}
