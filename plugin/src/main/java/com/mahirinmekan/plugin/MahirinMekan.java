package com.mahirinmekan.plugin;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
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
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.entity.Entity;
import org.bukkit.Particle;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EntityType;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.Sound;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.meta.SkullMeta;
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
import java.util.Collections;
import java.util.Random;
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
		PERKS.put("reach", Material.STICK);
		PERKS.put("fly", Material.FEATHER);
		PERKS.put("speed", Material.SUGAR);
		PERKS.put("haste", Material.GOLDEN_PICKAXE);
		PERKS.put("jump", Material.RABBIT_FOOT);
		PERKS.put("strength", Material.IRON_SWORD);
		PERKS.put("resist", Material.NAUTILUS_SHELL);
		PERKS.put("nofall", Material.SLIME_BALL);
		PERKS.put("magnet", Material.IRON_INGOT);
	}

	/** İksir etkisi olan yetenekler: id -> (etki, seviye). */
	private static final Map<String, PotionEffectType> EFFECTS = new LinkedHashMap<>();
	private static final Map<String, Integer> AMPS = new HashMap<>();

	static {
		EFFECTS.put("speed", PotionEffectType.SPEED);
		AMPS.put("speed", 1);
		EFFECTS.put("haste", PotionEffectType.HASTE);
		AMPS.put("haste", 1);
		EFFECTS.put("jump", PotionEffectType.JUMP_BOOST);
		AMPS.put("jump", 2);
		EFFECTS.put("strength", PotionEffectType.STRENGTH);
		AMPS.put("strength", 1);
		EFFECTS.put("resist", PotionEffectType.RESISTANCE);
		AMPS.put("resist", 1);
	}

	/** Mağaza yuvaları (45'lik envanter). */
	private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

	private static final List<String> WEAPONS = List.of("mekan_kilici", "simsek_kilici", "mekan_baltasi", "mekan_yayi");
	private static final List<String> TOOLS = List.of("kazma3", "kurek3");
	private static final List<String> EXTRAS = List.of("zirh_seti", "sandik_kucuk", "sandik_buyuk", "spawner_inek", "spawner_zombi", "spawner_iskelet", "spawner_orumcek");

	private static final class MenuHolder implements InventoryHolder {
		@Override
		public Inventory getInventory() {
			return null;
		}
	}

	private static final class ShopHolder implements InventoryHolder {
		final String cat;

		ShopHolder(String cat) {
			this.cat = cat;
		}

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
		loadIcons();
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
		for (Player pl : Bukkit.getOnlinePlayers()) {
			setReach(pl, false);
			if (pl.getOpenInventory().getTopInventory().getHolder() instanceof GuiHolder gh && gh.type.equals("sell")) {
				giveBackSell(pl, pl.getOpenInventory().getTopInventory());
			}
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
	private void openPerks(Player p) {
		Inventory inv = Bukkit.createInventory(new ShopHolder("perks"), 45, color("&6Mağaza &8» &bYetenekler"));
		int si = 0;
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
			if (si < SLOTS.length) {
				perkIcon(it, id);
				inv.setItem(SLOTS[si++], it);
			}
		}
		ItemStack info = new ItemStack(Material.GOLD_INGOT);
		ItemMeta im = info.getItemMeta();
		im.setDisplayName(color("&6Bakiyen: &f" + balance(p.getUniqueId())));
		im.setLore(List.of(color("&7Maden kırarak ve canavar"), color("&7öldürerek para kazanırsın.")));
		info.setItemMeta(im);
		inv.setItem(40, info);
		ItemStack back = new ItemStack(Material.ARROW);
		ItemMeta bm = back.getItemMeta();
		bm.setDisplayName(color("&eMağaza (kategoriler)"));
		back.setItemMeta(bm);
		inv.setItem(44, back);
		p.openInventory(inv);
	}

	// ---- Ana menü (DonutSMP tarzı) ----
	private ItemStack menuItem(Material m, String name, String... lore) {
		ItemStack it = new ItemStack(m);
		ItemMeta meta = it.getItemMeta();
		meta.setDisplayName(color(name));
		List<String> l = new ArrayList<>();
		for (String x : lore) {
			l.add(color(x));
		}
		meta.setLore(l);
		String plain = ChatColor.stripColor(color(name));
		for (IconDef d : iconDefs) {
			if (d.mat == m && !d.label.startsWith("perk:") && plain.startsWith(d.label)) {
				meta.setCustomModelData(d.cmd);
				break;
			}
		}
		it.setItemMeta(meta);
		return it;
	}

	private record IconDef(Material mat, String label, int cmd) {
	}

	private final List<IconDef> iconDefs = new ArrayList<>();
	private final Map<String, Integer> perkIcons = new HashMap<>();

	private void loadIcons() {
		try (java.io.InputStream in = getResource("icons.txt")) {
			if (in == null) {
				return;
			}
			for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
				String[] t = line.trim().split("\\|", -1);
				if (t.length != 3) {
					continue;
				}
				Material mt = Material.matchMaterial(t[0]);
				if (mt == null) {
					continue;
				}
				int c = Integer.parseInt(t[2]);
				if (t[1].startsWith("perk:")) {
					perkIcons.put(t[1].substring(5), c);
				} else {
					iconDefs.add(new IconDef(mt, t[1], c));
				}
			}
		} catch (IOException | NumberFormatException ex) {
			getLogger().warning("icons.txt okunamadı: " + ex.getMessage());
		}
	}

	private ItemStack perkIcon(ItemStack it, String id) {
		Integer c = perkIcons.get(id);
		if (c != null) {
			ItemMeta m = it.getItemMeta();
			m.setCustomModelData(c);
			it.setItemMeta(m);
		}
		return it;
	}

	private void openMenu(Player p) {
		Inventory inv = Bukkit.createInventory(new MenuHolder(), 36, color("&6&lMahir'in Mekan"));
		fill(inv);
		inv.setItem(10, menuItem(Material.EMERALD, "&aMağaza", "&7Yetenekler, silahlar, aletler, dekor", "", "&eTıkla"));
		inv.setItem(11, menuItem(Material.GOLD_INGOT, "&6Bakiyem", "&7Mekan Parası: &f" + balance(p.getUniqueId()), "", "&eTıkla: sohbete yaz"));
		inv.setItem(12, menuItem(Material.NETHER_STAR, "&bEn Zenginler", "&7İlk 10 oyuncu", "", "&eTıkla"));
		inv.setItem(13, menuItem(Material.BOOK, "&dFiyatlar", "&7Neyin kaç para ettiği", "", "&eTıkla"));
		inv.setItem(14, menuItem(Material.BARREL, "&eEşya Sat", "&7Eşyaları koy, onayla, para kazan", "", "&eTıkla"));
		inv.setItem(15, menuItem(Material.ENDER_EYE, "&5Yeteneklerim", "&7Aktif yetenekler ve süreler", "", "&eTıkla"));
		inv.setItem(16, menuItem(Material.PAPER, "&fPara Gönder", "&7Oyuncu seç, miktar seç", "", "&eTıkla"));
		inv.setItem(20, menuItem(Material.MAP, "&3Kaynak Paketi", "&7Özel silah görünümlerini yükler", "", "&eTıkla"));
		long dl = DAY_MS - (System.currentTimeMillis() - data.getLong("daily." + p.getUniqueId() + ".t", 0L));
		inv.setItem(21, menuItem(Material.PRISMARINE_CRYSTALS, "&eGünlük Ödül", dl <= 0 ? "&aHazır! Almak için tıkla" : "&7Kalan: &f" + fmt(dl), "", "&eTıkla"));
		inv.setItem(22, menuItem(Material.WRITABLE_BOOK, "&bGünlük Görevler", "&7Görevleri bitir, para kazan", "", "&eTıkla"));
		inv.setItem(23, menuItem(Material.HOPPER, "&6Oyuncu Pazarı", "&7Eşya sat ve satın al", "", "&eTıkla"));
		if (p.hasPermission("mekan.admin")) {
			inv.setItem(24, menuItem(Material.COMMAND_BLOCK, "&cYönetici Paneli", "&7Para ver/al, yetenek ver, sıfırla", "", "&eTıkla"));
		}
		inv.setItem(31, menuItem(Material.BARRIER, "&cKapat"));
		p.openInventory(inv);
	}

	@EventHandler
	public void onMenuClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder)) {
			return;
		}
		e.setCancelled(true);
		if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) {
			return;
		}
		switch (e.getSlot()) {
			case 10 -> openShop(p);
			case 11 -> {
				p.closeInventory();
				msg(p, "&7Bakiyen: &6" + balance(p.getUniqueId()) + " Mekan Parası");
			}
			case 12 -> openBaltop(p);
			case 13 -> openPrices(p, 0);
			case 14 -> openSell(p);
			case 15 -> openActive(p);
			case 16 -> openPayList(p, 0);
			case 20 -> {
				p.closeInventory();
				sendPack(p);
				msg(p, "&7Kaynak paketi gönderildi, kabul et.");
			}
			case 21 -> {
				claimDaily(p);
				openMenu(p);
			}
			case 22 -> openQuests(p);
			case 23 -> openMarket(p, 0);
			case 24 -> {
				if (p.hasPermission("mekan.admin")) {
					openAdminList(p, 0);
				}
			}
			case 31 -> p.closeInventory();
			default -> {
			}
		}
	}

	// ---- Genel menüler (baltop, fiyatlar, sat, para gönder, yönetici) ----
	private static final class GuiHolder implements InventoryHolder {
		final String type;
		final String arg;
		final int page;

		GuiHolder(String type, String arg, int page) {
			this.type = type;
			this.arg = arg;
			this.page = page;
		}

		@Override
		public Inventory getInventory() {
			return null;
		}
	}

	private void fill(Inventory inv) {
		ItemStack pane = menuItem(Material.GRAY_STAINED_GLASS_PANE, " ");
		for (int i = 0; i < inv.getSize(); i++) {
			inv.setItem(i, pane);
		}
	}

	private ItemStack head(OfflinePlayer op, String name, String... lore) {
		ItemStack it = new ItemStack(Material.PLAYER_HEAD);
		SkullMeta m = (SkullMeta) it.getItemMeta();
		m.setOwningPlayer(op);
		m.setDisplayName(color(name));
		List<String> l = new ArrayList<>();
		for (String x : lore) {
			l.add(color(x));
		}
		m.setLore(l);
		it.setItemMeta(m);
		return it;
	}

	private static final int[] TOP_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21};

	private void openBaltop(Player p) {
		Inventory inv = Bukkit.createInventory(new GuiHolder("baltop", "", 0), 36, color("&6En Zengin Oyuncular"));
		fill(inv);
		ConfigurationSection sec = data.getConfigurationSection("balance");
		if (sec != null) {
			List<Map.Entry<String, Object>> es = new ArrayList<>(sec.getValues(false).entrySet());
			es.sort((x, y) -> Long.compare(((Number) y.getValue()).longValue(), ((Number) x.getValue()).longValue()));
			for (int r = 0; r < es.size() && r < TOP_SLOTS.length; r++) {
				OfflinePlayer op = Bukkit.getOfflinePlayer(UUID.fromString(es.get(r).getKey()));
				String nm = op.getName() == null ? "?" : op.getName();
				inv.setItem(TOP_SLOTS[r], head(op, "&e#" + (r + 1) + " &f" + nm, "&7Bakiye: &6" + ((Number) es.get(r).getValue()).longValue()));
			}
		}
		inv.setItem(31, menuItem(Material.GOLD_INGOT, "&6Senin bakiyen: &f" + balance(p.getUniqueId())));
		inv.setItem(35, menuItem(Material.ARROW, "&eAna Menü"));
		p.openInventory(inv);
	}

	private void openActive(Player p) {
		Inventory inv = Bukkit.createInventory(new GuiHolder("active", "", 0), 27, color("&5Aktif Yeteneklerim"));
		fill(inv);
		UUID u = p.getUniqueId();
		int n = 0;
		for (Map.Entry<String, Material> en : PERKS.entrySet()) {
			if (active(u, en.getKey()) && n < SLOTS.length) {
				String nm = getConfig().getString("perks." + en.getKey() + ".name", en.getKey());
				inv.setItem(SLOTS[n++], perkIcon(menuItem(en.getValue(), nm, "&7Kalan: &f" + fmt(expiry(u, en.getKey()) - System.currentTimeMillis())), en.getKey()));
			}
		}
		if (n == 0) {
			inv.setItem(13, menuItem(Material.BARRIER, "&7Aktif yeteneğin yok", "&eMağazadan alabilirsin"));
		}
		inv.setItem(18, menuItem(Material.EMERALD, "&aMağaza"));
		inv.setItem(26, menuItem(Material.ARROW, "&eAna Menü"));
		p.openInventory(inv);
	}

	private void openPrices(Player p, int page) {
		ConfigurationSection sec = getConfig().getConfigurationSection("sell");
		List<String> keys = sec == null ? new ArrayList<>() : new ArrayList<>(sec.getKeys(false));
		int pages = Math.max(1, (keys.size() + 44) / 45);
		page = Math.max(0, Math.min(page, pages - 1));
		Inventory inv = Bukkit.createInventory(new GuiHolder("prices", "", page), 54, color("&dFiyatlar &8(" + (page + 1) + "/" + pages + ")"));
		fill(inv);
		for (int i = 0; i < 45; i++) {
			int idx = page * 45 + i;
			if (idx >= keys.size()) {
				break;
			}
			Material m = Material.matchMaterial(keys.get(idx));
			if (m == null || !m.isItem()) {
				continue;
			}
			inv.setItem(i, menuItem(m, "&f" + keys.get(idx).toLowerCase(Locale.ROOT).replace('_', ' '), "&7Tanesi: &6" + sec.getLong(keys.get(idx))));
		}
		inv.setItem(45, menuItem(Material.ARROW, "&e« Önceki"));
		inv.setItem(49, menuItem(Material.BOOK, "&dBilgi", "&7Listede olmayan her eşya da satılır:",
			"&7blok &6" + getConfig().getLong("block-default", 1L) + "&7, diğer &6" + getConfig().getLong("item-default", 1L),
			"&7Tek eşya: &e/fiyatlar <eşya>"));
		inv.setItem(52, menuItem(Material.ARROW, "&eAna Menü"));
		inv.setItem(53, menuItem(Material.ARROW, "&eSonraki »"));
		p.openInventory(inv);
	}

	// Sat menüsü: 0-44 serbest, alt satır kontrol
	private void openSell(Player p) {
		Inventory inv = Bukkit.createInventory(new GuiHolder("sell", "", 0), 54, color("&aSat: eşyaları koy, onayla"));
		ItemStack pane = menuItem(Material.GRAY_STAINED_GLASS_PANE, " ");
		for (int i = 45; i < 54; i++) {
			inv.setItem(i, pane);
		}
		inv.setItem(45, menuItem(Material.RED_STAINED_GLASS_PANE, "&cİptal", "&7Eşyalar sana geri verilir"));
		refreshSell(inv);
		p.openInventory(inv);
	}

	private long sellTotal(Inventory inv) {
		long t = 0;
		for (int i = 0; i < 45; i++) {
			ItemStack it = inv.getItem(i);
			long u = unitPrice(it);
			if (it != null && u >= 0) {
				t += u * it.getAmount();
			}
		}
		return t;
	}

	private void refreshSell(Inventory inv) {
		inv.setItem(49, menuItem(Material.LIME_STAINED_GLASS_PANE, "&aSat (onayla)", "&7Toplam: &6" + sellTotal(inv) + " Mekan Parası",
			"&8Fiyatı olmayan eşya geri verilir", "", "&eTıkla"));
	}

	private void doSell(Player p, Inventory inv) {
		long total = 0;
		int count = 0;
		for (int i = 0; i < 45; i++) {
			ItemStack it = inv.getItem(i);
			long u = unitPrice(it);
			if (it != null && u >= 0) {
				total += u * it.getAmount();
				count += it.getAmount();
				inv.setItem(i, null);
			}
		}
		if (count > 0) {
			setBalance(p.getUniqueId(), balance(p.getUniqueId()) + total);
			questProgress(p, "sell", count);
			save();
			snd(p, "coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
			msg(p, "&a" + count + " adet satıldı: &6+" + total + " Mekan Parası");
		} else {
			msg(p, "&7Satılacak eşya yok.");
		}
		p.closeInventory();
	}

	private void giveBackSell(Player p, Inventory inv) {
		for (int i = 0; i < 45; i++) {
			ItemStack it = inv.getItem(i);
			if (it != null && !it.getType().isAir()) {
				inv.setItem(i, null);
				for (ItemStack left : p.getInventory().addItem(it).values()) {
					p.getWorld().dropItemNaturally(p.getLocation(), left);
				}
			}
		}
	}

	@EventHandler
	public void onSellClose(InventoryCloseEvent e) {
		if (e.getInventory().getHolder() instanceof GuiHolder h && h.type.equals("sell") && e.getPlayer() instanceof Player p) {
			giveBackSell(p, e.getInventory());
		}
	}

	@EventHandler
	public void onSellDrag(InventoryDragEvent e) {
		if (e.getInventory().getHolder() instanceof GuiHolder h && h.type.equals("sell")) {
			for (int raw : e.getRawSlots()) {
				if (raw >= 45 && raw < 54) {
					e.setCancelled(true);
					return;
				}
			}
			Inventory inv = e.getInventory();
			getServer().getScheduler().runTask(this, () -> refreshSell(inv));
		}
	}

	private void openPayList(Player p, int page) {
		List<Player> pl = new ArrayList<>();
		for (Player o : Bukkit.getOnlinePlayers()) {
			if (!o.equals(p)) {
				pl.add(o);
			}
		}
		int pages = Math.max(1, (pl.size() + 44) / 45);
		page = Math.max(0, Math.min(page, pages - 1));
		Inventory inv = Bukkit.createInventory(new GuiHolder("paylist", "", page), 54, color("&fPara Gönder: oyuncu seç"));
		fill(inv);
		for (int i = 0; i < 45; i++) {
			int idx = page * 45 + i;
			if (idx >= pl.size()) {
				inv.setItem(i, null);
				continue;
			}
			inv.setItem(i, head(pl.get(idx), "&f" + pl.get(idx).getName(), "&eSeçmek için tıkla"));
		}
		if (pl.isEmpty()) {
			inv.setItem(22, menuItem(Material.BARRIER, "&7Başka oyuncu çevrimiçi değil"));
		}
		inv.setItem(45, menuItem(Material.ARROW, "&e« Önceki"));
		inv.setItem(49, menuItem(Material.GOLD_INGOT, "&6Bakiyen: &f" + balance(p.getUniqueId())));
		inv.setItem(52, menuItem(Material.ARROW, "&eAna Menü"));
		inv.setItem(53, menuItem(Material.ARROW, "&eSonraki »"));
		p.openInventory(inv);
	}

	private static final long[] PAY_AMOUNTS = {100, 500, 1000, 5000, 10000, 25000, 50000};

	private void openPayAmount(Player p, String target) {
		Inventory inv = Bukkit.createInventory(new GuiHolder("payamt", target, 0), 27, color("&fGönder: &e" + target));
		fill(inv);
		for (int i = 0; i < PAY_AMOUNTS.length; i++) {
			Material m = i < 3 ? Material.GOLD_NUGGET : i < 5 ? Material.GOLD_INGOT : Material.GOLD_BLOCK;
			inv.setItem(10 + i, menuItem(m, "&6" + PAY_AMOUNTS[i] + " Mekan Parası", "&eTıkla: gönder"));
		}
		inv.setItem(22, menuItem(Material.GOLD_INGOT, "&6Bakiyen: &f" + balance(p.getUniqueId())));
		inv.setItem(18, menuItem(Material.ARROW, "&eOyuncu listesi"));
		p.openInventory(inv);
	}

	private void openAdminList(Player p, int page) {
		List<Player> pl = new ArrayList<>(Bukkit.getOnlinePlayers());
		int pages = Math.max(1, (pl.size() + 44) / 45);
		page = Math.max(0, Math.min(page, pages - 1));
		Inventory inv = Bukkit.createInventory(new GuiHolder("adminlist", "", page), 54, color("&cYönetici: oyuncu seç"));
		fill(inv);
		for (int i = 0; i < 45; i++) {
			int idx = page * 45 + i;
			if (idx >= pl.size()) {
				inv.setItem(i, null);
				continue;
			}
			inv.setItem(i, head(pl.get(idx), "&f" + pl.get(idx).getName(), "&7Bakiye: &6" + balance(pl.get(idx).getUniqueId()), "&eYönetmek için tıkla"));
		}
		inv.setItem(45, menuItem(Material.ARROW, "&e« Önceki"));
		inv.setItem(48, menuItem(Material.GOLD_BLOCK, "&6Herkese 1000 ver", "&7Çevrimiçi herkese", "", "&eTıkla"));
		inv.setItem(52, menuItem(Material.ARROW, "&eAna Menü"));
		inv.setItem(53, menuItem(Material.ARROW, "&eSonraki »"));
		p.openInventory(inv);
	}

	private static final long[] ADMIN_MONEY = {1000, 10000, 100000, -1000, -10000};

	private void openAdminPanel(Player p, String target) {
		Inventory inv = Bukkit.createInventory(new GuiHolder("adminpanel", target, 0), 54, color("&cYönetici: &f" + target));
		fill(inv);
		OfflinePlayer t = target(target);
		long bal = t == null ? 0 : balance(t.getUniqueId());
		inv.setItem(4, t == null ? menuItem(Material.BARRIER, "&cOyuncu yok") : head(t, "&f" + target, "&7Bakiye: &6" + bal));
		for (int i = 0; i < ADMIN_MONEY.length; i++) {
			long v = ADMIN_MONEY[i];
			inv.setItem(i < 3 ? 1 + i : 5 + (i - 3), menuItem(v > 0 ? Material.LIME_DYE : Material.RED_DYE, (v > 0 ? "&a+" : "&c") + v + " para", "&eTıkla"));
		}
		int n = 0;
		for (Map.Entry<String, Material> en : PERKS.entrySet()) {
			if (n >= SLOTS.length) {
				break;
			}
			String nm = getConfig().getString("perks." + en.getKey() + ".name", en.getKey());
			inv.setItem(SLOTS[n++] + 9, perkIcon(menuItem(en.getValue(), nm, "&7Oyuncuya ver (" + getConfig().getInt("perks." + en.getKey() + ".minutes", 5) + " dk)", "&eTıkla"), en.getKey()));
		}
		inv.setItem(46, menuItem(Material.TNT_MINECART, "&cYetenekleri sıfırla", "&eTıkla"));
		inv.setItem(48, menuItem(Material.CLOCK, "&eFiyat artışını sıfırla", "&eTıkla"));
		inv.setItem(50, menuItem(Material.TNT, "&4Tamamen sıfırla", "&7Para + yetenek + fiyat", "&eTıkla"));
		inv.setItem(52, menuItem(Material.ARROW, "&eOyuncu listesi"));
		p.openInventory(inv);
	}

	@EventHandler
	public void onGuiClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof GuiHolder h) || !(e.getWhoClicked() instanceof Player p)) {
			return;
		}
		boolean top = e.getClickedInventory() == e.getView().getTopInventory();
		if (h.type.equals("sell")) {
			Inventory inv = e.getView().getTopInventory();
			if (top && e.getSlot() >= 45) {
				e.setCancelled(true);
				if (e.getSlot() == 49) {
					doSell(p, inv);
				} else if (e.getSlot() == 45) {
					p.closeInventory();
				}
				return;
			}
			if (e.getAction() == org.bukkit.event.inventory.InventoryAction.COLLECT_TO_CURSOR) {
				e.setCancelled(true);
				return;
			}
			getServer().getScheduler().runTask(this, () -> refreshSell(inv));
			return;
		}
		e.setCancelled(true);
		if (!top) {
			return;
		}
		int slot = e.getSlot();
		ItemStack cur = e.getCurrentItem();
		switch (h.type) {
			case "baltop" -> {
				if (slot == 35) {
					openMenu(p);
				}
			}
			case "active" -> {
				if (slot == 18) {
					openShop(p);
				} else if (slot == 26) {
					openMenu(p);
				}
			}
			case "prices" -> {
				if (slot == 45) {
					openPrices(p, h.page - 1);
				} else if (slot == 53) {
					openPrices(p, h.page + 1);
				} else if (slot == 52) {
					openMenu(p);
				}
			}
			case "paylist" -> {
				if (slot == 45) {
					openPayList(p, h.page - 1);
				} else if (slot == 53) {
					openPayList(p, h.page + 1);
				} else if (slot == 52) {
					openMenu(p);
				} else if (slot < 45 && cur != null && cur.getType() == Material.PLAYER_HEAD) {
					openPayAmount(p, ChatColor.stripColor(cur.getItemMeta().getDisplayName()));
				}
			}
			case "payamt" -> {
				if (slot == 18) {
					openPayList(p, 0);
				} else if (slot >= 10 && slot < 10 + PAY_AMOUNTS.length) {
					p.performCommand("pay " + h.arg + " " + PAY_AMOUNTS[slot - 10]);
					getServer().getScheduler().runTask(this, () -> openPayAmount(p, h.arg));
				}
			}
			case "quests" -> {
				if (slot == 22) {
					claimDaily(p);
					openQuests(p);
				} else if (slot == 26) {
					openMenu(p);
				}
			}
			case "market", "mymarket" -> marketClick(p, h, slot);
			case "adminlist" -> {
				if (!p.hasPermission("mekan.admin")) {
					return;
				}
				if (slot == 45) {
					openAdminList(p, h.page - 1);
				} else if (slot == 53) {
					openAdminList(p, h.page + 1);
				} else if (slot == 52) {
					openMenu(p);
				} else if (slot == 48) {
					p.performCommand("mekanadmin hepsinever 1000");
				} else if (slot < 45 && cur != null && cur.getType() == Material.PLAYER_HEAD) {
					openAdminPanel(p, ChatColor.stripColor(cur.getItemMeta().getDisplayName()));
				}
			}
			case "adminpanel" -> {
				if (!p.hasPermission("mekan.admin")) {
					return;
				}
				String t = h.arg;
				List<String> ids = new ArrayList<>(PERKS.keySet());
				int moneyIdx = slot >= 1 && slot <= 3 ? slot - 1 : slot >= 5 && slot <= 6 ? 3 + (slot - 5) : -1;
				if (moneyIdx >= 0) {
					long v = ADMIN_MONEY[moneyIdx];
					p.performCommand("mekanadmin " + (v > 0 ? "ver " : "al ") + t + " " + Math.abs(v));
					getServer().getScheduler().runTask(this, () -> openAdminPanel(p, t));
					return;
				}
				if (slot == 52) {
					openAdminList(p, 0);
				} else if (slot == 46) {
					p.performCommand("mekanadmin yetenek sifirla " + t);
				} else if (slot == 48) {
					p.performCommand("mekanadmin fiyatsifirla " + t);
				} else if (slot == 50) {
					p.performCommand("mekanadmin sifirla " + t);
					getServer().getScheduler().runTask(this, () -> openAdminPanel(p, t));
				} else {
					for (int i = 0; i < SLOTS.length && i < ids.size(); i++) {
						if (SLOTS[i] + 9 == slot) {
							p.performCommand("mekanadmin yetenek ver " + t + " " + ids.get(i));
						}
					}
				}
			}
			default -> {
			}
		}
	}

	// ---- Kategorili mağaza ----
	private ItemStack catItem(Material m, String name, String... lore) {
		return menuItem(m, name, lore);
	}

	private void openShop(Player p) {
		Inventory inv = Bukkit.createInventory(new ShopHolder("main"), 27, color("&6Mahir'in Mekan Mağazası"));
		inv.setItem(10, catItem(Material.NETHER_STAR, "&bYetenekler", "&7X-Ray, Reach, Fly, Hız...", "", "&eAçmak için tıkla"));
		inv.setItem(12, catItem(Material.NETHERITE_SWORD, "&cÖzel Silahlar", "&7Büyülü kılıç, balta, yay", "", "&eAçmak için tıkla"));
		inv.setItem(14, catItem(Material.NETHERITE_PICKAXE, "&6Aletler", "&73x3x3 Kazma ve Kürek", "", "&eAçmak için tıkla"));
		inv.setItem(16, catItem(Material.SEA_LANTERN, "&dDekorasyon", "&7Koltuk, masa, lamba ve süs blokları", "", "&eAçmak için tıkla"));
		inv.setItem(22, catItem(Material.TOTEM_OF_UNDYING, "&aÖzel Eşyalar", "&7Zırh seti, şans sandığı, spawner", "", "&eAçmak için tıkla"));
		inv.setItem(4, catItem(Material.GOLD_INGOT, "&6Bakiyen: &f" + balance(p.getUniqueId())));
		inv.setItem(26, catItem(Material.ARROW, "&eAna Menü"));
		p.openInventory(inv);
	}

	private List<String> catIds(String cat) {
		switch (cat) {
			case "perks":
				return new ArrayList<>(PERKS.keySet());
			case "weapons":
				return WEAPONS;
			case "tools":
				return TOOLS;
			case "extras":
				return EXTRAS;
			default: {
				ConfigurationSection sec = getConfig().getConfigurationSection("decor");
				List<String> l = new ArrayList<>(FURNITURE.keySet());
				if (sec != null) {
					l.addAll(sec.getKeys(false));
				}
				return l;
			}
		}
	}

	private void openCat(Player p, String cat) {
		if (cat.equals("perks")) {
			openPerks(p);
			return;
		}
		String title = cat.equals("weapons") ? "&cÖzel Silahlar" : cat.equals("tools") ? "&6Aletler" : cat.equals("extras") ? "&aÖzel Eşyalar" : "&dDekorasyon";
		Inventory inv = Bukkit.createInventory(new ShopHolder(cat), 45, color("&6Mağaza &8» " + title));
		List<String> ids = catIds(cat);
		for (int i = 0; i < ids.size() && i < SLOTS.length; i++) {
			String id = ids.get(i);
			ItemStack it = cat.equals("decor") ? decorStack(id) : cat.equals("extras") ? extraDisplay(id) : buildItem(id);
			if (it == null) {
				continue;
			}
			ItemMeta meta = it.getItemMeta();
			List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
			lore.add("");
			lore.add(color("&7Fiyat: &6" + itemPrice(cat, id) + " Mekan Parası"));
			lore.add(color("&eSatın almak için tıkla"));
			meta.setLore(lore);
			it.setItemMeta(meta);
			inv.setItem(SLOTS[i], it);
		}
		inv.setItem(40, catItem(Material.GOLD_INGOT, "&6Bakiyen: &f" + balance(p.getUniqueId())));
		inv.setItem(44, catItem(Material.ARROW, "&eMağaza (kategoriler)"));
		p.openInventory(inv);
	}

	private long itemPrice(String cat, String id) {
		if (FURNITURE.containsKey(id)) {
			return furniturePrice(id);
		}
		return getConfig().getLong((cat.equals("decor") ? "decor." : "items.") + id + ".price", 1000L);
	}

	private ItemStack decorStack(String id) {
		if (FURNITURE.containsKey(id)) {
			return furnitureItem(id);
		}
		ConfigurationSection cs = getConfig().getConfigurationSection("decor." + id);
		if (cs == null) {
			return null;
		}
		Material m = Material.matchMaterial(cs.getString("material", "STONE"));
		if (m == null || !m.isItem()) {
			return null;
		}
		ItemStack it = new ItemStack(m, Math.max(1, Math.min(64, cs.getInt("amount", 16))));
		ItemMeta meta = it.getItemMeta();
		meta.setDisplayName(color(cs.getString("name", id)));
		it.setItemMeta(meta);
		return it;
	}

	private NamespacedKey shopKey() {
		return new NamespacedKey(this, "shop");
	}

	private NamespacedKey itemKey() {
		return new NamespacedKey(this, "item");
	}

	private static void ench(ItemMeta m, Enchantment e, int lvl) {
		m.addEnchant(e, lvl, true);
	}

	/** Özel silah/alet. */
	private ItemStack buildItem(String id) {
		ConfigurationSection cs = getConfig().getConfigurationSection("items." + id);
		Material mat;
		switch (id) {
			case "mekan_kilici" -> mat = Material.NETHERITE_SWORD;
			case "simsek_kilici" -> mat = Material.DIAMOND_SWORD;
			case "mekan_baltasi" -> mat = Material.NETHERITE_AXE;
			case "mekan_yayi" -> mat = Material.BOW;
			case "kazma3" -> mat = Material.NETHERITE_PICKAXE;
			case "kurek3" -> mat = Material.NETHERITE_SHOVEL;
			default -> {
				return null;
			}
		}
		ItemStack it = new ItemStack(mat);
		ItemMeta m = it.getItemMeta();
		m.setDisplayName(color(cs == null ? id : cs.getString("name", id)));
		List<String> lore = new ArrayList<>();
		if (cs != null) {
			for (String l : cs.getStringList("lore")) {
				lore.add(color(l));
			}
		}
		m.setLore(lore);
		String tag = null;
		switch (id) {
			case "mekan_kilici" -> {
				tag = "flame";
				ench(m, Enchantment.SHARPNESS, 7);
				ench(m, Enchantment.SWEEPING_EDGE, 3);
				ench(m, Enchantment.FIRE_ASPECT, 2);
				ench(m, Enchantment.LOOTING, 3);
				ench(m, Enchantment.UNBREAKING, 5);
				ench(m, Enchantment.MENDING, 1);
			}
			case "simsek_kilici" -> {
				ench(m, Enchantment.SHARPNESS, 5);
				ench(m, Enchantment.UNBREAKING, 3);
				tag = "thunder";
			}
			case "mekan_baltasi" -> {
				ench(m, Enchantment.SHARPNESS, 6);
				ench(m, Enchantment.EFFICIENCY, 5);
				ench(m, Enchantment.UNBREAKING, 5);
				ench(m, Enchantment.MENDING, 1);
			}
			case "mekan_yayi" -> {
				tag = "explosive";
				ench(m, Enchantment.POWER, 7);
				ench(m, Enchantment.PUNCH, 3);
				ench(m, Enchantment.FLAME, 1);
				ench(m, Enchantment.INFINITY, 1);
				ench(m, Enchantment.UNBREAKING, 5);
			}
			case "kazma3" -> {
				ench(m, Enchantment.EFFICIENCY, 6);
				ench(m, Enchantment.FORTUNE, 3);
				ench(m, Enchantment.UNBREAKING, 5);
				ench(m, Enchantment.MENDING, 1);
				tag = "hammer";
			}
			case "kurek3" -> {
				ench(m, Enchantment.EFFICIENCY, 6);
				ench(m, Enchantment.UNBREAKING, 5);
				ench(m, Enchantment.MENDING, 1);
				tag = "hammer";
			}
			default -> {
			}
		}
		if (tag != null) {
			m.getPersistentDataContainer().set(itemKey(), PersistentDataType.STRING, tag);
		}
		m.getPersistentDataContainer().set(shopKey(), PersistentDataType.STRING, id);
		m.setCustomModelData(7351);
		it.setItemMeta(m);
		return it;
	}

	private void buyItem(Player p, String cat, String id) {
		if (cat.equals("extras")) {
			buyExtra(p, id);
			return;
		}
		ItemStack it = cat.equals("decor") ? decorStack(id) : buildItem(id);
		if (it == null) {
			return;
		}
		UUID u = p.getUniqueId();
		long price = itemPrice(cat, id);
		if (balance(u) < price) {
			snd(p, "error", Sound.ENTITY_VILLAGER_NO);
			msg(p, "&cYetersiz para. Gerekli: &f" + price + "&c, bakiyen: &f" + balance(u));
			return;
		}
		setBalance(u, balance(u) - price);
		save();
		for (ItemStack left : p.getInventory().addItem(it).values()) {
			p.getWorld().dropItemNaturally(p.getLocation(), left);
		}
		snd(p, "coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
		msg(p, "&aSatın alındı: " + it.getItemMeta().getDisplayName() + " &7(-" + price + ")");
	}

	@EventHandler
	public void onClick(InventoryClickEvent e) {
		if (!(e.getView().getTopInventory().getHolder() instanceof ShopHolder h)) {
			return;
		}
		e.setCancelled(true);
		if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) {
			return;
		}
		int slot = e.getSlot();
		if (h.cat.equals("main")) {
			switch (slot) {
				case 10 -> openCat(p, "perks");
				case 12 -> openCat(p, "weapons");
				case 14 -> openCat(p, "tools");
				case 16 -> openCat(p, "decor");
				case 22 -> openCat(p, "extras");
				case 26 -> openMenu(p);
				default -> {
				}
			}
			return;
		}
		if (slot == 44) {
			openShop(p);
			return;
		}
		int idx = -1;
		for (int i = 0; i < SLOTS.length; i++) {
			if (SLOTS[i] == slot) {
				idx = i;
			}
		}
		List<String> ids = catIds(h.cat);
		if (idx < 0 || idx >= ids.size()) {
			return;
		}
		if (!confirmed(p, h.cat + ":" + ids.get(idx), h.cat.equals("perks") ? priceOf(p.getUniqueId(), ids.get(idx)) : itemPrice(h.cat, ids.get(idx)))) {
			return;
		}
		if (h.cat.equals("perks")) {
			buy(p, ids.get(idx));
		} else {
			buyItem(p, h.cat, ids.get(idx));
		}
		openCat(p, h.cat);
	}

	/** 3x3x3 kazma/kürek: kırdığın yönde 3x3 yüzey, 3 blok derinlik. */
	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onHammer(BlockBreakEvent e) {
		Player p = e.getPlayer();
		ItemStack tool = p.getInventory().getItemInMainHand();
		if (tool.getType().isAir() || !tool.hasItemMeta() || p.getGameMode() == GameMode.CREATIVE || p.isSneaking()) {
			return;
		}
		String tag = tool.getItemMeta().getPersistentDataContainer().get(itemKey(), PersistentDataType.STRING);
		if (!"hammer".equals(tag)) {
			return;
		}
		Block origin = e.getBlock();
		BlockFace face = p.getTargetBlockFace(8);
		if (face == null) {
			face = BlockFace.UP;
		}
		soundNear(origin.getLocation(), "mine", null);
		int dx = face.getModX();
		int dy = face.getModY();
		int dz = face.getModZ();
		for (int depth = 0; depth < 3; depth++) {
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					if (depth == 0 && a == 0 && b == 0) {
						continue;
					}
					int x = origin.getX() - dx * depth;
					int y = origin.getY() - dy * depth;
					int z = origin.getZ() - dz * depth;
					if (dx != 0) {
						y += a;
						z += b;
					} else if (dy != 0) {
						x += a;
						z += b;
					} else {
						x += a;
						y += b;
					}
					Block t = origin.getWorld().getBlockAt(x, y, z);
					Material tm = t.getType();
					if (tm.isAir() || t.isLiquid() || tm.getHardness() < 0f || t.getState() instanceof Container) {
						continue;
					}
					if (!t.isPreferredTool(tool) && tm.getHardness() > origin.getType().getHardness() + 1.5f) {
						continue;
					}
					if (isOre(tm) && mayEarn(p) && !placed.remove(pkey(t))) {
						long add = oreValue(tm);
						setBalance(p.getUniqueId(), balance(p.getUniqueId()) + add);
					}
					t.breakNaturally(tool);
				}
			}
		}
	}

	@EventHandler(ignoreCancelled = true)
	public void onThunder(EntityDamageByEntityEvent e) {
		if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity victim)) {
			return;
		}
		ItemStack tool = p.getInventory().getItemInMainHand();
		if (tool.getType().isAir() || !tool.hasItemMeta()) {
			return;
		}
		String tag = tool.getItemMeta().getPersistentDataContainer().get(itemKey(), PersistentDataType.STRING);
		if ("thunder".equals(tag)) {
			victim.getWorld().strikeLightningEffect(victim.getLocation());
			e.setDamage(e.getDamage() + 4.0);
		}
	}

	private void buy(Player p, String id) {
		ConfigurationSection cs = getConfig().getConfigurationSection("perks." + id);
		if (cs == null) {
			return;
		}
		UUID u = p.getUniqueId();
		long price = priceOf(u, id);
		if (balance(u) < price) {
			snd(p, "error", Sound.ENTITY_VILLAGER_NO);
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
		snd(p, "perk", Sound.BLOCK_BEACON_ACTIVATE);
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
			case "fly" -> p.setAllowFlight(true);
			case "reach" -> setReach(p, true);
			default -> {
				PotionEffectType t = EFFECTS.get(id);
				if (t != null) {
					p.addPotionEffect(new PotionEffect(t, ticks, AMPS.getOrDefault(id, 0), false, false, true));
				}
			}
		}
	}

	private void setReach(Player p, boolean on) {
		NamespacedKey key = new NamespacedKey(this, "reach");
		double bonus = getConfig().getDouble("reach-bonus", 2.5);
		for (Attribute at : new Attribute[] {Attribute.ENTITY_INTERACTION_RANGE, Attribute.BLOCK_INTERACTION_RANGE}) {
			AttributeInstance ai = p.getAttribute(at);
			if (ai == null) {
				continue;
			}
			ai.removeModifier(key);
			if (on) {
				ai.addModifier(new AttributeModifier(key, bonus, AttributeModifier.Operation.ADD_NUMBER));
			}
		}
	}

	private boolean hasReach(Player p) {
		AttributeInstance ai = p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
		return ai != null && ai.getModifier(new NamespacedKey(this, "reach")) != null;
	}

	private void remove(Player p, String id) {
		switch (id) {
			case "reach" -> setReach(p, false);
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
				PotionEffectType t = EFFECTS.get(id);
				if (t != null) {
					p.removePotionEffect(t);
				}
			}
		}
	}

	// ---- Kaynak paketi ----
	private static final String DEFAULT_PACK_URL =
		"https://raw.githubusercontent.com/muzyagiz75-ai/mahirinmekan-client/main/resourcepack/MahirinMekanPack.zip";

	private String packSha1() {
		try (java.io.InputStream in = getResource("pack.sha1")) {
			return in == null ? "" : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
		} catch (IOException ex) {
			return "";
		}
	}

	private void sendPack(Player p) {
		if (!getConfig().getBoolean("resource-pack.enabled", true)) {
			return;
		}
		String url = getConfig().getString("resource-pack.url", "");
		if (url == null || url.isBlank()) {
			url = DEFAULT_PACK_URL;
		}
		String sha = getConfig().getString("resource-pack.sha1", "");
		if (sha == null || sha.isBlank()) {
			sha = packSha1();
		}
		try {
			p.setResourcePack(url, sha);
		} catch (Exception ex) {
			getLogger().warning("Kaynak paketi gönderilemedi: " + ex.getMessage());
		}
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent e) {
		Player p = e.getPlayer();
		getServer().getScheduler().runTaskLater(this, () -> {
			if (p.isOnline()) {
				sendPack(p);
				if (System.currentTimeMillis() - data.getLong("daily." + p.getUniqueId() + ".t", 0L) >= DAY_MS) {
					msg(p, "&eGünlük ödülün hazır! &7/gunluk yaz ya da &e/menu &7aç.");
				}
			}
		}, 40L);
		if (!active(p.getUniqueId(), "reach")) {
			setReach(p, false);
		}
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
		setReach(e.getPlayer(), false);
		save();
	}

	@EventHandler
	public void onFall(EntityDamageEvent e) {
		if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p && active(p.getUniqueId(), "nofall")) {
			e.setCancelled(true);
		}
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
				} else if (EFFECTS.containsKey(id)) {
					if (!p.hasPotionEffect(EFFECTS.get(id))) {
						apply(p, id);
					}
				} else if (id.equals("fly") && !p.getAllowFlight()) {
					apply(p, id);
				} else if (id.equals("reach") && !hasReach(p)) {
					apply(p, id);
				} else if (id.equals("magnet")) {
					Location pl = p.getLocation();
					for (Entity en : p.getNearbyEntities(7, 4, 7)) {
						if (en instanceof Item item && item.getPickupDelay() <= 0) {
							item.teleport(pl);
						}
					}
				}
			}
			if (hasFullSet(p)) {
				p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1, false, false, true));
				p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 60, 0, false, false, true));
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
		if (c.equals("mekanadmin")) {
			return admin(sender, a);
		}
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
			case "menu" -> {
				snd(p, "click", Sound.UI_BUTTON_CLICK);
				openMenu(p);
			}
			case "gunluk" -> claimDaily(p);
			case "gorev" -> openQuests(p);
			case "pazar" -> {
				if (a.length >= 2 && a[0].equalsIgnoreCase("sat")) {
					listHand(p, parse(a[1]));
				} else if (a.length >= 1 && (a[0].equalsIgnoreCase("ilanlarim") || a[0].equalsIgnoreCase("benim"))) {
					openMyMarket(p);
				} else {
					openMarket(p, 0);
				}
			}
			case "paket" -> {
				sendPack(p);
				msg(p, "&7Kaynak paketi gönderildi. Kabul et ve özel silahların görünümü gelsin.");
			}
			case "para" -> msg(p, "&7Bakiyen: &6" + balance(id) + " Mekan Parası");
			case "pay" -> {
				if (a.length == 0) {
					openPayList(p, 0);
					return true;
				}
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
				if (a.length == 0) {
					openPrices(p, 0);
					return true;
				}
				if (a.length > 0) {
					Material q = Material.matchMaterial(a[0]);
					long pr = q == null ? -1L : sellPrice(q);
					msg(p, pr < 0 ? "&cBu eşya satılamıyor." : "&f" + q.name().toLowerCase(Locale.ROOT).replace('_', ' ') + " &7tanesi: &6" + pr);
					return true;
				}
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
				if (getConfig().getBoolean("sell-all-blocks", true)) {
					msg(p, "&7Listede olmayan &etüm eşyalar&7 da satılır (en az &6" + getConfig().getLong("block-default", 1L)
						+ "&7). Tek eşya için: &e/fiyatlar <eşya>");
				}
			}
			case "sat" -> {
				if (a.length == 0) {
					openSell(p);
					return true;
				}
				ItemStack hand = p.getInventory().getItemInMainHand();
				if (hand.getType().isAir()) {
					msg(p, "&cElinde eşya yok.");
					return true;
				}
				long unit = unitPrice(hand);
				if (unit < 0) {
					msg(p, "&cBu eşya satılamıyor. &7/fiyatlar ile bak.");
					return true;
				}
				Material mt = hand.getType();
				int count = 0;
				if (a.length > 0 && a[0].equalsIgnoreCase("hepsi")) {
					for (int i = 0; i < p.getInventory().getStorageContents().length; i++) {
						ItemStack it = p.getInventory().getItem(i);
						if (it != null && it.getType() == mt && unitPrice(it) == unit) {
							count += it.getAmount();
							p.getInventory().setItem(i, null);
						}
					}
				} else {
					count = hand.getAmount();
					p.getInventory().setItemInMainHand(null);
				}
				long total = unit * count;
				questProgress(p, "sell", count);
				setBalance(id, balance(id) + total);
				save();
				snd(p, "coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
				msg(p, "&a" + count + " adet satıldı: &6+" + total + " Mekan Parası");
			}
			case "baltop" -> {
				if (a.length == 0) {
					openBaltop(p);
					return true;
				}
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
				if (a.length == 0) {
					openActive(p);
					return true;
				}
				boolean any = false;
				for (String perk : PERKS.keySet()) {
					if (active(id, perk)) {
						any = true;
						msg(p, color(getConfig().getString("perks." + perk + ".name", perk))
							+ "&7: kalan &f" + fmt(expiry(id, perk) - System.currentTimeMillis()));
					}
				}
				if (!any) {
					msg(p, "&7Aktif yeteneğin yok. &e/menu &7veya &e/magaza &7ile satın al.");
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---- Yönetici komutları ----
	private void adminHelp(CommandSender s) {
		msg(s, "&6Yönetici komutları (/mekanadmin):");
		msg(s, "&e ver|al|ayarla <oyuncu> <miktar> &7- para ver / al / ayarla");
		msg(s, "&e hepsinever <miktar> &7- çevrimiçi herkese para");
		msg(s, "&e bak <oyuncu> &7- bakiye ve aktif yetenekler");
		msg(s, "&e yetenek ver <oyuncu> <yetenek> [dk] &7- yetenek ver");
		msg(s, "&e yetenek al <oyuncu> <yetenek> &7- tek yeteneği al");
		msg(s, "&e yetenek sifirla <oyuncu> &7- tüm yetenekleri sıfırla");
		msg(s, "&e fiyatsifirla <oyuncu> &7- artan fiyatları sıfırla");
		msg(s, "&e sifirla <oyuncu> &7- para + yetenek + fiyat hepsi sıfır");
		msg(s, "&e yenile &7- config.yml'yi yeniden yükle");
		msg(s, "&7Yetenekler: &f" + String.join(", ", PERKS.keySet()));
	}

	private OfflinePlayer target(String name) {
		Player on = getServer().getPlayerExact(name);
		if (on != null) {
			return on;
		}
		OfflinePlayer off = getServer().getOfflinePlayer(name);
		return off.hasPlayedBefore() ? off : null;
	}

	private void clearPerk(OfflinePlayer t, String perk) {
		data.set("perks." + t.getUniqueId() + "." + perk, null);
		Player on = t.getPlayer();
		if (on != null) {
			remove(on, perk);
		}
	}

	private boolean admin(CommandSender sender, String[] a) {
		if (!sender.hasPermission("mekan.admin")) {
			msg(sender, "&cBunun için yetkin yok.");
			return true;
		}
		if (a.length == 0) {
			if (sender instanceof Player ap) {
				openAdminList(ap, 0);
			} else {
				adminHelp(sender);
			}
			return true;
		}
		String sub = a[0].toLowerCase(Locale.ROOT);
		switch (sub) {
			case "yenile" -> {
				reloadConfig();
				msg(sender, "&aconfig.yml yeniden yüklendi.");
			}
			case "hepsinever" -> {
				long n = a.length > 1 ? parse(a[1]) : 0;
				if (n <= 0) {
					msg(sender, "&eKullanım: /mekanadmin hepsinever <miktar>");
					return true;
				}
				for (Player pl : Bukkit.getOnlinePlayers()) {
					setBalance(pl.getUniqueId(), balance(pl.getUniqueId()) + n);
					msg(pl, "&a+" + n + " Mekan Parası aldın.");
				}
				save();
				msg(sender, "&aÇevrimiçi herkese &f" + n + " &averildi.");
			}
			case "ver", "al", "ayarla" -> {
				if (a.length < 3) {
					msg(sender, "&eKullanım: /mekanadmin " + sub + " <oyuncu> <miktar>");
					return true;
				}
				OfflinePlayer t = target(a[1]);
				long n = parse(a[2]);
				if (t == null || n < 0 || (n == 0 && !sub.equals("ayarla"))) {
					msg(sender, "&cOyuncu bulunamadı ya da miktar geçersiz.");
					return true;
				}
				UUID u = t.getUniqueId();
				long now = balance(u);
				long nv = sub.equals("ver") ? now + n : sub.equals("al") ? Math.max(0L, now - n) : n;
				setBalance(u, nv);
				save();
				msg(sender, "&a" + a[1] + " yeni bakiye: &f" + nv);
				if (t.getPlayer() != null) {
					msg(t.getPlayer(), "&7Bakiyen güncellendi: &6" + nv + " Mekan Parası");
				}
			}
			case "bak" -> {
				OfflinePlayer t = a.length > 1 ? target(a[1]) : null;
				if (t == null) {
					msg(sender, "&eKullanım: /mekanadmin bak <oyuncu>");
					return true;
				}
				UUID u = t.getUniqueId();
				msg(sender, "&6" + a[1] + " &7bakiye: &f" + balance(u));
				boolean any = false;
				for (String perk : PERKS.keySet()) {
					if (active(u, perk)) {
						any = true;
						msg(sender, " &7- " + color(getConfig().getString("perks." + perk + ".name", perk))
							+ "&7: &f" + fmt(expiry(u, perk) - System.currentTimeMillis()));
					}
				}
				if (!any) {
					msg(sender, " &7Aktif yetenek yok.");
				}
			}
			case "yetenek" -> {
				if (a.length < 3) {
					msg(sender, "&eKullanım: /mekanadmin yetenek ver|al|sifirla <oyuncu> [yetenek] [dk]");
					return true;
				}
				String op = a[1].toLowerCase(Locale.ROOT);
				OfflinePlayer t = target(a[2]);
				if (t == null) {
					msg(sender, "&cOyuncu bulunamadı.");
					return true;
				}
				UUID u = t.getUniqueId();
				if (op.equals("sifirla")) {
					for (String perk : PERKS.keySet()) {
						clearPerk(t, perk);
					}
					save();
					msg(sender, "&a" + a[2] + " oyuncusunun tüm yetenekleri sıfırlandı.");
					return true;
				}
				String perk = a.length > 3 ? a[3].toLowerCase(Locale.ROOT) : "";
				if (!PERKS.containsKey(perk)) {
					msg(sender, "&cGeçersiz yetenek. Seçenekler: &f" + String.join(", ", PERKS.keySet()));
					return true;
				}
				if (op.equals("al")) {
					clearPerk(t, perk);
					save();
					msg(sender, "&a" + perk + " alındı.");
				} else if (op.equals("ver")) {
					int min = a.length > 4 ? (int) Math.max(1L, Math.min(100000L, parse(a[4])))
						: getConfig().getInt("perks." + perk + ".minutes", 5);
					long base = Math.max(System.currentTimeMillis(), expiry(u, perk));
					data.set("perks." + u + "." + perk, base + min * 60_000L);
					save();
					if (t.getPlayer() != null) {
						apply(t.getPlayer(), perk);
						msg(t.getPlayer(), "&aYönetici sana yetenek verdi: " + color(getConfig().getString("perks." + perk + ".name", perk))
							+ " &7(" + min + " dk)");
					}
					msg(sender, "&a" + a[2] + " oyuncusuna " + perk + " verildi (" + min + " dk).");
				} else {
					msg(sender, "&eKullanım: /mekanadmin yetenek ver|al|sifirla <oyuncu> [yetenek] [dk]");
				}
			}
			case "fiyatsifirla", "sifirla" -> {
				OfflinePlayer t = a.length > 1 ? target(a[1]) : null;
				if (t == null) {
					msg(sender, "&eKullanım: /mekanadmin " + sub + " <oyuncu>");
					return true;
				}
				UUID u = t.getUniqueId();
				data.set("buys." + u, null);
				if (sub.equals("sifirla")) {
					for (String perk : PERKS.keySet()) {
						clearPerk(t, perk);
					}
					setBalance(u, getConfig().getLong("start-balance", 250L));
				}
				save();
				msg(sender, "&a" + a[1] + (sub.equals("sifirla") ? " tamamen sıfırlandı." : " fiyatları sıfırlandı."));
			}
			default -> adminHelp(sender);
		}
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] a) {
		List<String> out = new ArrayList<>();
		if (!cmd.getName().equalsIgnoreCase("mekanadmin") || !sender.hasPermission("mekan.admin")) {
			return out;
		}
		List<String> opts = new ArrayList<>();
		if (a.length == 1) {
			opts.addAll(List.of("ver", "al", "ayarla", "hepsinever", "bak", "yetenek", "fiyatsifirla", "sifirla", "yenile"));
		} else if (a.length == 2 && a[0].equalsIgnoreCase("yetenek")) {
			opts.addAll(List.of("ver", "al", "sifirla"));
		} else if (a.length == 4 && a[0].equalsIgnoreCase("yetenek")) {
			opts.addAll(PERKS.keySet());
		} else if ((a.length == 2 && !a[0].equalsIgnoreCase("hepsinever") && !a[0].equalsIgnoreCase("yenile"))
			|| (a.length == 3 && a[0].equalsIgnoreCase("yetenek"))) {
			for (Player pl : Bukkit.getOnlinePlayers()) {
				opts.add(pl.getName());
			}
		}
		String last = a[a.length - 1].toLowerCase(Locale.ROOT);
		for (String o : opts) {
			if (o.toLowerCase(Locale.ROOT).startsWith(last)) {
				out.add(o);
			}
		}
		return out;
	}

	private static final Set<String> NO_SELL = Set.of("BEDROCK", "BARRIER", "SPAWNER", "TRIAL_SPAWNER", "VAULT", "LIGHT",
		"STRUCTURE_BLOCK", "STRUCTURE_VOID", "JIGSAW", "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK",
		"REINFORCED_DEEPSLATE", "END_PORTAL_FRAME", "DEBUG_STICK", "FARMLAND", "DIRT_PATH", "PETRIFIED_OAK_SLAB",
		"TEST_BLOCK", "TEST_INSTANCE_BLOCK");

	/** Satış fiyatı: önce sell listesi, sonra block-patterns, sonra block-default. Satılamıyorsa -1. */
	private long sellPrice(Material m) {
		long exact = getConfig().getLong("sell." + m.name(), -1L);
		if (exact >= 0) {
			return exact;
		}
		if (!getConfig().getBoolean("sell-all-blocks", true) || m.isAir() || !m.isItem()
			|| m.name().startsWith("LEGACY_") || NO_SELL.contains(m.name())) {
			return -1L;
		}
		ConfigurationSection pat = getConfig().getConfigurationSection("block-patterns");
		if (pat != null) {
			for (String k : pat.getKeys(false)) {
				if (m.name().contains(k)) {
					return pat.getLong(k);
				}
			}
		}
		return m.isBlock() ? getConfig().getLong("block-default", 1L) : getConfig().getLong("item-default", 1L);
	}

	/** Bir eşyanın tanesinin satış fiyatı; satılamıyorsa -1. Mağaza eşyaları alış fiyatının bir kısmına, büyülüler ek değerle satılır. */
	private long unitPrice(ItemStack it) {
		if (it == null || it.getType().isAir()) {
			return -1L;
		}
		if (it.hasItemMeta()) {
			String sid = it.getItemMeta().getPersistentDataContainer().get(shopKey(), PersistentDataType.STRING);
			if (sid != null) {
				long buy = FURNITURE.containsKey(sid) ? furniturePrice(sid) : getConfig().getLong("items." + sid + ".price", 1000L);
				if (sid.equals("zirh_seti")) {
					buy = buy / 4;
				}
				return Math.max(1L, (long) (buy * getConfig().getDouble("shop-sell-ratio", 0.4)));
			}
		}
		long base = sellPrice(it.getType());
		if (base < 0) {
			return -1L;
		}
		if (it.hasItemMeta() && it.getItemMeta().hasEnchants()) {
			long lv = 0;
			for (int l : it.getItemMeta().getEnchants().values()) {
				lv += l;
			}
			base += lv * getConfig().getLong("enchant-bonus", 4L);
		}
		return base;
	}

	/** İsimsiz, büyüsüz, açıklamasız eşya (hasarlı alet/zırh serbest). */
	private static boolean plain(ItemStack it) {
		if (!it.hasItemMeta()) {
			return true;
		}
		ItemMeta m = it.getItemMeta();
		return !m.hasDisplayName() && !m.hasLore() && !m.hasEnchants();
	}

	// ======== Günlük ödül ve görevler ========
	private static final long DAY_MS = 86_400_000L;
	private static final List<String> QUEST_IDS = List.of("ore", "mob", "blocks", "sell");

	private void claimDaily(Player p) {
		UUID u = p.getUniqueId();
		long now = System.currentTimeMillis();
		long last = data.getLong("daily." + u + ".t", 0L);
		if (last != 0L && now - last < DAY_MS) {
			msg(p, "&7Günlük ödülün hazır olmasına: &f" + fmt(DAY_MS - (now - last)));
			return;
		}
		int streak = last != 0L && now - last < 2 * DAY_MS ? data.getInt("daily." + u + ".streak", 0) + 1 : 1;
		int cap = Math.max(1, getConfig().getInt("daily.max-streak", 7));
		long reward = getConfig().getLong("daily.base", 200L) + getConfig().getLong("daily.per-streak", 50L) * (Math.min(streak, cap) - 1);
		data.set("daily." + u + ".t", now);
		data.set("daily." + u + ".streak", streak);
		setBalance(u, balance(u) + reward);
		save();
		snd(p, "success", Sound.ENTITY_PLAYER_LEVELUP);
		msg(p, "&aGünlük ödül: &6+" + reward + " Mekan Parası &7(seri: " + streak + " gün)");
	}

	private List<String> todayQuests(UUID u) {
		List<String> l = new ArrayList<>(QUEST_IDS);
		Collections.shuffle(l, new Random(u.getMostSignificantBits() ^ (System.currentTimeMillis() / DAY_MS)));
		return l.subList(0, Math.min(3, l.size()));
	}

	private void questsRollover(UUID u) {
		long day = System.currentTimeMillis() / DAY_MS;
		if (data.getLong("quests." + u + ".day", -1L) != day) {
			data.set("quests." + u, null);
			data.set("quests." + u + ".day", day);
		}
	}

	private void questProgress(Player p, String id, int amount) {
		UUID u = p.getUniqueId();
		questsRollover(u);
		List<String> today = todayQuests(u);
		if (!today.contains(id) || data.getBoolean("quests." + u + ".done." + id, false)) {
			return;
		}
		int target = getConfig().getInt("quests." + id + ".target", 50);
		int now = data.getInt("quests." + u + ".p." + id, 0) + amount;
		if (now < target) {
			data.set("quests." + u + ".p." + id, now);
			return;
		}
		data.set("quests." + u + ".p." + id, target);
		data.set("quests." + u + ".done." + id, true);
		long reward = getConfig().getLong("quests." + id + ".reward", 200L);
		setBalance(u, balance(u) + reward);
		snd(p, "success", Sound.ENTITY_PLAYER_LEVELUP);
		msg(p, "&aGörev tamamlandı: &f" + getConfig().getString("quests." + id + ".name", id) + " &6+" + reward);
		boolean all = true;
		for (String q : today) {
			all &= data.getBoolean("quests." + u + ".done." + q, false);
		}
		if (all) {
			long bonus = getConfig().getLong("quests-bonus", 300L);
			setBalance(u, balance(u) + bonus);
			msg(p, "&6Bugünün tüm görevleri bitti! &e+" + bonus + " bonus");
		}
		save();
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onQuestBreak(BlockBreakEvent e) {
		Player p = e.getPlayer();
		if (p.getGameMode() == GameMode.CREATIVE) {
			return;
		}
		questProgress(p, "blocks", 1);
		if (isOre(e.getBlock().getType())) {
			questProgress(p, "ore", 1);
		}
	}

	@EventHandler(ignoreCancelled = true)
	public void onQuestKill(EntityDeathEvent e) {
		Player p = e.getEntity().getKiller();
		if (p != null && e.getEntity() instanceof Monster) {
			questProgress(p, "mob", 1);
		}
	}

	private static String bar(int v, int max) {
		int f = max <= 0 ? 0 : Math.min(10, v * 10 / max);
		return "&a" + "|".repeat(f) + "&8" + "|".repeat(10 - f);
	}

	private void openQuests(Player p) {
		UUID u = p.getUniqueId();
		questsRollover(u);
		Inventory inv = Bukkit.createInventory(new GuiHolder("quests", "", 0), 27, color("&bGünlük Görevler"));
		fill(inv);
		int[] slots = {11, 13, 15};
		List<String> today = todayQuests(u);
		Map<String, Material> mats = Map.of("ore", Material.DIAMOND_PICKAXE, "mob", Material.IRON_SWORD,
			"blocks", Material.COBBLESTONE, "sell", Material.GOLD_NUGGET);
		for (int i = 0; i < today.size(); i++) {
			String id = today.get(i);
			int target = getConfig().getInt("quests." + id + ".target", 50);
			int prog = data.getInt("quests." + u + ".p." + id, 0);
			boolean done = data.getBoolean("quests." + u + ".done." + id, false);
			inv.setItem(slots[i], menuItem(done ? Material.LIME_DYE : mats.getOrDefault(id, Material.PAPER),
				(done ? "&a✔ " : "&e") + getConfig().getString("quests." + id + ".name", id),
				bar(prog, target) + " &7" + prog + "/" + target,
				"&7Ödül: &6" + getConfig().getLong("quests." + id + ".reward", 200L)));
		}
		long dl = DAY_MS - (System.currentTimeMillis() - data.getLong("daily." + u + ".t", 0L));
		inv.setItem(22, menuItem(dl <= 0 ? Material.GOLD_BLOCK : Material.CLOCK, "&eGünlük Ödül",
			dl <= 0 ? "&aHazır! Almak için tıkla" : "&7Kalan: &f" + fmt(dl),
			"&7Seri: &f" + data.getInt("daily." + u + ".streak", 0) + " gün"));
		inv.setItem(26, menuItem(Material.ARROW, "&eAna Menü"));
		p.openInventory(inv);
	}

	// ======== Özel eşyalar (zırh seti, şans sandığı, spawner) ========
	private record Reward(int w, Material m, int amt, long money) {
	}

	private static final List<Reward> CRATE_SMALL = List.of(
		new Reward(25, Material.IRON_INGOT, 16, 0), new Reward(20, Material.GOLD_INGOT, 8, 0),
		new Reward(14, Material.DIAMOND, 2, 0), new Reward(14, Material.EMERALD, 3, 0),
		new Reward(10, Material.GOLDEN_APPLE, 2, 0), new Reward(10, Material.EXPERIENCE_BOTTLE, 16, 0),
		new Reward(5, Material.AIR, 0, 800), new Reward(2, Material.NETHERITE_SCRAP, 1, 0));
	private static final List<Reward> CRATE_BIG = List.of(
		new Reward(20, Material.DIAMOND, 8, 0), new Reward(20, Material.EMERALD, 10, 0),
		new Reward(17, Material.NETHERITE_SCRAP, 3, 0), new Reward(20, Material.GOLDEN_APPLE, 6, 0),
		new Reward(8, Material.TOTEM_OF_UNDYING, 1, 0), new Reward(6, Material.AIR, 0, 2500),
		new Reward(5, Material.NETHERITE_INGOT, 1, 0), new Reward(4, Material.ENCHANTED_GOLDEN_APPLE, 1, 0));

	private ItemStack armorPiece(Material m, String part) {
		ItemStack it = new ItemStack(m);
		ItemMeta meta = it.getItemMeta();
		meta.setDisplayName(color("&d&lMekan " + part));
		meta.setLore(List.of(color("&74 parçayı birlikte giyince:"), color("&7Hız II + Zıplama I")));
		ench(meta, Enchantment.PROTECTION, 5);
		ench(meta, Enchantment.UNBREAKING, 4);
		ench(meta, Enchantment.MENDING, 1);
		meta.getPersistentDataContainer().set(itemKey(), PersistentDataType.STRING, "mekanzirh");
		meta.getPersistentDataContainer().set(shopKey(), PersistentDataType.STRING, "zirh_seti");
		it.setItemMeta(meta);
		return it;
	}

	private boolean hasFullSet(Player p) {
		ItemStack[] arm = p.getInventory().getArmorContents();
		for (ItemStack a : arm) {
			if (a == null || !a.hasItemMeta()
				|| !"mekanzirh".equals(a.getItemMeta().getPersistentDataContainer().get(itemKey(), PersistentDataType.STRING))) {
				return false;
			}
		}
		return arm.length == 4;
	}

	private ItemStack spawnerItem(EntityType t, String name, String id) {
		ItemStack it = new ItemStack(Material.SPAWNER);
		BlockStateMeta bm = (BlockStateMeta) it.getItemMeta();
		CreatureSpawner cs = (CreatureSpawner) bm.getBlockState();
		cs.setSpawnedType(t);
		bm.setBlockState(cs);
		bm.setDisplayName(color(name));
		bm.setLore(List.of(color("&7Yere koy, canavar üretsin")));
		bm.getPersistentDataContainer().set(shopKey(), PersistentDataType.STRING, id);
		it.setItemMeta(bm);
		return it;
	}

	private ItemStack extraDisplay(String id) {
		ConfigurationSection cs = getConfig().getConfigurationSection("items." + id);
		String name = cs == null ? id : cs.getString("name", id);
		switch (id) {
			case "zirh_seti": {
				ItemStack it = armorPiece(Material.NETHERITE_CHESTPLATE, "Zırhı");
				ItemMeta m = it.getItemMeta();
				m.setDisplayName(color(name));
				List<String> l = new ArrayList<>();
				for (String x : cs == null ? List.<String>of() : cs.getStringList("lore")) {
					l.add(color(x));
				}
				m.setLore(l);
				it.setItemMeta(m);
				return it;
			}
			case "sandik_kucuk":
			case "sandik_buyuk": {
				ItemStack it = new ItemStack(id.equals("sandik_buyuk") ? Material.ENDER_CHEST : Material.CHEST);
				ItemMeta m = it.getItemMeta();
				m.setDisplayName(color(name));
				List<String> l = new ArrayList<>();
				for (String x : cs == null ? List.<String>of() : cs.getStringList("lore")) {
					l.add(color(x));
				}
				m.setLore(l);
				it.setItemMeta(m);
				return it;
			}
			case "spawner_inek":
				return spawnerItem(EntityType.COW, name, id);
			case "spawner_zombi":
				return spawnerItem(EntityType.ZOMBIE, name, id);
			case "spawner_iskelet":
				return spawnerItem(EntityType.SKELETON, name, id);
			case "spawner_orumcek":
				return spawnerItem(EntityType.SPIDER, name, id);
			default:
				return null;
		}
	}

	private void giveOrDrop(Player p, ItemStack it) {
		for (ItemStack left : p.getInventory().addItem(it).values()) {
			p.getWorld().dropItemNaturally(p.getLocation(), left);
		}
	}

	private void buyExtra(Player p, String id) {
		long price = itemPrice("extras", id);
		UUID u = p.getUniqueId();
		if (balance(u) < price) {
			snd(p, "error", Sound.ENTITY_VILLAGER_NO);
			msg(p, "&cYetersiz para. Gerekli: &f" + price + "&c, bakiyen: &f" + balance(u));
			return;
		}
		if (id.startsWith("sandik")) {
			List<Reward> table = id.equals("sandik_buyuk") ? CRATE_BIG : CRATE_SMALL;
			int total = 0;
			for (Reward r : table) {
				total += r.w();
			}
			int roll = new Random().nextInt(total);
			Reward win = table.get(0);
			for (Reward r : table) {
				roll -= r.w();
				if (roll < 0) {
					win = r;
					break;
				}
			}
			setBalance(u, balance(u) - price);
			if (win.money() > 0) {
				setBalance(u, balance(u) + win.money());
				msg(p, "&6Sandıktan çıktı: &e+" + win.money() + " Mekan Parası!");
			} else {
				giveOrDrop(p, new ItemStack(win.m(), win.amt()));
				msg(p, "&6Sandıktan çıktı: &f" + win.amt() + "x " + win.m().name().toLowerCase(Locale.ROOT).replace('_', ' '));
			}
			snd(p, "crate", Sound.ENTITY_PLAYER_LEVELUP);
			save();
			return;
		}
		if (id.equals("zirh_seti")) {
			setBalance(u, balance(u) - price);
			giveOrDrop(p, armorPiece(Material.NETHERITE_HELMET, "Miğferi"));
			giveOrDrop(p, armorPiece(Material.NETHERITE_CHESTPLATE, "Göğüslüğü"));
			giveOrDrop(p, armorPiece(Material.NETHERITE_LEGGINGS, "Pantolonu"));
			giveOrDrop(p, armorPiece(Material.NETHERITE_BOOTS, "Botları"));
			save();
			msg(p, "&aMekan Zırh Seti alındı! &7(-" + price + ")");
			return;
		}
		ItemStack it = extraDisplay(id);
		if (it == null) {
			return;
		}
		setBalance(u, balance(u) - price);
		giveOrDrop(p, it);
		save();
		snd(p, "coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
		msg(p, "&aSatın alındı: " + it.getItemMeta().getDisplayName() + " &7(-" + price + ")");
	}

	// ======== Oyuncu pazarı ========
	private List<String> marketIds(UUID only) {
		ConfigurationSection sec = data.getConfigurationSection("market");
		List<String> ids = new ArrayList<>();
		if (sec != null) {
			for (String k : sec.getKeys(false)) {
				if (only == null || only.toString().equals(sec.getString(k + ".seller"))) {
					ids.add(k);
				}
			}
		}
		ids.sort((x, y) -> Long.compare(data.getLong("market." + y + ".t"), data.getLong("market." + x + ".t")));
		return ids;
	}

	private void listHand(Player p, long price) {
		ItemStack hand = p.getInventory().getItemInMainHand();
		if (hand.getType().isAir()) {
			msg(p, "&cElinde eşya yok.");
			return;
		}
		if (price < 1 || price > 1_000_000_000L) {
			msg(p, "&eKullanım: /pazar sat <fiyat>  &7(elindeki eşyanın hepsi bu fiyata satılır)");
			return;
		}
		UUID u = p.getUniqueId();
		if (marketIds(u).size() >= getConfig().getInt("market.max-per-player", 8)) {
			msg(p, "&cEn fazla " + getConfig().getInt("market.max-per-player", 8) + " ilanın olabilir.");
			return;
		}
		long id = data.getLong("market-next", 1L);
		data.set("market-next", id + 1);
		data.set("market." + id + ".seller", u.toString());
		data.set("market." + id + ".name", p.getName());
		data.set("market." + id + ".price", price);
		data.set("market." + id + ".item", hand.clone());
		data.set("market." + id + ".t", System.currentTimeMillis());
		p.getInventory().setItemInMainHand(null);
		save();
		msg(p, "&aİlan verildi: &f" + hand.getAmount() + "x &7- &6" + price + " Mekan Parası &7(/pazar ile gör)");
	}

	private ItemStack listingStack(String id, boolean mine) {
		ItemStack base = data.getItemStack("market." + id + ".item");
		if (base == null) {
			return null;
		}
		ItemStack it = base.clone();
		ItemMeta m = it.getItemMeta();
		List<String> lore = m.hasLore() ? new ArrayList<>(m.getLore()) : new ArrayList<>();
		lore.add("");
		lore.add(color("&7Satıcı: &f" + data.getString("market." + id + ".name", "?")));
		lore.add(color("&7Fiyat: &6" + data.getLong("market." + id + ".price") + " Mekan Parası"));
		lore.add(color(mine ? "&cTıkla: ilanı iptal et, eşyayı geri al" : "&eTıkla: satın al"));
		m.setLore(lore);
		it.setItemMeta(m);
		return it;
	}

	private void openMarket(Player p, int page) {
		List<String> ids = marketIds(null);
		int pages = Math.max(1, (ids.size() + 44) / 45);
		page = Math.max(0, Math.min(page, pages - 1));
		Inventory inv = Bukkit.createInventory(new GuiHolder("market", "", page), 54, color("&6Oyuncu Pazarı &8(" + (page + 1) + "/" + pages + ")"));
		fill(inv);
		for (int i = 0; i < 45; i++) {
			int idx = page * 45 + i;
			ItemStack it = idx < ids.size() ? listingStack(ids.get(idx), false) : null;
			inv.setItem(i, it);
		}
		inv.setItem(45, menuItem(Material.ARROW, "&e« Önceki"));
		inv.setItem(48, menuItem(Material.CHEST, "&eİlanlarım", "&7Kendi ilanların", "", "&eTıkla"));
		inv.setItem(49, menuItem(Material.BOOK, "&dEşya nasıl satılır?", "&7Eşyayı elinde tut ve yaz:", "&e/pazar sat <fiyat>",
			"&7Satışta &f%" + (int) (getConfig().getDouble("market.tax", 0.05) * 100) + " &7vergi alınır."));
		inv.setItem(52, menuItem(Material.ARROW, "&eAna Menü"));
		inv.setItem(53, menuItem(Material.ARROW, "&eSonraki »"));
		p.openInventory(inv);
	}

	private void openMyMarket(Player p) {
		List<String> ids = marketIds(p.getUniqueId());
		Inventory inv = Bukkit.createInventory(new GuiHolder("mymarket", "", 0), 54, color("&6İlanlarım"));
		fill(inv);
		for (int i = 0; i < 45 && i < ids.size(); i++) {
			inv.setItem(i, listingStack(ids.get(i), true));
		}
		inv.setItem(49, menuItem(Material.BOOK, "&dİlan ver", "&7Eşyayı elinde tut:", "&e/pazar sat <fiyat>"));
		inv.setItem(52, menuItem(Material.ARROW, "&ePazar"));
		p.openInventory(inv);
	}

	private void marketClick(Player p, GuiHolder h, int slot) {
		boolean mine = h.type.equals("mymarket");
		if (slot == 52) {
			if (mine) {
				openMarket(p, 0);
			} else {
				openMenu(p);
			}
			return;
		}
		if (!mine && slot == 45) {
			openMarket(p, h.page - 1);
			return;
		}
		if (!mine && slot == 53) {
			openMarket(p, h.page + 1);
			return;
		}
		if (!mine && slot == 48) {
			openMyMarket(p);
			return;
		}
		if (slot < 0 || slot >= 45) {
			return;
		}
		List<String> ids = marketIds(mine ? p.getUniqueId() : null);
		int idx = (mine ? 0 : h.page * 45) + slot;
		if (idx >= ids.size()) {
			return;
		}
		String id = ids.get(idx);
		ConfigurationSection sec = data.getConfigurationSection("market." + id);
		if (sec == null) {
			msg(p, "&cBu ilan artık yok.");
			reopenMarket(p, mine, h.page);
			return;
		}
		UUID seller = UUID.fromString(sec.getString("seller"));
		ItemStack item = sec.getItemStack("item");
		long price = sec.getLong("price");
		if (item == null) {
			data.set("market." + id, null);
			return;
		}
		if (mine) {
			data.set("market." + id, null);
			save();
			giveOrDrop(p, item);
			msg(p, "&aİlan iptal edildi, eşya geri verildi.");
			reopenMarket(p, true, 0);
			return;
		}
		if (seller.equals(p.getUniqueId())) {
			msg(p, "&7Kendi ilanın. İptal için &e/pazar ilanlarim&7.");
			return;
		}
		UUID b = p.getUniqueId();
		if (balance(b) >= price && !confirmed(p, "pazar:" + id, price)) {
			return;
		}
		if (balance(b) < price) {
			snd(p, "error", Sound.ENTITY_VILLAGER_NO);
			msg(p, "&cYetersiz para. Gerekli: &f" + price + "&c, bakiyen: &f" + balance(b));
			return;
		}
		data.set("market." + id, null);
		long net = price - (long) (price * getConfig().getDouble("market.tax", 0.05));
		setBalance(b, balance(b) - price);
		setBalance(seller, balance(seller) + net);
		save();
		giveOrDrop(p, item);
		snd(p, "coin", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
		msg(p, "&aSatın alındı: &f" + item.getAmount() + "x &7(-" + price + ")");
		Player sp = Bukkit.getPlayer(seller);
		if (sp != null) {
			snd(sp, "sold", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
			msg(sp, "&aPazarda eşyan satıldı: &6+" + net + " Mekan Parası &7(" + p.getName() + ")");
		}
		reopenMarket(p, false, h.page);
	}

	private void reopenMarket(Player p, boolean mine, int page) {
		if (mine) {
			openMyMarket(p);
		} else {
			openMarket(p, page);
		}
	}

	// ======== Silah yetenekleri ========
	private final Map<String, Long> abilityCd = new HashMap<>();

	private boolean cooldownOk(Player p, String key, long ms) {
		String k = p.getUniqueId() + key;
		long now = System.currentTimeMillis();
		long until = abilityCd.getOrDefault(k, 0L);
		if (now < until) {
			p.sendActionBar(color("&7Yetenek hazır olmasına: &f" + fmt(until - now)));
			return false;
		}
		abilityCd.put(k, now + ms);
		return true;
	}

	@EventHandler
	public void onAbility(PlayerInteractEvent e) {
		if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) {
			return;
		}
		Player p = e.getPlayer();
		ItemStack tool = p.getInventory().getItemInMainHand();
		if (tool.getType().isAir() || !tool.hasItemMeta()) {
			return;
		}
		String tag = tool.getItemMeta().getPersistentDataContainer().get(itemKey(), PersistentDataType.STRING);
		if ("thunder".equals(tag)) {
			if (!cooldownOk(p, "thunder", getConfig().getLong("abilities.thunder-cooldown", 20L) * 1000L)) {
				return;
			}
			int n = 0;
			for (Entity en : p.getNearbyEntities(7, 4, 7)) {
				if (en instanceof LivingEntity le && !(en instanceof Player pl && pl.getGameMode() != GameMode.SURVIVAL)) {
					le.getWorld().strikeLightningEffect(le.getLocation());
					le.damage(8.0, p);
					n++;
				}
			}
			p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 80, 3, 1, 3, 0.1);
			soundNear(p.getLocation(), "thunder", Sound.ENTITY_LIGHTNING_BOLT_THUNDER);
			p.sendActionBar(color("&eYıldırım Dalgası! &7(" + n + " hedef)"));
		} else if ("flame".equals(tag)) {
			if (!cooldownOk(p, "flame", getConfig().getLong("abilities.flame-cooldown", 15L) * 1000L)) {
				return;
			}
			int n = 0;
			for (Entity en : p.getNearbyEntities(6, 3, 6)) {
				if (en instanceof LivingEntity le && !(en instanceof Player pl && pl.getGameMode() != GameMode.SURVIVAL)) {
					le.setFireTicks(100);
					le.damage(5.0, p);
					le.setVelocity(le.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0).normalize().multiply(0.9).setY(0.4));
					n++;
				}
			}
			p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 120, 2.5, 0.6, 2.5, 0.03);
			soundNear(p.getLocation(), "flame", Sound.ITEM_FIRECHARGE_USE);
			p.sendActionBar(color("&6Alev Dalgası! &7(" + n + " hedef)"));
		}
	}

	@EventHandler
	public void onShoot(EntityShootBowEvent e) {
		if (!(e.getEntity() instanceof Player) || !(e.getProjectile() instanceof Arrow arrow)) {
			return;
		}
		ItemStack bow = e.getBow();
		if (bow != null && bow.hasItemMeta()
			&& "explosive".equals(bow.getItemMeta().getPersistentDataContainer().get(itemKey(), PersistentDataType.STRING))) {
			arrow.getPersistentDataContainer().set(itemKey(), PersistentDataType.STRING, "explosive");
			soundNear(arrow.getLocation(), "shoot", null);
		}
	}

	@EventHandler
	public void onArrowHit(ProjectileHitEvent e) {
		if (!(e.getEntity() instanceof Arrow arrow)
			|| !"explosive".equals(arrow.getPersistentDataContainer().get(itemKey(), PersistentDataType.STRING))) {
			return;
		}
		Entity src = arrow.getShooter() instanceof Entity en ? en : null;
		soundNear(arrow.getLocation(), "boom", null);
		arrow.getWorld().createExplosion(arrow.getLocation(), 2.2f, false, false, src);
		arrow.remove();
	}


	// ======== Sesler ve onay ========
	private final Set<UUID> packLoaded = new HashSet<>();
	private final Map<UUID, String> pendingKey = new HashMap<>();
	private final Map<UUID, Long> pendingTime = new HashMap<>();

	@EventHandler
	public void onPackStatus(PlayerResourcePackStatusEvent e) {
		if (e.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
			packLoaded.add(e.getPlayer().getUniqueId());
		} else if (e.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED
			|| e.getStatus() == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) {
			packLoaded.remove(e.getPlayer().getUniqueId());
		}
	}

	@EventHandler
	public void onPackQuit(PlayerQuitEvent e) {
		packLoaded.remove(e.getPlayer().getUniqueId());
		pendingKey.remove(e.getPlayer().getUniqueId());
		pendingTime.remove(e.getPlayer().getUniqueId());
	}

	/** Paket yüklüyse özel ses, değilse vanilla yedeği (null: yedek yok). */
	private void snd(Player p, String key, Sound fallback) {
		if (packLoaded.contains(p.getUniqueId())) {
			p.playSound(p.getLocation(), "mekan:" + key, 1f, 1f);
		} else if (fallback != null) {
			p.playSound(p.getLocation(), fallback, 0.7f, 1f);
		}
	}

	private void soundNear(Location at, String key, Sound fallback) {
		for (Player o : at.getWorld().getPlayers()) {
			if (o.getLocation().distanceSquared(at) > 32 * 32) {
				continue;
			}
			if (packLoaded.contains(o.getUniqueId())) {
				o.playSound(at, "mekan:" + key, 1.5f, 1f);
			} else if (fallback != null) {
				o.playSound(at, fallback, 0.8f, 1f);
			}
		}
	}

	/** Pahalı alımlarda 5 saniye içinde ikinci tıklama ister. */
	private boolean confirmed(Player p, String key, long price) {
		long limit = getConfig().getLong("confirm-above", 1500L);
		if (limit <= 0 || price < limit) {
			return true;
		}
		UUID u = p.getUniqueId();
		long now = System.currentTimeMillis();
		if (key.equals(pendingKey.get(u)) && now - pendingTime.getOrDefault(u, 0L) < 5000L) {
			pendingKey.remove(u);
			return true;
		}
		pendingKey.put(u, key);
		pendingTime.put(u, now);
		snd(p, "click", Sound.UI_BUTTON_CLICK);
		msg(p, "&e" + price + " Mekan Parası harcanacak. Onaylamak için 5 saniye içinde tekrar tıkla.");
		return false;
	}

	private boolean ourGui(InventoryHolder h) {
		return h instanceof ShopHolder || h instanceof MenuHolder || h instanceof GuiHolder;
	}

	@EventHandler
	public void onGuiSound(InventoryClickEvent e) {
		if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()
			|| !ourGui(e.getView().getTopInventory().getHolder())) {
			return;
		}
		ItemStack it = e.getCurrentItem();
		if (it != null && !it.getType().isAir() && it.getType() != Material.GRAY_STAINED_GLASS_PANE) {
			snd(p, "click", Sound.UI_BUTTON_CLICK);
		}
	}

	/** Menüye sürüklenen eşya kapanınca kaybolurdu; satış menüsü dışında sürüklemeyi engelle. */
	@EventHandler
	public void onGuiDrag(InventoryDragEvent e) {
		InventoryHolder h = e.getView().getTopInventory().getHolder();
		if (!ourGui(h) || (h instanceof GuiHolder g && g.type.equals("sell"))) {
			return;
		}
		for (int raw : e.getRawSlots()) {
			if (raw < e.getView().getTopInventory().getSize()) {
				e.setCancelled(true);
				return;
			}
		}
	}

	// ======== Vuruş sesleri ========
	private final Map<UUID, Long> lastHitSound = new HashMap<>();

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onHitSound(EntityDamageByEntityEvent e) {
		if (!(e.getDamager() instanceof Player p)) {
			return;
		}
		ItemStack tool = p.getInventory().getItemInMainHand();
		if (tool.getType().isAir() || !tool.hasItemMeta()) {
			return;
		}
		String id = tool.getItemMeta().getPersistentDataContainer().get(shopKey(), PersistentDataType.STRING);
		if (id == null) {
			return;
		}
		String key = id.equals("mekan_kilici") ? "slash" : id.equals("simsek_kilici") ? "zap" : id.equals("mekan_baltasi") ? "chop" : null;
		long now = System.currentTimeMillis();
		if (key != null && now - lastHitSound.getOrDefault(p.getUniqueId(), 0L) > 200L) {
			lastHitSound.put(p.getUniqueId(), now);
			soundNear(e.getEntity().getLocation(), key, null);
		}
	}

	// ======== Mobilyalar ========
	/** ad, varsayılan fiyat, tıklama yüksekliği, oturma yüksekliği (-1: oturulmaz). */
	private record Furn(String name, long price, float height, double seat) {
	}

	/** Sıra, kaynak paketindeki model verisiyle (7360+i) aynı olmalı: resourcepack/tools/furniture.py */
	private static final Map<String, Furn> FURNITURE = new LinkedHashMap<>();

	static {
		FURNITURE.put("koltuk", new Furn("&cKoltuk", 300L, 0.95f, 0.45));
		FURNITURE.put("sandalye", new Furn("&6Sandalye", 150L, 1.05f, 0.49));
		FURNITURE.put("masa", new Furn("&6Masa", 200L, 0.85f, -1));
		FURNITURE.put("lamba", new Furn("&eLamba", 250L, 1.45f, -1));
		FURNITURE.put("televizyon", new Furn("&9Televizyon", 400L, 1.05f, -1));
		FURNITURE.put("saksi", new Furn("&aSaksı", 100L, 1.15f, -1));
	}

	private NamespacedKey decoKey() {
		return new NamespacedKey(this, "deco");
	}

	private long furniturePrice(String id) {
		return getConfig().getLong("furniture." + id + ".price", FURNITURE.get(id).price());
	}

	private ItemStack furnitureItem(String id) {
		ItemStack it = new ItemStack(Material.PAPER);
		ItemMeta m = it.getItemMeta();
		m.setDisplayName(color(FURNITURE.get(id).name()));
		List<String> lore = new ArrayList<>();
		lore.add(color("&7Bloğun üstüne sağ tık: yerleştir"));
		lore.add(color("&7Sol tık: geri al"));
		if (FURNITURE.get(id).seat() >= 0) {
			lore.add(color("&7Sağ tık: otur"));
		}
		m.setLore(lore);
		m.setCustomModelData(7360 + new ArrayList<>(FURNITURE.keySet()).indexOf(id));
		m.getPersistentDataContainer().set(decoKey(), PersistentDataType.STRING, id);
		m.getPersistentDataContainer().set(shopKey(), PersistentDataType.STRING, id);
		it.setItemMeta(m);
		return it;
	}

	private String decoId(Entity en) {
		return en.getPersistentDataContainer().get(decoKey(), PersistentDataType.STRING);
	}

	@EventHandler(priority = EventPriority.HIGH)
	public void onFurniturePlace(PlayerInteractEvent e) {
		if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) {
			return;
		}
		Player p = e.getPlayer();
		ItemStack hand = p.getInventory().getItemInMainHand();
		if (hand.getType().isAir() || !hand.hasItemMeta()) {
			return;
		}
		String id = hand.getItemMeta().getPersistentDataContainer().get(decoKey(), PersistentDataType.STRING);
		if (id == null || !FURNITURE.containsKey(id) || e.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) {
			return;
		}
		e.setCancelled(true);
		if (p.getGameMode() == GameMode.ADVENTURE || p.getGameMode() == GameMode.SPECTATOR) {
			return;
		}
		Block at = e.getClickedBlock().getRelative(BlockFace.UP);
		if (e.getBlockFace() != BlockFace.UP || !at.isPassable() || at.isLiquid()) {
			p.sendActionBar(color("&7Mobilyayı boş bir yere, bloğun üstüne koy."));
			return;
		}
		int inChunk = 0;
		for (Entity en : at.getChunk().getEntities()) {
			if (en instanceof Interaction && decoId(en) != null) {
				inChunk++;
				if (en.getLocation().getBlock().equals(at)) {
					p.sendActionBar(color("&7Burada zaten mobilya var."));
					return;
				}
			}
		}
		if (inChunk >= getConfig().getInt("furniture-per-chunk", 40)) {
			p.sendActionBar(color("&cBu bölgede çok fazla mobilya var."));
			return;
		}
		Furn f = FURNITURE.get(id);
		Location floor = at.getLocation().add(0.5, 0, 0.5);
		// Modelin ön yüzü oyuncuya baksın; 90 derecenin katlarına yuvarlanır
		float yaw = Math.round((p.getLocation().getYaw() + 180f) / 90f) * 90f + (float) getConfig().getDouble("furniture-yaw-offset", 0);
		ItemStack shown = furnitureItem(id);
		ItemDisplay display = floor.getWorld().spawn(floor.clone().add(0, 0.5, 0), ItemDisplay.class, d -> {
			d.setItemStack(shown);
			d.setRotation(yaw, 0f);
			d.getPersistentDataContainer().set(decoKey(), PersistentDataType.STRING, id);
		});
		floor.getWorld().spawn(floor, Interaction.class, i -> {
			i.setInteractionWidth(0.9f);
			i.setInteractionHeight(f.height());
			i.setRotation(yaw, 0f);
			i.getPersistentDataContainer().set(decoKey(), PersistentDataType.STRING, id);
			i.getPersistentDataContainer().set(new NamespacedKey(this, "display"), PersistentDataType.STRING, display.getUniqueId().toString());
			i.getPersistentDataContainer().set(new NamespacedKey(this, "owner"), PersistentDataType.STRING, p.getUniqueId().toString());
		});
		if (id.equals("lamba") && at.getType().isAir()) {
			at.setType(Material.LIGHT);
		}
		if (p.getGameMode() != GameMode.CREATIVE) {
			hand.setAmount(hand.getAmount() - 1);
		}
		soundNear(floor, "place", Sound.BLOCK_WOOD_PLACE);
	}

	@EventHandler
	public void onFurnitureSit(PlayerInteractEntityEvent e) {
		if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof Interaction box)) {
			return;
		}
		String id = decoId(box);
		if (id == null || !FURNITURE.containsKey(id)) {
			return;
		}
		e.setCancelled(true);
		Player p = e.getPlayer();
		Furn f = FURNITURE.get(id);
		if (f.seat() < 0 || p.isSneaking() || p.isInsideVehicle()) {
			return;
		}
		Location at = box.getLocation().add(0, f.seat(), 0);
		for (Entity en : at.getWorld().getNearbyEntities(at, 0.4, 0.6, 0.4)) {
			if (en instanceof ArmorStand && decoId(en) != null && !en.getPassengers().isEmpty()) {
				p.sendActionBar(color("&7Burada biri oturuyor."));
				return;
			}
		}
		ArmorStand seat = at.getWorld().spawn(at, ArmorStand.class, a -> {
			a.setInvisible(true);
			a.setMarker(true);
			a.setGravity(false);
			a.setPersistent(false);
			a.getPersistentDataContainer().set(decoKey(), PersistentDataType.STRING, "seat");
		});
		seat.addPassenger(p);
		snd(p, "sit", null);
	}

	@EventHandler
	public void onSeatLeave(EntityDismountEvent e) {
		if (e.getDismounted() instanceof ArmorStand seat && "seat".equals(decoId(seat))) {
			getServer().getScheduler().runTask(this, seat::remove);
		}
	}

	@EventHandler
	public void onSeatQuit(PlayerQuitEvent e) {
		Entity v = e.getPlayer().getVehicle();
		if (v instanceof ArmorStand && "seat".equals(decoId(v))) {
			v.remove();
		}
	}

	@EventHandler
	public void onFurniturePickup(PrePlayerAttackEntityEvent e) {
		if (!(e.getAttacked() instanceof Interaction box)) {
			return;
		}
		String id = decoId(box);
		if (id == null || !FURNITURE.containsKey(id)) {
			return;
		}
		e.setCancelled(true);
		Player p = e.getPlayer();
		String owner = box.getPersistentDataContainer().get(new NamespacedKey(this, "owner"), PersistentDataType.STRING);
		if (!p.getUniqueId().toString().equals(owner) && !p.hasPermission("mekan.admin")) {
			p.sendActionBar(color("&cBu mobilya sana ait değil."));
			return;
		}
		String disp = box.getPersistentDataContainer().get(new NamespacedKey(this, "display"), PersistentDataType.STRING);
		if (disp != null) {
			Entity d = Bukkit.getEntity(UUID.fromString(disp));
			if (d != null) {
				d.remove();
			}
		}
		Block at = box.getLocation().getBlock();
		if (id.equals("lamba") && at.getType() == Material.LIGHT) {
			at.setType(Material.AIR);
		}
		for (Entity en : box.getWorld().getNearbyEntities(box.getLocation(), 0.4, 1.0, 0.4)) {
			if (en instanceof ArmorStand && "seat".equals(decoId(en))) {
				en.remove();
			}
		}
		box.remove();
		if (p.getGameMode() != GameMode.CREATIVE) {
			giveOrDrop(p, furnitureItem(id));
		}
		soundNear(at.getLocation(), "place", Sound.BLOCK_WOOD_BREAK);
	}

	private static long parse(String s) {
		try {
			return Long.parseLong(s);
		} catch (NumberFormatException e) {
			return -1L;
		}
	}
}
