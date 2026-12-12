package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;
import org.joml.Vector4f;

/**
 * Sky Changer: gökyüzü (zirve), ufuk/sis ve gün batımı ışıması renklerini hazır havalarla veya kendi rengine göre değiştirir.
 * Orijinal rengi hedef rengin "referans gündüz rengine" oranıyla çarpar; böylece gece/yağmurda doğal olarak kararır.
 */
public final class SkyChanger {
	public static final String[] NAMES = {
		"Parlak Mavi", "Gün Batımı", "Mor Gece", "Pembe Rüya", "Okyanus", "Kasvetli Gri", "Kendi Rengim",
		"Altın Saat", "Cennet", "Kızıl Gün Batımı", "Aurora", "Buz Mavisi", "Lav", "Neon Mor", "Nane", "Şeker",
		"Gece Mavisi", "Çöl", "Orman Sisi", "Vaporwave", "Ay Işığı", "Kan Kırmızısı", "Zümrüt", "Alaska"
	};
	/** "Kendi Rengim" sırası: Config'teki özel renkler kullanılır. */
	public static final int CUSTOM = 6;
	// Her hava: {zirve, ufuk, gün batımı ışıması} RGB
	private static final int[][][] PRESETS = {
		{{35, 115, 255}, {150, 205, 255}, {255, 200, 130}},
		{{90, 70, 160}, {255, 150, 90}, {255, 120, 60}},
		{{110, 60, 190}, {190, 120, 230}, {200, 110, 255}},
		{{255, 140, 200}, {255, 205, 225}, {255, 160, 190}},
		{{0, 140, 170}, {110, 225, 215}, {120, 255, 220}},
		{{105, 110, 120}, {160, 165, 172}, {190, 190, 190}},
		{{0, 0, 0}, {0, 0, 0}, {0, 0, 0}}, // 6 = Kendi Rengim (yer tutucu)
		{{70, 100, 190}, {255, 190, 90}, {255, 170, 60}},
		{{90, 170, 255}, {255, 240, 200}, {255, 230, 170}},
		{{60, 30, 90}, {255, 80, 50}, {255, 70, 40}},
		{{10, 40, 70}, {40, 200, 150}, {90, 255, 170}},
		{{120, 200, 255}, {220, 245, 255}, {200, 240, 255}},
		{{90, 20, 10}, {255, 110, 20}, {255, 90, 20}},
		{{70, 10, 150}, {255, 50, 200}, {255, 80, 220}},
		{{80, 200, 170}, {200, 255, 230}, {170, 255, 210}},
		{{150, 170, 255}, {255, 180, 230}, {255, 190, 220}},
		{{10, 20, 70}, {40, 70, 150}, {80, 110, 220}},
		{{70, 150, 230}, {255, 215, 150}, {255, 190, 110}},
		{{90, 130, 110}, {190, 215, 190}, {200, 230, 190}},
		{{40, 20, 120}, {255, 110, 200}, {90, 230, 255}},
		{{30, 40, 90}, {120, 140, 200}, {170, 190, 240}},
		{{70, 0, 10}, {200, 20, 30}, {255, 40, 40}},
		{{10, 120, 80}, {110, 230, 170}, {120, 255, 190}},
		{{60, 110, 160}, {200, 225, 240}, {210, 235, 255}}
	};
	// Bulut tonu (çarpan): hava ile uyumlu, gerçekçi renkler
	private static final int[][] CLOUDS = {
		{255, 255, 255}, {255, 190, 150}, {205, 175, 240}, {255, 215, 235}, {225, 255, 250}, {150, 155, 162},
		{255, 255, 255}, // 6 = Kendi Rengim (yer tutucu)
		{255, 225, 170}, {255, 250, 235}, {255, 140, 110}, {160, 240, 210}, {235, 250, 255}, {200, 90, 50},
		{255, 150, 235}, {225, 255, 245}, {255, 215, 240}, {120, 140, 200}, {255, 235, 200}, {200, 215, 205},
		{255, 170, 235}, {150, 165, 215}, {170, 50, 60}, {200, 255, 225}, {225, 238, 248}
	};
	private static final double[][] cur = new double[4][3];
	private static boolean curInit;
	private static long lastNs;

	/** Vanilla gündüz referansları (oyunun varsayılan gökyüzü / ufuk rengi). */
	private static final int[] REF_ZENITH = {120, 167, 255};
	private static final int[] REF_HORIZON = {192, 216, 255};

	private SkyChanger() {
	}

	public static String presetName() {
		return NAMES[Math.max(0, Math.min(NAMES.length - 1, Config.get().skyPreset))];
	}

	/** Önizleme için bir havanın renkleri: {zirve, ufuk, ışıma, bulut} RGB. */
	public static int[][] preview(int idx) {
		Config c = Config.get();
		idx = Math.max(0, Math.min(NAMES.length - 1, idx));
		if (idx == CUSTOM) {
			return new int[][]{
				{(int) c.skyZR, (int) c.skyZG, (int) c.skyZB},
				{(int) c.skyHR, (int) c.skyHG, (int) c.skyHB},
				{(int) c.skyGR, (int) c.skyGG, (int) c.skyGB},
				{(int) (255 - (255 - c.skyHR) * 0.35), (int) (255 - (255 - c.skyHG) * 0.35), (int) (255 - (255 - c.skyHB) * 0.35)}
			};
		}
		return new int[][]{PRESETS[idx][0], PRESETS[idx][1], PRESETS[idx][2], CLOUDS[idx]};
	}

	public static void nextPreset() {
		Config c = Config.get();
		c.skyPreset = (c.skyPreset + 1) % NAMES.length;
		Config.markDirty();
	}

	/** Hava değişince renkler ani sıçramaz; hedefe yumuşakça kayar. */
	private static void update() {
		long now = System.nanoTime();
		double dt = lastNs == 0 ? 16.0 : Math.min(100.0, (now - lastNs) / 1_000_000.0);
		lastNs = now;
		double f = 1.0 - Math.exp(-dt / 450.0);
		for (int s = 0; s < 4; s++) {
			int[] t = target(s);
			for (int i = 0; i < 3; i++) {
				cur[s][i] = curInit ? cur[s][i] + (t[i] - cur[s][i]) * f : t[i];
			}
		}
		curInit = true;
	}

	private static int[] color(int slot) {
		if (!curInit) {
			update();
		}
		return new int[]{(int) Math.round(cur[slot][0]), (int) Math.round(cur[slot][1]), (int) Math.round(cur[slot][2])};
	}

	private static int[] target(int slot) {
		Config c = Config.get();
		if (slot == 3) {
			if (c.skyPreset == CUSTOM) {
				// Özel hava: bulut = ufuk renginin beyaza yakın hafif tonu
				return new int[]{(int) (255 - (255 - c.skyHR) * 0.35), (int) (255 - (255 - c.skyHG) * 0.35), (int) (255 - (255 - c.skyHB) * 0.35)};
			}
			return CLOUDS[c.skyPreset];
		}
		if (c.skyPreset == CUSTOM) {
			return switch (slot) {
				case 0 -> new int[]{(int) c.skyZR, (int) c.skyZG, (int) c.skyZB};
				case 1 -> new int[]{(int) c.skyHR, (int) c.skyHG, (int) c.skyHB};
				default -> new int[]{(int) c.skyGR, (int) c.skyGG, (int) c.skyGB};
			};
		}
		return PRESETS[c.skyPreset][slot];
	}

	private static boolean active() {
		if (!Config.get().skyEnabled) {
			return false;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		return mc.world != null && mc.world.getRegistryKey() == World.OVERWORLD;
	}

	private static double k() {
		return Math.max(0.0, Math.min(1.0, Config.get().skyStrength / 100.0));
	}

	private static double mixChannel(double orig, double tinted) {
		return orig + (tinted - orig) * k();
	}

	/** Gökyüzü zirve rengi (ARGB veya RGB): alfa korunur. */
	public static int zenith(int argb) {
		if (!active()) {
			return argb;
		}
		update();
		int[] t = color(0);
		int out = argb & 0xFF000000;
		for (int i = 0; i < 3; i++) {
			int shift = 16 - 8 * i;
			double orig = (argb >> shift) & 255;
			double tinted = Math.min(255.0, orig * t[i] / (double) REF_ZENITH[i]);
			out |= ((int) Math.round(Math.max(0.0, Math.min(255.0, mixChannel(orig, tinted))))) << shift;
		}
		return out;
	}

	/** Gün doğumu/batımı ışıması: renk doğrudan hedefe çekilir, alfa (görünürlük) korunur. */
	public static int glow(int argb) {
		if (!active()) {
			return argb;
		}
		int[] t = color(2);
		int out = argb & 0xFF000000;
		for (int i = 0; i < 3; i++) {
			int shift = 16 - 8 * i;
			double orig = (argb >> shift) & 255;
			out |= ((int) Math.round(Math.max(0.0, Math.min(255.0, mixChannel(orig, t[i]))))) << shift;
		}
		return out;
	}

	/** Ufuk/sis rengi; suda veya lavdayken değişmez. Değişmeyecekse null döner. */
	public static Vector4f horizon(Vector4f in) {
		if (in == null || !active()) {
			return null;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null && (mc.player.isSubmergedInWater() || mc.player.isInLava())) {
			return null;
		}
		int[] t = color(1);
		float[] o = {in.x, in.y, in.z};
		float[] n = new float[3];
		for (int i = 0; i < 3; i++) {
			double tinted = Math.min(1.0, o[i] * t[i] / (double) REF_HORIZON[i]);
			n[i] = (float) Math.max(0.0, Math.min(1.0, mixChannel(o[i], tinted)));
		}
		return new Vector4f(n[0], n[1], n[2], in.w);
	}

	/** Bulut rengi: orijinal (gece/yağmur karartması dahil) hava tonuyla çarpılır. */
	public static int cloud(int argb) {
		Config c = Config.get();
		if (!active() || !c.skyClouds) {
			return argb;
		}
		int[] t = color(3);
		int out = argb & 0xFF000000;
		for (int i = 0; i < 3; i++) {
			int shift = 16 - 8 * i;
			double orig = (argb >> shift) & 255;
			double tinted = Math.min(255.0, orig * t[i] / 255.0);
			out |= ((int) Math.round(Math.max(0.0, Math.min(255.0, mixChannel(orig, tinted))))) << shift;
		}
		return out;
	}

	/** Bulut yüksekliği; 0 = vanilla. Alçak bulutlar daha gerçekçi/yakın görünür. */
	public static float cloudHeight(float vanilla) {
		Config c = Config.get();
		if (!active() || c.skyCloudHeight <= 0.5) {
			return vanilla;
		}
		return (float) c.skyCloudHeight;
	}
}
