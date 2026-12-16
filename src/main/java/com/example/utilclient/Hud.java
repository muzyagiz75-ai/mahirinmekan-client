package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Ekrandaki tüm HUD modülleri: bilgi paneli, CPS, keystrokes, zırh durumu. */
public final class Hud {
	/** Tema (vurgu) rengi; Config.accentColor ile değiştirilir. */
	public static int ACCENT = 0xFF8C1A;

	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	private static long lastNanos;
	private static double dt = 16.0;
	private static double shownFps = -1;

	private static final Anim infoA = new Anim();
	private static final Anim cpsA = new Anim();
	private static final Anim keysA = new Anim();
	private static final Anim armorA = new Anim();
	private static final Anim reachA = new Anim();
	private static final Anim mouseA = new Anim();
	private static final Anim[] keyAnim = new Anim[7];

	static {
		for (int i = 0; i < keyAnim.length; i++) {
			keyAnim[i] = new Anim();
		}
	}

	private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
	private static final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
	private static boolean lastLeft;
	private static boolean lastRight;

	private Hud() {
	}

	/** Üstel yumuşatma ile hedefe giden animasyon değeri. */
	private static final class Anim {
		double v;

		double to(double target, double dtMs, double tauMs) {
			v += (target - v) * (1.0 - Math.exp(-dtMs / tauMs));
			return v;
		}
	}

	public static void render(DrawContext ctx, MinecraftClient mc) {
		long now = System.nanoTime();
		dt = lastNanos == 0 ? 16.0 : Math.min(100.0, (now - lastNanos) / 1_000_000.0);
		lastNanos = now;

		sampleClicks(mc);
		Pvp.sample(mc);
		if (mc.player == null) {
			return;
		}

		Config c = Config.get();
		boolean show = !mc.options.hudHidden;
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		TextRenderer tr = mc.textRenderer;

		group(ctx, "info", sw, sh, (w, h) -> info(ctx, mc, tr, c, show, w, h));
		group(ctx, "cps", sw, sh, (w, h) -> cps(ctx, tr, c, show, w, h));
		group(ctx, "reach", sw, sh, (w, h) -> reach(ctx, tr, c, show, w, h));
		group(ctx, "mouse", sw, sh, (w, h) -> mousestrokes(ctx, mc, c, show, w, h));
		for (MiniHud.Def d : MiniHud.DEFS) {
			group(ctx, d.gid(), sw, sh, (w, h) -> MiniHud.draw(ctx, mc, tr, c, d, show, w, h));
		}
		group(ctx, "keys", sw, sh, (w, h) -> keystrokes(ctx, mc, tr, c, show, w, h));
		group(ctx, "armor", sw, sh, (w, h) -> armor(ctx, mc, tr, c, show, w, h));
		group(ctx, "pvp", sw, sh, (w, h) -> Pvp.render(ctx, mc, tr, c, show, w, h));
		group(ctx, "voice", sw, sh, (w, h) -> VoiceHud.render(ctx, mc, tr, c, show, w, h));
		group(ctx, "smp", sw, sh, (w, h) -> Smp.render(ctx, mc, tr, c, show, w, h));
		LowHealth.render(ctx, mc, sw, sh, show);
		DamageTint.render(ctx, mc, sw, sh, show);
		if (mc.currentScreen == null) {
			Economy.drawNotice(ctx, mc);
			if (show) {
				Culling.drawNames(ctx, mc);
			}
		}
	}

	/** O an çizilen HUD grubunun saydamlığı (0-1); argb() alfayı bununla çarpar. */
	private static double opacity = 1.0;

	private interface Draw {
		void run(int sw, int sh);
	}

	/** Bir HUD grubunu kendi boyut ve saydamlığıyla çizer: ekran yüzdesine göre konum korunur. */
	private static void group(DrawContext ctx, String g, int sw, int sh, Draw d) {
		Config c = Config.get();
		double s = c.scaleOf(g);
		boolean scaled = Math.abs(s - 1.0) > 0.001;
		if (scaled) {
			ctx.getMatrices().pushMatrix();
			ctx.getMatrices().scale((float) s, (float) s);
		}
		opacity = c.opacityOf(g) / 100.0;
		try {
			d.run(scaled ? (int) Math.round(sw / s) : sw, scaled ? (int) Math.round(sh / s) : sh);
		} finally {
			opacity = 1.0;
			if (scaled) {
				ctx.getMatrices().popMatrix();
			}
		}
	}

	// ---------------------------------------------------------------- yardımcılar

	static int argb(int rgb, double alpha) {
		int a = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha * opacity)) * 255.0);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** Yüzde konumu (0-100) piksel konumuna çevirir. */
	static int place(double pct, int screen, int size) {
		return Math.max(0, (int) Math.round((screen - size) * pct / 100.0));
	}

	static void panel(DrawContext ctx, int x, int y, int w, int h, double a, boolean bg) {
		if (bg) {
			round(ctx, x, y, w, h, argb(0x000000, Config.get().hudBgAlpha / 100.0 * a), 4, true, true);
		}
	}

	/** Yuvarlak köşeli dolu dikdörtgen. left/right: o taraftaki köşeler yuvarlak olsun mu (satırlar üst üste binmez). */
	static void round(DrawContext ctx, int x, int y, int w, int h, int argb, int r, boolean left, boolean right) {
		if (w <= 0 || h <= 0 || (argb >>> 24) == 0) {
			return;
		}
		r = Math.min(r, Math.min(w, h) / 2);
		if (r <= 1) {
			ctx.fill(x, y, x + w, y + h, argb);
			return;
		}
		int a0 = argb >>> 24;
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			double insetF = r - Math.sqrt(r * (double) r - dy * dy);
			int f = (int) Math.floor(insetF);
			double cov = 1.0 - (insetF - f); // f. pikselin kapsama oranı
			boolean full = cov > 0.96;
			int solid = full ? f : f + 1;
			int edge = full ? 0 : (int) Math.round(a0 * cov);
			int edgeCol = (edge << 24) | (argb & 0xFFFFFF);
			int l = left ? solid : 0;
			int rt = right ? solid : 0;
			int ey1 = y + i, ey2 = y + h - 1 - i;
			ctx.fill(x + l, ey1, x + w - rt, ey1 + 1, argb);
			ctx.fill(x + l, ey2, x + w - rt, ey2 + 1, argb);
			if (edge > 4) {
				if (left) {
					ctx.fill(x + f, ey1, x + f + 1, ey1 + 1, edgeCol);
					ctx.fill(x + f, ey2, x + f + 1, ey2 + 1, edgeCol);
				}
				if (right) {
					ctx.fill(x + w - f - 1, ey1, x + w - f, ey1 + 1, edgeCol);
					ctx.fill(x + w - f - 1, ey2, x + w - f, ey2 + 1, edgeCol);
				}
			}
		}
		ctx.fill(x, y + r, x + w, y + h - r, argb);
	}

	static void round(DrawContext ctx, int x, int y, int w, int h, int argb, int r) {
		round(ctx, x, y, w, h, argb, r, true, true);
	}

	private static void sampleClicks(MinecraftClient mc) {
		boolean l = mc.options.attackKey.isPressed();
		boolean r = mc.options.useKey.isPressed();
		long ms = System.currentTimeMillis();
		if (l && !lastLeft) {
			leftClicks.addLast(ms);
		}
		if (r && !lastRight) {
			rightClicks.addLast(ms);
		}
		lastLeft = l;
		lastRight = r;
		trim(leftClicks, ms);
		trim(rightClicks, ms);
	}

	private static void trim(ArrayDeque<Long> q, long nowMs) {
		while (!q.isEmpty() && nowMs - q.peekFirst() > 1000L) {
			q.pollFirst();
		}
	}

	private static int ping(MinecraftClient mc) {
		if (mc.getNetworkHandler() == null || mc.player == null) {
			return -1;
		}
		PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
		return e == null ? -1 : e.getLatency();
	}

	// ---------------------------------------------------------------- bilgi paneli

	private static double shownSpeed;
	private static double prevX;
	private static double prevZ;
	private static long prevNs;

	private static void info(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
							 boolean show, int sw, int sh) {
		int fps = mc.getCurrentFps();
		if (shownFps < 0) {
			shownFps = fps;
		}
		shownFps += (fps - shownFps) * (1.0 - Math.exp(-dt / 250.0));

		List<String> lines = new ArrayList<>();
		if (c.hudFps) {
			lines.add("FPS: " + Math.round(shownFps) + (c.boostEnabled ? "  [BOOST]" : ""));
		}
		if (c.hudCoords) {
			lines.add(String.format("XYZ: %.1f / %.1f / %.1f",
				mc.player.getX(), mc.player.getY(), mc.player.getZ()));
		}
		if (c.hudDirection) {
			String f = switch (mc.player.getHorizontalFacing()) {
				case NORTH -> "Kuzey (-Z)";
				case SOUTH -> "Güney (+Z)";
				case EAST -> "Doğu (+X)";
				case WEST -> "Batı (-X)";
				default -> "?";
			};
			lines.add("Yön: " + f);
		}
		if (c.hudPing) {
			int p = ping(mc);
			lines.add("Ping: " + (p < 0 ? "-" : p + " ms"));
		}
		if (c.hudSpeed) {
			long nowNs = System.nanoTime();
			double px = mc.player.getX();
			double pz = mc.player.getZ();
			if (prevNs != 0 && nowNs > prevNs) {
				double secs = (nowNs - prevNs) / 1.0e9;
				double v = Math.sqrt((px - prevX) * (px - prevX) + (pz - prevZ) * (pz - prevZ)) / secs;
				if (v < 200.0) {
					shownSpeed += (v - shownSpeed) * (1.0 - Math.exp(-dt / 250.0));
				}
			}
			prevNs = nowNs;
			prevX = px;
			prevZ = pz;
			lines.add(String.format("Hız: %.1f b/s", shownSpeed));
		}
		if (c.hudMemory) {
			Runtime rt = Runtime.getRuntime();
			long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
			lines.add("RAM: " + used + " / " + (rt.maxMemory() / 1048576L) + " MB");
		}
		if (c.hudClock) {
			lines.add("Saat: " + LocalTime.now().format(CLOCK));
		}

		double a = infoA.to(c.hudEnabled && show && !lines.isEmpty() ? 1.0 : 0.0, dt, 90.0);
		if (a < 0.05 || lines.isEmpty()) {
			return;
		}

		int pad = 4;
		int lh = 10;
		int tw = 0;
		for (String s : lines) {
			tw = Math.max(tw, tr.getWidth(s));
		}
		int w = tw + pad * 2 + 2;
		int h = lines.size() * lh + pad * 2 - 2;
		HudLayout.seen("info", w, h);
		int x = place(c.hudX, sw, w) - (int) Math.round((1.0 - a) * 14.0);
		int y = place(c.hudY, sh, h);

		panel(ctx, x, y, w, h, a, c.hudBackground);
		int ty = y + pad;
		for (String s : lines) {
			ctx.drawTextWithShadow(tr, s, x + pad + 2, ty, argb(0xFFFFFF, a));
			ty += lh;
		}
	}

	// ---------------------------------------------------------------- CPS

	private static void cps(DrawContext ctx, TextRenderer tr, Config c, boolean show, int sw, int sh) {
		double a = cpsA.to(c.cpsEnabled && show ? 1.0 : 0.0, dt, 90.0);
		if (a < 0.05) {
			return;
		}
		String s = "CPS: " + leftClicks.size() + " | " + rightClicks.size();
		int pad = 4;
		int w = tr.getWidth(s) + pad * 2 + 2;
		int h = 8 + pad * 2 - 1;
		HudLayout.seen("cps", w, h);
		int x = place(c.cpsX, sw, w) - (int) Math.round((1.0 - a) * 14.0);
		int y = place(c.cpsY, sh, h);
		panel(ctx, x, y, w, h, a, true);
		ctx.drawTextWithShadow(tr, s, x + pad + 2, y + pad, argb(0xFFFFFF, a));
	}

	// ---------------------------------------------------------------- reach göstergesi

	private static void reach(DrawContext ctx, TextRenderer tr, Config c, boolean show, int sw, int sh) {
		boolean recent = Pvp.lastReach >= 0 && System.currentTimeMillis() - Pvp.lastReachMs < 4000L;
		double a = reachA.to(c.reachEnabled && show && (recent || (net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof HudEditorScreen)) ? 1.0 : 0.0, dt, 120.0);
		if (a < 0.05) {
			return;
		}
		String s = String.format("Reach: %.2f", Pvp.lastReach < 0 ? 3.0 : Pvp.lastReach);
		int pad = 4;
		int w = tr.getWidth(s) + pad * 2 + 2;
		int h = 8 + pad * 2 - 1;
		HudLayout.seen("reach", w, h);
		int x = place(c.reachX, sw, w) - (int) Math.round((1.0 - a) * 14.0);
		int y = place(c.reachY, sh, h);
		panel(ctx, x, y, w, h, a, true);
		double r = Pvp.lastReach;
		int col = r < 0 ? 0xFFFFFF : (r > 3.0 ? 0xFF8855 : 0x55FF55);
		ctx.drawTextWithShadow(tr, s, x + pad + 2, y + pad, argb(col, a));
	}

	// ---------------------------------------------------------------- mousestrokes

	private static float prevYaw;
	private static float prevPitch;
	private static double mdx;
	private static double mdy;

	private static void mousestrokes(DrawContext ctx, MinecraftClient mc, Config c, boolean show, int sw, int sh) {
		float yaw = mc.player.getYaw();
		float pitch = mc.player.getPitch();
		double dyaw = yaw - prevYaw;
		if (dyaw > 180) {
			dyaw -= 360;
		} else if (dyaw < -180) {
			dyaw += 360;
		}
		double dpitch = pitch - prevPitch;
		prevYaw = yaw;
		prevPitch = pitch;
		mdx += (Math.max(-12, Math.min(12, dyaw)) - mdx) * (1.0 - Math.exp(-dt / 90.0));
		mdy += (Math.max(-12, Math.min(12, dpitch)) - mdy) * (1.0 - Math.exp(-dt / 90.0));

		double a = mouseA.to(c.mouseEnabled && show ? 1.0 : 0.0, dt, 90.0);
		if (a < 0.05) {
			return;
		}
		int size = 40;
		HudLayout.seen("mouse", size, size);
		int x = place(c.mouseX, sw, size) - (int) Math.round((1.0 - a) * 14.0);
		int y = place(c.mouseY, sh, size);
		panel(ctx, x, y, size, size, a, true);
		int cx = x + size / 2;
		int cy = y + size / 2;
		ctx.fill(cx - 1, y + 4, cx, y + size - 4, argb(0xFFFFFF, 0.12 * a));
		ctx.fill(x + 4, cy - 1, x + size - 4, cy, argb(0xFFFFFF, 0.12 * a));
		int dx = (int) Math.round(mdx / 12.0 * (size / 2 - 6));
		int dy = (int) Math.round(mdy / 12.0 * (size / 2 - 6));
		round(ctx, cx + dx - 2, cy + dy - 2, 4, 4, argb(ACCENT, a), 2);
	}

	// ---------------------------------------------------------------- keystrokes

	private static void keystrokes(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
								   boolean show, int sw, int sh) {
		double a = keysA.to(c.keysEnabled && show ? 1.0 : 0.0, dt, 90.0);
		if (a < 0.05) {
			return;
		}
		int bs = 22;
		int gap = 2;
		int w = bs * 3 + gap * 2;
		int h = bs * 2 + gap;
		int mouseH = 18;
		int spaceH = 14;
		if (c.keysMouse) {
			h += gap + mouseH;
		}
		if (c.keysSpace) {
			h += gap + spaceH;
		}
		HudLayout.seen("keys", w, h);
		int x = place(c.keysX, sw, w) - (int) Math.round((1.0 - a) * 14.0);
		int y = place(c.keysY, sh, h);

		var o = mc.options;
		key(ctx, tr, keyAnim[0], o.forwardKey.isPressed(), x + bs + gap, y, bs, bs, "W", a);
		int y2 = y + bs + gap;
		key(ctx, tr, keyAnim[1], o.leftKey.isPressed(), x, y2, bs, bs, "A", a);
		key(ctx, tr, keyAnim[2], o.backKey.isPressed(), x + bs + gap, y2, bs, bs, "S", a);
		key(ctx, tr, keyAnim[3], o.rightKey.isPressed(), x + (bs + gap) * 2, y2, bs, bs, "D", a);

		int cy = y2 + bs + gap;
		if (c.keysMouse) {
			int mw = (w - gap) / 2;
			String l = c.keysCps ? "LMB " + leftClicks.size() : "LMB";
			String r = c.keysCps ? "RMB " + rightClicks.size() : "RMB";
			key(ctx, tr, keyAnim[4], o.attackKey.isPressed(), x, cy, mw, mouseH, l, a);
			key(ctx, tr, keyAnim[5], o.useKey.isPressed(), x + mw + gap, cy, w - mw - gap, mouseH, r, a);
			cy += mouseH + gap;
		}
		if (c.keysSpace) {
			key(ctx, tr, keyAnim[6], o.jumpKey.isPressed(), x, cy, w, spaceH, "SPACE", a);
		}
	}

	private static void key(DrawContext ctx, TextRenderer tr, Anim an, boolean pressed,
							int x, int y, int w, int h, String label, double alpha) {
		double t = an.to(pressed ? 1.0 : 0.0, dt, 55.0);
		round(ctx, x, y, w, h, argb(0x000000, Config.get().hudBgAlpha / 100.0 * alpha), 3);
		if (t > 0.02) {
			round(ctx, x, y, w, h, argb(ACCENT, 0.9 * t * alpha), 3);
		}
		ctx.drawTextWithShadow(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2,
			argb(0xFFFFFF, alpha));
	}

	// ---------------------------------------------------------------- zırh durumu

	private static void armor(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
							  boolean show, int sw, int sh) {
		EquipmentSlot[] slots = c.armorMainHand
			? new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET, EquipmentSlot.MAINHAND}
			: new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET};

		List<ItemStack> stacks = new ArrayList<>();
		List<String> texts = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		int tw = 0;
		for (EquipmentSlot slot : slots) {
			ItemStack st = mc.player.getEquippedStack(slot);
			if (st.isEmpty()) {
				continue;
			}
			String t = "";
			int color = 0xFFFFFF;
			if (c.armorDurability && st.isDamageable()) {
				int max = st.getMaxDamage();
				int left = max - st.getDamage();
				t = c.armorPercent ? Math.round(100.0 * left / Math.max(1, max)) + "%" : String.valueOf(left);
				float f = max <= 0 ? 1f : left / (float) max;
				color = f > 0.6f ? 0x55FF55 : (f > 0.3f ? 0xFFFF55 : 0xFF5555);
			} else if (st.getCount() > 1) {
				t = "x" + st.getCount();
			}
			stacks.add(st);
			texts.add(t);
			colors.add(color);
			tw = Math.max(tw, tr.getWidth(t));
		}

		double a = armorA.to(c.armorEnabled && show && !stacks.isEmpty() ? 1.0 : 0.0, dt, 90.0);
		if (a < 0.05 || stacks.isEmpty()) {
			return;
		}

		int rowH = 18;
		int w = 20 + tw + 4;
		int h = stacks.size() * rowH;
		HudLayout.seen("armor", w, h);
		int x = place(c.armorX, sw, w) + (int) Math.round((1.0 - a) * 14.0);
		int y = place(c.armorY, sh, h);

		for (int i = 0; i < stacks.size(); i++) {
			int ry = y + i * rowH;
			if (a > 0.6) {
				ctx.drawItem(stacks.get(i), x, ry);
			}
			ctx.drawTextWithShadow(tr, texts.get(i), x + 20, ry + 5, argb(colors.get(i), a));
		}
	}
}
