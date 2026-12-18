package com.mahirinmekan.plugin;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Mahir'in Mekan: home, tpa, back, spawn, rtp ve ölüm noktası. */
public final class MahirinMekan extends JavaPlugin implements Listener {
	private static final String PREFIX = ChatColor.GOLD + "[Mekan] " + ChatColor.RESET;

	private File homesFile;
	private YamlConfiguration homes;
	private final Map<UUID, Location> back = new HashMap<>();
	private final Map<UUID, Long> tpaTo = new HashMap<>();      // hedef -> istek zamanı
	private final Map<UUID, UUID> tpaFrom = new HashMap<>();    // hedef -> isteği gönderen
	private final Map<UUID, BukkitTask> pending = new HashMap<>();
	private final Map<UUID, Long> rtpCool = new HashMap<>();

	@Override
	public void onEnable() {
		saveDefaultConfig();
		homesFile = new File(getDataFolder(), "homes.yml");
		homes = YamlConfiguration.loadConfiguration(homesFile);
		getServer().getPluginManager().registerEvents(this, this);
		getLogger().info("Mahir'in Mekan plugin açıldı.");
	}

	private void msg(CommandSender s, String m) {
		s.sendMessage(PREFIX + ChatColor.translateAlternateColorCodes('&', m));
	}

	private void saveHomes() {
		try {
			homes.save(homesFile);
		} catch (IOException e) {
			getLogger().warning("homes.yml kaydedilemedi: " + e.getMessage());
		}
	}

	// ---- Olaylar ----
	@EventHandler
	public void onDeath(PlayerDeathEvent e) {
		Player p = e.getEntity();
		Location l = p.getLocation();
		back.put(p.getUniqueId(), l.clone());
		msg(p, "&cÖldün! Konum: &f" + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ()
			+ " &7(" + l.getWorld().getName() + ")  &e/back &7ile dönebilirsin.");
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent e) {
		String m = getConfig().getString("join-message", "");
		if (!m.isEmpty()) {
			e.setJoinMessage(ChatColor.translateAlternateColorCodes('&', m.replace("%player%", e.getPlayer().getName())));
		}
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent e) {
		cancelPending(e.getPlayer().getUniqueId());
		String m = getConfig().getString("quit-message", "");
		if (!m.isEmpty()) {
			e.setQuitMessage(ChatColor.translateAlternateColorCodes('&', m.replace("%player%", e.getPlayer().getName())));
		}
	}

	// ---- Işınlanma (bekleme + hareket iptali) ----
	private void cancelPending(UUID id) {
		BukkitTask t = pending.remove(id);
		if (t != null) {
			t.cancel();
		}
	}

	private void teleport(Player p, Location dest, String what) {
		int delay = getConfig().getInt("teleport-delay-seconds", 3);
		cancelPending(p.getUniqueId());
		if (delay <= 0) {
			doTp(p, dest);
			return;
		}
		Location start = p.getLocation().clone();
		msg(p, "&7" + what + " için &f" + delay + " sn &7bekle, hareket etme.");
		final int[] left = {delay};
		BukkitTask task = getServer().getScheduler().runTaskTimer(this, () -> {
			if (!p.isOnline()) {
				cancelPending(p.getUniqueId());
				return;
			}
			Location now = p.getLocation();
			if (now.getWorld() != start.getWorld() || now.distanceSquared(start) > 0.6) {
				cancelPending(p.getUniqueId());
				msg(p, "&cHareket ettin, ışınlanma iptal.");
				return;
			}
			left[0]--;
			if (left[0] <= 0) {
				cancelPending(p.getUniqueId());
				doTp(p, dest);
			}
		}, 20L, 20L);
		pending.put(p.getUniqueId(), task);
	}

	private void doTp(Player p, Location dest) {
		back.put(p.getUniqueId(), p.getLocation().clone());
		p.teleportAsync(dest).thenAccept(ok -> {
			if (ok) {
				msg(p, "&aIşınlandın.");
			}
		});
	}

	// ---- Komutlar ----
	@Override
	public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
		if (!(sender instanceof Player p)) {
			sender.sendMessage("Bu komutu sadece oyuncular kullanabilir.");
			return true;
		}
		String c = cmd.getName().toLowerCase(Locale.ROOT);
		UUID id = p.getUniqueId();
		switch (c) {
			case "sethome" -> {
				String n = (a.length > 0 ? a[0] : "home").toLowerCase(Locale.ROOT);
				ConfigurationSection sec = homes.getConfigurationSection(id.toString());
				int count = sec == null ? 0 : sec.getKeys(false).size();
				boolean exists = sec != null && sec.contains(n);
				if (!exists && count >= getConfig().getInt("max-homes", 3) && !p.hasPermission("mekan.homes.unlimited")) {
					msg(p, "&cEn fazla " + getConfig().getInt("max-homes", 3) + " home kaydedebilirsin. &7/delhome ile sil.");
					return true;
				}
				homes.set(id + "." + n, p.getLocation());
				saveHomes();
				msg(p, "&aHome kaydedildi: &f" + n);
			}
			case "home" -> {
				String n = (a.length > 0 ? a[0] : "home").toLowerCase(Locale.ROOT);
				Object o = homes.get(id + "." + n);
				if (!(o instanceof Location l)) {
					msg(p, "&cBu isimde home yok. &7/homes ile listele.");
					return true;
				}
				teleport(p, l, "Home '" + n + "'");
			}
			case "delhome" -> {
				if (a.length == 0) {
					msg(p, "&eKullanım: /delhome <isim>");
					return true;
				}
				String n = a[0].toLowerCase(Locale.ROOT);
				if (!homes.contains(id + "." + n)) {
					msg(p, "&cBu isimde home yok.");
					return true;
				}
				homes.set(id + "." + n, null);
				saveHomes();
				msg(p, "&aHome silindi: &f" + n);
			}
			case "homes" -> {
				ConfigurationSection sec = homes.getConfigurationSection(id.toString());
				if (sec == null || sec.getKeys(false).isEmpty()) {
					msg(p, "&7Hiç home yok. &e/sethome &7ile kaydet.");
				} else {
					List<String> l = new ArrayList<>(sec.getKeys(false));
					Collections.sort(l);
					msg(p, "&7Home'ların: &f" + String.join("&7, &f", l));
				}
			}
			case "tpa" -> {
				if (a.length == 0) {
					msg(p, "&eKullanım: /tpa <oyuncu>");
					return true;
				}
				Player t = getServer().getPlayerExact(a[0]);
				if (t == null || t == p) {
					msg(p, "&cOyuncu bulunamadı.");
					return true;
				}
				tpaFrom.put(t.getUniqueId(), id);
				tpaTo.put(t.getUniqueId(), System.currentTimeMillis());
				msg(p, "&aİstek gönderildi: &f" + t.getName());
				msg(t, "&f" + p.getName() + " &7sana ışınlanmak istiyor. &a/tpaccept &7ya da &c/tpdeny");
			}
			case "tpaccept" -> {
				UUID from = tpaFrom.get(id);
				Long when = tpaTo.get(id);
				long ttl = getConfig().getLong("tpa-expire-seconds", 60) * 1000L;
				if (from == null || when == null || System.currentTimeMillis() - when > ttl) {
					msg(p, "&cBekleyen istek yok.");
					return true;
				}
				Player f = getServer().getPlayer(from);
				tpaFrom.remove(id);
				tpaTo.remove(id);
				if (f == null) {
					msg(p, "&cOyuncu çevrimdışı.");
					return true;
				}
				msg(p, "&aİstek kabul edildi.");
				teleport(f, p.getLocation(), p.getName() + " yanına ışınlanma");
			}
			case "tpdeny" -> {
				UUID from = tpaFrom.remove(id);
				tpaTo.remove(id);
				if (from == null) {
					msg(p, "&cBekleyen istek yok.");
					return true;
				}
				Player f = getServer().getPlayer(from);
				if (f != null) {
					msg(f, "&c" + p.getName() + " isteğini reddetti.");
				}
				msg(p, "&7İstek reddedildi.");
			}
			case "back" -> {
				Location l = back.get(id);
				if (l == null) {
					msg(p, "&cDönülecek konum yok.");
					return true;
				}
				teleport(p, l.clone(), "Önceki konuma dönmek");
			}
			case "spawn" -> teleport(p, p.getWorld().getSpawnLocation().add(0.5, 0, 0.5), "Spawn'a gitmek");
			case "rtp" -> rtp(p);
			default -> {
				return false;
			}
		}
		return true;
	}

	private void rtp(Player p) {
		long now = System.currentTimeMillis();
		long cool = getConfig().getLong("rtp-cooldown-seconds", 60) * 1000L;
		Long last = rtpCool.get(p.getUniqueId());
		if (last != null && now - last < cool && !p.hasPermission("mekan.rtp.nocooldown")) {
			msg(p, "&c/rtp için &f" + ((cool - (now - last)) / 1000L + 1) + " sn &cbeklemelisin.");
			return;
		}
		World w = p.getWorld();
		if (w.getEnvironment() != World.Environment.NORMAL) {
			msg(p, "&c/rtp sadece Overworld'de çalışır.");
			return;
		}
		int r = Math.max(100, getConfig().getInt("rtp-radius", 3000));
		Location c = w.getSpawnLocation();
		for (int i = 0; i < 12; i++) {
			int x = c.getBlockX() + ThreadLocalRandom.current().nextInt(-r, r + 1);
			int z = c.getBlockZ() + ThreadLocalRandom.current().nextInt(-r, r + 1);
			int y = w.getHighestBlockYAt(x, z);
			Material ground = w.getBlockAt(x, y, z).getType();
			if (ground == Material.WATER || ground == Material.LAVA || ground == Material.AIR || ground == Material.BEDROCK) {
				continue;
			}
			rtpCool.put(p.getUniqueId(), now);
			teleport(p, new Location(w, x + 0.5, y + 1, z + 0.5), "Rastgele ışınlanma");
			return;
		}
		msg(p, "&cUygun yer bulunamadı, tekrar dene.");
	}
}
