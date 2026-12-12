package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.Optional;

/** Nick Hider: sohbette kendi oyuncu adını seçtiğin takma adla değiştirir (sadece senin ekranında). */
public final class NickHider {
	public static final String[] ALIASES = {"Gizli", "Oyuncu", "Steve", "Anonim"};

	private NickHider() {
	}

	public static String alias() {
		return ALIASES[Math.max(0, Math.min(ALIASES.length - 1, Config.get().nickAlias))];
	}

	public static void nextAlias() {
		Config c = Config.get();
		c.nickAlias = (c.nickAlias + 1) % ALIASES.length;
		Config.markDirty();
	}

	public static Text hide(Text t) {
		try {
			if (t == null || !Config.get().nickHide) {
				return t;
			}
			String name = MinecraftClient.getInstance().getSession().getUsername();
			if (name == null || name.isEmpty() || !t.getString().contains(name)) {
				return t;
			}
			String a = alias();
			MutableText out = Text.empty();
			t.visit((style, str) -> {
				out.append(Text.literal(str.replace(name, a)).setStyle(style));
				return Optional.empty();
			}, Style.EMPTY);
			return out;
		} catch (Throwable e) {
			return t;
		}
	}
}
