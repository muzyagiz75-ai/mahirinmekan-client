package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;

/** Freelook: tuşa basılıyken kamera oyuncudan bağımsız döner. Kamera ve fare mixin'lerle bağlanır. */
public final class Freelook {
	public static boolean active;
	public static float yaw;
	public static float pitch;

	private static Perspective saved;
	private static boolean toggled;

	private Freelook() {
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		KeyBinding key = UtilClient.freelookKey;

		while (key.wasPressed()) {
			if (c.freelookToggle) {
				toggled = !toggled;
			}
		}
		if (!c.freelookToggle) {
			toggled = false;
		}

		boolean want = c.freelookEnabled
			&& mc.player != null
			&& mc.currentScreen == null
			&& (c.freelookToggle ? toggled : key.isPressed());

		if (want && !active) {
			yaw = mc.player.getYaw();
			pitch = mc.player.getPitch();
			if (c.freelookThirdPerson) {
				saved = mc.options.getPerspective();
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
			}
			active = true;
		} else if (!want && active) {
			active = false;
			if (saved != null) {
				mc.options.setPerspective(saved);
				saved = null;
			}
		}
	}

	/** Fare X hareketi: freelook açıkken kamerayı döndürür, oyuncuya 0 verir. */
	public static double onMouseX(double dx) {
		yaw += (float) (dx * 0.15 * Config.get().freelookSens);
		return 0.0;
	}

	/** Fare Y hareketi. */
	public static double onMouseY(double dy) {
		float d = (float) (dy * 0.15 * Config.get().freelookSens);
		pitch += Config.get().freelookInvertPitch ? -d : d;
		pitch = Math.max(-90f, Math.min(90f, pitch));
		return 0.0;
	}
}
