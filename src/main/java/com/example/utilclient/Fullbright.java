package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.SimpleOption;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Fullbright (Gamma modu): parlaklık (gamma) değerini ayardaki seviyeye (varsayılan 16) çeker.
 * Vanilla ayar kaydırıcısı 0-1 dışını reddettiği için değer, yansıma (reflection) ile doğrudan yazılır.
 * Kapatınca ve oyundan çıkarken eski parlaklık geri yüklenir (options.txt bozulmaz).
 */
public final class Fullbright {
	private static Field valueField;
	private static boolean lookupDone;
	private static boolean applied;
	private static double saved = 0.5;

	private Fullbright() {
	}

	public static void tick(MinecraftClient mc) {
		if (mc.options == null) {
			return;
		}
		SimpleOption<Double> gamma = mc.options.getGamma();
		if (Config.get().fullbright) {
			if (!applied) {
				saved = gamma.getValue();
				applied = true;
			}
			if (Math.abs(gamma.getValue() - Config.get().fbGamma) > 0.01) {
				setRaw(gamma, Config.get().fbGamma);
			}
		} else if (applied) {
			setRaw(gamma, saved);
			applied = false;
		}
	}

	public static void restore(MinecraftClient mc) {
		if (applied && mc.options != null) {
			setRaw(mc.options.getGamma(), saved);
			applied = false;
		}
	}

	private static void setRaw(SimpleOption<Double> option, double v) {
		try {
			if (!lookupDone) {
				lookupDone = true;
				findField(option);
			}
			if (valueField != null) {
				valueField.set(option, Double.valueOf(v));
			}
		} catch (Exception ignored) {
			// Yazılamazsa "Gece görüşü efekti" ayarı yedek olarak kullanılabilir.
		}
	}

	/** "value" alanını bulur: yeni bir Double nesnesi atayıp o nesneyi tutan alanı arar. */
	private static void findField(SimpleOption<Double> option) throws Exception {
		double before = option.getValue();
		option.setValue(0.4375);
		Object marker = option.getValue();
		for (Field f : SimpleOption.class.getDeclaredFields()) {
			if (Modifier.isStatic(f.getModifiers())) {
				continue;
			}
			f.setAccessible(true);
			if (f.get(option) == marker) {
				valueField = f;
				break;
			}
		}
		option.setValue(before);
	}
}
