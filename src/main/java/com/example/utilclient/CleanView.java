package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.SimpleOption;

/** Temiz Görüş ayarları: hangi sis türleri kaldırılsın (su, lav, toz kar, darkness). */
public final class CleanView {
	private static boolean held;
	private static double savedScale;
	private static int poll;

	private CleanView() {
	}

	public static boolean skipFog(boolean water, boolean lava, boolean snow, boolean darkness) {
		Config c = Config.get();
		if (!c.cvEnabled) {
			return false;
		}
		return (water && c.cvWater) || (lava && c.cvLava) || (snow && c.cvSnow) || (darkness && c.cvDarkness);
	}

	/** Darkness efektinin ışık titreşimi ("Darkness Pulsing" seçeneği) modül açıkken 0'da tutulur. */
	public static void tick(MinecraftClient mc) {
		if (mc.options == null || ++poll < 10) {
			return;
		}
		poll = 0;
		SimpleOption<Double> opt = mc.options.getDarknessEffectScale();
		Config c = Config.get();
		if (c.cvEnabled && c.cvDarkness) {
			if (!held) {
				savedScale = opt.getValue();
				held = true;
			}
			if (opt.getValue() != 0.0) {
				opt.setValue(0.0);
			}
		} else if (held) {
			opt.setValue(savedScale);
			held = false;
		}
	}

	public static void restore(MinecraftClient mc) {
		if (held && mc.options != null) {
			mc.options.getDarknessEffectScale().setValue(savedScale);
			held = false;
		}
	}
}
