package com.example.utilclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Economy: SMP sunucularındaki ihale (açık artırma / pazar) menüsünü açtığında eşyaların fiyatlarını öğrenir
 * ve eşyanın üzerine gelince "İhale: X" yazar. İhalede hiç görülmemiş eşya için "İhale: Bilinmiyor" yazar.
 * Sadece ihale menüsü görülmüş sunucularda gösterilir. Fiyatlar sunucu başına config/mahirinmekan_economy.json'da tutulur.
 */
public final class Economy {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Pattern PRICE = Pattern.compile(
		"(?i)(fiyat|price|bedel|ücret|ucret|cost|başlangıç|teklif)[^0-9]{0,24}([0-9][0-9.,]*)\\s*([kKmMbB]?)");
	private static final Pattern ORDER_PRICE = Pattern.compile(
		"(?i)(ödeme|pays?|payment|reward|ödül|offer|bid|teklif|per item|her biri|tane başı|fiyat|price|bedel)[^0-9]{0,24}([0-9][0-9.,]*)\\s*([kKmMbB]?)");
	private static final Pattern DOLLAR = Pattern.compile(
		"(?i)(?:[$₺€£¢⛁💰]\\s*([0-9][0-9.,]*)\\s*([kKmMbB]?)|([0-9][0-9.,]*)\\s*([kKmMbB]?)\\s*(?:[$₺€£]|coins?|coin|para|tl\\b|altın|altin|gold|credits?|gem|elmas))");
	private static final String[] ORDER_WORDS = {"order", "sipariş", "siparis", "buy request", "bounty"};
	private static final String[] AUCTION_WORDS = {"ihale", "auction", "açık artırma", "acik artirma", "/ah", "bazaar", "listing", "ilan", "market", "pazar", "shop", "mağaza", "magaza", "satış", "satis"};
	/** Bunlar sıradan depolama/eşya menüleridir; asla taranmaz. */
	private static final String[] STORAGE_WORDS = {"chest", "sandık", "sandik", "barrel", "varil", "shulker", "ender", "hopper", "dropper", "dispenser", "furnace", "fırın", "crafting", "anvil", "enchant"};

	/** sunucu -> (eşya id -> birim fiyat). Sunucu anahtarı varsa o sunucuda ihale var demektir. */
	private static Map<String, Map<String, Double>> data = new HashMap<>();
	private static final String ORDER_SUFFIX = "|order";
	private static boolean loaded;
	private static boolean dirty;
	private static int scanCd;
	private static boolean inAuction;
	private static boolean inOrder;
	private static String announced = "";
	private static String noticeTitle = "";
	private static String noticeSub = "";
	private static String noticeSub2 = "";
	private static boolean noticeOrder;
	private static String lastDebugTitle = "";
	private static long noticeAt;

	private Economy() {
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> {
			try {
				tooltip(stack, lines);
			} catch (Throwable ignored) {
			}
		});
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("mahirinmekan_economy.json");
	}

	private static void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		try {
			Path p = path();
			if (Files.exists(p)) {
				Map<String, Map<String, Double>> m = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8),
					new TypeToken<Map<String, Map<String, Double>>>() { }.getType());
				if (m != null) {
					data = m;
				}
			}
		} catch (Exception e) {
			System.err.println("[MahirinMekan] Economy verisi okunamadı: " + e);
		}
	}

	public static void save() {
		if (!dirty) {
			return;
		}
		try {
			Files.writeString(path(), GSON.toJson(data), StandardCharsets.UTF_8);
			dirty = false;
		} catch (Exception e) {
			System.err.println("[MahirinMekan] Economy verisi kaydedilemedi: " + e);
		}
	}

	private static String server(MinecraftClient mc) {
		if (mc.getCurrentServerEntry() == null) {
			return null;
		}
		return mc.getCurrentServerEntry().address.toLowerCase(Locale.ROOT);
	}

	/** Bu sunucudaki kayıtlı fiyatları siler (menüden). */
	public static void clearCurrent() {
		load();
		MinecraftClient mc = MinecraftClient.getInstance();
		String s = server(mc);
		if (s != null) {
			boolean a = data.remove(s) != null;
			boolean b = data.remove(s + ORDER_SUFFIX) != null;
			if (a || b) {
				dirty = true;
				save();
			}
		}
		if (mc.player != null) {
			mc.player.sendMessage(Lang.lit("Economy: bu sunucunun fiyatları silindi"), true);
		}
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		if (!c.ecoEnabled || mc.player == null) {
			inAuction = false;
			return;
		}
		load();
		String srv = server(mc);
		if (srv == null || !(mc.currentScreen instanceof HandledScreen<?> hs)) {
			inAuction = false;
			inOrder = false;
			announced = "";
			return;
		}
		String title = hs.getTitle().getString().toLowerCase(Locale.ROOT);
		boolean storage = false;
		for (String w : STORAGE_WORDS) {
			if (title.contains(w)) {
				storage = true;
				break;
			}
		}
		boolean ord = false;
		for (String w : ORDER_WORDS) {
			if (!storage && title.contains(w)) {
				ord = true;
				break;
			}
		}
		boolean auc = false;
		if (!ord && !storage) {
			for (String w : AUCTION_WORDS) {
				if (title.contains(w)) {
					auc = true;
					break;
				}
			}
		}
		if (!auc && !ord && !storage && looksLikeShop(hs, mc)) {
			// Başlık tanınmasa bile içinde fiyat satırlı birçok eşya varsa ihale menüsü say.
			auc = true;
		}
		inAuction = auc;
		inOrder = ord;
		if (c.huntDebug && !title.equals(lastDebugTitle)) {
			lastDebugTitle = title;
			debugNotice(hs, title, auc ? "İhale" : (ord ? "Order" : "Tanınmadı"), mc);
		}
		if (!(auc || ord)) {
			announced = "";
		}
		if (!(auc || ord) || !c.ecoLearn || ++scanCd < 10) {
			return;
		}
		scanCd = 0;
		String key = ord ? srv + ORDER_SUFFIX : srv;
		Map<String, Double> prices = data.get(key);
		if (prices == null) {
			prices = new HashMap<>();
			data.put(key, prices);
			dirty = true;
		}
		Map<String, Double> seen = new HashMap<>();
		for (Slot slot : hs.getScreenHandler().slots) {
			if (slot.inventory == mc.player.getInventory()) {
				continue;
			}
			ItemStack st = slot.getStack();
			if (st.isEmpty()) {
				continue;
			}
			LoreComponent lore = st.get(DataComponentTypes.LORE);
			if (lore == null) {
				continue;
			}
			double total = -1;
			for (Text line : lore.lines()) {
				String str = line.getString();
				Matcher m = (ord ? ORDER_PRICE : PRICE).matcher(str);
				if (m.find()) {
					total = parse(m.group(2), m.group(3));
					break;
				}
				{
					Matcher d = DOLLAR.matcher(str);
					if (d.find()) {
						total = d.group(1) != null ? parse(d.group(1), d.group(2)) : parse(d.group(3), d.group(4));
						break;
					}
				}
			}
			if (total <= 0) {
				continue;
			}
			String id = Registries.ITEM.getId(st.getItem()).toString();
			if (ord) {
				// Order fiyatı birim (adet başı) kabul edilir; aynı eşyada en yüksek teklif alınır.
				seen.merge(id, total, Math::max);
			} else {
				double unit = total / Math.max(1, st.getCount());
				// Aynı eşyanın birden fazla ilanında en ucuzu al.
				seen.merge(id, unit, Math::min);
			}
		}
		for (Map.Entry<String, Double> e : seen.entrySet()) {
			Double old = prices.get(e.getKey());
			if (old == null || Math.abs(old - e.getValue()) > 1e-9) {
				prices.put(e.getKey(), e.getValue());
				dirty = true;
			}
		}
		String kind = ord ? "o" : "a";
		if (!seen.isEmpty() && !kind.equals(announced) && c.huntEnabled) {
			announced = kind;
			announce(ord, seen.size());
		}
	}

	private static boolean looksLikeShop(HandledScreen<?> hs, MinecraftClient mc) {
		int n = 0;
		for (Slot slot : hs.getScreenHandler().slots) {
			if (slot.inventory == mc.player.getInventory()) {
				continue;
			}
			LoreComponent lore = slot.getStack().get(DataComponentTypes.LORE);
			if (lore == null) {
				continue;
			}
			for (Text line : lore.lines()) {
				String str = line.getString();
				if (PRICE.matcher(str).find() || DOLLAR.matcher(str).find()) {
					n++;
					break;
				}
			}
			if (n >= 3) {
				return true;
			}
		}
		return false;
	}

	private static void debugNotice(HandledScreen<?> hs, String title, String kind, MinecraftClient mc) {
		String line = "";
		for (Slot slot : hs.getScreenHandler().slots) {
			if (slot.inventory == mc.player.getInventory()) {
				continue;
			}
			LoreComponent lore = slot.getStack().get(DataComponentTypes.LORE);
			if (lore == null) {
				continue;
			}
			StringBuilder sb = new StringBuilder();
			for (Text l : lore.lines()) {
				String t = l.getString().trim();
				if (!t.isEmpty() && t.matches(".*[0-9].*")) {
					if (sb.length() > 0) {
						sb.append(" | ");
					}
					sb.append(t);
					if (sb.length() > 70) {
						break;
					}
				}
			}
			if (sb.length() > 0) {
				line = sb.toString();
				break;
			}
		}
		noticeOrder = false;
		noticeTitle = "Menü: " + (title.length() > 28 ? title.substring(0, 28) : title);
		noticeSub = "Tür: " + kind;
		noticeSub2 = line.isEmpty() ? "Fiyat satırı bulunamadı" : (line.length() > 44 ? line.substring(0, 44) : line);
		noticeAt = System.currentTimeMillis();
	}

	private static void announce(boolean ord, int count) {
		noticeOrder = ord;
		noticeTitle = ord ? "Order okundu" : "İhale okundu";
		noticeSub = count + " eşya fiyatı öğrenildi";
		noticeSub2 = "";
		List<Opp> o = opportunities();
		for (Opp x : o) {
			if (x.ah() > 0) {
				noticeSub2 = "En iyi kâr: " + itemName(x.id()) + " +" + fmt(x.profit()) + "/adet";
				break;
			}
		}
		if (noticeSub2.isEmpty() && !(hasAuctionData() && hasOrderData())) {
			noticeSub2 = ord ? "Şimdi ihale menüsünü de aç" : "Şimdi order menüsünü de aç";
		}
		noticeAt = System.currentTimeMillis();
	}

	private static String itemName(String id) {
		net.minecraft.util.Identifier i = net.minecraft.util.Identifier.tryParse(id);
		if (i == null) {
			return id;
		}
		return Registries.ITEM.get(i).getName().getString();
	}

	/** Sağ tarafta kısa süre görünen "okundu" bildirimi (HUD'da ve açık menülerde). */
	public static void drawNotice(DrawContext ctx, MinecraftClient mc) {
		long age = System.currentTimeMillis() - noticeAt;
		if (noticeAt == 0 || age > 5000L || noticeTitle.isEmpty()) {
			return;
		}
		net.minecraft.client.font.TextRenderer tr = mc.textRenderer;
		String t = Lang.t(noticeTitle);
		String a = Lang.t(noticeSub);
		String b = Lang.t(noticeSub2);
		int w = Math.max(tr.getWidth(t), Math.max(tr.getWidth(a), tr.getWidth(b))) + 16;
		int h = b.isEmpty() ? 34 : 44;
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		double in = Math.min(1.0, age / 250.0);
		in = 1.0 - Math.pow(1.0 - in, 3.0);
		double out = age > 4500L ? 1.0 - (age - 4500L) / 500.0 : 1.0;
		int x = sw - 6 - (int) Math.round(w * in);
		int y = sh / 3;
		int alpha = (int) Math.round(255 * Math.max(0.0, out));
		if (alpha < 8) {
			return;
		}
		int accent = noticeOrder ? 0x55CCFF : 0xFFAA33;
		Hud.round(ctx, x, y, w, h, (Math.min(alpha, 215) << 24) | 0x10141C, 4);
		ctx.fill(x, y + 4, x + 2, y + h - 4, (alpha << 24) | accent);
		ctx.drawTextWithShadow(tr, noticeTitle, x + 8, y + 5, (alpha << 24) | accent);
		ctx.drawTextWithShadow(tr, noticeSub, x + 8, y + 16, (alpha << 24) | 0xFFFFFF);
		if (!b.isEmpty()) {
			ctx.drawTextWithShadow(tr, noticeSub2, x + 8, y + 27, (alpha << 24) | 0x66FF88);
		}
	}

	/** Bir fırsat: ihaleden al, order'a sat (veya sadece order var). */
	public record Opp(String id, double ah, double order) {
		public double profit() {
			return ah > 0 ? order - ah : 0;
		}

		public double pct() {
			return ah > 0 ? (order - ah) / ah * 100.0 : 0;
		}
	}

	public static boolean hasAuctionData() {
		load();
		String srv = server(MinecraftClient.getInstance());
		return srv != null && data.containsKey(srv);
	}

	public static boolean hasOrderData() {
		load();
		String srv = server(MinecraftClient.getInstance());
		return srv != null && data.containsKey(srv + ORDER_SUFFIX);
	}

	/** Kâra göre sıralı fırsatlar: önce ihale+order kesişimi (kârlı olanlar), sonra sadece order'ı olanlar. */
	public static List<Opp> opportunities() {
		load();
		List<Opp> out = new java.util.ArrayList<>();
		String srv = server(MinecraftClient.getInstance());
		if (srv == null) {
			return out;
		}
		Map<String, Double> ah = data.getOrDefault(srv, new HashMap<>());
		Map<String, Double> od = data.getOrDefault(srv + ORDER_SUFFIX, new HashMap<>());
		List<Opp> flips = new java.util.ArrayList<>();
		List<Opp> only = new java.util.ArrayList<>();
		for (Map.Entry<String, Double> e : od.entrySet()) {
			Double a = ah.get(e.getKey());
			if (a == null) {
				only.add(new Opp(e.getKey(), -1, e.getValue()));
			} else if (e.getValue() > a) {
				flips.add(new Opp(e.getKey(), a, e.getValue()));
			}
		}
		flips.sort((x, y) -> Double.compare(y.profit(), x.profit()));
		only.sort((x, y) -> Double.compare(y.order(), x.order()));
		out.addAll(flips);
		out.addAll(only);
		return out;
	}

	public static String money(double v) {
		return fmt(v);
	}

	/** "1.250", "1,250", "1.5k", "2m" gibi yazıları sayıya çevirir. */
	static double parse(String num, String suffix) {
		String n = num.replaceAll("[.,]+$", "");
		double mul = 1;
		switch (suffix.toLowerCase(Locale.ROOT)) {
			case "k" -> mul = 1_000;
			case "m" -> mul = 1_000_000;
			case "b" -> mul = 1_000_000_000;
			default -> { }
		}
		try {
			if (mul > 1) {
				return Double.parseDouble(n.replace(',', '.')) * mul;
			}
			int dots = n.length() - n.replace(".", "").length();
			int commas = n.length() - n.replace(",", "").length();
			if (dots > 0 && commas > 0) {
				int lastDot = n.lastIndexOf('.');
				int lastCom = n.lastIndexOf(',');
				if (lastDot > lastCom) {
					return Double.parseDouble(n.replace(",", ""));
				}
				return Double.parseDouble(n.replace(".", "").replace(',', '.'));
			}
			if (dots + commas > 1) {
				return Double.parseDouble(n.replace(".", "").replace(",", ""));
			}
			if (dots + commas == 1) {
				char sep = dots == 1 ? '.' : ',';
				int idx = n.indexOf(sep);
				// "1.250" -> 3 haneli ise binlik ayracı say
				if (n.length() - idx - 1 == 3) {
					return Double.parseDouble(n.replace(String.valueOf(sep), ""));
				}
				return Double.parseDouble(n.replace(',', '.'));
			}
			return Double.parseDouble(n);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static String fmt(double v) {
		if (v >= 1_000_000) {
			return trim(v / 1_000_000) + "M";
		}
		if (v >= 1_000) {
			return trim(v / 1_000) + "K";
		}
		return trim(v);
	}

	private static String trim(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v);
	}

	private static void tooltip(ItemStack stack, List<Text> lines) {
		Config c = Config.get();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!c.ecoEnabled || stack.isEmpty() || inAuction || inOrder) {
			return;
		}
		load();
		String srv = server(mc);
		Map<String, Double> prices = srv == null ? null : data.get(srv);
		if (prices == null) {
			return; // bu sunucuda ihale görülmemiş: hiçbir şey yazma
		}
		String itemId = Registries.ITEM.getId(stack.getItem()).toString();
		Map<String, Double> ords = data.get(srv + ORDER_SUFFIX);
		Double ordPrice = ords == null ? null : ords.get(itemId);
		Double unit = prices.get(itemId);
		if (c.huntEnabled && ordPrice != null) {
			lines.add(Lang.lit("Order: " + fmt(ordPrice)).formatted(Formatting.AQUA));
			if (unit != null && ordPrice > unit) {
				lines.add(Lang.lit("Kâr: +" + fmt(ordPrice - unit) + " / adet (ihaleden al → order'a sat)").formatted(Formatting.GREEN));
			}
		}
		if (unit == null) {
			lines.add(Lang.lit("İhale: Bilinmiyor").formatted(Formatting.GRAY));
			return;
		}
		String s = "İhale: " + fmt(unit) + (stack.getCount() > 1 ? " (adet) • " + fmt(unit * stack.getCount()) + " (toplam)" : "");
		lines.add(Lang.lit(s).formatted(Formatting.GOLD));
	}
}
