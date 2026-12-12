package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Özel crosshair: boyut, kalınlık, boşluk, renk ve hedefe/vuruşa göre renk değişimi.
 * Vanilla crosshair UtilClient içinde bu elemanla değiştirilir.
 */
public final class Crosshair {
	/** Ayar menüsü önizleme: 0 = normal renk, 1 = vuruş rengi. previewUntil geçince devre dışı kalır. */
	public static int previewValue = -1;
	public static long previewUntil;

	public static final String[] STYLES = {"Artı", "Nokta", "Kare", "Daire"};

	private static double hit;
	private static long last;
	private static double dyn;
	private static boolean wasAttack;
	private static long markUntil;
	private static double ready;
	private static boolean wasReady;
	private static long flashUntil;

	private Crosshair() {
	}

	private static int mix(int a, int b, double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		int r = (int) Math.round(((a >> 16) & 255) * (1.0 - t) + ((b >> 16) & 255) * t);
		int g = (int) Math.round(((a >> 8) & 255) * (1.0 - t) + ((b >> 8) & 255) * t);
		int bl = (int) Math.round((a & 255) * (1.0 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	private static int rgb(double r, double g, double b) {
		return ((int) r << 16) | ((int) g << 8) | (int) b;
	}

	public static void render(DrawContext ctx, MinecraftClient mc) {
		if (mc.player == null || !mc.options.getPerspective().isFirstPerson()) {
			return;
		}
		Config c = Config.get();

		long nowNs = System.nanoTime();
		double dt = last == 0 ? 16.0 : Math.min(100.0, (nowNs - last) / 1_000_000.0);
		last = nowNs;

		// Renk tetikleyicisi: hedef üzerindeyken (veya "sadece vururken" açıksa vururken) vuruş rengi.
		boolean overEntity = mc.currentScreen == null
			&& mc.crosshairTarget instanceof EntityHitResult ehr
			&& ehr.getEntity() instanceof LivingEntity;
		boolean attacking = mc.currentScreen == null && mc.options.attackKey.isPressed();
		// Vuruş işaretçisi: hedefe bakarken vurmaya başlayınca kısa süre görünür
		if (attacking && !wasAttack && overEntity) {
			markUntil = System.currentTimeMillis() + 260L;
		}
		wasAttack = attacking;
		boolean trigger = c.crossHitOnly ? (overEntity && attacking) : overEntity;
		double target = trigger ? 1.0 : 0.0;
		if (System.currentTimeMillis() < previewUntil && previewValue >= 0) {
			target = previewValue;
		}
		hit = target;

		// Tam vuruş hazır: hedefe bakıyoruz (menzildeyiz) ve saldırı çubuğu dolu. Hazır olunca kısa bir parlama.
		boolean canHit = c.crossReady && overEntity && mc.player.getAttackCooldownProgress(0.0f) >= 0.97f;
		if (canHit && !wasReady) {
			flashUntil = System.currentTimeMillis() + 160L;
		}
		wasReady = canHit;
		ready = canHit ? 1.0 : 0.0;

		int base = rgb(c.crossR, c.crossG, c.crossB);
		int hitCol = rgb(c.crossHitR, c.crossHitG, c.crossHitB);
		int readyCol = rgb(c.crossReadyR, c.crossReadyG, c.crossReadyB);
		long flashLeft = flashUntil - System.currentTimeMillis();
		if (flashLeft > 0) {
			readyCol = mix(readyCol, 0xFFFFFF, 0.55 * flashLeft / 160.0);
		}
		int mixed = mix(mix(base, hitCol, hit), readyCol, ready);
		int color = Hud.argb(mixed, c.crossAlpha / 100.0);
		int shadow = Hud.argb(0x000000, 0.55 * c.crossAlpha / 100.0);

		int cx = mc.getWindow().getScaledWidth() / 2;
		int cy = mc.getWindow().getScaledHeight() / 2;
		int size = (int) c.crossSize;
		int th = Math.max(1, (int) c.crossThick);

		// Dinamik boşluk: hareket, koşu ve havadayken açılır
		double want = 0.0;
		if (c.crossDynamic) {
			double sp = Math.sqrt(mc.player.getVelocity().x * mc.player.getVelocity().x
				+ mc.player.getVelocity().z * mc.player.getVelocity().z);
			want = Math.min(9.0, sp * 34.0 + (mc.player.isOnGround() ? 0.0 : 3.0) + (mc.player.isSprinting() ? 1.5 : 0.0));
		}
		dyn += (want - dyn) * (1.0 - Math.exp(-dt / 90.0));
		int gap = (int) Math.round(c.crossGap + dyn);

		int x0 = cx - th / 2;
		int x1 = x0 + th;
		int y0 = cy - th / 2;
		int y1 = y0 + th;
		int style = Math.max(0, Math.min(STYLES.length - 1, c.crossStyle));
		int extent = gap + size; // merkezden en uzak nokta

		if (style == 0) {
			int[][] arms = {
				{x0, y0 - gap - size, x1, y0 - gap},
				{x0, y1 + gap, x1, y1 + gap + size},
				{x0 - gap - size, y0, x0 - gap, y1},
				{x1 + gap, y0, x1 + gap + size, y1}
			};
			if (c.crossShadow) {
				for (int[] a : arms) {
					ctx.fill(a[0] - 1, a[1] - 1, a[2] + 1, a[3] + 1, shadow);
				}
			}
			for (int[] a : arms) {
				ctx.fill(a[0], a[1], a[2], a[3], color);
			}
		} else if (style == 1) {
			int d = th + 2;
			int dx0 = cx - d / 2;
			int dy0 = cy - d / 2;
			if (c.crossShadow) {
				ctx.fill(dx0 - 1, dy0 - 1, dx0 + d + 1, dy0 + d + 1, shadow);
			}
			ctx.fill(dx0, dy0, dx0 + d, dy0 + d, color);
		} else if (style == 2) {
			int h = Math.max(3, extent / 2 + 1);
			int[][] edges = {
				{cx - h, cy - h, cx + h + 1, cy - h + th},
				{cx - h, cy + h + 1 - th, cx + h + 1, cy + h + 1},
				{cx - h, cy - h, cx - h + th, cy + h + 1},
				{cx + h + 1 - th, cy - h, cx + h + 1, cy + h + 1}
			};
			if (c.crossShadow) {
				for (int[] e : edges) {
					ctx.fill(e[0] - 1, e[1] - 1, e[2] + 1, e[3] + 1, shadow);
				}
			}
			for (int[] e : edges) {
				ctx.fill(e[0], e[1], e[2], e[3], color);
			}
		} else {
			double rad = Math.max(3.0, extent / 2.0 + 1.0);
			int steps = (int) Math.max(24, rad * 9);
			if (c.crossShadow) {
				for (int i = 0; i < steps; i++) {
					double ang = i * 2.0 * Math.PI / steps;
					int px = cx + (int) Math.round(Math.cos(ang) * rad);
					int py = cy + (int) Math.round(Math.sin(ang) * rad);
					ctx.fill(px - 1, py - 1, px + th + 1, py + th + 1, shadow);
				}
			}
			for (int i = 0; i < steps; i++) {
				double ang = i * 2.0 * Math.PI / steps;
				int px = cx + (int) Math.round(Math.cos(ang) * rad);
				int py = cy + (int) Math.round(Math.sin(ang) * rad);
				ctx.fill(px, py, px + th, py + th, color);
			}
		}

		if (c.crossDot && style != 1) {
			if (c.crossShadow) {
				ctx.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, shadow);
			}
			ctx.fill(x0, y0, x1, y1, color);
		}

		// Vuruş işaretçisi (X): vurunca kısa süre belirir ve söner
		long left = markUntil - System.currentTimeMillis();
		if (c.crossHitMarker && left > 0) {
			double fade = Math.min(1.0, left / 260.0);
			int mark = Hud.argb(mix(0xFFFFFF, hitCol, 0.5), fade);
			int off = Math.max(extent, 4) + 3 + (int) Math.round((1.0 - fade) * 3.0);
			for (int i = 0; i < 4; i++) {
				for (int sx = -1; sx <= 1; sx += 2) {
					for (int sy = -1; sy <= 1; sy += 2) {
						int px = cx + sx * (off + i);
						int py = cy + sy * (off + i);
						ctx.fill(px, py, px + 1, py + 1, mark);
					}
				}
			}
		}

		// Saldırı bekleme çubuğu: crosshair'in altında, hazır olunca yeşile döner
		if (c.crossCooldown) {
			float prog = mc.player.getAttackCooldownProgress(0.0f);
			if (prog < 0.999f || c.crossCooldownAlways) {
				int bw = 22;
				int bx = cx - bw / 2;
				int by = cy + Math.max(extent, 4) + 7;
				ctx.fill(bx - 1, by - 1, bx + bw + 1, by + 3, Hud.argb(0x000000, 0.5 * c.crossAlpha / 100.0));
				int fw = Math.round(bw * Math.max(0f, Math.min(1f, prog)));
				int bar = mix(0xFF8C1A, 0x55FF77, Math.max(0.0, (prog - 0.75) * 4.0));
				ctx.fill(bx, by, bx + fw, by + 2, Hud.argb(bar, c.crossAlpha / 100.0));
			}
		}
	}
}
