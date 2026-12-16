package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.List;
import java.util.function.Function;

/** Küçük tek satırlık HUD modülleri (her biri ayrı açılır, taşınır ve boyutlanır). */
public final class MiniHud {
	public record Def(String id, String label, String desc, Function<MinecraftClient, String> text) {
		public String gid() {
			return "mini_" + id;
		}
	}

	private static Object lastWorld;
	private static long joinMs = System.currentTimeMillis();

	private static String dayTime(MinecraftClient mc) {
		long t = ((mc.world.getTimeOfDay() % 24000L) + 24000L) % 24000L;
		long hour = (t / 1000L + 6L) % 24L;
		long min = (t % 1000L) * 60L / 1000L;
		return String.format("%02d:%02d", hour, min);
	}

	private static String count(MinecraftClient mc, String name, Item item) {
		int n = 0;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.size(); i++) {
			var st = inv.getStack(i);
			if (st.isOf(item)) {
				n += st.getCount();
			}
		}
		return name + ": " + n;
	}

	private static String compass(float yaw) {
		String[] n = {"G", "GB", "B", "KB", "K", "KD", "D", "GD"};
		int i = Math.floorMod(Math.round(yaw / 45.0f), 8);
		// Minecraft'ta yaw 0 = güney, 90 = batı, 180 = kuzey; dizi güneyden başlar
		return n[i];
	}

	public static final List<Def> DEFS = List.of(
		new Def("biome", "Biyom", "Bulunduğun biyomun adını gösterir.", mc -> {
			var e = mc.world.getBiome(mc.player.getBlockPos());
			String id = e.getKey().map(k -> Text.translatable(k.getValue().toTranslationKey("biome")).getString()).orElse("?");
			return "Biyom: " + id;
		}),
		new Def("light", "Işık Seviyesi", "Durduğun yerin ışık seviyesini gösterir (0-15; canavarlar 0'da doğar).",
			mc -> "Işık: " + mc.world.getLightLevel(mc.player.getBlockPos())),
		new Def("gametime", "Oyun Saati", "Oyun içi günün saatini gösterir (06:00 gün doğumu).",
			mc -> "Oyun saati: " + dayTime(mc)),
		new Def("day", "Gün Sayacı", "Dünyanın kaçıncı gününde olduğunu gösterir.",
			mc -> "Gün: " + (mc.world.getTimeOfDay() / 24000L + 1L)),
		new Def("playtime", "Oyun Süresi", "Bu oturumda ne kadar süredir oyundasın.", mc -> {
			long s = (System.currentTimeMillis() - joinMs) / 1000L;
			return String.format("Süre: %d:%02d:%02d", s / 3600L, (s / 60L) % 60L, s % 60L);
		}),
		new Def("server", "Sunucu Adresi", "Bağlı olduğun sunucunun adresini gösterir.", mc -> {
			var si = mc.getCurrentServerEntry();
			return "Sunucu: " + (si == null ? "Tek oyunculu" : si.address);
		}),
		new Def("status", "Hareket Durumu", "Koşuyor, eğiliyor, uçuyor veya yüzüyor durumunu gösterir.", mc -> {
			var p = mc.player;
			if (p.getAbilities().flying) {
				return "Uçuyor";
			}
			if (p.isSwimming()) {
				return "Yüzüyor";
			}
			if (p.isSneaking()) {
				return "Eğiliyor";
			}
			if (p.isSprinting()) {
				return "Koşuyor";
			}
			return "Yürüyor";
		}),
		new Def("held", "Eldeki Eşya", "Elindeki eşyanın adını ve kalan dayanıklılığını gösterir.", mc -> {
			var s = mc.player.getMainHandStack();
			if (s.isEmpty()) {
				return "Elin boş";
			}
			String n = s.getName().getString();
			if (s.isDamageable()) {
				n += "  " + (s.getMaxDamage() - s.getDamage()) + "/" + s.getMaxDamage();
			} else if (s.getCount() > 1) {
				n += "  x" + s.getCount();
			}
			return n;
		}),
		new Def("health", "Can Göstergesi", "Canını sayı olarak gösterir (altın kalp dahil).", mc -> {
			float a = mc.player.getAbsorptionAmount();
			return String.format("Can: %.1f", mc.player.getHealth()) + (a > 0 ? String.format(" +%.1f", a) : "");
		}),
		new Def("hunger", "Açlık Göstergesi", "Açlık seviyeni sayı olarak gösterir.",
			mc -> "Açlık: " + mc.player.getHungerManager().getFoodLevel() + "/20"),
		new Def("xp", "XP Seviyesi", "Deneyim seviyeni gösterir.",
			mc -> "XP Seviyesi: " + mc.player.experienceLevel),
		new Def("block", "Bakılan Blok", "Baktığın bloğun adını gösterir.", mc -> {
			if (mc.crosshairTarget instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
				return "Blok: " + mc.world.getBlockState(b.getBlockPos()).getBlock().getName().getString();
			}
			return "";
		}),
		new Def("chunk", "Chunk Koordinatı", "Bulunduğun chunk'ın koordinatını gösterir.",
			mc -> "Chunk: " + (mc.player.getBlockX() >> 4) + ", " + (mc.player.getBlockZ() >> 4)),
		new Def("speed", "Hız", "Yatay hızını saniyedeki blok olarak gösterir.", mc -> {
			var v = mc.player.getVelocity();
			return String.format("Hız: %.1f blok/sn", Math.hypot(v.x, v.z) * 20.0);
		}),
		new Def("direction", "Yön", "Baktığın yönü pusula harfleriyle gösterir.",
			mc -> "Yön: " + compass(mc.player.getYaw())),
		new Def("target", "Hedef Can", "Baktığın canlının canını gösterir.", mc -> {
			if (mc.crosshairTarget instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity le) {
				return String.format("%s: %.1f / %.1f", le.getName().getString(), le.getHealth(), le.getMaxHealth());
			}
			return "";
		}),
		new Def("totems", "Totem Sayısı", "Envanterindeki Ölümsüzlük Totemi sayısı.",
			mc -> count(mc, "Totem", Items.TOTEM_OF_UNDYING)),
		new Def("crystals", "Kristal Sayısı", "Envanterindeki End Kristali sayısı.",
			mc -> count(mc, "Kristal", Items.END_CRYSTAL)),
		new Def("pearls", "İnci Sayısı", "Envanterindeki Ender İncisi sayısı.",
			mc -> count(mc, "İnci", Items.ENDER_PEARL)),
		new Def("gapples", "Altın Elma Sayısı", "Envanterindeki Altın Elma sayısı.",
			mc -> count(mc, "Altın Elma", Items.GOLDEN_APPLE)),
		new Def("arrows", "Ok Sayısı", "Envanterindeki ok sayısı.",
			mc -> count(mc, "Ok", Items.ARROW)),
		new Def("players", "Oyuncu Sayısı", "Yakınındaki (yüklü bölgedeki) oyuncu sayısını gösterir.",
			mc -> "Oyuncular: " + mc.world.getPlayers().size()),
		new Def("entities", "Varlık Sayacı", "Yüklü bölgedeki canlı ve varlık sayısını gösterir (performans için).", mc -> {
			int n = 0;
			for (var e : mc.world.getEntities()) {
				n++;
			}
			return "Varlık: " + n;
		}),
		new Def("angles", "Bakış Açısı", "Yaw ve pitch açılarını gösterir.",
			mc -> String.format("Yaw %.1f  Pitch %.1f", net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw()), mc.player.getPitch())),
		new Def("nearest", "En Yakın Oyuncu", "Sana en yakın diğer oyuncunun adını ve uzaklığını gösterir.", mc -> {
			net.minecraft.entity.player.PlayerEntity best = null;
			double bd = Double.MAX_VALUE;
			for (var o : mc.world.getPlayers()) {
				if (o == mc.player) {
					continue;
				}
				double d = o.squaredDistanceTo(mc.player);
				if (d < bd) {
					bd = d;
					best = o;
				}
			}
			return best == null ? "" : "En yakın: " + best.getName().getString() + "  " + Math.round(Math.sqrt(bd)) + "m";
		})
	);

	private static final java.util.Set<String> HIDDEN = java.util.Set.of("Varlık Sayacı", "Bakış Açısı", "En Yakın Oyuncu");

	public static boolean isHidden(String label) {
		return HIDDEN.contains(label);
	}

	private MiniHud() {
	}

	public static boolean isLabel(String n) {
		for (Def d : DEFS) {
			if (d.label().equals(n)) {
				return true;
			}
		}
		return false;
	}

	public static boolean on(String id) {
		Boolean b = Config.get().miniOn.get(id);
		return b != null && b;
	}

	public static void set(String id, boolean v) {
		Config.get().miniOn.put(id, v);
		Config.markDirty();
	}

	private static int index(String id) {
		for (int i = 0; i < DEFS.size(); i++) {
			if (DEFS.get(i).id().equals(id)) {
				return i;
			}
		}
		return 0;
	}

	public static double defX(String id) {
		return 1 + (index(id) / 12) * 25;
	}

	public static double defY(String id) {
		return 10 + (index(id) % 12) * 7;
	}

	public static double x(String id) {
		Double v = Config.get().miniX.get(id);
		return v == null ? defX(id) : v;
	}

	public static double y(String id) {
		Double v = Config.get().miniY.get(id);
		return v == null ? defY(id) : v;
	}

	public static void setX(String id, double v) {
		Config.get().miniX.put(id, v);
	}

	public static void setY(String id, double v) {
		Config.get().miniY.put(id, v);
	}

	public static void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c, Def d,
							boolean show, int sw, int sh) {
		if (mc.world != lastWorld) {
			lastWorld = mc.world;
			joinMs = System.currentTimeMillis();
		}
		if (!show || !on(d.id())) {
			return;
		}
		String s;
		try {
			s = d.text().apply(mc);
		} catch (Throwable e) {
			return;
		}
		if (s == null || s.isEmpty()) {
			return;
		}
		int pad = 4;
		int w = tr.getWidth(s) + pad * 2 + 2;
		int h = 8 + pad * 2 - 1;
		HudLayout.seen(d.gid(), w, h);
		int x = Hud.place(x(d.id()), sw, w);
		int y = Hud.place(y(d.id()), sh, h);
		Hud.panel(ctx, x, y, w, h, 1.0, c.hudBackground);
		ctx.drawTextWithShadow(tr, s, x + pad + 2, y + pad, Hud.argb(0xFFFFFF, 1.0));
	}
}
