package com.example.utilclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.text.Text;

import java.util.HashMap;
import java.util.Map;

/**
 * FPS Boost: üç seviyeli (Dengeli / Yüksek / Maksimum / Patates / PC) toplu optimizasyon + isteğe bağlı otomatik görüş mesafesi.
 * Seçenekleri sadece DÜŞÜRÜR (senin ayarından yüksek yapmaz), kapatınca hepsini eski haline getirir.
 * Kendi modülü açık olan ayarlara (FPS Sınırı, Mesafe, Parçacık &amp; Hava, Sade Grafik, Rendering) dokunmaz.
 * Shader paketi açıkken shader'ın çizdiği yaprak/şeffaflık ayarlarına dokunmaz.
 */
public final class FpsBoost {
	public static final String[] LEVELS = {"Dengeli", "Yüksek", "Maksimum", "Patates (zayıf cihaz)", "PC (güçlü bilgisayar)"};

	// Seviye tabloları (Dengeli, Yüksek, Maksimum)
	private static final int[] VIEW_CAP = {12, 8, 6, 4, 24};
	private static final int[] SIM_CAP = {10, 8, 5, 5, 12};
	private static final double[] ENT_CAP = {0.8, 0.6, 0.5, 0.5, 1.0};
	private static final int[] BLEND_CAP = {3, 1, 0, 0, 5};
	private static final int[] WEATHER_CAP = {4, 2, 0, 0, 10};
	private static final int[] PARTICLE_MIN = {1, 2, 2, 2, 0};   // ParticlesMode sırası: ALL, DECREASED, MINIMAL
	private static final int[] CLOUD_MAX = {1, 0, 0, 0, 2};      // CloudRenderMode sırası: OFF, FAST, FANCY
	private static final int[] CLOUD_DIST_CAP = {64, 32, 16, 8, 128};
	private static final int[] CULL_RANGE = {64, 48, 32, 32, 0};
	private static final boolean[] AO_OFF = {false, true, true, true, false};
	private static final boolean[] VIGNETTE_OFF = {false, true, true, true, false};

	private static final Map<String, Object> saved = new HashMap<>();
	private static boolean applied;
	private static boolean lastShader;
	private static int poll;
	private static int adaptTick;
	private static int adaptCd;
	private static int autoView = -1;
	private static double ema = -1;
	private static double liveFps = -1;
	private static int measureTicks;
	private static int fpsBefore = -1;

	/** "Uygula" ile son kaydedilen ayarlar ("Geri al" buna döner). */
	private record Snap(int level, boolean auto, double target, double minView, boolean fx, boolean blur,
						boolean uncap, boolean shader) {
		static Snap take(Config c) {
			return new Snap(c.boostLevel, c.boostAuto, c.boostTarget, c.boostMinView, c.boostFx, c.boostBlur,
				c.boostUncap, c.boostShaderSafe);
		}

		void restore(Config c) {
			c.boostLevel = level;
			c.boostAuto = auto;
			c.boostTarget = target;
			c.boostMinView = minView;
			c.boostFx = fx;
			c.boostBlur = blur;
			c.boostUncap = uncap;
			c.boostShaderSafe = shader;
		}
	}

	private static Snap lastApplied;

	private FpsBoost() {
	}

	// ------------------------------------------------------------ menü / tuş

	public static String levelName() {
		return LEVELS[Math.max(0, Math.min(LEVELS.length - 1, Config.get().boostLevel))];
	}

	public static void nextLevel() {
		Config c = Config.get();
		c.boostLevel = (c.boostLevel + 1) % LEVELS.length;
		autoView = -1;
		Config.markDirty();
	}

	/** Menüde canlı durum satırı. */
	public static String status() {
		MinecraftClient mc = MinecraftClient.getInstance();
		Config c = Config.get();
		if (!c.boostEnabled) {
			return "Durum: KAPALI";
		}
		String s = "Durum: AÇIK • " + levelName();
		if (mc.options != null) {
			s += " • Görüş " + mc.options.getViewDistance().getValue();
		}
		return s;
	}

	private static void note(MinecraftClient mc, String msg) {
		if (mc != null && mc.player != null) {
			mc.player.sendMessage(Lang.lit(msg), true);
		}
	}

	/** "Uygula": seçili değerleri kaydet, boost'u aç ve hemen uygula. */
	public static void apply(MinecraftClient mc) {
		Config c = Config.get();
		lastApplied = Snap.take(c);
		c.boostEnabled = true;
		autoView = -1;
		Config.markDirty();
		fpsBefore = liveFps > 0 ? (int) Math.round(liveFps) : -1;
		measureTicks = fpsBefore > 0 ? 300 : 0;
		sync(mc, false);
		note(mc, "FPS Boost: " + levelName() + " uygulandı");
	}

	/** Oyunda ölçülen FPS'e göre seviye seçip uygular. */
	public static void recommend(MinecraftClient mc) {
		if (liveFps < 0) {
			note(mc, "FPS Boost: önce oyunda birkaç saniye oyna, FPS'ini ölçeyim");
			return;
		}
		int fps = (int) Math.round(liveFps);
		int rec = fps < 30 ? 3 : fps < 50 ? 2 : fps < 80 ? 1 : fps < 140 ? 0 : 4;
		Config.get().boostLevel = rec;
		apply(mc);
		note(mc, "FPS Boost: ölçülen " + fps + " FPS, önerilen seviye " + LEVELS[rec]);
	}

	/** "Geri al": anahtarları en son uygulanan değerlere döndür. */
	public static void undo(MinecraftClient mc) {
		Config c = Config.get();
		if (lastApplied == null) {
			lastApplied = Snap.take(c);
		}
		lastApplied.restore(c);
		autoView = -1;
		Config.markDirty();
		if (c.boostEnabled) {
			sync(mc, false);
		}
		note(mc, "FPS Boost: değişiklikler geri alındı");
	}

	/** Aç/kapat (tuş veya menü). */
	public static void set(MinecraftClient mc, boolean enable) {
		Config.get().boostEnabled = enable;
		autoView = -1;
		Config.markDirty();
		sync(mc, true);
	}

	/** Her tick çağrılır: yarım saniyede bir ayarları senkronlar, otomatik görüş mesafesini yürütür. */
	public static void ensureApplied(MinecraftClient mc) {
		if (mc.options == null) {
			return;
		}
		if (lastApplied == null) {
			lastApplied = Snap.take(Config.get());
		}
		if (measureTicks > 0 && --measureTicks == 0) {
			if (mc.world != null && mc.currentScreen == null && liveFps > 0 && fpsBefore > 0) {
				note(mc, "FPS Boost sonucu: " + fpsBefore + " → " + Math.round(liveFps) + " FPS");
			} else if (mc.world != null) {
				measureTicks = 40;
			}
		}
		if (++poll < 10) {
			return;
		}
		poll = 0;
		if (mc.world != null && mc.currentScreen == null) {
			int cur = mc.getCurrentFps();
			liveFps = liveFps < 0 ? cur : liveFps + (cur - liveFps) * 0.2;
		}
		Config c = Config.get();
		if (c.boostEnabled || applied) {
			if (c.boostEnabled && c.boostAuto) {
				adapt(mc, c);
			}
			sync(mc, false);
		}
	}

	/** Oyun kapanırken orijinal ayarları geri yükle (options.txt bozulmasın). */
	public static void restore(MinecraftClient mc) {
		if (applied && mc.options != null) {
			Config c = Config.get();
			boolean was = c.boostEnabled;
			c.boostEnabled = false;
			sync(mc, false);
			c.boostEnabled = was;
		}
	}

	/** Iris/Oculus yüklü ve bir shader paketi seçiliyse true (yansıma ile, bağımlılık yok). */
	public static boolean shadersActive() {
		FabricLoader fl = FabricLoader.getInstance();
		if (!fl.isModLoaded("iris") && !fl.isModLoaded("oculus")) {
			return false;
		}
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object inst = api.getMethod("getInstance").invoke(null);
			return (boolean) api.getMethod("isShaderPackInUse").invoke(inst);
		} catch (Throwable t) {
			return false;
		}
	}

	// ------------------------------------------------------------ otomatik FPS

	/** FPS hedefin altındaysa görüş mesafesini bir azaltır, bol bolsa geri artırır (yavaş ve kademeli). */
	private static void adapt(MinecraftClient mc, Config c) {
		if (mc.world == null || mc.currentScreen != null || mc.options == null) {
			return;
		}
		int fps = mc.getCurrentFps();
		ema = ema < 0 ? fps : ema + (fps - ema) * 0.35;
		if (adaptCd > 0) {
			adaptCd--;
			return;
		}
		if (++adaptTick < 5) {
			return;
		}
		adaptTick = 0;
		int base = viewBase(mc.options, c);
		int min = Math.min((int) c.boostMinView, base);
		if (autoView < 0) {
			autoView = base;
		}
		autoView = Math.max(min, Math.min(base, autoView));
		if (ema < c.boostTarget * 0.92 && autoView > min) {
			autoView--;
			adaptCd = 4;
		} else if (ema > c.boostTarget * 1.4 && autoView < base) {
			autoView++;
			adaptCd = 6;
		}
	}

	private static int viewBase(GameOptions o, Config c) {
		int orig = orig("view", o.getViewDistance());
		return Math.min(orig, VIEW_CAP[lv(c)]);
	}

	// ------------------------------------------------------------ senkron

	/** Boost açıkken, Akıllı Render kapalı olsa bile duvar arkasını çizmeme (PC seviyesinde kapalı). */
	public static boolean cullActive() {
		Config c = Config.get();
		return c.boostEnabled && c.boostCull && CULL_RANGE[lv(c)] > 0;
	}

	public static double cullRange() {
		return CULL_RANGE[lv(Config.get())];
	}

	private static int lv(Config c) {
		return Math.max(0, Math.min(LEVELS.length - 1, c.boostLevel));
	}

	@SuppressWarnings("unchecked")
	private static <T> T orig(String key, SimpleOption<T> opt) {
		return saved.containsKey(key) ? (T) saved.get(key) : opt.getValue();
	}

	/** want ise değeri uygular (ilk seferde eskisini saklar), değilse saklanan eski değeri geri yazar. */
	@SuppressWarnings("unchecked")
	private static <T> void hold(String key, SimpleOption<T> opt, boolean want, T value) {
		if (want) {
			if (!saved.containsKey(key)) {
				saved.put(key, opt.getValue());
			}
			if (!opt.getValue().equals(value)) {
				opt.setValue(value);
			}
		} else if (saved.containsKey(key)) {
			T old = (T) saved.remove(key);
			if (!opt.getValue().equals(old)) {
				opt.setValue(old);
			}
		}
	}

	/** Enum seçenek: ordinal'i "lower" yönünde en fazla hedefe kadar çeker (orijinalden daha kötü yapmaz). */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void holdEnum(String key, SimpleOption opt, boolean want, int targetOrdinal, boolean higherIsLower) {
		Enum cur = (Enum) opt.getValue();
		Enum[] all = (Enum[]) cur.getDeclaringClass().getEnumConstants();
		if (want) {
			if (!saved.containsKey(key)) {
				saved.put(key, cur);
			}
			Enum o = (Enum) saved.get(key);
			int t = Math.max(0, Math.min(all.length - 1, targetOrdinal));
			int pick = higherIsLower ? Math.max(o.ordinal(), t) : Math.min(o.ordinal(), t);
			if (cur != all[pick]) {
				opt.setValue(all[pick]);
			}
		} else if (saved.containsKey(key)) {
			Enum old = (Enum) saved.remove(key);
			if (cur != old) {
				opt.setValue(old);
			}
		}
	}

	/** Enum seçeneği adıyla (ör. "AFK") ayarlar; kapatınca eski değere döner. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void holdEnumNamed(String key, SimpleOption opt, boolean want, String name) {
		Enum cur = (Enum) opt.getValue();
		if (want) {
			if (!saved.containsKey(key)) {
				saved.put(key, cur);
			}
			for (Object e : cur.getDeclaringClass().getEnumConstants()) {
				if (((Enum) e).name().equals(name)) {
					if (cur != e) {
						opt.setValue(e);
					}
					break;
				}
			}
		} else if (saved.containsKey(key)) {
			Enum old = (Enum) saved.remove(key);
			if (cur != old) {
				opt.setValue(old);
			}
		}
	}

	private static void sync(MinecraftClient mc, boolean announce) {
		if (mc.options == null) {
			return;
		}
		Config c = Config.get();
		GameOptions o = mc.options;
		boolean on = c.boostEnabled;
		int l = lv(c);
		boolean shaders = shadersActive();
		lastShader = shaders;
		boolean sh = c.boostShaderSafe && shaders;

		// Her zaman bu modüle ait olan: yaprak/şeffaflık (shader'da dokunma), menü bulanıklığı, hareket efektleri
		boolean look = on && !c.boostKeepLook; // görüntüyü değiştiren ayarlar (yaprak, AO, geçiş...) yalnız izin verilirse
		hold("leaves", o.getCutoutLeaves(), look && !sh, false);
		hold("transp", o.getImprovedTransparency(), look && !sh, false);
		hold("blur", o.getMenuBackgroundBlurriness(), on && c.boostBlur, 0);
		hold("fov", o.getFovEffectScale(), on && c.boostFx, 0.0);
		hold("dist", o.getDistortionEffectScale(), on && c.boostFx, 0.0);

		// Mesafe: Mesafe Ayarı modülü açıksa o karar verir
		boolean dist = on && !c.distEnabled;
		int viewCap = Math.min(orig("view", o.getViewDistance()), VIEW_CAP[l]);
		int viewVal = c.boostAuto && autoView > 0 ? Math.min(viewCap, autoView) : viewCap;
		hold("view", o.getViewDistance(), dist, viewVal);
		hold("sim", o.getSimulationDistance(), dist, Math.min(orig("sim", o.getSimulationDistance()), SIM_CAP[l]));
		hold("ent", o.getEntityDistanceScaling(), dist, Math.min(orig("ent", o.getEntityDistanceScaling()), ENT_CAP[l]));

		// Parçacık & hava
		boolean part = on && !c.partEnabled;
		holdEnum("particles", o.getParticles(), part, PARTICLE_MIN[l], true);
		hold("weather", o.getWeatherRadius(), part, Math.min(orig("weather", o.getWeatherRadius()), WEATHER_CAP[l]));

		// Sade grafik (shader açıkken gölge/AO/bulut shader'ın işi)
		boolean plain = on && !c.simpEnabled && !shaders;
		hold("shadows", o.getEntityShadows(), plain, false);
		hold("ao", o.getAo(), plain && look && AO_OFF[l], false);
		holdEnum("clouds", o.getCloudRenderMode(), plain, CLOUD_MAX[l], false);
		hold("clouddist", o.getCloudRenderDistance(), plain,
			Math.min(orig("clouddist", o.getCloudRenderDistance()), CLOUD_DIST_CAP[l]));
		hold("blend", o.getBiomeBlendRadius(), look && !c.simpEnabled,
			Math.min(orig("blend", o.getBiomeBlendRadius()), BLEND_CAP[l]));

		// Ek render ayarları: şimşek parlaması, parıltı, kayıt göstergesi
		boolean ex = on && c.boostExtra;
		hold("lightning", o.getHideLightningFlashes(), ex, true);
		hold("autosave", o.getShowAutosaveIndicator(), ex, false);
		hold("glint", o.getGlintStrength(), ex && l >= 2, 0.0);

		// Rendering modülü açık değilse: chunk geçişi, vinyet, hasar sallanması
		boolean rnd = on && !c.rndEnabled;
		hold("fade", o.getChunkFade(), rnd && look, 0.0);
		hold("vignette", o.getVignette(), rnd && look && VIGNETTE_OFF[l], false);
		hold("tilt", o.getDamageTiltStrength(), rnd && c.boostFx, 0.0);

		// FPS sınırı: FPS Sınırı modülü açıksa o karar verir
		boolean cap = on && (c.boostUncap || c.boostMenuCap) && !c.flEnabled;
		int capVal = c.boostUncap ? (int) Math.round(c.boostHeatCap) : orig("maxfps", o.getMaxFps());
		if (c.boostMenuCap && mc.currentScreen != null && mc.world != null) {
			capVal = Math.min(capVal, 30);
		}
		hold("maxfps", o.getMaxFps(), cap, capVal);
		hold("vsync", o.getEnableVsync(), on && c.boostUncap && !c.flEnabled, false);

		// Pencere küçükken / boştayken FPS'i düşür (ısı ve pil)
		holdEnumNamed("afk", o.getInactivityFpsLimit(), on && c.boostAfk, "AFK");

		applied = !saved.isEmpty();
		if (announce && mc.player != null) {
			note(mc, "FPS Boost: " + (on ? "AÇIK • " + levelName() + (sh ? " (shader uyumlu)" : "") : "KAPALI"));
		}
	}
}
