package com.example.utilclient;

/** Yumuşak zoom: FOV çarpanı her karede hedefe doğru kayar (GameRendererMixin içinden okunur). */
public final class Zoom {
	private static double factor = 1.0;
	private static long last;
	/** Fare tekerleğiyle ayarlanan geçici seviye; 0 = ayardaki seviyeyi kullan. */
	private static double live;

	private Zoom() {
	}

	public static double level() {
		return live > 0 ? live : Config.get().zoomLevel;
	}

	/** Zoom sırasında tekerlek: true dönerse olay tüketildi (hotbar kaymaz). */
	public static boolean scroll(double dy) {
		Config c = Config.get();
		if (!c.zoomEnabled || !c.zoomScroll || dy == 0 || !UtilClient.zoomActive()) {
			return false;
		}
		double v = level() * Math.pow(1.15, dy > 0 ? 1 : -1);
		live = Math.max(1.1, Math.min(30.0, v));
		return true;
	}

	public static float factor() {
		Config c = Config.get();
		long now = System.nanoTime();
		double dt = last == 0 ? 16.0 : Math.min(100.0, (now - last) / 1_000_000.0);
		last = now;

		boolean on = UtilClient.zoomActive();
		if (!on && Math.abs(factor - 1.0) < 0.0005) {
			live = 0; // zoom tamamen kapandı: bir sonraki zoom ayardaki seviyeden başlar
		}
		double target = on ? 1.0 / level() : 1.0;
		if (c.zoomSmooth <= 0.5) {
			factor = target;
		} else {
			factor += (target - factor) * (1.0 - Math.exp(-dt / c.zoomSmooth));
			if (Math.abs(factor - target) < 0.0005) {
				factor = target;
			}
		}
		return (float) factor;
	}
}
