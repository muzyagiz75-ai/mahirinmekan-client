package com.mahirinmekan.plugin;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Mahir'in Mekan: para kazan, mağazadan X-Ray gibi süreli yetenekler satın al. */
public final class MahirinMekan extends JavaPlugin implements Listener {
	private static final String PREFIX = ChatColor.GOLD + "[Mekan] " + ChatColor.RESET;

	/** Mağazadaki yetenek sırası ve simgesi. */
	private static final Map<String, Material> PERKS = new LinkedHashMap<>();

	static {
		PERKS.put("xray", Material.DIAMOND);
		PERKS.put("nightvision", Material.GOLDEN_CARROT);
		PERKS.put("speed", Material.SUGAR);
		PERKS.put("haste", Material.GOLDEN_PICKAXE);
		PERKS.put("fly", Material.FEATHER);
	}

	private static final class ShopHolder implements InventoryHolder {
		@Override
		public Inventory getInventory() {
			return null;
		}
	}

	private File dataFile;
	private YamlConfiguration data;
	/** Oyuncu -> (konum anahtarı -> parlayan görüntü). */
	private final Map<UUID, Map<Long, BlockDisplay>> glow = new HashMap<>();
	private int tick;
	private final Map<UUID, Location> lastScanLoc = new HashMap<>();
	private final Map<UUID, Integer> lastScanTick = new HashMap<>();
	private final Set<String> placed = new HashSet<>();

	@Override
	public void onEnable() {
		saveDefaultConfig();
		dataFile = new File(getDataFolder(), "data.yml");
		data = YamlConfiguration.loadConfiguration(dataFile);
		getServer().getPluginManager().registerEvents(this, this);
		getServer().getScheduler().runTaskTimer(this, this::everySecond, 20L, 20L);
		getLogger().info("Mahir'in Mekan mağaza plugin'i açıldı.");
	}

	@Override
	public void onDisable() {
		for (UUID id : new ArrayList<>(glow.keySet())) {
			clearGlow(id);
		}
		save();
	}

	// ---- Yardımcılar ----
	private void msg(CommandSender s, String m) {
		s.sendMessage(PREFIX + ChatColor.translateAlternateColorCodes('&', m));
	}

	private String color(String s) {
		return ChatColor.translateAlternateColorCodes('&', s);
	}

	private void save() {
		try {
			data.save(dataFile);
		} catch (IOException e) {
			getLogger().warning("data.yml kaydedilemedi: " + e.getMessage());
		}
	}

	private long balance(UUID id) {
		return data.getLong("balance." + id, getConfig().getLong("start-balance", 100));
	}

	private void setBalance(UUID id, long v) {
		data.set("balance." + id, Math.max(0L, v));
	}

	private long expiry(UUID id, String perk) {
		return data.getLong("perks." + id + "." + perk, 0L);
	}

	private boolean active(UUID id, String perk) {
		return expiry(id, perk) > System.currentTimeMillis();
	}

	/** Son satın alımlara göre artan fiyat. Sayaç 10 dakikada bir 1 azalır. */
	private int recent(UUID id, String perk) {
		long last = data.getLong("buys." + id + "." + perk + ".t", 0L);
		int n = data.getInt("buys." + id + "." + perk + ".n", 0);
		long decay = (System.currentTimeMillis() - last) / 600_000L;
		return (int) Math.max(0L, n - decay);
	}

	private long priceOf(UUID id, String perk) {
		long base = getConfig().getLong("perks." + perk + ".price", 100);
		double step = getConfig().getDouble("price-step", 0.25);
		return Math.round(base * (1.0 + step * recent(id, perk)));
	}

	private static String fmt(long ms) {
		long s = Math.max(0L, ms / 1000L);
		return String.format("%d:%02d", s / 60L, s % 60L);
	}

	// ---- Para kazanma ----
	private boolean mayEarn(Player p) {
		return !getConfig().getBoolean("earn.survival-only", true) || p.getGameMode() == GameMode.SURVIVAL;
	}

	private static boolean isOre(Material m) {
		return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
	}

	private static String pkey(org.bukkit.block.Block b) {
		return b.getWorld().getUID() + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ();
	}

	@EventHandler(ignoreCancelled = true)
	public void onPlace(BlockPlaceEvent e) {
		if (isOre(e.getBlockPlaced().getType()) && getConfig().getBoolean("earn.deny-placed", true)) {
			if (placed.size() > 20000) {
				placed.clear();
			}
			placed.add(pkey(e.getBlockPlaced()));
		}
	}

	private long oreValue(Material m) {
		String n = m.name().replace("DEEPSLATE_", "");
		return getConfig().getLong("earn.ore." + n, getConfig().getLong("earn.ore-default", 2));
	}

	@EventHandler(ignoreCancelled = true)
	public void onBreak(BlockBreakEvent e) {
		Player p = e.getPlayer();
		Material m = e.getBlock().getType();
		if (!isOre(m) || !mayEarn(p)) {
			return;
		}
		if (placed.remove(pkey(e.getBlock()))) {
			return;
		}
		long add = oreValue(m);
		setBalance(p.getUniqueId(), balance(p.getUniqueId()) + add);
		p.sendActionBar(color("&6+" + add + " Mekan Parası"));
	}

	@EventHandler
	public void onKill(EntityDeathEvent e) {
		Player p = e.getEntity().getKiller();
		if (p == null || !mayEarn(p)) {
			return;
		}
		String t = e.getEntityType().name();
		long add;
		if (getConfig().contains("earn.mob." + t)) {
			add = getConfig().getLong("earn.mob." + t);
		} else if (e.getEntity() instanceof Monster) {
			add = getConfig().getLong("earn.mob-default", 3);
		} else {
			return;
		}
		setBalance(p.getUniqueId(), balance(p.getUniqueId()) + add);
		p.sendActionBar(color("&6+" + add + " Mekan Parası"));
	}

	// ---- Mağaza ----
	private void openShop(Player p) {
		Inventory inv = Bukkit.createInventory(new ShopHolder(), 27, color("&6Mahir'in Mekan Mağazası"));
		int slot = 11;
		for (Map.Entry<String, Material> en : PERKS.entrySet()) {
			String id = en.getKey();
			ConfigurationSection cs = getConfig().getConfigurationSection("perks." + id);
			if (cs == null) {
				continue;
			}
			ItemStack it = new ItemStack(en.getValue());
			ItemMeta meta = it.getItemMeta();
			meta.setDisplayName(color(cs.getString("name", id)));
			List<String> lore = new ArrayList<>();
			lore.add(color("&7Süre: &f" + cs.getInt("minutes", 5) + " dk"));
			lore.add(color("&7Fiyat: &6" + priceOf(p.getUniqueId(), id) + " Mekan Parası"));
			if (recent(p.getUniqueId(), id) > 0) {
				lore.add(color("&8Sık aldığın için fiyat arttı, zamanla düşer."));
			}
			if (active(p.getUniqueId(), id)) {
				lore.add(color("&aAktif, kalan: &f" + fmt(expiry(p.getUniqueId(), id) - System.currentTimeMillis())));
				lore.add(color("&7Tekrar alırsan süre uzar."));
			}
			lore.add("");
			lore.add(color("&eSatın almak için tıkla"));
			meta.setLore(lore);
			it.setItemMeta(meta);
			inv.setItem(slot++, it);
		}
		ItemStack info = new ItemStack(Material.GOLD_INGOT);
		ItemMeta im = info.getItemMeta();
		im.setDisplayName(color("&6Bakiyen: &f" + balance(p.getUniqueId())));
		im.setLore(List.of(color("&7Maden kırarak ve canavar"), color("&7öldürerek para kazanırsın.")));
		info.setItemMeta(im);
		inv.setItem(22, info);
		p.openInventory(inv);
	}

	@EventHandler
	public void onClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof ShopHolder)) {
			return;
		}
		e.setCancelled(true);
		if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) {
			return;
		}
		int idx = e.getSlot() - 11;
		if (idx < 0 || idx >= PERKS.size()) {
			return;
		}
		String id = new ArrayList<>(PERKS.keySet()).get(idx);
		buy(p, id);
		openShop(p);
	}

	private void buy(Player p, String id) {
		ConfigurationSection cs = getConfig().getConfigurationSection("perks." + id);
		if (cs == null) {
			return;
		}
		UUID u = p.getUniqueId();
		long price = priceOf(u, id);
		if (balance(u) < price) {
			msg(p, "&cYetersiz para. Gerekli: &f" + price + "&c, bakiyen: &f" + balance(u));
			return;
		}
		long now = System.currentTimeMillis();
		long base = Math.max(now, expiry(u, id));
		long until = base + cs.getInt("minutes", 5) * 60_000L;
		setBalance(u, balance(u) - price);
		data.set("buys." + u + "." + id + ".n", recent(u, id) + 1);
		data.set("buys." + u + "." + id + ".t", now);
		data.set("perks." + u + "." + id, until);
		save();
		apply(p, id);
		msg(p, "&aSatın alındı: " + color(cs.getString("name", id)) + " &7(kalan " + fmt(until - now) + ")");
	}

	// ---- Yetenekleri uygulama ----
	private void apply(Player p, String id) {
		long left = expiry(p.getUniqueId(), id) - System.currentTimeMillis();
		if (left <= 0) {
			return;
		}
		int ticks = (int) Math.min(Integer.MAX_VALUE, left / 50L);
		switch (id) {
			case "nightvision" -> p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, ticks, 0, false, false, true));
			case "speed" -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 1, false, false, true));
			case "haste" -> p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, ticks, 1, false, false, true));
			case "fly" -> p.setAllowFlight(true);
			default -> {
			}
		}
	}

	private void remove(Player p, String id) {
		switch (id) {
			case "nightvision" -> p.removePotionEffect(PotionEffectType.NIGHT_VISION);
			case "speed" -> p.removePotionEffect(PotionEffectType.SPEED);
			case "haste" -> p.removePotionEffect(PotionEffectType.HASTE);
			case "fly" -> {
				if (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE) {
					boolean air = p.isFlying() || !p.isOnGround();
					p.setFlying(false);
					p.setAllowFlight(false);
					if (air) {
						// Havadayken süre bitince hasar almasın: 8 sn yavaş düşme
						p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 160, 0, false, false, true));
					}
				}
			}
			case "xray" -> clearGlow(p.getUniqueId());
			default -> {
			}
		}
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent e) {
		Player p = e.getPlayer();
		for (String id : PERKS.keySet()) {
			if (active(p.getUniqueId(), id)) {
				apply(p, id);
			}
		}
	}

	/** Dünya/mod/yeniden doğma uçuş iznini sıfırlar; sunucu atmasın diye hemen geri açılır. */
	private void reapplyLater(Player p) {
		getServer().getScheduler().runTaskLater(this, () -> {
			if (p.isOnline()) {
				for (String id : PERKS.keySet()) {
					if (active(p.getUniqueId(), id)) {
						apply(p, id);
					}
				}
			}
		}, 2L);
	}

	@EventHandler
	public void onWorld(PlayerChangedWorldEvent e) {
		reapplyLater(e.getPlayer());
	}

	@EventHandler
	public void onRespawn(PlayerRespawnEvent e) {
		reapplyLater(e.getPlayer());
	}

	@EventHandler
	public void onGm(PlayerGameModeChangeEvent e) {
		reapplyLater(e.getPlayer());
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent e) {
		clearGlow(e.getPlayer().getUniqueId());
		save();
	}

	private void everySecond() {
		tick++;
		for (Player p : Bukkit.getOnlinePlayers()) {
			UUID u = p.getUniqueId();
			for (String id : PERKS.keySet()) {
				long ex = expiry(u, id);
				if (ex == 0L) {
					continue;
				}
				if (ex <= System.currentTimeMillis()) {
					data.set("perks." + u + "." + id, null);
					remove(p, id);
					msg(p, "&7Yeteneğin süresi bitti: " + color(getConfig().getString("perks." + id + ".name", id)));
				} else if (!id.equals("xray") && !id.equals("fly")) {
					PotionEffectType t = id.equals("nightvision") ? PotionEffectType.NIGHT_VISION
						: id.equals("speed") ? PotionEffectType.SPEED : PotionEffectType.HASTE;
					if (!p.hasPotionEffect(t)) {
						apply(p, id);
					}
				} else if (id.equals("fly") && !p.getAllowFlight()) {
					apply(p, id);
				}
			}
			if (active(u, "xray")) {
				Location now = p.getLocation();
				Location prev = lastScanLoc.get(u);
				int lt = lastScanTick.getOrDefault(u, -100);
				boolean moved = prev == null || prev.getWorld() != now.getWorld() || prev.distanceSquared(now) >= 9.0;
				if (moved ? tick - lt >= 2 : tick - lt >= 5) {
					lastScanLoc.put(u, now.clone());
					lastScanTick.put(u, tick);
					refreshGlow(p);
				}
			} else if (glow.containsKey(u)) {
				clearGlow(u);
			}
		}
	}

	// ---- X-Ray: yakındaki madenleri sadece satın alan oyuncuya parlat ----
	private static long key(int x, int y, int z) {
		return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
	}

	private static Color glowColor(Material m) {
		String n = m.name();
		if (n.contains("DIAMOND")) {
			return Color.AQUA;
		}
		if (n.contains("EMERALD")) {
			return Color.LIME;
		}
		if (n.contains("GOLD")) {
			return Color.YELLOW;
		}
		if (n.contains("REDSTONE")) {
			return Color.RED;
		}
		if (n.contains("LAPIS")) {
			return Color.BLUE;
		}
		if (n.contains("IRON") || n.contains("COPPER")) {
			return Color.ORANGE;
		}
		if (m == Material.ANCIENT_DEBRIS) {
			return Color.PURPLE;
		}
		return Color.WHITE;
	}

	private void refreshGlow(Player p) {
		World w = p.getWorld();
		int r = Math.max(4, Math.min(24, getConfig().getInt("perks.xray.radius", 12)));
		int max = Math.max(10, getConfig().getInt("perks.xray.max-ores", 150));
		Location c = p.getLocation();
		int cx = c.getBlockX(), cy = c.getBlockY(), cz = c.getBlockZ();
		Map<Long, BlockDisplay> mine = glow.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());

		Set<Long> seen = new HashSet<>();
		int found = 0;
		for (int x = cx - r; x <= cx + r && found < max; x++) {
			for (int z = cz - r; z <= cz + r && found < max; z++) {
				if (!w.isChunkLoaded(x >> 4, z >> 4)) {
					continue;
				}
				for (int y = Math.max(w.getMinHeight(), cy - r); y <= Math.min(w.getMaxHeight() - 1, cy + r); y++) {
					Material m = w.getBlockAt(x, y, z).getType();
					if (!isOre(m)) {
						continue;
					}
					long k = key(x, y, z);
					seen.add(k);
					found++;
					if (!mine.containsKey(k)) {
						final Material fm = m;
						BlockDisplay d = w.spawn(new Location(w, x, y, z), BlockDisplay.class, bd -> {
							bd.setBlock(fm.createBlockData());
							bd.setGlowing(true);
							bd.setGlowColorOverride(glowColor(fm));
							bd.setTransformation(new Transformation(new Vector3f(-0.002f, -0.002f, -0.002f), new AxisAngle4f(),
								new Vector3f(1.004f, 1.004f, 1.004f), new AxisAngle4f()));
							bd.setVisibleByDefault(false);
							bd.setPersistent(false);
						});
						p.showEntity(this, d);
						mine.put(k, d);
					}
					if (found >= max) {
						break;
					}
				}
			}
		}
		// Artık maden olmayan ya da menzil dışı kalanları kaldır
		mine.entrySet().removeIf(en -> {
			boolean gone = !seen.contains(en.getKey()) || en.getValue().getWorld() != w;
			if (gone) {
				en.getValue().remove();
			}
			return gone;
		});
	}

	private void clearGlow(UUID id) {
		lastScanLoc.remove(id);
		lastScanTick.remove(id);
		Map<Long, BlockDisplay> m = glow.remove(id);
		if (m != null) {
			for (BlockDisplay d : m.values()) {
				d.remove();
			}
		}
	}

	// ---- Komutlar ----
	@Override
	public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
		String c = cmd.getName().toLowerCase(Locale.ROOT);
		if (c.equals("paraver")) {
			if (a.length < 2) {
				msg(sender, "&eKullanım: /paraver <oyuncu> <miktar>");
				return true;
			}
			Player t = getServer().getPlayerExact(a[0]);
			long n = parse(a[1]);
			if (t == null || n <= 0) {
				msg(sender, "&cOyuncu bulunamadı ya da miktar geçersiz.");
				return true;
			}
			setBalance(t.getUniqueId(), balance(t.getUniqueId()) + n);
			save();
			msg(sender, "&a" + t.getName() + " oyuncusuna &f" + n + " &averildi.");
			msg(t, "&a+" + n + " Mekan Parası aldın.");
			return true;
		}
		if (!(sender instanceof Player p)) {
			sender.sendMessage("Bu komutu sadece oyuncular kullanabilir.");
			return true;
		}
		UUID id = p.getUniqueId();
		switch (c) {
			case "magaza" -> openShop(p);
			case "para" -> msg(p, "&7Bakiyen: &6" + balance(id) + " Mekan Parası");
			case "pay" -> {
				if (a.length < 2) {
					msg(p, "&eKullanım: /pay <oyuncu> <miktar>");
					return true;
				}
				Player t = getServer().getPlayerExact(a[0]);
				long n = parse(a[1]);
				if (t == null || t == p || n <= 0) {
					msg(p, "&cOyuncu bulunamadı ya da miktar geçersiz.");
					return true;
				}
				if (balance(id) < n) {
					msg(p, "&cYeterli paran yok.");
					return true;
				}
				setBalance(id, balance(id) - n);
				setBalance(t.getUniqueId(), balance(t.getUniqueId()) + n);
				save();
				msg(p, "&a" + t.getName() + " oyuncusuna &f" + n + " &agönderdin.");
				msg(t, "&a" + p.getName() + " sana &f" + n + " &aMekan Parası gönderdi.");
			}
			case "fiyatlar" -> {
				ConfigurationSection sec = getConfig().getConfigurationSection("sell");
				if (sec == null) {
					msg(p, "&7Satış listesi boş.");
					return true;
				}
				List<String> l = new ArrayList<>();
				for (String k : sec.getKeys(false)) {
					l.add("&f" + k.toLowerCase(Locale.ROOT).replace('_', ' ') + " &6" + sec.getLong(k));
				}
				msg(p, "&7Satış fiyatları (tanesi): " + String.join("&7, ", l));
			}
			case "sat" -> {
				ItemStack hand = p.getInventory().getItemInMainHand();
				if (hand.getType().isAir()) {
					msg(p, "&cElinde eşya yok.");
					return true;
				}
				long unit = getConfig().getLong("sell." + hand.getType().name(), -1L);
				if (unit < 0) {
					msg(p, "&cBu eşya satılamıyor. &7/fiyatlar ile bak.");
					return true;
				}
				Material mt = hand.getType();
				int count = 0;
				if (a.length > 0 && a[0].equalsIgnoreCase("hepsi")) {
					for (int i = 0; i < p.getInventory().getSize(); i++) {
						ItemStack it = p.getInventory().getItem(i);
						if (it != null && it.getType() == mt && !it.hasItemMeta()) {
							count += it.getAmount();
							p.getInventory().setItem(i, null);
						}
					}
				} else if (!hand.hasItemMeta()) {
					count = hand.getAmount();
					p.getInventory().setItemInMainHand(null);
				}
				if (count <= 0) {
					msg(p, "&cBu eşya satılamıyor (özel isimli eşya).");
					return true;
				}
				long total = unit * count;
				setBalance(id, balance(id) + total);
				save();
				msg(p, "&a" + count + " adet satıldı: &6+" + total + " Mekan Parası");
			}
			case "baltop" -> {
				ConfigurationSection sec = data.getConfigurationSection("balance");
				if (sec == null) {
					msg(p, "&7Henüz kimse yok.");
					return true;
				}
				List<Map.Entry<String, Object>> es = new ArrayList<>(sec.getValues(false).entrySet());
				es.sort((x, y) -> Long.compare(((Number) y.getValue()).longValue(), ((Number) x.getValue()).longValue()));
				msg(p, "&6En zengin oyuncular:");
				int rank = 1;
				for (Map.Entry<String, Object> en : es) {
					if (rank > 10) {
						break;
					}
					OfflinePlayer op = Bukkit.getOfflinePlayer(UUID.fromString(en.getKey()));
					String nm = op.getName() == null ? "?" : op.getName();
					p.sendMessage(color("&e" + rank + ". &f" + nm + " &6" + ((Number) en.getValue()).longValue()));
					rank++;
				}
			}
			case "yeteneklerim" -> {
				boolean any = false;
				for (String perk : PERKS.keySet()) {
					if (active(id, perk)) {
						any = true;
						msg(p, color(getConfig().getString("perks." + perk + ".name", perk))
							+ "&7: kalan &f" + fmt(expiry(id, perk) - System.currentTimeMillis()));
					}
				}
				if (!any) {
					msg(p, "&7Aktif yeteneğin yok. &e/magaza &7ile satın al.");
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private static long parse(String s) {
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			return -1L;
		}
	}
}
