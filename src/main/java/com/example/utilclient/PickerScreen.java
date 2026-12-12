package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Sky Changer / Skin / Pelerin için görsel seçici: her seçeneğin küçük resmi, üstüne gelince (ya da dokununca)
 * büyük önizleme. Tıklayınca uygular ve modülü açar.
 */
public final class PickerScreen extends Screen {
	public enum Kind { SKY, SKIN, CAPE }

	private static final int PANEL = 0x151A26;
	private static final int CARD = 0x222836;

	private final Screen parent;
	private final Kind kind;
	private final String title;
	private final String[] names;
	private final IntSupplier get;
	private final IntConsumer set;
	private final BooleanSupplier enabledGet;
	private final Consumer<Boolean> enabledSet;

	private final List<ButtonWidget> cardBtns = new ArrayList<>();
	private ButtonWidget doneBtn;
	private ButtonWidget toggleBtn;
	private double[] hov;
	private double scroll;
	private double scrollTarget;
	private final long openStart = System.currentTimeMillis();
	private long lastFrame = openStart;
	private int shownIdx = -1;
	private long shownAt;
	private double doneHover;
	private double toggleHover;

	// yerleşim (her karede hesaplanır)
	private int px, py, pw, ph;
	private int gx, gy, gw, gh;
	private int prx, pry, prw, prh;
	private int cols, cardW, cardH, offX;

	private PickerScreen(Screen parent, Kind kind, String title, String[] names, IntSupplier get, IntConsumer set,
						 BooleanSupplier enabledGet, Consumer<Boolean> enabledSet) {
		super(Lang.lit(title));
		this.parent = parent;
		this.kind = kind;
		this.title = title;
		this.names = names;
		this.get = get;
		this.set = set;
		this.enabledGet = enabledGet;
		this.enabledSet = enabledSet;
		this.hov = new double[names.length];
	}

	// ------------------------------------------------------------ açılış kısayolları

	public static void sky() {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.setScreen(new PickerScreen(mc.currentScreen, Kind.SKY, "Gökyüzü Seç", SkyChanger.NAMES,
			() -> Config.get().skyPreset, v -> Config.get().skyPreset = v,
			() -> Config.get().skyEnabled, v -> Config.get().skyEnabled = v));
	}

	public static void skin() {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.setScreen(new PickerScreen(mc.currentScreen, Kind.SKIN, "Kıyafet Seç", SkinChanger.NAMES,
			() -> Config.get().skinChoice, v -> Config.get().skinChoice = v,
			() -> Config.get().skinEnabled, v -> Config.get().skinEnabled = v));
	}

	public static void cape() {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.setScreen(new PickerScreen(mc.currentScreen, Kind.CAPE, "Pelerin Seç", SkinChanger.CAPES,
			() -> Config.get().capeChoice, v -> Config.get().capeChoice = v,
			() -> Config.get().capeEnabled, v -> Config.get().capeEnabled = v));
	}

	// ------------------------------------------------------------ yardımcılar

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

	private static int rgb(int[] c) {
		return ((c[0] & 255) << 16) | ((c[1] & 255) << 8) | (c[2] & 255);
	}

	private void text(DrawContext ctx, String s, int x, int y, int color, double a) {
		if (a > 0.06) {
			ctx.drawTextWithShadow(this.textRenderer, s, x, y, Hud.argb(color, a));
		}
	}

	private void centered(DrawContext ctx, String s, int cx, int y, int color, double a) {
		text(ctx, s, cx - this.textRenderer.getWidth(s) / 2, y, color, a);
	}

	private String trim(String s, int w) {
		return this.textRenderer.getWidth(s) <= w ? s : this.textRenderer.trimToWidth(s, Math.max(0, w - 6)) + "..";
	}

	private ButtonWidget invisible(Runnable r) {
		ButtonWidget b = ButtonWidget.builder(Text.empty(), bt -> r.run()).dimensions(0, 0, 10, 10).build();
		this.addSelectableChild(b);
		return b;
	}

	private void pill(DrawContext ctx, int x, int y, int w, int h, int color, double hover, String label, double a) {
		Hud.round(ctx, x, y, w, h, Hud.argb(mix(color, 0xFFFFFF, 0.14 * hover), a), 5);
		centered(ctx, label, x + w / 2, y + (h - 8) / 2, 0xFFFFFF, a);
	}

	// ------------------------------------------------------------ önizlemeler

	/** Gökyüzü sahnesi: zirve->ufuk gradyanı, gün batımı ışıması, bulutlar, güneş ve zemin. */
	private static void drawSky(DrawContext ctx, int x, int y, int w, int h, int idx) {
		int[][] p = SkyChanger.preview(idx);
		int zen = 0xFF000000 | rgb(p[0]);
		int hor = 0xFF000000 | rgb(p[1]);
		ctx.fillGradient(x, y, x + w, y + h, zen, hor);
		int glowH = Math.max(4, (int) (h * 0.5));
		int gl = rgb(p[2]);
		ctx.fillGradient(x, y + h - glowH, x + w, y + h, (0 << 24) | gl, (150 << 24) | gl);
		int ground = Math.max(3, (int) (h * 0.16));
		int horizonY = y + h - ground;
		int sr = Math.max(3, h / 9);
		Hud.round(ctx, x + (int) (w * 0.68) - sr, horizonY - sr - 1, sr * 2, sr * 2, Hud.argb(mix(rgb(p[2]), 0xFFFFFF, 0.55), 0.92), sr);
		int cc = rgb(p[3]);
		int ch = Math.max(3, h / 9);
		Hud.round(ctx, x + (int) (w * 0.10), y + (int) (h * 0.18), (int) (w * 0.30), ch, Hud.argb(cc, 0.88), ch / 2);
		Hud.round(ctx, x + (int) (w * 0.16), y + (int) (h * 0.18) - ch / 2, (int) (w * 0.16), ch, Hud.argb(cc, 0.88), ch / 2);
		Hud.round(ctx, x + (int) (w * 0.55), y + (int) (h * 0.34), (int) (w * 0.34), ch, Hud.argb(cc, 0.80), ch / 2);
		Hud.round(ctx, x + (int) (w * 0.62), y + (int) (h * 0.34) - ch / 2, (int) (w * 0.16), ch, Hud.argb(cc, 0.80), ch / 2);
		ctx.fill(x, horizonY, x + w, y + h, Hud.argb(mix(0x16241A, rgb(p[1]), 0.12), 1.0));
		int tree = Math.max(2, ground / 2);
		for (int i = 0; i < 6; i++) {
			int tx = x + (int) (w * (0.06 + i * 0.17));
			ctx.fill(tx, horizonY - tree, tx + Math.max(2, w / 28), horizonY, Hud.argb(0x0F1A12, 1.0));
		}
	}

	/** Pelerinin arkadan görünen yüzü (64x32 dokunun 1,1 - 10x16 bölgesi). */
	private static void drawCape(DrawContext ctx, int x, int y, int w, int h, int idx) {
		Identifier id = SkinChanger.capeTexture(idx);
		int sc = SkinChanger.capeScale(idx);
		ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, Hud.argb(0x000000, 0.55));
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, (float) sc, (float) sc, w, h, 10 * sc, 16 * sc, 64 * sc, 32 * sc);
	}

	private static void part(DrawContext ctx, Identifier id, int sc, int x, int y, int s, int u, int v, int rw, int rh, int dx, int dy) {
		ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x + dx * s, y + dy * s, (float) (u * sc), (float) (v * sc),
			rw * s, rh * s, rw * sc, rh * sc, 64 * sc, 64 * sc);
	}

	/** Karakterin önden görünüşü (kafa, gövde, kollar, bacaklar + üst katmanlar). 16x32 birim, s = birim başına piksel. */
	private static void drawSkin(DrawContext ctx, int x, int y, int s, int idx) {
		Identifier id = SkinChanger.skinTexture(idx);
		int sc = SkinChanger.skinScale(idx);
		// temel katman
		part(ctx, id, sc, x, y, s, 8, 8, 8, 8, 4, 0);
		part(ctx, id, sc, x, y, s, 20, 20, 8, 12, 4, 8);
		part(ctx, id, sc, x, y, s, 44, 20, 4, 12, 0, 8);
		part(ctx, id, sc, x, y, s, 36, 52, 4, 12, 12, 8);
		part(ctx, id, sc, x, y, s, 4, 20, 4, 12, 4, 20);
		part(ctx, id, sc, x, y, s, 20, 52, 4, 12, 8, 20);
		// üst katman
		part(ctx, id, sc, x, y, s, 40, 8, 8, 8, 4, 0);
		part(ctx, id, sc, x, y, s, 20, 36, 8, 12, 4, 8);
		part(ctx, id, sc, x, y, s, 44, 36, 4, 12, 0, 8);
		part(ctx, id, sc, x, y, s, 52, 52, 4, 12, 12, 8);
		part(ctx, id, sc, x, y, s, 4, 36, 4, 12, 4, 20);
		part(ctx, id, sc, x, y, s, 4, 52, 4, 12, 8, 20);
	}

	// ------------------------------------------------------------ yerleşim

	private void layout() {
		pw = Math.min(640, this.width - 16);
		px = (this.width - pw) / 2;
		py = 8;
		ph = this.height - 16;
		boolean wide = pw >= 470;
		cardW = kind == Kind.SKY ? 92 : 64;
		cardH = kind == Kind.SKY ? 68 : 82;
		if (wide) {
			prw = 190;
			gx = px + 10;
			gy = py + 36;
			gw = pw - 20 - prw - 10;
			gh = Math.max(40, ph - 36 - 38);
			prx = gx + gw + 10;
			pry = gy;
			prh = gh;
		} else {
			prx = px + 10;
			pry = py + 34;
			prw = pw - 20;
			prh = kind == Kind.SKY ? 76 : 92;
			gx = px + 10;
			gy = pry + prh + 6;
			gw = pw - 20;
			gh = Math.max(40, py + ph - 38 - gy);
		}
		cols = Math.max(1, (gw + 6) / (cardW + 6));
		offX = Math.max(0, (gw - (cols * (cardW + 6) - 6)) / 2);
	}

	@Override
	protected void init() {
		cardBtns.clear();
		for (int i = 0; i < names.length; i++) {
			final int idx = i;
			cardBtns.add(invisible(() -> choose(idx)));
		}
		doneBtn = invisible(this::close);
		toggleBtn = invisible(() -> {
			enabledSet.accept(!enabledGet.getAsBoolean());
			Config.markDirty();
		});
	}

	private void choose(int i) {
		set.accept(i);
		enabledSet.accept(true);
		Config.markDirty();
	}

	// ------------------------------------------------------------ çizim

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		long now = System.currentTimeMillis();
		double dt = Math.max(1, Math.min(60, now - lastFrame));
		lastFrame = now;
		layout();

		int n = names.length;
		int rows = (n + cols - 1) / cols;
		int contentH = rows * (cardH + 6) - 6;
		double maxScroll = Math.max(0, contentH - gh);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		scroll = approach(scroll, scrollTarget, dt, 70.0);

		double open = ease((now - openStart) / 320.0);
		ctx.fill(0, 0, this.width, this.height, Hud.argb(0x0B0E15, 0.88 * open));
		Hud.round(ctx, px, py, pw, ph, Hud.argb(PANEL, 0.97 * open), 8);
		text(ctx, Lang.t(title), px + 12, py + 12, 0xFFFFFF, open);
		String cur = Lang.t(names[Math.max(0, Math.min(n - 1, get.getAsInt()))]);
		boolean on = enabledGet.getAsBoolean();
		String st = Lang.t(on ? "Seçili" : "Seçili (modül kapalı)") + ": " + cur;
		text(ctx, trim(st, pw / 2 - 12), px + pw - 12 - Math.min(this.textRenderer.getWidth(st), pw / 2 - 12), py + 12,
			on ? 0x8FE3A0 : 0x9AA3B8, open);

		// Kart ızgarası
		int selected = get.getAsInt();
		int hoverIdx = -1;
		boolean inGrid = in(mouseX, mouseY, gx, gy, gw, gh);
		for (int i = 0; i < n; i++) {
			int cx = gx + offX + (i % cols) * (cardW + 6);
			int cy = gy + (i / cols) * (cardH + 6) - (int) Math.round(scroll);
			if (inGrid && in(mouseX, mouseY, cx, cy, cardW, cardH)) {
				hoverIdx = i;
			}
		}
		ctx.enableScissor(gx, gy, gx + gw, gy + gh);
		for (int i = 0; i < n; i++) {
			int cx = gx + offX + (i % cols) * (cardW + 6);
			int cy = gy + (i / cols) * (cardH + 6) - (int) Math.round(scroll);
			boolean vis = cy + cardH > gy && cy < gy + gh;
			hov[i] = approach(hov[i], i == hoverIdx ? 1.0 : 0.0, dt, 80.0);
			ButtonWidget b = cardBtns.get(i);
			if (!vis) {
				b.active = false;
				continue;
			}
			double a = open * ease((now - openStart - (i % cols + i / cols) * 25L) / 280.0);
			int lift = (int) Math.round(-2.0 * hov[i]);
			int y = cy + lift;
			boolean sel = i == selected;
			if (sel) {
				Hud.round(ctx, cx - 2, y - 2, cardW + 4, cardH + 4, Hud.argb(Hud.ACCENT, a), 6);
			}
			Hud.round(ctx, cx, y, cardW, cardH, Hud.argb(mix(CARD, 0x323B52, hov[i]), (0.92) * a), 5);
			int tx = cx + 4;
			int ty = y + 4;
			if (kind == Kind.SKY) {
				drawSky(ctx, tx, ty, cardW - 8, 44, i);
			} else if (kind == Kind.CAPE) {
				drawCape(ctx, cx + (cardW - 36) / 2, ty, 36, 58, i);
			} else {
				drawSkin(ctx, cx + (cardW - 32) / 2, ty, 2, i);
			}
			String label = trim(Lang.t(names[i]), cardW - 6);
			centered(ctx, label, cx + cardW / 2, y + cardH - 14, sel ? 0xFFFFFF : 0xC4CCDC, a);
			// Tıklama alanı: kartın ızgaradan taşmayan kısmı
			int by0 = Math.max(cy, gy);
			int by1 = Math.min(cy + cardH, gy + gh);
			b.setPosition(cx, by0);
			b.setWidth(cardW);
			b.setHeight(Math.max(1, by1 - by0));
			b.active = by1 > by0;
		}
		ctx.disableScissor();

		// Kaydırma çubuğu
		if (maxScroll > 0) {
			int trackX = gx + gw + 2;
			int barH = Math.max(14, (int) (gh * (gh / (double) contentH)));
			int barY = gy + (int) ((gh - barH) * (scroll / maxScroll));
			if (pw >= 470) {
				trackX = gx + gw + 3;
			}
			Hud.round(ctx, trackX, barY, 3, barH, Hud.argb(0xFFFFFF, 0.28 * open), 1);
		}

		// Önizleme paneli
		int pi = hoverIdx >= 0 ? hoverIdx : selected;
		if (pi != shownIdx) {
			shownIdx = pi;
			shownAt = now;
		}
		double fade = ease((now - shownAt) / 200.0);
		Hud.round(ctx, prx, pry, prw, prh, Hud.argb(0x0F131D, 0.9 * open), 6);
		int innerX = prx + 8;
		int innerW = prw - 16;
		int labelH = 22;
		int availH = prh - 16 - labelH;
		if (kind == Kind.SKY) {
			int sh = Math.min(availH, (int) (innerW * 0.62));
			drawSky(ctx, innerX, pry + 8, innerW, Math.max(20, sh), pi);
			if (prh >= 120) {
				int[][] pc = SkyChanger.preview(pi);
				String[] lbl = {"Zirve", "Ufuk", "Işıma"};
				int ly = pry + 8 + Math.max(20, sh) + 6;
				for (int k = 0; k < 3; k++) {
					int sx = innerX + k * (innerW / 3);
					Hud.round(ctx, sx, ly, 8, 8, Hud.argb(rgb(pc[k]), open), 2);
					text(ctx, Lang.t(lbl[k]), sx + 11, ly, 0xAEB6C8, open);
				}
			}
		} else if (kind == Kind.CAPE) {
			int ch = Math.max(24, Math.min(190, availH));
			int cw = ch * 10 / 16;
			drawCape(ctx, prx + (prw - cw) / 2, pry + 8, cw, ch, pi);
		} else {
			int s = Math.max(2, Math.min(7, availH / 32));
			drawSkin(ctx, prx + (prw - 16 * s) / 2, pry + 8, s, pi);
		}
		Hud.round(ctx, prx, pry, prw, prh, Hud.argb(0x0F131D, 0.9 * (1.0 - fade) * open), 6);
		String nm = Lang.t(names[pi]);
		centered(ctx, trim(nm, prw - 8), prx + prw / 2, pry + prh - 18, 0xFFFFFF, open);
		String hint = pi == selected ? Lang.t("Uygulandı") : Lang.t("Tıkla ve uygula");
		centered(ctx, hint, prx + prw / 2, pry + prh - 9, pi == selected ? 0x8FE3A0 : 0x7C869C, open);

		// Alt çubuk
		int fy = py + ph - 28;
		int dw = 80;
		int dx = px + pw - 10 - dw;
		boolean dh = in(mouseX, mouseY, dx, fy, dw, 20);
		doneHover = approach(doneHover, dh ? 1.0 : 0.0, dt, 80.0);
		pill(ctx, dx, fy, dw, 20, Hud.ACCENT, doneHover, Lang.t("Tamam"), open);
		doneBtn.setPosition(dx, fy);
		doneBtn.setWidth(dw);
		doneBtn.setHeight(20);

		int tw = 110;
		int tgx = px + 10;
		boolean th = in(mouseX, mouseY, tgx, fy, tw, 20);
		toggleHover = approach(toggleHover, th ? 1.0 : 0.0, dt, 80.0);
		pill(ctx, tgx, fy, tw, 20, on ? 0x2E7D4F : 0x3A4258, toggleHover,
			Lang.t(on ? "Modül: AÇIK" : "Modül: KAPALI"), open);
		toggleBtn.setPosition(tgx, fy);
		toggleBtn.setWidth(tw);
		toggleBtn.setHeight(20);

		super.render(ctx, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		scrollTarget -= verticalAmount * 34.0;
		return true;
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void close() {
		Config.save();
		MinecraftClient.getInstance().setScreen(parent);
	}
}
