package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Voice Chat göstergesi: konuşan oyuncular (kafa + isim), ses seviyesi çubuğu, fısıltı işareti ve kendi mikrofonun.
 * Satırlar yumuşakça belirir/kaybolur, yer değiştirmez.
 */
public final class VoiceHud {
	private static final long HOLD_MS = 450L;
	private static final UUID SELF = new UUID(0L, 0L);

	/** Ses iş parçacığından yazılır, çizim iş parçacığından okunur. */
	private static final class Speaker {
		volatile long last;
		volatile float level;
		volatile boolean whisper;
	}

	/** Çizim iş parçacığına ait satır durumu. */
	private static final class Row {
		double alpha;
		double level;
		boolean active;
		boolean whisper;
		String name = "";
	}

	private static final Map<UUID, Speaker> LIVE = new ConcurrentHashMap<>();
	private static final Map<UUID, Row> ROWS = new LinkedHashMap<>();
	private static double panelAlpha;
	private static long lastNanos;

	private VoiceHud() {
	}

	private static float level(short[] a) {
		double sum = 0.0;
		for (short v : a) {
			double d = v / 32768.0;
			sum += d * d;
		}
		double rms = Math.sqrt(sum / a.length);
		return (float) Math.min(1.0, Math.sqrt(rms) * 2.2);
	}

	private static void put(UUID id, short[] audio, boolean whisper) {
		Speaker s = LIVE.computeIfAbsent(id, k -> new Speaker());
		if (audio != null && audio.length > 0) {
			s.level = level(audio);
			s.whisper = whisper;
			s.last = System.currentTimeMillis();
		} else {
			s.last = 0L; // iletim bitti
		}
	}

	/** Ses eklentisinden (ses iş parçacığı) çağrılır. */
	public static void heard(UUID id, short[] audio, boolean whisper) {
		if (id != null) {
			put(id, audio, whisper);
		}
	}

	public static void selfSpoke(short[] audio, boolean whisper) {
		put(SELF, audio, whisper);
	}

	private static int rgb(double r, double g, double b) {
		return ((int) r << 16) | ((int) g << 8) | (int) b;
	}

	private static String nameOf(MinecraftClient mc, UUID id) {
		if (id.equals(SELF)) {
			return Lang.t("Sen");
		}
		PlayerEntity p = mc.world.getPlayerByUuid(id);
		if (p != null) {
			return p.getName().getString();
		}
		PlayerListEntry e = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(id);
		if (e != null) {
			try {
				Object prof = e.getProfile();
				for (String m : new String[]{"name", "getName"}) {
					try {
						Object n = prof.getClass().getMethod(m).invoke(prof);
						if (n instanceof String s && !s.isEmpty()) {
							return s;
						}
					} catch (NoSuchMethodException ignored) {
					}
				}
			} catch (Throwable ignored) {
			}
		}
		return Lang.t("Oyuncu");
	}

	private static void mic(DrawContext ctx, int x, int y, int color, double a) {
		int col = Hud.argb(color, a);
		ctx.fill(x + 2, y, x + 5, y + 5, col);
		ctx.fill(x, y + 3, x + 1, y + 6, col);
		ctx.fill(x + 6, y + 3, x + 7, y + 6, col);
		ctx.fill(x, y + 6, x + 7, y + 7, col);
		ctx.fill(x + 3, y + 7, x + 4, y + 9, col);
	}

	private static void ring(DrawContext ctx, int x, int y, int s, int color, double a) {
		int col = Hud.argb(color, a);
		ctx.fill(x - 1, y - 1, x + s + 1, y, col);
		ctx.fill(x - 1, y + s, x + s + 1, y + s + 1, col);
		ctx.fill(x - 1, y, x, y + s, col);
		ctx.fill(x + s, y, x + s + 1, y + s, col);
	}

	public static void render(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
							  boolean show, int sw, int sh) {
		long nano = System.nanoTime();
		double dt = lastNanos == 0 ? 16.0 : Math.min(100.0, (nano - lastNanos) / 1_000_000.0);
		lastNanos = nano;
		if (mc.world == null) {
			ROWS.clear();
			return;
		}

		long ms = System.currentTimeMillis();
		int max = (int) Math.max(2, Math.min(10, c.voiceMax));
		boolean on = c.voiceEnabled && show;

		// Ses iş parçacığındaki durumu satırlara aktar
		for (Row r : ROWS.values()) {
			r.active = false;
		}
		for (Map.Entry<UUID, Speaker> e : LIVE.entrySet()) {
			Speaker sp = e.getValue();
			boolean live = ms - sp.last < HOLD_MS;
			if (!live) {
				if (ms - sp.last > 5000L) {
					LIVE.remove(e.getKey());
				}
				continue;
			}
			if (e.getKey().equals(SELF) && !c.voiceSelf) {
				continue;
			}
			Row r = ROWS.get(e.getKey());
			if (r == null) {
				if (ROWS.size() >= max) {
					continue;
				}
				r = new Row();
				r.name = nameOf(mc, e.getKey());
				ROWS.put(e.getKey(), r);
			}
			r.active = true;
			r.whisper = sp.whisper;
			double target = sp.level;
			r.level += (target - r.level) * (1.0 - Math.exp(-dt / (target > r.level ? 40.0 : 140.0)));
		}

		double maxAlpha = 0.0;
		var it = ROWS.entrySet().iterator();
		while (it.hasNext()) {
			var en = it.next();
			Row r = en.getValue();
			double target = r.active && on ? 1.0 : 0.0;
			r.alpha += (target - r.alpha) * (1.0 - Math.exp(-dt / (target > r.alpha ? 80.0 : 160.0)));
			if (!r.active) {
				r.level += (0.0 - r.level) * (1.0 - Math.exp(-dt / 120.0));
			}
			if (target == 0.0 && r.alpha < 0.02) {
				it.remove();
				continue;
			}
			if ("Oyuncu".equals(r.name) || Lang.t("Oyuncu").equals(r.name)) {
				r.name = nameOf(mc, en.getKey());
			}
			maxAlpha = Math.max(maxAlpha, r.alpha);
		}
		panelAlpha += (maxAlpha - panelAlpha) * (1.0 - Math.exp(-dt / 60.0));
		if (ROWS.isEmpty() || panelAlpha < 0.04) {
			return;
		}

		boolean heads = c.voiceHeads;
		boolean meter = c.voiceMeter;
		int pad = 4;
		int rowH = 12;
		int head = 9;
		int meterW = 14;
		int tw = 0;
		double hsum = 0.0;
		for (Row r : ROWS.values()) {
			tw = Math.max(tw, tr.getWidth(r.name));
			hsum += rowH * r.alpha;
		}
		int w = pad * 2 + head + 3 + tw + (meter ? 6 + meterW : 0);
		int h = (int) Math.round(hsum) + pad * 2 - 2;
		HudLayout.seen("voice", w, h);
		int x = Hud.place(c.voiceX, sw, w);
		int y = Hud.place(c.voiceY, sh, h) + (int) Math.round((1.0 - panelAlpha) * 8.0);

		Hud.panel(ctx, x, y, w, h, panelAlpha, true);

		int speakerColor = rgb(c.voiceR, c.voiceG, c.voiceB);
		int selfColor = rgb(c.voiceSelfR, c.voiceSelfG, c.voiceSelfB);
		double pulse = 0.80 + 0.20 * Math.sin(ms / 110.0);
		double cy = y + pad;
		for (Map.Entry<UUID, Row> en : ROWS.entrySet()) {
			Row r = en.getValue();
			double a = r.alpha;
			int ry = (int) Math.round(cy);
			cy += rowH * a;
			if (a < 0.05) {
				continue;
			}
			boolean self = en.getKey().equals(SELF);
			int col = self ? selfColor : speakerColor;
			int hx = x + pad;

			PlayerListEntry entry = null;
			if (heads && mc.getNetworkHandler() != null) {
				UUID id = self && mc.player != null ? mc.player.getUuid() : en.getKey();
				entry = mc.getNetworkHandler().getPlayerListEntry(id);
			}
			if (entry != null && a > 0.5) {
				PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), hx, ry, head);
				ring(ctx, hx, ry, head, col, a * (r.active ? pulse : 0.4));
			} else if (entry == null) {
				mic(ctx, hx + 1, ry, col, a * pulse);
			}

			String label = r.whisper ? "§o" + r.name : r.name;
			ctx.drawTextWithShadow(tr, label, hx + head + 3, ry + 1, Hud.argb(r.whisper ? 0xB7C0D8 : 0xFFFFFF, a));

			if (meter) {
				int mx = x + w - pad - meterW;
				for (int b = 0; b < 5; b++) {
					int bh = 2 + b * 2;
					boolean lit = r.level > (b + 0.4) / 5.0;
					int bx = mx + b * 3;
					int by = ry + head - bh;
					ctx.fill(bx, by, bx + 2, ry + head, Hud.argb(lit ? col : 0x3A4258, a * (lit ? 1.0 : 0.55)));
				}
			}
		}
	}
}
