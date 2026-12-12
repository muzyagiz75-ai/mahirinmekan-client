package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * HUD düzenleyici: öğeleri fareyle sürükleyip bırak. Kenarlara, merkeze ve diğer öğelere yapışır.
 * Fare düğmesi doğrudan GLFW ile okunur (sürükleme için), Bitti/Sıfırla düğmeleri normal widget'tır.
 */
public class HudEditorScreen extends Screen {
	private static final int SNAP = 5;

	private final Screen parent;
	private final List<HudLayout.Element> elements = enabledOnly(HudLayout.all());

	private static List<HudLayout.Element> enabledOnly(List<HudLayout.Element> all) {
		List<HudLayout.Element> r = new java.util.ArrayList<>();
		for (HudLayout.Element e : all) {
			if (e.isEnabled()) {
				r.add(e);
			}
		}
		return r;
	}
	private HudLayout.Element drag;
	private HudLayout.Element hover;
	private HudLayout.Element selected;
	private double grabX;
	private double grabY;
	private boolean wasDown;
	private boolean first = true;
	private int guideX = -1;
	private int guideY = -1;
	private Rect doneRect;
	private Rect resetRect;

	private record Rect(int x, int y, int w, int h) {
		boolean has(int mx, int my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	public HudEditorScreen(Screen parent) {
		super(Lang.lit("HUD Düzenle"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		doneRect = new Rect(this.width / 2 + 4, this.height - 26, 70, 16);
		resetRect = new Rect(this.width / 2 - 74, this.height - 26, 70, 16);
		this.addSelectableChild(ButtonWidget.builder(Text.empty(), b -> this.close())
			.dimensions(doneRect.x(), doneRect.y(), doneRect.w(), doneRect.h()).build());
		this.addSelectableChild(ButtonWidget.builder(Text.empty(), b -> resetAll())
			.dimensions(resetRect.x(), resetRect.y(), resetRect.w(), resetRect.h()).build());
	}

	private void resetAll() {
		for (HudLayout.Element e : elements) {
			e.set(e.defX, e.defY);
		}
		HudLayout.resetStyle();
	}

	private static final int TB_W = 156;
	private static final int TB_H = 34;

	/** Seçili öğenin boyut/saydamlık araç çubuğu: öğenin altında, sığmazsa üstünde. */
	private Rect toolbarRect(HudLayout.Element e) {
		int x = Math.max(4, Math.min(this.width - TB_W - 4, px(e) + e.w() / 2 - TB_W / 2));
		int y = py(e) + e.h() + 6;
		if (y + TB_H > this.height - 32) {
			y = py(e) - TB_H - 6;
		}
		return new Rect(x, Math.max(4, y), TB_W, TB_H);
	}

	/** Araç çubuğundaki düğme: row 0 = boyut, row 1 = saydamlık; plus = artır. */
	private static Rect tbButton(Rect tb, int row, boolean plus) {
		return new Rect(tb.x() + tb.w() - (plus ? 18 : 38), tb.y() + 4 + row * 14, 16, 12);
	}

	private void toolbarClick(Rect tb, int mx, int my) {
		if (selected == null) {
			return;
		}
		String id = selected.id;
		if (tbButton(tb, 0, true).has(mx, my)) {
			HudLayout.adjustScale(id, 0.1);
		} else if (tbButton(tb, 0, false).has(mx, my)) {
			HudLayout.adjustScale(id, -0.1);
		} else if (tbButton(tb, 1, true).has(mx, my)) {
			HudLayout.adjustOpacity(id, 10);
		} else if (tbButton(tb, 1, false).has(mx, my)) {
			HudLayout.adjustOpacity(id, -10);
		}
	}

	/** Fare tekerleği: boyut (Shift basılıysa saydamlık). */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		HudLayout.Element t = hover != null ? hover : selected;
		if (t == null) {
			return false;
		}
		long h = MinecraftClient.getInstance().getWindow().getHandle();
		boolean shift = GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
			|| GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
		int dir = verticalAmount > 0 ? 1 : -1;
		if (shift) {
			HudLayout.adjustOpacity(t.id, 10 * dir);
		} else {
			HudLayout.adjustScale(t.id, 0.1 * dir);
		}
		selected = t;
		return true;
	}

	@Override
	public void close() {
		Config.save();
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
	}

	private int px(HudLayout.Element e) {
		return Hud.place(e.x(), this.width, e.w());
	}

	private int py(HudLayout.Element e) {
		return Hud.place(e.y(), this.height, e.h());
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static int snap(int v, int... candidates) {
		int best = v;
		int bestD = SNAP + 1;
		for (int c : candidates) {
			int d = Math.abs(c - v);
			if (d < bestD) {
				bestD = d;
				best = c;
			}
		}
		return bestD <= SNAP ? best : v;
	}

	private void updateDrag(int mx, int my) {
		int w = drag.w();
		int h = drag.h();
		int nx = (int) Math.round(mx - grabX);
		int ny = (int) Math.round(my - grabY);
		nx = Math.max(0, Math.min(this.width - w, nx));
		ny = Math.max(0, Math.min(this.height - h, ny));

		int[] xs = new int[3 + elements.size() * 3];
		int[] ys = new int[3 + elements.size() * 3];
		int n = 0;
		xs[n] = 0;
		ys[n++] = 0;
		xs[n] = (this.width - w) / 2;
		ys[n++] = (this.height - h) / 2;
		xs[n] = this.width - w;
		ys[n++] = this.height - h;
		for (HudLayout.Element o : elements) {
			if (o == drag) {
				continue;
			}
			xs[n] = px(o);
			ys[n++] = py(o);
			xs[n] = px(o) + o.w() - w;
			ys[n++] = py(o) + o.h() - h;
			xs[n] = px(o) + o.w();
			ys[n++] = py(o) + o.h();
		}
		int sx = snap(nx, java.util.Arrays.copyOf(xs, n));
		int sy = snap(ny, java.util.Arrays.copyOf(ys, n));
		guideX = sx != nx ? sx : -1;
		guideY = sy != ny ? sy : -1;
		nx = Math.max(0, Math.min(this.width - w, sx));
		ny = Math.max(0, Math.min(this.height - h, sy));

		int spanX = this.width - w;
		int spanY = this.height - h;
		double pctX = spanX > 0 ? nx * 100.0 / spanX : 0.0;
		double pctY = spanY > 0 ? ny * 100.0 / spanY : 0.0;
		drag.set(Math.round(pctX * 10.0) / 10.0, Math.round(pctY * 10.0) / 10.0);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		TextRenderer tr = this.textRenderer;
		MinecraftClient mc = MinecraftClient.getInstance();

		boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		if (first) {
			wasDown = down;
			first = false;
		}
		Rect tb = selected != null ? toolbarRect(selected) : null;
		boolean overTb = tb != null && tb.has(mouseX, mouseY);
		boolean overButtons = doneRect.has(mouseX, mouseY) || resetRect.has(mouseX, mouseY) || overTb;

		hover = null;
		for (int i = elements.size() - 1; i >= 0 && !overTb; i--) {
			HudLayout.Element e = elements.get(i);
			if (in(mouseX, mouseY, px(e), py(e), e.w(), e.h())) {
				hover = e;
				break;
			}
		}
		if (down && !wasDown && overTb) {
			toolbarClick(tb, mouseX, mouseY);
		}
		if (down && !wasDown && hover != null && !overButtons) {
			selected = hover;
			drag = hover;
			grabX = mouseX - px(drag);
			grabY = mouseY - py(drag);
		}
		if (!down && wasDown && drag != null) {
			drag = null;
			guideX = -1;
			guideY = -1;
			Config.save();
		}
		if (drag != null && down) {
			updateDrag(mouseX, mouseY);
		}
		wasDown = down;

		ctx.fill(0, 0, this.width, this.height, Hud.argb(0x000000, 0.35));

		// Hizalama çizgileri ve merkez çizgileri
		ctx.fill(this.width / 2, 0, this.width / 2 + 1, this.height, Hud.argb(0xFFFFFF, 0.06));
		ctx.fill(0, this.height / 2, this.width, this.height / 2 + 1, Hud.argb(0xFFFFFF, 0.06));
		if (drag != null) {
			if (guideX >= 0) {
				ctx.fill(guideX, 0, guideX + 1, this.height, Hud.argb(Hud.ACCENT, 0.8));
			}
			if (guideY >= 0) {
				ctx.fill(0, guideY, this.width, guideY + 1, Hud.argb(Hud.ACCENT, 0.8));
			}
		}

		for (HudLayout.Element e : elements) {
			int x = px(e);
			int y = py(e);
			int w = e.w();
			int h = e.h();
			boolean active = e == drag || e == selected;
			boolean hov = e == hover && drag == null;
			double on = e.isEnabled() ? 1.0 : 0.45;

			ctx.fill(x, y, x + w, y + h, Hud.argb(active ? Hud.ACCENT : 0xFFFFFF, (active ? 0.28 : hov ? 0.16 : 0.08) * on));
			int bc = active || hov ? Hud.ACCENT : 0xFFFFFF;
			double ba = (active || hov ? 0.95 : 0.35) * on;
			ctx.fill(x, y, x + w, y + 1, Hud.argb(bc, ba));
			ctx.fill(x, y + h - 1, x + w, y + h, Hud.argb(bc, ba));
			ctx.fill(x, y, x + 1, y + h, Hud.argb(bc, ba));
			ctx.fill(x + w - 1, y, x + w, y + h, Hud.argb(bc, ba));

			String label = e.isEnabled() ? e.label : e.label + " (kapalı)";
			label = tr.trimToWidth(label, Math.max(20, w - 4));
			int ly = h >= 14 ? y + (h - 8) / 2 : y - 10;
			ctx.drawTextWithShadow(tr, label, x + Math.max(2, (w - tr.getWidth(label)) / 2), ly,
				Hud.argb(0xFFFFFF, on));
			if (active) {
				String pos = String.format(Locale.ROOT, "%.0f%%, %.0f%%", e.x(), e.y());
				ctx.drawTextWithShadow(tr, pos, x, Math.max(0, y - 10), Hud.argb(Hud.ACCENT, 1.0));
			}
		}

		if (selected != null && tb != null) {
			String g = HudLayout.groupLabel(selected.id);
			Hud.round(ctx, tb.x() - 1, tb.y() - 1, tb.w() + 2, tb.h() + 2, Hud.argb(Hud.ACCENT, 0.7), 5);
			Hud.round(ctx, tb.x(), tb.y(), tb.w(), tb.h(), Hud.argb(0x0B0E15, 0.97), 5);
			String sv = String.format(Locale.ROOT, "Boyut %.1fx", Config.get().scaleOf(HudLayout.group(selected.id)));
			String ov = String.format(Locale.ROOT, "Saydamlık %d%%", Math.round(Config.get().opacityOf(HudLayout.group(selected.id))));
			ctx.drawTextWithShadow(tr, sv, tb.x() + 6, tb.y() + 6, Hud.argb(0xFFFFFF, 1.0));
			ctx.drawTextWithShadow(tr, ov, tb.x() + 6, tb.y() + 20, Hud.argb(0xFFFFFF, 1.0));
			for (int row = 0; row < 2; row++) {
				for (int k = 0; k < 2; k++) {
					boolean plus = k == 1;
					Rect b = tbButton(tb, row, plus);
					boolean hv = b.has(mouseX, mouseY);
					Hud.round(ctx, b.x(), b.y(), b.w(), b.h(), Hud.argb(hv ? Hud.ACCENT : 0x3A4258, hv ? 0.95 : 0.9), 3);
					ctx.drawTextWithShadow(tr, plus ? "+" : "-", b.x() + 5, b.y() + 2, Hud.argb(0xFFFFFF, 1.0));
				}
			}
			ctx.drawTextWithShadow(tr, g, tb.x() + tb.w() - tr.getWidth(g) - 6, tb.y() - 10, Hud.argb(Hud.ACCENT, 1.0));
		}

		String hint = "Öğeyi sürükle  |  Dokun: seç, + / - ile boyut ve saydamlık  |  Bitti: kaydet";
		ctx.drawTextWithShadow(tr, hint, (this.width - tr.getWidth(hint)) / 2, 8, Hud.argb(0xFFFFFF, 0.9));

		button(ctx, tr, resetRect, "Sıfırla", mouseX, mouseY, 0x8A93AA);
		button(ctx, tr, doneRect, "Bitti", mouseX, mouseY, Hud.ACCENT);
	}

	private void button(DrawContext ctx, TextRenderer tr, Rect r, String label, int mx, int my, int color) {
		boolean hov = r.has(mx, my);
		Hud.round(ctx, r.x(), r.y(), r.w(), r.h(), Hud.argb(color, hov ? 0.95 : 0.7), 4);
		ctx.drawTextWithShadow(tr, label, r.x() + (r.w() - tr.getWidth(label)) / 2, r.y() + 4,
			Hud.argb(0xFFFFFF, 1.0));
	}
}
