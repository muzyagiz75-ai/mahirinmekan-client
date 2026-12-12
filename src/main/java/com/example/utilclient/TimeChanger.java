package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

/**
 * Zaman değiştirici: sunucuyu etkilemez, sadece senin ekranında günün saatini ayarlar.
 * Saat 6:00 = gün doğumu (tick 0), 12:00 = öğle, 18:00 = gün batımı, 0:00 = gece yarısı.
 */
public final class TimeChanger {
	private static boolean applied;
	private static long running;
	private static double lastHour = -1;

	private TimeChanger() {
	}

	private static long hourToTicks(double hour) {
		return (long) (((hour - 6.0 + 24.0) % 24.0) * 1000.0);
	}

	public static void tick(MinecraftClient mc) {
		ClientWorld w = mc.world;
		if (w == null) {
			applied = false;
			return;
		}
		Config c = Config.get();
		if (c.timeEnabled && c.timeReal) {
			java.time.LocalTime t = java.time.LocalTime.now();
			running = hourToTicks(t.getHour() + t.getMinute() / 60.0 + t.getSecond() / 3600.0);
			lastHour = -1;
			applied = true;
			w.setTime(w.getTime(), running, false);
		} else if (c.timeEnabled) {
			if (!applied || c.timeHour != lastHour) {
				running = hourToTicks(c.timeHour);
				lastHour = c.timeHour;
			} else if (c.timeSpeed > 0) {
				running += (long) c.timeSpeed;
			}
			applied = true;
			// Üçüncü parametre false: gün döngüsü ilerlemez, değer bizim verdiğimiz kalır.
			w.setTime(w.getTime(), running, false);
		} else if (applied) {
			// Kapatınca döngüyü yeniden başlat; sunucu bir sonraki paketle gerçek saati düzeltir.
			w.setTime(w.getTime(), running, true);
			applied = false;
		}
	}
}
