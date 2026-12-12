package com.example.utilclient;

/** Hitbox rengi: vanilla beyaz kutu, kırmızı göz çizgisi ve mavi bakış çizgisi kullanıcı renklerine çevrilir. */
public final class HitboxColors {
	private HitboxColors() {
	}

	private static boolean is(float r, float g, float b, float er, float eg, float eb) {
		return Math.abs(r - er) < 0.02f && Math.abs(g - eg) < 0.02f && Math.abs(b - eb) < 0.02f;
	}

	private static float[] rgb(double r, double g, double b) {
		return new float[]{(float) (r / 255.0), (float) (g / 255.0), (float) (b / 255.0)};
	}

	/** Yeni renk (0..1) veya değiştirme yoksa null. */
	public static float[] recolor(float r, float g, float b) {
		Config c = Config.get();
		if (!c.hbEnabled) {
			return null;
		}
		if (is(r, g, b, 1f, 1f, 1f)) {
			return rgb(c.hbR, c.hbG, c.hbB);
		}
		if (is(r, g, b, 1f, 0f, 0f)) {
			return rgb(c.hbEyeR, c.hbEyeG, c.hbEyeB);
		}
		if (is(r, g, b, 0f, 0f, 1f)) {
			return rgb(c.hbViewR, c.hbViewG, c.hbViewB);
		}
		return null;
	}
}
