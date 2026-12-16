package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Modül ayar menüsü (varsayılan: Sağ Shift, Mod Menu'den de açılır).
 *
 * OneConfig tarzı: yüzen yuvarlak pencere, sol kenar çubuğu (kategoriler), üstte arama,
 * modül kartları ızgarası; karta tıklayınca modülün ayar sayfası açılır.
 * Çizim tamamen özeldir; tıklama/sürükleme girdisi görünmez vanilla widget'larla alınır.
 */
public class SettingsScreen extends Screen {
	private static final Identifier LOGO = Identifier.of(UtilClient.MOD_ID, "textures/gui/logo.png");
	private static final int LOGO_TEX = 128;

	private static final int SW = 92;
	private static final int PANEL = 0x121722;
	private static final int SIDE = 0x0B0E15;
	private static final int CARD = 0x1C2332;
	private static final int OFF = 0x2B3345;

	private static final String[] CATS = {"Hepsi", "HUD", "Savaş", "Görsel", "Performans", "SMP", "Kozmetik", "Diğer", "Hile"};
	private static final int NAV = CATS.length + 2;
	private static final int NAV_LOOK = CATS.length;
	private static final int NAV_EDIT = CATS.length + 1;

	private static String catOf(String n) {
		switch (n) {
			case "Bilgi HUD":
			case "CPS":
			case "Keystrokes":
			case "Mousestrokes":
			case "Voice Chat":
			case "HUD Gizleme":
			case "Tab MS":
			case "Eşya İpuçları":
				return "HUD";
			case "Crosshair":
			case "Hitbox":
			case "PvP":
			case "Zoom":
			case "Shield Raise":
			case "Side Shield":
			case "Zırh Durumu":
			case "Reach":
			case "Low Health":
			case "Damage Tint":
				return "Savaş";
			case "Freelook":
			case "BehindYou":
			case "Blok Çerçevesi":
			case "Temiz Görüş":
			case "Sky Changer":
			case "Fullbright":
			case "Motion Blur":
			case "Zaman Değiştirici":
			case "Hava Değiştirici":
			case "FOV Ayarı":
			case "Low Fire":
			case "No Pumpkin Blur":
			case "Inventory Sneak":
			case "Menü Görünümü":
				return "Görsel";
			case "FPS Boost":
			case "FPS Sınırı":
			case "Mesafe Ayarı":
			case "Parçacık & Hava":
			case "Sade Grafik":
			case "Rendering":
			case "Akıllı Render":
				return "Performans";
			case "Economy":
			case "Konum Noktaları":
			case "Nether Çevirici":
			case "Eşya Uyarısı":
			case "Sohbet Uyarısı":
			case "Yakın Oyuncu Uyarısı":
			case "Anti-AFK":
				return "SMP";
			case "Skin":
			case "Pelerin":
			case "Kozmetik":
			case "Client Etiketi":
			case "Nick Hider":
				return "Kozmetik";
			case "İhale Araştır":
				return "Hile";
			case "Sohbet Geliştirme":
			case "Komut Tuşları":
			case "Otomatik Koşu":
			case "Client Ağı":
				return "Diğer";
			default:
				return MiniHud.isHidden(n) ? "Hile" : MiniHud.isLabel(n) ? "HUD" : "Diğer";
		}
	}

	/** Modül kartlarında kullanılan oyun içi eşya simgeleri. */
	private static final Map<String, ItemStack> ITEM_ICONS = new java.util.HashMap<>();

	private static Item itemOf(String n) {
		return switch (n) {
			case "Bilgi HUD" -> Items.OAK_SIGN;
			case "Reach" -> Items.FISHING_ROD;
			case "Mousestrokes" -> Items.STRING;
			case "Sohbet Geliştirme" -> Items.WRITTEN_BOOK;
			case "Hava Değiştirici" -> Items.LIGHTNING_ROD;
			case "FOV Ayarı" -> Items.GLASS_PANE;
			case "HUD Gizleme" -> Items.BARRIER;
			case "Low Health" -> Items.GOLDEN_APPLE;
			case "Damage Tint" -> Items.RED_DYE;
			case "BehindYou" -> Items.ENDER_EYE;
			case "Tab MS" -> Items.REDSTONE;
			case "Low Fire" -> Items.FIRE_CHARGE;
			case "Inventory Sneak" -> Items.CHEST;
			case "Shield Raise", "Side Shield" -> Items.SHIELD;
			case "No Pumpkin Blur" -> Items.CARVED_PUMPKIN;
			case "Komut Tuşları" -> Items.COMMAND_BLOCK;
			case "Eşya İpuçları" -> Items.SHULKER_BOX;
			case "Nick Hider" -> Items.GLASS_BOTTLE;
			case "CPS" -> Items.LEVER;
			case "Keystrokes" -> Items.STONE_BUTTON;
			case "Zırh Durumu" -> Items.IRON_CHESTPLATE;
			case "Crosshair" -> Items.TARGET;
			case "Hitbox" -> Items.ARMOR_STAND;
			case "PvP" -> Items.DIAMOND_SWORD;
			case "Zoom" -> Items.SPYGLASS;
			case "Freelook" -> Items.ENDER_EYE;
			case "Blok Çerçevesi" -> Items.ITEM_FRAME;
			case "Voice Chat" -> Items.NOTE_BLOCK;
			case "Sky Changer" -> Items.ELYTRA;
			case "Temiz Görüş" -> Items.WATER_BUCKET;
			case "Fullbright" -> Items.TORCH;
			case "Motion Blur" -> Items.COBWEB;
			case "Zaman Değiştirici" -> Items.CLOCK;
			case "Rendering" -> Items.PAINTING;
			case "Konum Noktaları" -> Items.COMPASS;
			case "Nether Çevirici" -> Items.OBSIDIAN;
			case "Eşya Uyarısı" -> Items.BELL;
			case "Sohbet Uyarısı" -> Items.WRITABLE_BOOK;
			case "Yakın Oyuncu Uyarısı" -> Items.TRIPWIRE_HOOK;
			case "Anti-AFK" -> Items.RED_BED;
			case "Economy" -> Items.EMERALD;
			case "İhale Araştır" -> Items.GOLD_INGOT;
			case "Skin" -> Items.PLAYER_HEAD;
			case "Pelerin" -> Items.WHITE_BANNER;
			case "Kozmetik" -> Items.GOLDEN_HELMET;
			case "Client Etiketi" -> Items.NAME_TAG;
			case "Client Ağı" -> Items.ENDER_CHEST;
			case "Otomatik Koşu" -> Items.LEATHER_BOOTS;
			case "FPS Boost" -> Items.FEATHER;
			case "Akıllı Render" -> Items.OBSERVER;
			case "FPS Sınırı" -> Items.REPEATER;
			case "Mesafe Ayarı" -> Items.ENDER_PEARL;
			case "Parçacık & Hava" -> Items.SNOWBALL;
			case "Sade Grafik" -> Items.GLASS;
			case "Menü Görünümü" -> Items.BOOK;
			default -> null;
		};
	}

	private static ItemStack itemIconFor(String module) {
		return ITEM_ICONS.computeIfAbsent(module, n -> {
			Item it = itemOf(n);
			return it == null ? ItemStack.EMPTY : new ItemStack(it);
		});
	}

	/** Modül adına göre simge dosyası (textures/gui/icons/<ad>.png, 256x256 beyaz); yoksa null. */
	private static final Map<String, Identifier> ICONS = new java.util.HashMap<>();

	private static Identifier iconFor(String module) {
		return ICONS.computeIfAbsent(module, n -> {
			String f = switch (n) {
				case "Bilgi HUD" -> "info";
				case "CPS" -> "cps";
				case "Keystrokes" -> "keys";
				case "Zırh Durumu" -> "armor";
				case "Crosshair" -> "crosshair";
				case "Hitbox" -> "hitbox";
				case "PvP" -> "pvp";
				case "Voice Chat" -> "voice";
				case "Zoom" -> "zoom";
				case "Freelook" -> "freelook";
				case "Blok Çerçevesi" -> "outline";
				case "Temiz Görüş" -> "clean";
				case "Sky Changer" -> "sky";
				case "Fullbright" -> "bright";
				case "Zaman Değiştirici" -> "time";
				case "Otomatik Koşu" -> "sprint";
				case "Economy" -> "eco";
				case "Skin" -> "skin";
				case "Pelerin" -> "cape";
				case "Client Etiketi" -> "tag";
				case "Rendering" -> "render";
				case "Konum Noktaları" -> "pin";
				case "Nether Çevirici" -> "portal";
				case "Eşya Uyarısı" -> "warn";
				case "Sohbet Uyarısı" -> "chat";
				case "FPS Boost" -> "boost";
				case "FPS Sınırı" -> "fpslimit";
				case "Mesafe Ayarı" -> "distance";
				case "Parçacık & Hava" -> "particles";
				case "Sade Grafik" -> "simple";
				case "Menü Görünümü" -> "look";
				default -> null;
			};
			return f == null ? null : Identifier.of(UtilClient.MOD_ID, "textures/gui/icons/" + f + ".png");
		});
	}

	private record Rect(int x, int y, int w, int h) {
	}

	/** Kaydırılan içerikteki bir öğe (kart, durum satırı veya ayar). baseY kaydırmasız konumdur. */
	private static final class Box {
		final int x;
		final int baseY;
		final int w;
		final int h;
		final Object ref;
		final int idx;
		ClickableWidget main;
		ClickableWidget tog;
		double hover;

		Box(int x, int baseY, int w, int h, Object ref, int idx) {
			this.x = x;
			this.baseY = baseY;
			this.w = w;
			this.h = h;
			this.ref = ref;
			this.idx = idx;
		}
	}

	private final Screen parent;
	private final List<Modules.Module> modules = Modules.all();
	private final List<Box> boxes = new ArrayList<>();
	private final Map<Object, double[]> state = new IdentityHashMap<>();
	private final double[] navHover = new double[NAV];
	private final int[] navY = new int[NAV];
	private final double[] cardOn;

	private double openT;
	/** Açıldığından beri geçen süre (ms, sınırsız büyür): kart/menü kaskad animasyonu bununla hesaplanır. */
	private double openClock;
	private double contentT = -0.2;
	private boolean closing;
	private long lastFrame;
	private double peek;
	private double closeHover;
	private double backHover;
	private double selY;
	private boolean selInit;

	private int cat;
	private int openModule = -1;
	private String query = "";
	private TextFieldWidget search;
	private boolean needRebuild;

	private List<String> descLines = List.of();
	private double tipA;
	private String tipTitle;
	private String tipText;
	private int[] catCount = new int[CATS.length];
	/** Gizli Hile kategorisi: "?" simgesine 5 kez basınca açılır/kapanır. */
	private double hileA = Config.get().hileUnlocked ? 1.0 : 0.0;
	private int helpClicks;
	private long helpLast;
	private Rect helpRect;

	private static boolean isHile(int i) {
		return i < CATS.length && CATS[i].equals("Hile");
	}

	private void helpClick() {
		long now = System.currentTimeMillis();
		helpClicks = now - helpLast > 2500 ? 1 : helpClicks + 1;
		helpLast = now;
		if (helpClicks >= 5) {
			helpClicks = 0;
			Config c = Config.get();
			c.hileUnlocked = !c.hileUnlocked;
			Config.markDirty();
			if (!c.hileUnlocked && CATS[cat].equals("Hile")) {
				cat = 0;
				openModule = -1;
				pageChanged();
			} else {
				recount();
			}
		}
	}

	private void recount() {
		boolean lock = !Config.get().hileUnlocked;
		for (int i = 0; i < CATS.length; i++) {
			int n = 0;
			for (Modules.Module mm : modules) {
				boolean hile = catOf(mm.name).equals("Hile");
				if (hile && lock) {
					continue;
				}
				if (i == 0 || catOf(mm.name).equals(CATS[i])) {
					n++;
				}
			}
			catCount[i] = n;
		}
	}

	private double scroll;
	private double scrollTarget;
	private double contentH;

	private int px;
	private int py;
	private int pw;
	private int ph;
	private int ih;
	private int cx;
	private int cw;
	private int vtop;
	private int vbot;
	private Rect closeRect;
	private Rect backRect;
	private Rect searchRect;
	private ClickableWidget upBtn;
	private ClickableWidget downBtn;

	public SettingsScreen() {
		this(null);
	}

	public SettingsScreen(Screen parent) {
		super(Lang.lit("Mahir'in Mekan Client"));
		this.parent = parent;
		cardOn = new double[modules.size()];
		for (int i = 0; i < cardOn.length; i++) {
			cardOn[i] = modules.get(i).isEnabled() ? 1.0 : 0.0;
		}
	}

	// ---------------------------------------------------------------- kapanış

	/** Menü kapanırken yapılan her şey diske yazılır (ESC, X veya Mod Menu geri tuşu). */
	@Override
	public void close() {
		Config.save();
		closing = true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		scrollTarget -= verticalAmount * 28.0;
		return true;
	}

	// ---------------------------------------------------------------- gezinme

	private void navTo(int i) {
		if (isHile(i) && !Config.get().hileUnlocked) {
			return;
		}
		if (i < CATS.length) {
			cat = i;
			openModule = -1;
		} else if (i == NAV_EDIT) {
			MinecraftClient mc = MinecraftClient.getInstance();
			mc.setScreen(new HudEditorScreen(mc.currentScreen));
			return;
		} else {
			for (int k = 0; k < modules.size(); k++) {
				if (modules.get(k).name.equals("Menü Görünümü")) {
					openModule = k;
				}
			}
		}
		pageChanged();
	}

	private void openMod(int idx) {
		openModule = idx;
		pageChanged();
	}

	private void back() {
		openModule = -1;
		pageChanged();
	}

	private void pageChanged() {
		scroll = 0.0;
		scrollTarget = 0.0;
		contentT = 0.0;
		rebuild();
	}

	private int navSel() {
		if (openModule >= 0 && modules.get(openModule).name.equals("Menü Görünümü")) {
			return NAV_LOOK;
		}
		return cat;
	}

	private List<Integer> filtered() {
		List<Integer> ids = new ArrayList<>();
		String q = query.trim().toLowerCase(Locale.ROOT);
		for (int i = 0; i < modules.size(); i++) {
			Modules.Module m = modules.get(i);
			if (!Config.get().hileUnlocked && catOf(m.name).equals("Hile")) {
				continue;
			}
			if (cat != 0 && !catOf(m.name).equals(CATS[cat])) {
				continue;
			}
			if (!q.isEmpty() && !m.name.toLowerCase(Locale.ROOT).contains(q)
				&& !m.desc.toLowerCase(Locale.ROOT).contains(q)) {
				continue;
			}
			ids.add(i);
		}
		return ids;
	}

	// ---------------------------------------------------------------- yerleşim ve girdi

	@Override
	protected void init() {
		pw = Math.min(this.width - 20, 460);
		ph = Math.min(this.height - 20, 270);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;

		recount();
		ih = Math.max(11, Math.min(17, (ph - 128) / 12));
		int y = py + 46;
		for (int i = 0; i < CATS.length; i++) {
			navY[i] = y;
			y += ih + 1;
		}
		y += 14;
		navY[NAV_LOOK] = y;
		navY[NAV_EDIT] = y + ih + 1;

		if (search == null) {
			search = new TextFieldWidget(this.textRenderer, 0, 0, 100, 14, Text.empty());
			search.setMaxLength(20);
			search.setChangedListener(s -> {
				query = s;
				scrollTarget = 0.0;
				needRebuild = true;
			});
		}
		build();
	}

	private ButtonWidget invisible(int x, int y, int w, int h, Runnable r) {
		ButtonWidget b = ButtonWidget.builder(Text.empty(), bt -> r.run()).dimensions(x, y, w, h).build();
		this.addSelectableChild(b);
		return b;
	}

	/** Sayfa/arama değişince: vanilla clearAndInit() çocukları temizleyip init() -> build() çağırır. */
	private void rebuild() {
		this.clearAndInit();
	}

	private void build() {
		boxes.clear();

		cx = px + SW + 10;
		cw = pw - SW - 20 - 14;
		descLines = openModule >= 0 ? wrap(this.textRenderer, modules.get(openModule).desc, cw + 10) : List.of();
		vtop = descLines.isEmpty() ? py + 44 : py + 34 + descLines.size() * 10 + 6;
		vbot = py + ph - 8;

		// Sabit öğeler: kenar çubuğu, kapat, arama / geri, kaydırma düğmeleri
		for (int i = 0; i < NAV; i++) {
			final int idx = i;
			invisible(px + 6, navY[i], SW - 12, ih, () -> navTo(idx));
		}
		helpRect = new Rect(px + SW - 18, navY[0] - 13, 12, 11);
		invisible(helpRect.x(), helpRect.y(), helpRect.w(), helpRect.h(), this::helpClick);
		closeRect = new Rect(px + pw - 24, py + 9, 14, 14);
		invisible(closeRect.x(), closeRect.y(), closeRect.w(), closeRect.h(), this::close);

		backRect = null;
		searchRect = null;
		if (openModule >= 0) {
			backRect = new Rect(cx, py + 8, 120, 16);
			invisible(backRect.x(), backRect.y(), backRect.w(), backRect.h(), this::back);
		} else {
			searchRect = new Rect(closeRect.x() - 112, py + 9, 104, 14);
			search.setPosition(searchRect.x(), searchRect.y());
			search.setWidth(searchRect.w());
			this.addSelectableChild(search);
		}
		upBtn = invisible(px + pw - 20, vtop, 12, 14, () -> scrollTarget -= 44.0);
		downBtn = invisible(px + pw - 20, vbot - 14, 12, 14, () -> scrollTarget += 44.0);

		// İçerik
		if (openModule < 0) {
			buildGrid();
		} else {
			buildPage();
		}
		clampScroll();
	}

	private void buildGrid() {
		List<Integer> ids = filtered();
		int gap = 6;
		int cols = Math.max(2, (cw + gap) / (96 + gap));
		int w = (cw - gap * (cols - 1)) / cols;
		int h = 62;
		for (int k = 0; k < ids.size(); k++) {
			final int id = ids.get(k);
			final Modules.Module m = modules.get(id);
			int x = cx + (k % cols) * (w + gap);
			int by = (k / cols) * (h + gap);
			Box b = new Box(x, by, w, h, m, id);
			if (m.toggleable) {
				b.tog = invisible(x + w - 30, 0, 28, 16, () -> m.setEnabled(!m.isEnabled()));
			}
			b.main = invisible(x, 0, w, h, () -> openMod(id));
			boxes.add(b);
		}
		int rows = (ids.size() + cols - 1) / cols;
		contentH = rows == 0 ? 0 : rows * (h + gap) - gap;
	}

	private void buildPage() {
		final Modules.Module m = modules.get(openModule);
		int y = 0;
		if (m.toggleable) {
			Box b = new Box(cx, 0, cw, 20, m, -1);
			b.main = invisible(cx, 0, cw, 20, () -> m.setEnabled(!m.isEnabled()));
			boxes.add(b);
			y = 26;
		}
		int gap = 4;
		int colW = (cw - gap) / 2;
		int n = m.settings.size();
		for (int i = 0; i < n; i++) {
			int col = i % 2;
			boolean last = i == n - 1 && col == 0;
			int w = last ? cw : colW;
			int x = cx + col * (colW + gap);
			int by = y + (i / 2) * 22;
			Modules.Setting s = m.settings.get(i);
			Box b = new Box(x, by, w, 20, s, -1);
			b.main = s.create(x, 0, w, 20);
			this.addSelectableChild(b.main);
			boxes.add(b);
		}
		contentH = y + ((n + 1) / 2) * 22;
	}

	private void clampScroll() {
		double max = Math.max(0.0, contentH - (vbot - vtop));
		scrollTarget = Math.max(0.0, Math.min(max, scrollTarget));
		scroll = Math.max(0.0, Math.min(max, scroll));
	}

	/** Her kare: içerik widget'larını kaydırmaya göre konumlandır, görünmeyenleri devre dışı bırak. */
	private void layout() {
		clampScroll();
		int sy = (int) Math.round(scroll);
		for (Box b : boxes) {
			int y = vtop + b.baseY - sy;
			boolean vis = y + b.h * 0.6 >= vtop && y + b.h * 0.4 <= vbot;
			b.main.setPosition(b.x, y);
			b.main.visible = vis;
			b.main.active = vis;
			if (b.tog != null) {
				b.tog.setPosition(b.x + b.w - 30, y + 2);
				b.tog.visible = vis;
				b.tog.active = vis;
			}
		}
		double max = Math.max(0.0, contentH - (vbot - vtop));
		boolean canUp = max > 0.5 && scrollTarget > 0.5;
		boolean canDown = max > 0.5 && scrollTarget < max - 0.5;
		upBtn.visible = canUp;
		upBtn.active = canUp;
		downBtn.visible = canDown;
		downBtn.active = canDown;
	}

	// ---------------------------------------------------------------- yardımcılar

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

	/** Alfa çok düşükken metin çizilmez (oyun alfa < 4 olan metni opak çizer). */
	private static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int rgb, double alpha) {
		if (alpha < 0.04) {
			return;
		}
		ctx.drawTextWithShadow(tr, s, x, y, Hud.argb(rgb, alpha));
	}

	private static void bigText(DrawContext ctx, TextRenderer tr, String s, int x, int y, float sc, int rgb, double alpha) {
		if (alpha < 0.04) {
			return;
		}
		var mat = ctx.getMatrices();
		mat.pushMatrix();
		mat.translate((float) x, (float) y);
		mat.scale(sc, sc);
		ctx.drawTextWithShadow(tr, s, 0, 0, Hud.argb(rgb, alpha));
		mat.popMatrix();
	}

	private static void fill(DrawContext ctx, int x, int y, int w, int h, int rgb, double alpha) {
		if (alpha < 0.004 || w <= 0 || h <= 0) {
			return;
		}
		ctx.fill(x, y, x + w, y + h, Hud.argb(rgb, alpha));
	}

	/** Yuvarlak köşeli dikdörtgen: büyük paneller 6, diğerleri 4 piksel yarıçap. */
	private static void rfill(DrawContext ctx, int x, int y, int w, int h, int rgb, double a) {
		if (a < 0.004 || w < 6 || h < 6) {
			fill(ctx, x, y, w, h, rgb, a);
			return;
		}
		Hud.round(ctx, x, y, w, h, Hud.argb(rgb, a), h >= 100 ? 6 : 4);
	}

	/** Kartın alt çubuğu: alt köşeleri kartla aynı yuvarlaklıkta. */
	private static void barFill(DrawContext ctx, int x, int y, int w, int h, int rgb, double a) {
		fill(ctx, x, y, w, h - 2, rgb, a);
		fill(ctx, x + 1, y + h - 2, w - 2, 1, rgb, a);
		fill(ctx, x + 2, y + h - 1, w - 4, 1, rgb, a);
	}

	private static void drawSwitch(DrawContext ctx, int x, int y, double t, double a) {
		rfill(ctx, x, y, 22, 10, mix(0x3C4458, Hud.ACCENT, t), a);
		int kx = x + 1 + (int) Math.round(12.0 * t);
		fill(ctx, kx, y + 1, 8, 8, 0xFFFFFF, a);
	}

	private void drawLogo(DrawContext ctx, int x, int y, int size, double alpha) {
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0.0f, 0.0f, size, size,
			LOGO_TEX, LOGO_TEX, LOGO_TEX, LOGO_TEX, Hud.argb(0xFFFFFF, alpha));
	}

	// ---------------------------------------------------------------- çizim

	/** Vanilla bulanıklık (isteğe bağlı); panel açılırken/konum ayarında kapalı. */
	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		if (Config.get().menuBlur && peek < 0.3 && !closing) {
			super.renderBackground(ctx, mouseX, mouseY, delta);
		}
	}

	private Integer savedBlur;

	/** Bulanıklık gücünü bu menü açıkken uygular (FPS Boost 0'a çekmiş olsa bile); kapanınca eski değer döner. */
	private void applyBlurLevel() {
		try {
			net.minecraft.client.option.SimpleOption<Integer> o = MinecraftClient.getInstance().options.getMenuBackgroundBlurriness();
			if (savedBlur == null) {
				savedBlur = o.getValue();
			}
			int want = Config.get().menuBlur ? (int) Math.round(Config.get().menuBlurLevel) : savedBlur;
			if (o.getValue() != want) {
				o.setValue(want);
			}
		} catch (Throwable ignored) {
		}
	}

	@Override
	public void removed() {
		try {
			if (savedBlur != null) {
				MinecraftClient.getInstance().options.getMenuBackgroundBlurriness().setValue(savedBlur);
				savedBlur = null;
			}
		} catch (Throwable ignored) {
		}
		super.removed();
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		applyBlurLevel();
		long now = System.nanoTime();
		double dt = lastFrame == 0 ? 16.0 : Math.min(100.0, (now - lastFrame) / 1_000_000.0);
		lastFrame = now;

		double animDt = Math.min(dt, 34.0);
		if (closing) {
			openT = Math.max(0.0, openT - animDt / 260.0);
			if (openT <= 0.0) {
				MinecraftClient.getInstance().setScreen(parent);
				return;
			}
		} else {
			openT = Math.min(1.0, openT + animDt / 520.0);
		}
		contentT = Math.min(1.0, contentT + animDt / 320.0);
		if (!closing) {
			openClock += animDt;
		}

		if (needRebuild) {
			needRebuild = false;
			boolean focus = search != null && search.isFocused();
			rebuild();
			if (focus && openModule < 0) {
				this.setFocused(search);
				search.setFocused(true);
			}
		}
		scroll = approach(scroll, scrollTarget, dt, 70.0);
		layout();

		Config c = Config.get();
		TextRenderer tr = this.textRenderer;
		double openRaw = ease(openT);
		if (openRaw < 0.02) {
			return;
		}
		int oy = (int) Math.round((1.0 - openRaw) * 28.0);
		int top = py + oy;
		int sy = (int) Math.round(scroll);

		// Konum (X/Y) kaydırıcısı üstündeyken menü silikleşir: HUD'un yerini arkada canlı görürsün.
		Box peekBox = null;
		for (Box b : boxes) {
			if (!(b.ref instanceof Modules.Setting s) || s.isBool() || !s.name().startsWith("Konum")) {
				continue;
			}
			int by = vtop + b.baseY - sy;
			boolean over = peek > 0.5
				? in(mouseX, mouseY, b.x - 12, by - 30, b.w + 24, b.h + 60)
				: in(mouseX, mouseY, b.x, by, b.w, b.h);
			if (over) {
				peekBox = b;
				break;
			}
		}
		peek = approach(peek, peekBox != null ? 1.0 : 0.0, dt, 90.0);
		double open = openRaw * (1.0 - 0.88 * peek);

		fill(ctx, 0, 0, this.width, this.height, 0x000000, c.menuDim / 100.0 * open);

		// Pencere hafifçe büyüyerek gelir (%95 -> %100), merkezden ölçeklenir.
		var mat = ctx.getMatrices();
		mat.pushMatrix();
		float scx = px + pw / 2.0f;
		float scy = top + ph / 2.0f;
		float sc = (float) (0.95 + 0.05 * openRaw);
		mat.translate(scx, scy);
		mat.scale(sc, sc);
		mat.translate(-scx, -scy);

		// Pencere: fotoğraf + koyu lacivert katman, ince kenarlık
		rfill(ctx, px - 1, top - 1, pw + 2, ph + 2, 0xFFFFFF, 0.10 * open);
		rfill(ctx, px, top, pw, ph, 0x05070B, 0.55 * open);
		rfill(ctx, px, top, pw, ph, PANEL, Math.min(0.95, 0.35 + c.menuAlpha / 100.0 * 0.6) * open);

		// Kenar çubuğu
		Hud.round(ctx, px, top, SW, ph, Hud.argb(SIDE, 0.55 * open), 6, true, false);
		fill(ctx, px + SW, top + 6, 1, ph - 12, 0xFFFFFF, 0.07 * open);

		int bx = px + 10;
		if (c.menuLogo) {
			drawLogo(ctx, px + 8, top + 8, 20, open);
			bx = px + 32;
		}
		text(ctx, tr, "MAHİR'İN", bx, top + 9, 0xFFFFFF, open);
		text(ctx, tr, "MEKAN", bx, top + 19, Hud.ACCENT, open);

		text(ctx, tr, "KATEGORİLER", px + 10, navY[0] - 11, 0x6D7690, open);
		text(ctx, tr, "MENÜ", px + 10, navY[NAV_LOOK] - 11, 0x6D7690, open);

		int ns = navSel();
		if (!selInit) {
			selY = navY[ns];
			selInit = true;
		}
		selY = approach(selY, navY[ns], dt, 55.0);
		rfill(ctx, px + 6, (int) Math.round(selY) + oy, SW - 12, ih, Hud.ACCENT, open);

		hileA = approach(hileA, Config.get().hileUnlocked ? 1.0 : 0.0, dt, 140.0);
		if (hileA < 0.01) {
			hileA = 0.0;
		}
		boolean hh = in(mouseX, mouseY, helpRect.x(), helpRect.y(), helpRect.w(), helpRect.h());
		text(ctx, tr, "?", helpRect.x() + 4, helpRect.y() + oy + 1, hh ? 0xFFFFFF : 0x4A5268, open);

		for (int i = 0; i < NAV; i++) {
			boolean hov = in(mouseX, mouseY, px + 6, navY[i], SW - 12, ih);
			if (isHile(i) && hileA <= 0.0) {
				hov = false;
			}
			navHover[i] = approach(navHover[i], hov ? 1.0 : 0.0, dt, 70.0);
			double ra = open * ease((openClock - 40.0 - i * 24.0) / 260.0);
			int ny = navY[i] + oy;
			if (isHile(i)) {
				ra *= hileA;
				if (hileA <= 0.0) {
					continue;
				}
			}
			if (i != ns) {
				rfill(ctx, px + 6, ny, SW - 12, ih, 0xFFFFFF, 0.07 * navHover[i] * ra);
			}
			String label = i < CATS.length ? CATS[i] : (i == NAV_LOOK ? "Görünüm" : "HUD Düzenle");
			text(ctx, tr, label, px + 14, ny + (ih - 8) / 2, i == ns ? 0xFFFFFF : mix(0x9AA3B8, 0xFFFFFF, navHover[i]), ra);
			if (i < CATS.length) {
				String cnt = String.valueOf(catCount[i]);
				text(ctx, tr, cnt, px + SW - 12 - tr.getWidth(cnt), ny + (ih - 8) / 2,
					i == ns ? 0xFFE2C2 : 0x6D7690, ra);
			}
		}

		// Kullanıcı bloğu
		int uy = top + ph - 28;
		rfill(ctx, px + 8, uy, 16, 16, Hud.ACCENT, open);
		String uname = "Oyuncu";
		try {
			uname = MinecraftClient.getInstance().getSession().getUsername();
		} catch (Throwable ignored) {
		}
		text(ctx, tr, uname.isEmpty() ? "?" : uname.substring(0, 1).toUpperCase(Locale.ROOT), px + 14, uy + 4, 0xFFFFFF, open);
		text(ctx, tr, tr.trimToWidth(uname, SW - 36), px + 29, uy + 1, 0xFFFFFF, open);
		text(ctx, tr, "Fabric 1.21.11", px + 29, uy + 9, 0x6D7690, open);

		// ---- Üst başlık
		double ct = ease(contentT);
		double ca = open * ct;
		int ox = (int) Math.round((1.0 - ct) * 10.0);

		if (openModule < 0) {
			String title = cat == 0 ? "Modüller" : CATS[cat];
			bigText(ctx, tr, title, cx + ox, top + 11, 1.4f, 0xFFFFFF, ca);

			rfill(ctx, searchRect.x(), searchRect.y() + oy, searchRect.w(), searchRect.h(), 0x000000, 0.35 * open);
			String q = search.getText();
			int sx = searchRect.x() + 6;
			int stY = searchRect.y() + oy + 3;
			if (q.isEmpty()) {
				text(ctx, tr, "Modül ara...", sx, stY, 0x6D7690, open);
			} else {
				text(ctx, tr, tr.trimToWidth(q, searchRect.w() - 12), sx, stY, 0xFFFFFF, open);
			}
			if (search.isFocused() && (System.currentTimeMillis() / 450L) % 2L == 0L) {
				int qw = Math.min(tr.getWidth(q), searchRect.w() - 12);
				fill(ctx, sx + qw, stY - 1, 1, 10, 0xFFFFFF, open);
			}
		} else {
			Modules.Module mm = modules.get(openModule);
			boolean bh = in(mouseX, mouseY, backRect.x(), backRect.y(), backRect.w(), backRect.h());
			backHover = approach(backHover, bh ? 1.0 : 0.0, dt, 70.0);
			int arrowCol = mix(0x9AA3B8, Hud.ACCENT, backHover);
			bigText(ctx, tr, "<", cx + ox, top + 11, 1.4f, arrowCol, ca);
			bigText(ctx, tr, mm.name, cx + 14 + ox, top + 11, 1.4f, 0xFFFFFF, ca);
			for (int i = 0; i < descLines.size(); i++) {
				text(ctx, tr, descLines.get(i), cx + ox, top + 31 + i * 10, 0x9AA3B8, ca);
			}
		}

		boolean ch = in(mouseX, mouseY, closeRect.x(), closeRect.y(), closeRect.w(), closeRect.h());
		closeHover = approach(closeHover, ch ? 1.0 : 0.0, dt, 70.0);
		rfill(ctx, closeRect.x(), closeRect.y() + oy, closeRect.w(), closeRect.h(), Hud.ACCENT, 0.85 * closeHover * open);
		text(ctx, tr, "x", closeRect.x() + 5, closeRect.y() + oy + 3, mix(0x9AA3B8, 0xFFFFFF, closeHover), open);

		// ---- İçerik (kaydırılabilir alan)
		ctx.enableScissor(cx - 4, vtop + oy, px + pw - 4, vbot + oy);

		if (openModule < 0) {
			int idxCount = 0;
			for (Box b : boxes) {
				drawCard(ctx, tr, b, idxCount++, mouseX, mouseY, dt, oy, sy, open, ca, ox);
			}
			if (boxes.isEmpty()) {
				text(ctx, tr, "Sonuç bulunamadı.", cx + ox, vtop + 6 + oy, 0x9AA3B8, ca);
			}
		} else {
			Modules.Module mm = modules.get(openModule);
			for (Box b : boxes) {
				int bxx = b.x + ox;
				int by = vtop + b.baseY - sy + oy;
				if (by + b.h < vtop + oy || by > vbot + oy) {
					continue;
				}
				if (b.ref instanceof Modules.Module) {
					double[] st = state.computeIfAbsent(mm, k -> new double[]{mm.isEnabled() ? 1.0 : 0.0, 0.0});
					boolean hov = in(mouseX, mouseY, b.x, by - oy, b.w, b.h);
					st[0] = approach(st[0], mm.isEnabled() ? 1.0 : 0.0, dt, 90.0);
					st[1] = approach(st[1], hov ? 1.0 : 0.0, dt, 70.0);
					rfill(ctx, bxx, by, b.w, b.h, CARD, 0.80 * ca);
					rfill(ctx, bxx, by, b.w, b.h, 0xFFFFFF, 0.06 * st[1] * ca);
					text(ctx, tr, "Durum", bxx + 8, by + 6, 0xFFFFFF, ca);
					String label = mm.isEnabled() ? "AÇIK" : "KAPALI";
					text(ctx, tr, label, bxx + b.w - 34 - tr.getWidth(label), by + 6,
						mix(0xFF6B6B, 0x6BFF8A, st[0]), ca);
					drawSwitch(ctx, bxx + b.w - 28, by + 5, st[0], ca);
					continue;
				}
				Modules.Setting s = (Modules.Setting) b.ref;
				double ia = b == peekBox ? openRaw * ct : ca;
				if (s.isButton()) {
					boolean bhov = in(mouseX, mouseY, b.x, by - oy, b.w, b.h);
					double[] bst = state.computeIfAbsent(s, k -> new double[]{0.0, 0.0});
					bst[1] = approach(bst[1], bhov ? 1.0 : 0.0, dt, 70.0);
					rfill(ctx, bxx, by, b.w, b.h, mix(0x3A2A18, Hud.ACCENT, 0.35 + 0.45 * bst[1]), 0.95 * ia);
					String bl = s.name();
					int sw = s.swatch();
					if (sw >= 0) {
						text(ctx, tr, tr.trimToWidth(bl, b.w - 30), bxx + 8, by + 6, 0xFFFFFF, ia);
						rfill(ctx, bxx + b.w - 20, by + 3, 14, 14, 0xFFFFFF, 0.9 * ia);
						rfill(ctx, bxx + b.w - 19, by + 4, 12, 12, sw, ia);
					} else {
						text(ctx, tr, bl, bxx + (b.w - tr.getWidth(bl)) / 2, by + 6, 0xFFFFFF, ia);
					}
					continue;
				}
				boolean bool = s.isBool();
				double target = bool ? (s.boolValue() ? 1.0 : 0.0) : s.progress();
				double[] st = state.computeIfAbsent(s, k -> new double[]{target, 0.0});
				boolean hov = in(mouseX, mouseY, b.x, by - oy, b.w, b.h);
				st[0] = approach(st[0], target, dt, bool ? 90.0 : 60.0);
				st[1] = approach(st[1], hov ? 1.0 : 0.0, dt, 70.0);

				rfill(ctx, bxx, by, b.w, b.h, CARD, 0.80 * ia);
				if (bool) {
					rfill(ctx, bxx, by, b.w, b.h, 0xFFFFFF, 0.06 * st[1] * ia);
					text(ctx, tr, tr.trimToWidth(s.name(), b.w - 40), bxx + 8, by + 6, 0xFFFFFF, ia);
					drawSwitch(ctx, bxx + b.w - 28, by + 5, st[0], ia);
				} else {
					int fw = (int) Math.round(b.w * Math.max(0.0, Math.min(1.0, st[0])));
					if (fw > 5) {
						rfill(ctx, bxx, by, fw, b.h, Hud.ACCENT, 0.60 * ia);
					} else {
						fill(ctx, bxx, by, fw, b.h, Hud.ACCENT, 0.60 * ia);
					}
					rfill(ctx, bxx, by, b.w, b.h, 0xFFFFFF, 0.05 * st[1] * ia);
					if (fw > 3) {
						fill(ctx, bxx + fw - 2, by + 2, 2, b.h - 4, 0xFFFFFF, (0.55 + 0.4 * st[1]) * ia);
					}
					String vt = s.valueText();
					text(ctx, tr, vt, bxx + (b.w - tr.getWidth(vt)) / 2, by + 6, 0xFFFFFF, ia);
				}
			}
			if (mm.settings.isEmpty() && !mm.toggleable) {
				text(ctx, tr, "Bu modülün ek ayarı yok.", cx + ox, vtop + 6 + oy, 0x9AA3B8, ca);
			} else if (mm.settings.isEmpty()) {
				text(ctx, tr, "Bu modülün ek ayarı yok.", cx + ox, vtop + 32 + oy, 0x9AA3B8, ca);
			}
		}
		ctx.disableScissor();

		// ---- Kaydırma düğmeleri
		double maxScroll = Math.max(0.0, contentH - (vbot - vtop));
		if (maxScroll > 0.5) {
			double upA = scrollTarget > 0.5 ? 1.0 : 0.3;
			double dnA = scrollTarget < maxScroll - 0.5 ? 1.0 : 0.3;
			drawArrow(ctx, tr, px + pw - 20, vtop, "^", mouseX, mouseY, oy, open * upA);
			drawArrow(ctx, tr, px + pw - 20, vbot - 14, "v", mouseX, mouseY, oy, open * dnA);
			// kaydırma çubuğu
			int trackY = vtop + 18;
			int trackH = vbot - vtop - 36;
			if (trackH > 8) {
				fill(ctx, px + pw - 15, trackY + oy, 2, trackH, 0xFFFFFF, 0.08 * open);
				double view = vbot - vtop;
				int thumbH = Math.max(10, (int) Math.round(trackH * view / contentH));
				int thumbY = trackY + (int) Math.round((trackH - thumbH) * (scroll / maxScroll));
				fill(ctx, px + pw - 15, thumbY + oy, 2, thumbH, Hud.ACCENT, 0.9 * open);
			}
		}

		mat.popMatrix();

		// ---- Açıklama balonu: üzerine gelinen modül/ayar
		String tt = null;
		String ttx = null;
		if (!closing && openRaw > 0.95 && peek < 0.3 && mouseY >= vtop && mouseY <= vbot && mouseX >= cx - 4) {
			for (Box b : boxes) {
				int by = vtop + b.baseY - sy;
				if (!in(mouseX, mouseY, b.x, by, b.w, b.h)) {
					continue;
				}
				if (b.ref instanceof Modules.Module mo && openModule < 0) {
					tt = mo.name;
					ttx = mo.desc;
				} else if (b.ref instanceof Modules.Setting st) {
					String h = Modules.hint(st.name());
					if (h != null) {
						tt = null;
						ttx = h;
					}
				}
				break;
			}
		}
		if (ttx != null) {
			tipTitle = tt;
			tipText = ttx;
		}
		tipA = approach(tipA, ttx != null ? 1.0 : 0.0, dt, 90.0);
		if (tipA > 0.05 && tipText != null) {
			drawTip(ctx, tr, mouseX, mouseY, tipTitle, tipText, tipA * openRaw);
		}
	}

	/** Kelimelere bölerek verilen genişliğe sığdırır. */
	private static List<String> wrap(TextRenderer tr, String text, int maxW) {
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String w : text.split(" ")) {
			String test = cur.length() == 0 ? w : cur + " " + w;
			if (cur.length() > 0 && tr.getWidth(test) > maxW) {
				out.add(cur.toString());
				cur = new StringBuilder(w);
			} else {
				cur = new StringBuilder(test);
			}
		}
		if (cur.length() > 0) {
			out.add(cur.toString());
		}
		return out;
	}

	private void drawTip(DrawContext ctx, TextRenderer tr, int mx, int my, String title, String body, double a) {
		List<String> lines = wrap(tr, body, 170);
		int w = 0;
		for (String l : lines) {
			w = Math.max(w, tr.getWidth(l));
		}
		if (title != null) {
			w = Math.max(w, tr.getWidth(title));
		}
		w += 12;
		int h = lines.size() * 10 + 8 + (title != null ? 12 : 0);
		int x = Math.min(this.width - w - 4, mx + 12);
		int y = my + 14;
		if (y + h > this.height - 4) {
			y = my - h - 8;
		}
		x = Math.max(4, x);
		y = Math.max(4, y);
		Hud.round(ctx, x - 1, y - 1, w + 2, h + 2, Hud.argb(Hud.ACCENT, 0.6 * a), 5);
		Hud.round(ctx, x, y, w, h, Hud.argb(0x0B0E15, 0.97 * a), 5);
		int ty = y + 5;
		if (title != null) {
			text(ctx, tr, title, x + 6, ty, Hud.ACCENT, a);
			ty += 12;
		}
		for (String l : lines) {
			text(ctx, tr, l, x + 6, ty, 0xE6EAF5, a);
			ty += 10;
		}
	}

	private void drawArrow(DrawContext ctx, TextRenderer tr, int x, int y, String glyph, int mx, int my, int oy, double a) {
		boolean hov = in(mx, my, x, y, 12, 14);
		rfill(ctx, x, y + oy, 12, 14, hov ? Hud.ACCENT : 0xFFFFFF, hov ? 0.7 * a : 0.08 * a);
		text(ctx, tr, glyph, x + 3, y + oy + 3, 0xFFFFFF, a);
	}

	private void drawCard(DrawContext ctx, TextRenderer tr, Box b, int order, int mx, int my, double dt,
						  int oy, int sy, double open, double ca, int ox) {
		Modules.Module m = (Modules.Module) b.ref;
		int by = vtop + b.baseY - sy;
		if (by + b.h < vtop || by > vbot) {
			return;
		}
		boolean hov = in(mx, my, b.x, by, b.w, b.h);
		b.hover = approach(b.hover, hov ? 1.0 : 0.0, dt, 80.0);
		cardOn[b.idx] = approach(cardOn[b.idx], m.isEnabled() ? 1.0 : 0.0, dt, 100.0);
		double on = m.toggleable ? cardOn[b.idx] : 1.0;

		double ra = open * ease((openClock - 60.0 - Math.min(order, 10) * 26.0) / 280.0) * (contentT >= 1.0 ? 1.0 : ease(contentT));
		int x = b.x + ox;
		int y = by + oy - (int) Math.round(b.hover * 1.0);

		rfill(ctx, x, y, b.w, b.h, CARD, (0.82 + 0.10 * b.hover) * ra);
		rfill(ctx, x, y, b.w, b.h, 0xFFFFFF, 0.05 * b.hover * ra);

		// Simge: renkli kare içinde baş harf
		int is = 28;
		int ix = x + (b.w - is) / 2;
		int iy = y + 8;
		rfill(ctx, ix, iy, is, is, mix(0x2A3248, Hud.ACCENT, 0.25 + 0.35 * on), 0.95 * ra);
		Identifier icon = iconFor(m.name);
		int tint = mix(0xA9B2C8, 0xFFFFFF, on);
		ItemStack stack = itemIconFor(m.name);
		if (!stack.isEmpty()) {
			if (ra > 0.5) {
				var mat = ctx.getMatrices();
				mat.pushMatrix();
				mat.translate((float) (ix + 4), (float) (iy + 4));
				mat.scale(1.25f, 1.25f);
				ctx.drawItem(stack, 0, 0);
				mat.popMatrix();
				if (on < 0.99) {
					rfill(ctx, ix, iy, is, is, 0x1A1F2E, 0.55 * (1.0 - on) * ra);
				}
			}
		} else if (icon != null && ra > 0.04) {
			ctx.drawTexture(RenderPipelines.GUI_TEXTURED, icon, ix + 4, iy + 4, 0.0f, 0.0f, 20, 20,
				256, 256, 256, 256, Hud.argb(tint, ra));
		} else {
			bigText(ctx, tr, m.name.substring(0, 1).toUpperCase(Locale.ROOT), ix + is / 2 - 6, iy + 6, 2.0f,
				tint, ra);
		}

		// Alt çubuk: açıkken turuncu, kapalıyken gri
		int barH = 16;
		barFill(ctx, x, y + b.h - barH, b.w, barH, mix(OFF, Hud.ACCENT, on), ra);
		String nm = tr.trimToWidth(m.name, b.w - 8);
		text(ctx, tr, nm, x + (b.w - tr.getWidth(nm)) / 2, y + b.h - barH + 4, 0xFFFFFF, ra);

		if (m.toggleable) {
			drawSwitch(ctx, x + b.w - 26, y + 4, on, ra);
		}
	}
}
