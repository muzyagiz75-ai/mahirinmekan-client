package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;

import java.util.Locale;

/**
 * Client Etiketi: oyuncu adının önüne amblem koyar. Sunucu üzerinden otomatik tanıma yoktur;
 * kendi adın (isteğe bağlı) ve elle eklediğin oyuncular (arkadaş listesi) etiketlenir.
 * Amblem, assets/utilclient/font/logo.json yazı tipindeki özel karakterdir (U+E000).
 */
public final class ClientTag {
	private static final Identifier FONT = Identifier.of(UtilClient.MOD_ID, "logo");

	private ClientTag() {
	}

	public static boolean listed(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		for (String s : Config.get().tagList) {
			if (s.equalsIgnoreCase(n)) {
				return true;
			}
		}
		return false;
	}

	/** Görünen ad: etiketlenecekse önüne amblem eklenmiş yeni metin, yoksa null. */
	public static Text decorate(Object entity, Text original) {
		Config c = Config.get();
		if (!c.tagEnabled || original == null || !(entity instanceof PlayerEntity p)) {
			return null;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean show = p == mc.player ? c.tagSelf : (listed(p.getName().getString()) || SyncService.has(p.getUuid()));
		if (!show) {
			return null;
		}
		Text icon = Lang.lit("\uE000").setStyle(
			Style.EMPTY.withFont(new StyleSpriteSource.Font(FONT)).withColor(Formatting.WHITE));
		return Text.empty().append(icon).append(Lang.lit(" ")).append(original);
	}

	private static void note(String msg) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) {
			mc.player.sendMessage(Lang.lit(msg), true);
		}
	}

	private static PlayerEntity looked() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.crosshairTarget instanceof EntityHitResult ehr) {
			Entity e = ehr.getEntity();
			if (e instanceof PlayerEntity p && p != mc.player) {
				return p;
			}
		}
		return null;
	}

	public static void addLooked() {
		PlayerEntity p = looked();
		if (p == null) {
			note("Etiketlemek için bir oyuncuya bak");
			return;
		}
		String n = p.getName().getString();
		if (!listed(n)) {
			Config.get().tagList.add(n);
			Config.markDirty();
		}
		note("Etiketlendi: " + n);
	}

	public static void removeLooked() {
		PlayerEntity p = looked();
		if (p == null) {
			note("Çıkarmak için bir oyuncuya bak");
			return;
		}
		String n = p.getName().getString();
		Config.get().tagList.removeIf(s -> s.equalsIgnoreCase(n));
		Config.markDirty();
		note("Etiket kaldırıldı: " + n);
	}

	public static void addNearby() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.player == null) {
			return;
		}
		int added = 0;
		for (PlayerEntity p : mc.world.getPlayers()) {
			if (p == mc.player) {
				continue;
			}
			String n = p.getName().getString();
			if (!listed(n)) {
				Config.get().tagList.add(n);
				added++;
			}
		}
		Config.markDirty();
		note("Yakındaki " + added + " oyuncu etiketlendi");
	}

	public static void clear() {
		Config.get().tagList.clear();
		Config.markDirty();
		note("Etiket listesi temizlendi");
	}
}
