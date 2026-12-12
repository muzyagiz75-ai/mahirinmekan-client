package com.example.utilclient;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Eşya ipuçları: eşyanın üzerine gelince dayanıklılık ve eşya kimliği satırı ekler. */
public final class ItemTips {
	private ItemTips() {
	}

	private static boolean shift() {
		try {
			long w = net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle();
			return org.lwjgl.glfw.GLFW.glfwGetKey(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) == 1
				|| org.lwjgl.glfw.GLFW.glfwGetKey(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT) == 1;
		} catch (Throwable t) {
			return false;
		}
	}

	public static void add(ItemStack stack, List<Text> lines) {
		Config c = Config.get();
		if (!c.tipsEnabled || stack == null || stack.isEmpty()) {
			return;
		}
		if (c.tipsDurability && stack.isDamageable()) {
			int max = stack.getMaxDamage();
			int left = max - stack.getDamage();
			int pct = Math.round(100f * left / Math.max(1, max));
			lines.add(Lang.lit("Dayanıklılık: " + left + "/" + max + " (" + pct + "%)").formatted(Formatting.GRAY));
		}
		if (c.tipsShulker) {
			try {
				net.minecraft.component.type.ContainerComponent cc = stack.get(net.minecraft.component.DataComponentTypes.CONTAINER);
				if (cc != null) {
					java.util.Map<String, Integer> sum = new java.util.LinkedHashMap<>();
					cc.streamNonEmpty().forEach(s -> sum.merge(s.getName().getString(), s.getCount(), Integer::sum));
					if (!sum.isEmpty()) {
						if (shift()) {
							lines.add(Lang.lit("İçerik özeti:").formatted(Formatting.GOLD));
							int shown = 0;
							for (java.util.Map.Entry<String, Integer> e : sum.entrySet()) {
								if (shown++ >= 14) {
									lines.add(Text.literal("  ...").formatted(Formatting.GRAY));
									break;
								}
								lines.add(Text.literal("  " + e.getKey() + " x" + e.getValue()).formatted(Formatting.GRAY));
							}
						} else {
							lines.add(Lang.lit("Shift: içerik özeti (" + sum.size() + " çeşit)").formatted(Formatting.DARK_GRAY));
						}
					}
				}
			} catch (Throwable ignored) {
			}
		}
		if (c.tipsId) {
			lines.add(Text.literal(Registries.ITEM.getId(stack.getItem()).toString()).formatted(Formatting.DARK_GRAY));
		}
	}
}
