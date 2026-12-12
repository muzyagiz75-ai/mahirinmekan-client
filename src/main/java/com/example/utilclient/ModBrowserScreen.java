package com.example.utilclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Modrinth'ten mod arayıp doğrudan mods klasörüne indiren basit ekran (Fabric + oyun sürümü filtreli). */
public class ModBrowserScreen extends Screen {
	private static final String API = "https://api.modrinth.com/v2";
	private int perPage() {
		return Math.max(2, Math.min(8, (this.height - LIST_Y - 52) / ROW_STEP));
	}
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();

	private record Hit(String id, String title, String author, String desc, long downloads, String icon) {
	}

	private static final int ICON = 48;
	private static final Map<String, Identifier> ICONS = new ConcurrentHashMap<>();
	private static final Map<String, Boolean> REQUESTED = new ConcurrentHashMap<>();
	/** İndirilemeyen / çözülemeyen (webp, svg gibi) ikonlar: bunlar için harfli yedek simge çizilir. */
	private static final Map<String, int[]> SIZES = new ConcurrentHashMap<>();
	private static final Map<String, Boolean> FAILED = new ConcurrentHashMap<>();
	private static final ConcurrentLinkedQueue<Object[]> PENDING = new ConcurrentLinkedQueue<>();
	private static int iconSeq;

	/** İkonu arka planda indirir, 48x48 PNG'ye çevirir; GPU'ya yükleme çizim iş parçacığında yapılır. */
	private static void requestIcon(String url) {
		if (url == null || url.isEmpty() || REQUESTED.putIfAbsent(url, Boolean.TRUE) != null) {
			return;
		}
		fetchIcon(url, false);
	}

	/** proxied=true: doğrudan indirme/çözme başarısız olduysa PNG dönüştürücü üzerinden yeniden dener. */
	private static void fetchIcon(String url, boolean proxied) {
		Thread t = new Thread(() -> {
			try {
				String low = url.toLowerCase();
				int q = low.indexOf('?');
				String path = q >= 0 ? low.substring(0, q) : low;
				String fetchUrl = url;
				if (proxied || path.endsWith(".webp") || path.endsWith(".svg") || path.endsWith(".avif")) {
					// Minecraft bu biçimleri okuyamaz: herkese açık görsel dönüştürücüden 64px PNG iste.
					fetchUrl = "https://wsrv.nl/?w=64&h=64&fit=contain&output=png&url="
						+ java.net.URLEncoder.encode(url, java.nio.charset.StandardCharsets.UTF_8);
				}
				HttpRequest r = HttpRequest.newBuilder(URI.create(fetchUrl)).header("User-Agent", "mahirinmekan-client/1.0").GET().build();
				HttpResponse<byte[]> res = HTTP.send(r, HttpResponse.BodyHandlers.ofByteArray());
				if (res.statusCode() != 200) {
					if (proxied) {
						FAILED.put(url, Boolean.TRUE);
					} else {
						fetchIcon(url, true);
					}
					return;
				}
				BufferedImage src = null;
				try {
					src = ImageIO.read(new ByteArrayInputStream(res.body()));
				} catch (Throwable ignored) {
				}
				if (src == null) {
					// Java'nın resim okuyucusu çalışmıyorsa Minecraft'ın kendi okuyucusuna (PNG/JPG/GIF/BMP) ham veriyi ver.
					PENDING.add(new Object[]{url, res.body(), proxied});
					return;
				}
				BufferedImage dst = new BufferedImage(ICON, ICON, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = dst.createGraphics();
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g.drawImage(src, 0, 0, ICON, ICON, null);
				g.dispose();
				ByteArrayOutputStream out = new ByteArrayOutputStream();
				ImageIO.write(dst, "png", out);
				PENDING.add(new Object[]{url, out.toByteArray(), proxied});
			} catch (Throwable ignored) {
				if (proxied) {
					FAILED.put(url, Boolean.TRUE);
				} else {
					fetchIcon(url, true);
				}
			}
		}, "mm-modrinth-icon");
		t.setDaemon(true);
		t.start();
	}

	/** Bekleyen ikonları dokuya çevirip kaydeder (her karede en fazla 2 tane). */
	private static void uploadIcons() {
		for (int n = 0; n < 2; n++) {
			Object[] p = PENDING.poll();
			if (p == null) {
				return;
			}
			try {
				String url = (String) p[0];
				NativeImage img = NativeImage.read(new ByteArrayInputStream((byte[]) p[1]));
				Identifier id = Identifier.of(UtilClient.MOD_ID, "dl_icon/" + (iconSeq++));
				SIZES.put(url, new int[]{Math.max(1, img.getWidth()), Math.max(1, img.getHeight())});
				Object tex = null;
				for (java.lang.reflect.Constructor<?> k : NativeImageBackedTexture.class.getConstructors()) {
					Class<?>[] pt = k.getParameterTypes();
					if (pt.length == 2 && pt[1] == NativeImage.class) {
						final String nm = id.toString();
						Object first = pt[0] == String.class ? nm : (pt[0] == Supplier.class ? (Supplier<String>) () -> nm : null);
						if (first != null) {
							tex = k.newInstance(first, img);
							break;
						}
					}
				}
				if (tex == null) {
					img.close();
					FAILED.put(url, Boolean.TRUE);
					continue;
				}
				MinecraftClient.getInstance().getTextureManager().registerTexture(id, (NativeImageBackedTexture) tex);
				ICONS.put(url, id);
			} catch (Throwable ignored) {
				try {
					boolean was = p.length > 2 && Boolean.TRUE.equals(p[2]);
					if (was) {
						FAILED.put((String) p[0], Boolean.TRUE);
					} else {
						fetchIcon((String) p[0], true);
					}
				} catch (Throwable ignored2) {
				}
			}
		}
	}

	/** Modrinth'ten tek tuşla bir modu (slug) indirir; sonucu ekranın altına yazar. */
	public static void quickInstall(String slug, String label) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ModBrowserScreen s = new ModBrowserScreen(null);
		note(mc, label + " indiriliyor...");
		Thread t = new Thread(() -> {
			String msg;
			try {
				int n = s.fetch(slug, new HashSet<>(), 0);
				msg = n == 0 ? label + " zaten yüklü" : label + " indirildi (" + n + " dosya). Oyunu yeniden başlat.";
			} catch (Throwable ex) {
				msg = label + " indirilemedi: " + ex.getMessage();
			}
			final String m = msg;
			mc.execute(() -> note(mc, m));
		}, "mm-quick-install");
		t.setDaemon(true);
		t.start();
	}

	private static void note(MinecraftClient mc, String msg) {
		if (mc.player != null) {
			mc.player.sendMessage(Lang.lit(msg), true);
		}
	}

	private final Screen parent;
	private TextFieldWidget field;
	private String query = "";
	private String lastText = "";
	private long lastEdit;
	private boolean pendingSearch;
	private int page;
	private volatile List<Hit> hits = new ArrayList<>();
	private volatile long total;
	private volatile String status = "";
	private volatile boolean searching = true;
	private volatile long hitsStamp = System.currentTimeMillis();
	/** Satır başına indirme durumu: "busy", "done", "err". */
	private final Map<String, String> dl = new ConcurrentHashMap<>();
	private final String gameVersion;
	private static final String[] TYPES = {"mod", "resourcepack", "shader"};
	private static final String[] TYPE_NAMES = {"Modlar", "Kaynak Paketleri", "Shaderlar"};
	private static final String[] DIRS = {"mods", "resourcepacks", "shaderpacks"};
	private int type;

	private static final int ROW_H = 40;
	private static final int ROW_STEP = 44;
	private static final int LIST_Y = 84;
	private static final int MAX_ROWS = 8;
	private static final int GREEN = 0x3BB273;
	private static final int RED = 0xD9534F;

	private final long openStart = System.currentTimeMillis();
	private long lastFrame = openStart;
	private long lastWheel;
	private final double[] tabAnim = new double[3];
	private final double[] rowHover = new double[MAX_ROWS];
	private final double[] footHover = new double[3];
	private final List<ButtonWidget> rowBtns = new ArrayList<>();
	private final List<ButtonWidget> tabBtns = new ArrayList<>();
	private final List<ButtonWidget> footBtns = new ArrayList<>();

	public ModBrowserScreen(Screen parent) {
		super(Lang.lit("Mod Yükle"));
		this.parent = parent;
		String v = "1.21.11";
		try {
			v = FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString();
		} catch (Throwable ignored) {
		}
		this.gameVersion = v;
	}

	private int panelW() {
		return Math.min(440, this.width - 16);
	}

	private ButtonWidget invisible(Runnable r) {
		ButtonWidget b = ButtonWidget.builder(Text.empty(), bt -> r.run()).dimensions(0, 0, 10, 20).build();
		this.addSelectableChild(b);
		return b;
	}

	@Override
	protected void init() {
		rowBtns.clear();
		tabBtns.clear();
		footBtns.clear();
		int pw = panelW();
		int px = (this.width - pw) / 2;
		field = new TextFieldWidget(this.textRenderer, px + 10, 54, pw - 20, 20, Text.empty());
		field.setMaxLength(40);
		field.setText(lastText);
		field.setPlaceholder(Lang.lit("Mod ara..."));
		this.addDrawableChild(field);
		this.setInitialFocus(field);
		for (int i = 0; i < 3; i++) {
			final int ti = i;
			tabBtns.add(invisible(() -> {
				if (type != ti) {
					type = ti;
					page = 0;
					hits = new ArrayList<>();
					total = 0;
					search();
				}
			}));
		}
		for (int i = 0; i < MAX_ROWS; i++) {
			final int ri = i;
			rowBtns.add(invisible(() -> {
				List<Hit> l = hits;
				if (ri < l.size()) {
					download(l.get(ri));
				}
			}));
		}
		footBtns.add(invisible(this::close));
		footBtns.add(invisible(() -> {
			if (page > 0 && !searching) {
				page--;
				search();
			}
		}));
		footBtns.add(invisible(() -> {
			if (!searching && (page + 1) * perPage() < total) {
				page++;
				search();
			}
		}));
		if (hits.isEmpty() && searching) {
			search();
		}
	}

	private void search() {
		searching = true;
		status = "";
		final String q = query;
		final int lim = perPage();
		final int off = page * lim;
		final int ty = type;
		Thread t = new Thread(() -> {
			try {
				String facets = "[[\"project_type:" + TYPES[ty] + "\"],[\"versions:" + gameVersion + "\"]"
					+ (ty == 0 ? ",[\"categories:fabric\"]" : "") + "]";
				String url = API + "/search?query=" + URLEncoder.encode(q, StandardCharsets.UTF_8)
					+ "&facets=" + URLEncoder.encode(facets, StandardCharsets.UTF_8)
					+ "&limit=" + lim + "&offset=" + off + "&index=" + (q.isEmpty() ? "downloads" : "relevance");
				JsonObject o = JsonParser.parseString(get(url)).getAsJsonObject();
				List<Hit> list = new ArrayList<>();
				for (JsonElement e : o.getAsJsonArray("hits")) {
					JsonObject h = e.getAsJsonObject();
					list.add(new Hit(h.get("project_id").getAsString(), h.get("title").getAsString(),
						h.has("author") ? h.get("author").getAsString() : "", h.get("description").getAsString(),
						h.has("downloads") ? h.get("downloads").getAsLong() : 0,
						h.has("icon_url") && !h.get("icon_url").isJsonNull() ? h.get("icon_url").getAsString() : ""));
				}
				total = o.get("total_hits").getAsLong();
				for (Hit h : list) {
					requestIcon(h.icon());
				}
				hits = list;
				hitsStamp = System.currentTimeMillis();
				status = list.isEmpty() ? "Sonuç yok" : "";
			} catch (Throwable ex) {
				hits = new ArrayList<>();
				status = "Bağlantı hatası: " + ex.getClass().getSimpleName();
			} finally {
				searching = false;
			}
		}, "mm-modrinth-search");
		t.setDaemon(true);
		t.start();
	}

	private static String get(String url) throws Exception {
		HttpRequest r = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "mahirinmekan-client/1.0").GET().build();
		HttpResponse<String> res = HTTP.send(r, HttpResponse.BodyHandlers.ofString());
		if (res.statusCode() != 200) {
			throw new IllegalStateException("HTTP " + res.statusCode());
		}
		return res.body();
	}

	private void download(Hit h) {
		String cur = dl.get(h.id());
		if ("busy".equals(cur) || "done".equals(cur)) {
			return;
		}
		dl.put(h.id(), "busy");
		final int ty = type;
		status = h.title() + " indiriliyor...";
		Thread t = new Thread(() -> {
			try {
				Set<String> done = new HashSet<>();
				int n = fetch(h.id(), done, 0);
				dl.put(h.id(), "done");
				status = h.title() + (n == 0 ? " zaten yüklü. " : " indirildi (" + n + " dosya). ")
					+ (ty == 0 ? "Oyunu yeniden başlat." : ty == 1 ? "Seçenekler > Kaynak Paketleri'nden aç." : "Iris varsa Shader menüsünden seç.");
			} catch (Throwable ex) {
				dl.put(h.id(), "err");
				status = "İndirilemedi: " + ex.getMessage();
			}
		}, "mm-modrinth-dl");
		t.setDaemon(true);
		t.start();
	}

	/** Projenin uygun sürümünü indirir; gerekli bağımlılıkları (Fabric API hariç) en fazla 2 kademe indirir. */
	private int fetch(String project, Set<String> done, int depth) throws Exception {
		if (!done.add(project)) {
			return 0;
		}
		String url = API + "/project/" + project + "/version?"
			+ (type == 0 ? "loaders=" + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8) + "&" : "")
			+ "game_versions="
			+ URLEncoder.encode("[\"" + gameVersion + "\"]", StandardCharsets.UTF_8);
		JsonArray vs = JsonParser.parseString(get(url)).getAsJsonArray();
		if (vs.isEmpty()) {
			throw new IllegalStateException("bu sürüm için dosya yok");
		}
		JsonObject v = vs.get(0).getAsJsonObject();
		JsonArray files = v.getAsJsonArray("files");
		JsonObject f = files.get(0).getAsJsonObject();
		for (JsonElement e : files) {
			if (e.getAsJsonObject().has("primary") && e.getAsJsonObject().get("primary").getAsBoolean()) {
				f = e.getAsJsonObject();
			}
		}
		String name = f.get("filename").getAsString().replaceAll("[^A-Za-z0-9._+\\-]", "_");
		Path mods = FabricLoader.getInstance().getGameDir().resolve(DIRS[type]);
		Files.createDirectories(mods);
		Path target = mods.resolve(name);
		int count = 0;
		if (!Files.exists(target)) {
			HttpRequest r = HttpRequest.newBuilder(URI.create(f.get("url").getAsString()))
				.header("User-Agent", "mahirinmekan-client/1.0").GET().build();
			HttpResponse<InputStream> res = HTTP.send(r, HttpResponse.BodyHandlers.ofInputStream());
			if (res.statusCode() != 200) {
				throw new IllegalStateException("HTTP " + res.statusCode());
			}
			try (InputStream in = res.body()) {
				Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
			}
			count++;
		}
		if (depth < 2 && v.has("dependencies")) {
			for (JsonElement e : v.getAsJsonArray("dependencies")) {
				JsonObject d = e.getAsJsonObject();
				if (d.has("dependency_type") && "required".equals(d.get("dependency_type").getAsString())
					&& d.has("project_id") && !d.get("project_id").isJsonNull()) {
					String pid = d.get("project_id").getAsString();
					if (pid.equals("P7dR8mSH") || FabricLoader.getInstance().isModLoaded("fabric-api") && pid.equals("P7dR8mSH")) {
						continue;
					}
					count += fetch(pid, done, depth + 1);
				}
			}
		}
		return count;
	}

	// ------------------------------------------------------------ çizim

	private static double ease(double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		return 1.0 - Math.pow(1.0 - t, 4.0);
	}

	private static double approach(double cur, double target, double dtMs, double tauMs) {
		return cur + (target - cur) * (1.0 - Math.exp(-dtMs / tauMs));
	}

	private static int mix(int a, int b, double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		int r = (int) Math.round(((a >> 16) & 255) * (1.0 - t) + ((b >> 16) & 255) * t);
		int g = (int) Math.round(((a >> 8) & 255) * (1.0 - t) + ((b >> 8) & 255) * t);
		int bl = (int) Math.round((a & 255) * (1.0 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void text(DrawContext ctx, String s, int x, int y, int rgb, double a) {
		if (a > 0.06) {
			ctx.drawTextWithShadow(this.textRenderer, s, x, y, Hud.argb(rgb, a));
		}
	}

	private void centered(DrawContext ctx, String s, int cx, int y, int rgb, double a) {
		text(ctx, s, cx - this.textRenderer.getWidth(s) / 2, y, rgb, a);
	}

	private static String compact(long n) {
		if (n >= 1_000_000) {
			return String.format("%.1fM", n / 1_000_000.0);
		}
		if (n >= 1_000) {
			return String.format("%.1fk", n / 1_000.0);
		}
		return Long.toString(n);
	}

	private static String dots(long now) {
		return ".".repeat((int) ((now / 350) % 4));
	}

	/** Yuvarlak "hap" düğme çizer; hover 0..1. */
	private void pill(DrawContext ctx, int x, int y, int w, int h, int rgb, double hover, String label, int txt, double a) {
		Hud.round(ctx, x, y, w, h, Hud.argb(mix(rgb, 0xFFFFFF, 0.14 * hover), a), 5);
		centered(ctx, label, x + w / 2, y + (h - 8) / 2, txt, a);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		long now = System.currentTimeMillis();
		double dt = Math.max(1, Math.min(60, now - lastFrame));
		lastFrame = now;
		uploadIcons();

		// Yazarken otomatik ara (yarım saniye bekleyip)
		String cur = field.getText();
		if (!cur.equals(lastText)) {
			lastText = cur;
			lastEdit = now;
			pendingSearch = true;
		}
		if (pendingSearch && !searching && now - lastEdit > 500) {
			pendingSearch = false;
			query = cur.trim();
			page = 0;
			search();
		}

		double open = ease((now - openStart) / 350.0);
		int pw = panelW();
		int px = (this.width - pw) / 2;
		ctx.fill(0, 0, this.width, this.height, Hud.argb(0x0B0E15, 0.88 * open));
		Hud.round(ctx, px, 6, pw, this.height - 12, Hud.argb(0x151A26, 0.97 * open), 8);

		text(ctx, Lang.t("Mod Yükle"), px + 12, 14, 0xFFFFFF, open);
		String ver = "Minecraft " + gameVersion;
		text(ctx, ver, px + pw - 12 - this.textRenderer.getWidth(ver), 14, 0x8A93A8, open);

		// Sekmeler
		int tw = (pw - 20 - 12) / 3;
		for (int i = 0; i < 3; i++) {
			int tx = px + 10 + i * (tw + 6);
			int ty = 28;
			boolean hov = in(mouseX, mouseY, tx, ty, tw, 20);
			tabAnim[i] = approach(tabAnim[i], type == i ? 1.0 : (hov ? 0.3 : 0.0), dt, 90.0);
			int bg = mix(0x262D40, Hud.ACCENT, tabAnim[i]);
			Hud.round(ctx, tx, ty, tw, 20, Hud.argb(bg, open), 5);
			centered(ctx, Lang.t(TYPE_NAMES[i]), tx + tw / 2, ty + 6, 0xFFFFFF, open);
			ButtonWidget b = tabBtns.get(i);
			b.setPosition(tx, ty);
			b.setWidth(tw);
		}

		// Liste
		int rows = perPage();
		List<Hit> list = hits;
		int rx = px + 10;
		int rw = pw - 20;
		boolean loading = searching && list.isEmpty();
		for (int i = 0; i < MAX_ROWS; i++) {
			ButtonWidget rb = rowBtns.get(i);
			boolean has = i < list.size() && i < rows && !searching;
			rb.active = has && !"busy".equals(dl.get(list.get(i).id())) && !"done".equals(dl.get(list.get(i).id()));
			int ry = LIST_Y + i * ROW_STEP;
			rb.setPosition(rx + rw - 68, ry + 10);
			rb.setWidth(62);
			if (i >= rows) {
				continue;
			}
			if (loading) {
				double sh = 0.30 + 0.12 * Math.sin(now / 280.0 - i * 0.7);
				Hud.round(ctx, rx, ry, rw, ROW_H, Hud.argb(0x222836, sh * open), 5);
				Hud.round(ctx, rx + 6, ry + 4, 32, 32, Hud.argb(0x303848, sh * open), 4);
				Hud.round(ctx, rx + 46, ry + 9, 110, 7, Hud.argb(0x303848, sh * open), 3);
				Hud.round(ctx, rx + 46, ry + 23, 170, 6, Hud.argb(0x2A3142, sh * open), 3);
				continue;
			}
			if (i >= list.size()) {
				continue;
			}
			Hit h = list.get(i);
			double t = ease((now - hitsStamp - i * 45L) / 320.0);
			double a = t * open;
			int xo = (int) Math.round((1.0 - t) * 22.0);
			boolean hov = in(mouseX, mouseY, rx, ry, rw, ROW_H);
			rowHover[i] = approach(rowHover[i], hov ? 1.0 : 0.0, dt, 80.0);
			int x = rx + xo;
			Hud.round(ctx, x, ry, rw, ROW_H, Hud.argb(mix(0x222836, 0x2E364A, rowHover[i]), (0.88 + 0.08 * rowHover[i]) * a), 5);
			Identifier ic = ICONS.get(h.icon());
			if (ic != null) {
				int[] sz = SIZES.get(h.icon());
				int iw = sz == null ? ICON : sz[0];
				int ih = sz == null ? ICON : sz[1];
				ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ic, x + 6, ry + 4, 0.0f, 0.0f, 32, 32, iw, ih, iw, ih, Hud.argb(0xFFFFFF, a));
			} else {
				boolean failed = h.icon() == null || h.icon().isEmpty() || FAILED.containsKey(h.icon());
				if (failed) {
					int hue = Math.abs(h.title().hashCode()) % 6;
					int[] cols = {0x6C5CE7, 0x00A878, 0xE67E22, 0x2D9CDB, 0xD6457E, 0x8E9AAF};
					Hud.round(ctx, x + 6, ry + 4, 32, 32, Hud.argb(cols[hue], a), 6);
					String ch = h.title().isEmpty() ? "?" : h.title().substring(0, 1).toUpperCase();
					ctx.drawTextWithShadow(this.textRenderer, ch, x + 6 + (32 - this.textRenderer.getWidth(ch)) / 2, ry + 4 + 12, Hud.argb(0xFFFFFF, a));
				} else {
					Hud.round(ctx, x + 6, ry + 4, 32, 32, Hud.argb(0x303848, a), 4);
				}
			}
			String dls = "\u2193 " + compact(h.downloads());
			int dw = this.textRenderer.getWidth(dls);
			int textW = rw - 46 - 74 - dw - 8;
			text(ctx, trim(h.title(), textW), x + 46, ry + 7, 0xFFFFFF, a);
			text(ctx, trim(h.desc(), rw - 46 - 74), x + 46, ry + 22, 0xAEB6C8, a);
			text(ctx, dls, x + rw - 74 - dw, ry + 7, 0x7C869C, a);
			if (!h.author().isEmpty()) {
				int aw = this.textRenderer.getWidth(h.author());
				int tx = x + 46 + Math.min(this.textRenderer.getWidth(trim(h.title(), textW)) + 6, textW);
				if (tx + aw < x + rw - 74 - dw - 6) {
					text(ctx, h.author(), tx, ry + 7, 0x7C869C, a);
				}
			}
			String st = dl.get(h.id());
			int bx = x + rw - 68;
			int by = ry + 10;
			boolean bh = in(mouseX, mouseY, bx, by, 62, 20) && rb.active;
			if ("busy".equals(st)) {
				pill(ctx, bx, by, 62, 20, 0x3A4258, 0, Lang.t("İndiriliyor") + dots(now), 0xFFFFFF, a);
			} else if ("done".equals(st)) {
				pill(ctx, bx, by, 62, 20, GREEN, 0, Lang.t("Yüklendi") + " \u2713", 0xFFFFFF, a);
			} else if ("err".equals(st)) {
				pill(ctx, bx, by, 62, 20, RED, bh ? 1 : 0, Lang.t("Tekrar dene"), 0xFFFFFF, a);
			} else {
				pill(ctx, bx, by, 62, 20, Hud.ACCENT, bh ? 1 : 0, Lang.t("İndir"), 0xFFFFFF, a);
			}
		}

		// Durum satırı
		String s = status;
		if (s.isEmpty() && searching && !list.isEmpty()) {
			s = Lang.t("Aranıyor") + dots(now);
		} else if (s.isEmpty() && loading) {
			s = Lang.t("Aranıyor") + dots(now);
		}
		if (!s.isEmpty()) {
			centered(ctx, Lang.t(s), this.width / 2, this.height - 46, 0xC9D0E0, open);
		}

		// Alt çubuk: Geri / Önceki / sayfa / Sonraki
		int fy = this.height - 30;
		int pages = (int) Math.max(1, (total + rows - 1) / rows);
		int[] fx = {px + 10, this.width / 2 - 92, this.width / 2 + 32};
		int[] fw = {64, 60, 60};
		String[] fl = {"< Geri", "Önceki", "Sonraki"};
		boolean[] fen = {true, page > 0 && !searching, (page + 1) * rows < total && !searching};
		for (int i = 0; i < 3; i++) {
			boolean hov = fen[i] && in(mouseX, mouseY, fx[i], fy, fw[i], 20);
			footHover[i] = approach(footHover[i], hov ? 1.0 : 0.0, dt, 80.0);
			pill(ctx, fx[i], fy, fw[i], 20, 0x2A3248, footHover[i], Lang.t(fl[i]), fen[i] ? 0xFFFFFF : 0x6B7389, open);
			ButtonWidget b = footBtns.get(i);
			b.setPosition(fx[i], fy);
			b.setWidth(fw[i]);
			b.active = fen[i];
		}
		centered(ctx, (page + 1) + " / " + pages, this.width / 2, fy + 6, 0x8A93A8, open);

		super.render(ctx, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		long now = System.currentTimeMillis();
		if (searching || now - lastWheel < 260 || verticalAmount == 0.0) {
			return true;
		}
		if (verticalAmount < 0 && (page + 1) * perPage() < total) {
			lastWheel = now;
			page++;
			search();
		} else if (verticalAmount > 0 && page > 0) {
			lastWheel = now;
			page--;
			search();
		}
		return true;
	}

	private String trim(String s, int w) {
		if (w < 12) {
			return "";
		}
		return this.textRenderer.getWidth(s) <= w ? s : this.textRenderer.trimToWidth(s, w - 8) + "...";
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent);
	}

	/** Ekran kapanınca indirilen ikon dokularını bellekten at (RAM/VRAM sızıntısı olmasın). */
	@Override
	public void removed() {
		try {
			for (Identifier id : ICONS.values()) {
				MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
			}
		} catch (Throwable ignored) {
		}
		ICONS.clear();
		REQUESTED.clear();
		FAILED.clear();
		SIZES.clear();
		PENDING.clear();
		super.removed();
	}
}
