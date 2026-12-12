package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

import java.util.Optional;

/**
 * Skin ve Pelerin modülleri: sadece kendi ekranında kendi karakterinin kıyafetini/pelerinini değiştirir (başkaları görmez, hesabın skin'i değişmez).
 * Skin dosyaları assets/utilclient/textures/skin/ altındadır (64x64, klasik kol).
 */
public final class SkinChanger {
	public static final String[] NAMES = {"Cerrah Mavi", "Cerrah Yeşil", "Cerrah Mor", "Logo Turuncu", "Logo Kırmızı",
		"Cerrah Kırmızı", "Cerrah Turuncu", "Cerrah Pembe", "Cerrah Siyah", "Cerrah Beyaz"};
	private static final String[] FILES = {"skin/scrubs_blue", "skin/scrubs_green", "skin/scrubs_purple", "skin/logo_orange", "skin/logo_red",
		"skin/scrubs_red", "skin/scrubs_orange", "skin/scrubs_pink", "skin/scrubs_black", "skin/scrubs_white"};

	/** Önizleme için skin dokusu ve 64 piksellik birim başına doku katı (2048 -> 32, 512 -> 8). */
	public static Identifier skinTexture(int i) {
		i = Math.max(0, Math.min(FILES.length - 1, i));
		return Identifier.of(UtilClient.MOD_ID, "textures/" + FILES[i] + ".png");
	}

	public static int skinScale(int i) {
		return 8;
	}

	private SkinChanger() {
	}

	public static String name() {
		return NAMES[Math.max(0, Math.min(NAMES.length - 1, Config.get().skinChoice))];
	}

	public static void next() {
		Config c = Config.get();
		c.skinChoice = (c.skinChoice + 1) % NAMES.length;
		Config.markDirty();
	}

	public static final String[] CAPES = {"Turuncu", "Mavi", "Siyah", "Mor", "Fotoğraf", "Kırmızı Mızrak", "Logo",
		"Kırmızı", "Yeşil", "Pembe", "Beyaz", "Altın", "Gökkuşağı", "Galaksi", "Buz",
		"Alev", "Gün Batımı", "Aurora", "Neon Izgara", "Sakura", "Okyanus"};
	private static final String[] CAPE_FILES = {"cape/orange", "cape/blue", "cape/black", "cape/purple", "cape/photo", "cape/red_spear", "cape/logo",
		"cape/red", "cape/green", "cape/pink", "cape/white", "cape/gold", "cape/rainbow", "cape/galaxy", "cape/ice",
		"cape/flame", "cape/sunset", "cape/aurora", "cape/neon", "cape/sakura", "cape/ocean"};

	public static Identifier capeTexture(int i) {
		i = Math.max(0, Math.min(CAPE_FILES.length - 1, i));
		return Identifier.of(UtilClient.MOD_ID, "textures/" + CAPE_FILES[i] + ".png");
	}

	/** Pelerin dokusunun 64x32 birimine düşen piksel katı (2560x1280 -> 40, 512x256 -> 8). */
	public static int capeScale(int i) {
		return 8;
	}

	public static String capeName() {
		return CAPES[Math.max(0, Math.min(CAPES.length - 1, Config.get().capeChoice))];
	}

	public static void nextCape() {
		Config c = Config.get();
		c.capeChoice = (c.capeChoice + 1) % CAPES.length;
		Config.markDirty();
	}

	/** Verilen nesne (oyuncu veya oyuncu listesi girdisi) yerel oyuncuya mı ait? */
	public static boolean isLocal(Object o) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) {
			return false;
		}
		if (o == mc.player) {
			return true;
		}
		if (o instanceof PlayerListEntry && mc.getNetworkHandler() != null) {
			return mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid()) == o;
		}
		return false;
	}

	/** Oyuncu girdisi (liste) veya oyuncu nesnesinden oyuncu adı; bulunamazsa null. */
	private static String ownerName(Object o) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (o instanceof PlayerEntity p) {
			return p.getName().getString();
		}
		if (o instanceof PlayerListEntry && mc.world != null && mc.getNetworkHandler() != null) {
			for (PlayerEntity p : mc.world.getPlayers()) {
				if (mc.getNetworkHandler().getPlayerListEntry(p.getUuid()) == o) {
					return p.getName().getString();
				}
			}
		}
		return null;
	}

	/** Oyuncu girdisi (liste) veya oyuncu nesnesinden UUID; bulunamazsa null. */
	private static java.util.UUID ownerUuid(Object o) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (o instanceof PlayerEntity p) {
			return p.getUuid();
		}
		if (o instanceof PlayerListEntry && mc.world != null && mc.getNetworkHandler() != null) {
			for (PlayerEntity p : mc.world.getPlayers()) {
				if (mc.getNetworkHandler().getPlayerListEntry(p.getUuid()) == o) {
					return p.getUuid();
				}
			}
		}
		return null;
	}

	/** Orijinal dokuları seçili skin/pelerinle değiştirir; yapılacak bir şey yoksa null döner. */
	public static SkinTextures apply(Object owner, Object value) {
		Config c = Config.get();
		if (!(value instanceof SkinTextures orig)) {
			return null;
		}
		int skinIdx = -1;
		int capeIdx = -1;
		boolean local = isLocal(owner);
		if (local) {
			skinIdx = c.skinEnabled ? c.skinChoice : -1;
			capeIdx = c.capeEnabled ? c.capeChoice : -1;
		} else {
			// 1) Client Ağı: aynı modu kullanan oyuncunun kendi seçimi
			if (c.syncEnabled && c.syncShow) {
				int[] r = SyncService.get(ownerUuid(owner));
				if (r != null) {
					skinIdx = r[0];
					capeIdx = r[1];
				}
			}
			// 2) Elle etiketlenenlere senin skin/pelerinin
			if (skinIdx < 0 && capeIdx < 0 && c.tagEnabled && (c.tagCape || c.tagSkin) && !c.tagList.isEmpty()) {
				String n = ownerName(owner);
				if (n != null && ClientTag.listed(n)) {
					skinIdx = c.skinEnabled && c.tagSkin ? c.skinChoice : -1;
					capeIdx = c.capeEnabled && c.tagCape ? c.capeChoice : -1;
				}
			}
		}
		if (skinIdx < 0 && capeIdx < 0) {
			return null;
		}
		Optional<AssetInfo.TextureAssetInfo> body = Optional.empty();
		Optional<PlayerSkinType> model = Optional.empty();
		if (skinIdx >= 0) {
			int i = Math.min(FILES.length - 1, skinIdx);
			body = Optional.of(new AssetInfo.TextureAssetInfo(Identifier.of(UtilClient.MOD_ID, FILES[i])));
			model = Optional.of(PlayerSkinType.WIDE);
		}
		Optional<AssetInfo.TextureAssetInfo> cape = Optional.empty();
		if (capeIdx >= 0) {
			int i = Math.min(CAPE_FILES.length - 1, capeIdx);
			cape = Optional.of(new AssetInfo.TextureAssetInfo(Identifier.of(UtilClient.MOD_ID, CAPE_FILES[i])));
		}
		return orig.withOverride(new SkinTextures.SkinOverride(body, cape, cape, model));
	}
}
