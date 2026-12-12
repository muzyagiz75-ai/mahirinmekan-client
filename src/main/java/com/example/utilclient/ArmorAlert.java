package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/** Zırh dayanıklılığı eşiğin altına düşünce ses çalar ve ekranda uyarır (isteğe bağlı tekrarlar). */
public final class ArmorAlert {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] NAMES = {"Kask", "Göğüslük", "Pantolon", "Bot"};
	private static final boolean[] low = new boolean[4];
	private static final long[] last = new long[4];
	private static int beepTicks = -1;

	private ArmorAlert() {
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		if (mc.player == null || mc.world == null) {
			return;
		}
		if (beepTicks >= 0) {
			if (beepTicks == 0 || beepTicks == 4) {
				mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, beepTicks == 0 ? 0.6f : 0.5f);
			}
			beepTicks = beepTicks >= 4 ? -1 : beepTicks + 1;
		}
		if (!c.armorEnabled || !c.armorAlert) {
			return;
		}
		long now = System.currentTimeMillis();
		for (int i = 0; i < 4; i++) {
			ItemStack st = mc.player.getEquippedStack(SLOTS[i]);
			boolean isLow = false;
			if (!st.isEmpty() && st.isDamageable() && st.getMaxDamage() > 0) {
				double left = (st.getMaxDamage() - st.getDamage()) / (double) st.getMaxDamage();
				isLow = left * 100.0 <= c.armorAlertPct;
			}
			if (isLow && (!low[i] || (c.armorAlertRepeat && now - last[i] > 15000L))) {
				last[i] = now;
				beepTicks = 0;
				mc.player.sendMessage(Lang.lit("⚠ " + NAMES[i] + " dayanıklılığı azaldı!"), true);
			}
			low[i] = isLow;
		}
	}
}
