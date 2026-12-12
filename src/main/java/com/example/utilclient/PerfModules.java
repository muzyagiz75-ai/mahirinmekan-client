package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;

/**
 * Ek performans modülleri: FPS Sınırı, Mesafe Ayarı, Parçacık &amp; Hava, Sade Grafik.
 * Her biri açıkken seçenekleri yarım saniyede bir istenen değerde tutar; kapanınca/oyundan çıkınca
 * orijinal değerleri geri yükler (options.txt bozulmaz).
 */
public final class PerfModules {
	/** Bir seçeneği "istenirken" geçersiz kılar, istenmeyince eski değerine döndürür. */
	private static final class Held<T> {
		boolean on;
		T saved;

		void sync(boolean want, SimpleOption<T> opt, T value) {
			if (want) {
				if (!on) {
					saved = opt.getValue();
					on = true;
				}
				if (!opt.getValue().equals(value)) {
					opt.setValue(value);
				}
			} else if (on) {
				opt.setValue(saved);
				on = false;
			}
		}

		void restore(SimpleOption<T> opt) {
			if (on) {
				opt.setValue(saved);
				on = false;
			}
		}
	}

	/** Enum seçenekler (parçacık, bulut) için: mod 0 = son değer (MINIMAL), mod 1 = "OFF" adlı değer. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void heldEnum(Held h, boolean want, SimpleOption opt, int mode) {
		Enum cur = (Enum) opt.getValue();
		if (want) {
			if (!h.on) {
				h.saved = cur;
				h.on = true;
			}
			Enum[] all = (Enum[]) cur.getDeclaringClass().getEnumConstants();
			Enum pick = mode == 0 ? all[all.length - 1] : all[0];
			if (mode == 1) {
				for (Enum e : all) {
					if (e.name().equals("OFF")) {
						pick = e;
						break;
					}
				}
			}
			if (cur != pick) {
				opt.setValue(pick);
			}
		} else if (h.on) {
			opt.setValue(h.saved);
			h.on = false;
		}
	}

	private static final Held<Integer> maxFps = new Held<>();
	private static final Held<Boolean> vsync = new Held<>();
	private static final Held<Integer> view = new Held<>();
	private static final Held<Integer> sim = new Held<>();
	private static final Held<Double> ent = new Held<>();
	private static final Held<Integer> weather = new Held<>();
	private static final Held<Boolean> shadows = new Held<>();
	private static final Held<Boolean> ao = new Held<>();
	private static final Held<Integer> blend = new Held<>();
	@SuppressWarnings("rawtypes")
	private static final Held particles = new Held();
	@SuppressWarnings("rawtypes")
	private static final Held clouds = new Held();

	private static final Held<Integer> cloudDist = new Held<>();
	private static final Held<Double> chunkFade = new Held<>();
	private static final Held<Boolean> vignette = new Held<>();
	private static final Held<Double> tilt = new Held<>();
	private static final Held<Double> glint = new Held<>();

	private static int poll;

	private PerfModules() {
	}

	public static void tick(MinecraftClient mc) {
		if (mc.options == null || ++poll < 10) {
			return;
		}
		poll = 0;
		Config c = Config.get();
		GameOptions o = mc.options;

		maxFps.sync(c.flEnabled, o.getMaxFps(), (int) c.flMax);
		vsync.sync(c.flEnabled && c.flVsync, o.getEnableVsync(), false);

		view.sync(c.distEnabled, o.getViewDistance(), (int) c.distView);
		sim.sync(c.distEnabled, o.getSimulationDistance(), (int) c.distSim);
		ent.sync(c.distEnabled, o.getEntityDistanceScaling(), c.distEnt);

		heldEnum(particles, c.partEnabled && c.partMinimal, o.getParticles(), 0);
		weather.sync(c.partEnabled, o.getWeatherRadius(), (int) c.partWeather);

		// Shader açıkken shader'ın kendi çizdiği şeylere dokunma
		boolean plain = c.simpEnabled && !FpsBoost.shadersActive();
		shadows.sync(plain && c.simpShadows, o.getEntityShadows(), false);
		ao.sync(plain && c.simpAo, o.getAo(), false);
		heldEnum(clouds, plain && c.simpClouds, o.getCloudRenderMode(), 1);
		blend.sync(c.simpEnabled && c.simpBlend, o.getBiomeBlendRadius(), 0);

		// Rendering: sadece düşürülebilen/kapatılabilen görsel ayarlar
		cloudDist.sync(c.rndEnabled && c.rndCloudLimit, o.getCloudRenderDistance(), (int) c.rndCloudDist);
		chunkFade.sync(c.rndEnabled && c.rndNoFade, o.getChunkFade(), 0.0);
		vignette.sync(c.rndEnabled && c.rndNoVignette, o.getVignette(), false);
		tilt.sync(c.rndEnabled && c.rndNoTilt, o.getDamageTiltStrength(), 0.0);
		glint.sync(c.rndEnabled && c.rndNoGlint, o.getGlintStrength(), 0.0);
	}

	/** Oyundan çıkarken hepsini eski haline getir. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void restore(MinecraftClient mc) {
		GameOptions o = mc.options;
		if (o == null) {
			return;
		}
		maxFps.restore(o.getMaxFps());
		vsync.restore(o.getEnableVsync());
		view.restore(o.getViewDistance());
		sim.restore(o.getSimulationDistance());
		ent.restore(o.getEntityDistanceScaling());
		weather.restore(o.getWeatherRadius());
		shadows.restore(o.getEntityShadows());
		ao.restore(o.getAo());
		blend.restore(o.getBiomeBlendRadius());
		cloudDist.restore(o.getCloudRenderDistance());
		chunkFade.restore(o.getChunkFade());
		vignette.restore(o.getVignette());
		tilt.restore(o.getDamageTiltStrength());
		glint.restore(o.getGlintStrength());
		heldEnum(particles, false, o.getParticles(), 0);
		heldEnum(clouds, false, o.getCloudRenderMode(), 1);
	}
}
