package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.HashSet;
import java.util.Set;

/** SMP ekstraları: yakındaki oyuncu uyarısı ve Anti-AFK. */
public final class SmpExtras {
	private static final Set<String> near = new HashSet<>();
	private static int scan;
	private static int afkTick;
	private static int jumpHold;

	private SmpExtras() {
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		if (mc.player == null || mc.world == null) {
			near.clear();
			return;
		}
		if (c.nearEnabled && ++scan >= 10) {
			scan = 0;
			nearby(mc, c);
		}
		afk(mc, c);
	}

	private static void nearby(MinecraftClient mc, Config c) {
		Set<String> now = new HashSet<>();
		double r2 = c.nearRadius * c.nearRadius;
		for (PlayerEntity p : mc.world.getPlayers()) {
			if (p == mc.player || p.isSpectator()) {
				continue;
			}
			if (p.squaredDistanceTo(mc.player) <= r2) {
				String n = p.getName().getString();
				now.add(n);
				if (!near.contains(n)) {
					int d = (int) Math.round(Math.sqrt(p.squaredDistanceTo(mc.player)));
					mc.player.sendMessage(Text.literal("⚠ " + n + " yaklaştı (" + d + "m)"), true);
					if (c.nearSound) {
						mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.7f);
					}
				}
			}
		}
		near.clear();
		near.addAll(now);
	}

	private static void afk(MinecraftClient mc, Config c) {
		if (jumpHold > 0) {
			jumpHold--;
			if (jumpHold == 0) {
				mc.options.jumpKey.setPressed(false);
			}
		}
		if (!c.afkEnabled || mc.currentScreen != null) {
			afkTick = 0;
			return;
		}
		if (++afkTick >= (int) (c.afkSeconds * 20.0)) {
			afkTick = 0;
			mc.options.jumpKey.setPressed(true);
			jumpHold = 3;
			mc.player.setYaw(mc.player.getYaw() + (mc.world.getTime() % 2 == 0 ? 3.0f : -3.0f));
		}
	}
}
