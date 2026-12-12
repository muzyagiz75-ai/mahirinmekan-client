package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

/** BehindYou: atanan tuş basılıyken kamera karakterin önüne geçer (arkana bakarsın); bırakınca eski görünüme döner. */
public final class BehindYou {
	private static boolean active;
	private static Perspective saved;

	private BehindYou() {
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		boolean want = c.behindEnabled && mc.player != null && mc.currentScreen == null
			&& UtilClient.behindKey != null && UtilClient.behindKey.isPressed();
		if (want && !active) {
			saved = mc.options.getPerspective();
			mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
			active = true;
		} else if (!want && active) {
			if (saved != null) {
				mc.options.setPerspective(saved);
			}
			active = false;
		}
	}
}
