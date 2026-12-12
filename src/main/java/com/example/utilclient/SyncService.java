package com.example.utilclient;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client Ağı: aynı modu kullananların seçtiği skin/pelerin bilgisini ortak (kendi kurduğun) bir servis üzerinden paylaşır.
 * Servis kapalıysa/yanlışsa hiçbir şey olmaz; oyun etkilenmez. Servis kodu: worker/worker.js.
 */
public final class SyncService {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
	private static final Map<UUID, int[]> REMOTE = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> ASKED = new ConcurrentHashMap<>();
	private static final AtomicBoolean BUSY = new AtomicBoolean(false);
	private static String lastKey = "";
	private static long lastPostAt;
	private static long lastQuery;
	private static long failUntil;
	private static int counter;
	private static volatile String status = "Kapalı";

	private SyncService() {
	}

	public static String status() {
		return status;
	}

	/** Bu oyuncu modu kullanıyor mu (servise kayıtlı)? */
	public static boolean has(UUID id) {
		return id != null && Config.get().syncEnabled && REMOTE.containsKey(id);
	}

	/** {skin, pelerin} indeksleri (-1 = seçilmemiş) veya kayıt yoksa null. */
	public static int[] get(UUID id) {
		if (id == null || !Config.get().syncEnabled) {
			return null;
		}
		return REMOTE.get(id);
	}

	private static String base() {
		String u = Config.get().syncUrl;
		if (u == null) {
			return "";
		}
		u = u.trim();
		while (u.endsWith("/")) {
			u = u.substring(0, u.length() - 1);
		}
		return u.startsWith("https://") || u.startsWith("http://") ? u : "";
	}

	/** Panodaki adresi ayara yazar (menüdeki düğme). */
	public static void pasteUrl() {
		MinecraftClient mc = MinecraftClient.getInstance();
		String clip = "";
		try {
			clip = mc.keyboard.getClipboard();
		} catch (Throwable ignored) {
		}
		clip = clip == null ? "" : clip.trim();
		if (clip.startsWith("https://") || clip.startsWith("http://")) {
			Config.get().syncUrl = clip;
			lastKey = "";
			Config.markDirty();
			note("Client Ağı adresi kaydedildi");
		} else {
			note("Panoda geçerli bir adres yok (https://...)");
		}
	}

	public static void showStatus() {
		note("Client Ağı: " + status);
	}

	private static void note(String msg) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) {
			mc.player.sendMessage(Lang.lit(msg), true);
		}
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		if (mc.world == null || mc.player == null) {
			REMOTE.clear();
			ASKED.clear();
			lastKey = "";
			return;
		}
		if (!c.syncEnabled) {
			status = "Kapalı";
			if (!REMOTE.isEmpty()) {
				REMOTE.clear();
				ASKED.clear();
			}
			return;
		}
		String base = base();
		if (base.isEmpty()) {
			status = "Adres girilmemiş";
			return;
		}
		if (++counter < 20) {
			return;
		}
		counter = 0;
		long now = System.currentTimeMillis();
		if (now < failUntil || BUSY.get()) {
			return;
		}
		int s = c.skinEnabled ? c.skinChoice : -1;
		int cp = c.capeEnabled ? c.capeChoice : -1;
		int ks = Cosmetics.localMask();
		String key = s + "," + cp + "," + ks;
		if (!key.equals(lastKey) || now - lastPostAt > 6L * 3600_000L) {
			post(base, mc.player.getUuid(), s, cp, ks, key, now);
			return;
		}
		if (c.syncShow && now - lastQuery > 8000L) {
			List<UUID> ask = new ArrayList<>();
			for (PlayerEntity p : mc.world.getPlayers()) {
				if (p == mc.player) {
					continue;
				}
				Long t = ASKED.get(p.getUuid());
				if ((t == null || now - t > 60_000L) && ask.size() < 40) {
					ask.add(p.getUuid());
				}
			}
			lastQuery = now;
			if (!ask.isEmpty()) {
				query(base, ask, now);
			}
		}
	}

	private static void post(String base, UUID id, int s, int c, int k, String key, long now) {
		BUSY.set(true);
		Thread t = new Thread(() -> {
			try {
				String body = "{\"id\":\"" + id + "\",\"s\":" + s + ",\"c\":" + c + ",\"k\":" + k + "}";
				HttpRequest r = HttpRequest.newBuilder(URI.create(base + "/set")).timeout(Duration.ofSeconds(6))
					.header("content-type", "application/json").header("User-Agent", "mahirinmekan-client/1.0")
					.POST(HttpRequest.BodyPublishers.ofString(body)).build();
				HttpResponse<String> res = HTTP.send(r, HttpResponse.BodyHandlers.ofString());
				if (res.statusCode() == 200) {
					lastKey = key;
					lastPostAt = now;
					status = "Bağlı";
				} else {
					fail("HTTP " + res.statusCode());
				}
			} catch (Throwable e) {
				fail(e.getClass().getSimpleName());
			} finally {
				BUSY.set(false);
			}
		}, "mm-sync-post");
		t.setDaemon(true);
		t.start();
	}

	private static void query(String base, List<UUID> ask, long now) {
		BUSY.set(true);
		Thread t = new Thread(() -> {
			try {
				StringBuilder ids = new StringBuilder();
				for (UUID u : ask) {
					if (ids.length() > 0) {
						ids.append(',');
					}
					ids.append(u);
				}
				String url = base + "/get?ids=" + URLEncoder.encode(ids.toString(), StandardCharsets.UTF_8);
				HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(6))
					.header("User-Agent", "mahirinmekan-client/1.0").GET().build();
				HttpResponse<String> res = HTTP.send(r, HttpResponse.BodyHandlers.ofString());
				if (res.statusCode() != 200) {
					fail("HTTP " + res.statusCode());
					return;
				}
				JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
				for (UUID u : ask) {
					JsonElement e = o.get(u.toString());
					if (e != null && e.isJsonObject()) {
						JsonObject v = e.getAsJsonObject();
						REMOTE.put(u, new int[]{v.get("s").getAsInt(), v.get("c").getAsInt(),
							v.has("k") ? v.get("k").getAsInt() : 0});
					} else {
						REMOTE.remove(u);
					}
					ASKED.put(u, now);
				}
				status = "Bağlı";
			} catch (Throwable e) {
				fail(e.getClass().getSimpleName());
			} finally {
				BUSY.set(false);
			}
		}, "mm-sync-get");
		t.setDaemon(true);
		t.start();
	}

	private static void fail(String why) {
		status = "Bağlantı hatası (" + why + ")";
		failUntil = System.currentTimeMillis() + 120_000L;
	}
}
