package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Renk seçici: parlaklık/doygunluk karesi + renk tonu çubuğu + hazır renkler.
 * Fare GLFW ile okunur (sürükleme için). Renk anında uygulanır; "Bitti" veya ESC kaydedip geri döner.
 */
public class ColorPickerScreen extends Screen {
	private static final int[] PRESETS = {
		0xFFFFFF, 0xFF3B3B, 0xFF8C1A, 0xFFD21A,
		0x6BFF8A, 0x1AD1FF, 0x3A7BFF, 0xB45CFF,
		0xFF6BC8, 0x9AA3B8, 0x2A2F3F, 0x000000
	};
	private static final int CELLS = 50;
	private static final int CELL = 2;
	private static final int PW = 250;
	private static final int PH = 172;

	private final Screen parent;
	private final String label;
	private final IntSupplier getter;
	private final IntConsumer setter;
	private final int original;
	private float hue;
	private float sat;
	private float val;
	private int dragging; // 0 yok, 1 kare, 2 ton çubuğu
	private boolean wasDown = true;
	private int px;
	private int py;

	public ColorPickerScreen(Screen parent, String label, IntSupplier getter, IntConsumer setter) {
		super(Lang.lit("Renk seç"));
		this.parent = parent;
		this.label = label;
		this.getter = getter;
		this.setter = setter;
		this.original = getter.getAsInt() & 0xFFFFFF;
		fromRgb(original);
	}

	private void fromRgb(int rgb) {
		float r = ((rgb >> 16) & 255) / 255.0f;
		float g = ((rgb >> 8) & 255) / 255.0f;
		float b = (rgb & 255) / 255.0f;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float d = max - min;
		val = max;
		sat = max <= 0.0f ? 0.0f : d / max;
		if (d > 1e-6f) {
			float h;
			if (max == r) {
				h = ((g - b) / d) % 6.0f;
			} else if (max == g) {
				h = (b - r) / d + 2.0f;
			} else {
				h = (r - g) / d + 4.0f;
			}
			h /= 6.0f;
			hue = h < 0 ? h + 1.0f : h;
		}
	}

	private static int hsv(float h, float s, float v) {
		float x = (h % 1.0f) * 6.0f;
		int i = (int) Math.floor(x);
		float f = x - i;
		float p = v * (1 - s);
		float q = v * (1 - s * f);
		float t = v * (1 - s * (1 - f));
		float r;
		float g;
		float b;
		switch (((i % 6) + 6) % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	private void apply() {
		setter.accept(hsv(hue, sat, val));
		Config.markDirty();
	}

	@Override
	protected void init() {
		px = (this.width - PW) / 2;
		py = (this.height - PH) / 2;
	}

	@Override
	public void close() {
		Config.save();
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static int solid(int rgb) {
		return 0xFF000000 | (rgb & 0xFFFFFF);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		TextRenderer tr = this.textRenderer;
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

		int svx = px + 12;
		int svy = py + 30;
		int svs = CELLS * CELL;
		int hx = svx + svs + 10;
		int rx = hx + 12 + 12;
		int rw = px + PW - 12 - rx;
		int doneX = px + PW - 12 - 70;
		int resetX = doneX - 74;
		int btnY = py + PH - 26;

		if (down && !wasDown) {
			if (in(mouseX, mouseY, svx, svy, svs, svs)) {
				dragging = 1;
			} else if (in(mouseX, mouseY, hx - 2, svy, 16, svs)) {
				dragging = 2;
			} else if (in(mouseX, mouseY, doneX, btnY, 70, 16)) {
				close();
				wasDown = true;
				return;
			} else if (in(mouseX, mouseY, resetX, btnY, 70, 16)) {
				fromRgb(original);
				apply();
			} else {
				for (int i = 0; i < PRESETS.length; i++) {
					int cx = rx + (i % 4) * (rw / 4);
					int cy = svy + 34 + (i / 4) * 22;
					if (in(mouseX, mouseY, cx, cy, (rw / 4) - 4, 18)) {
						fromRgb(PRESETS[i]);
						apply();
					}
				}
			}
		}
		if (!down) {
			dragging = 0;
		}
		if (dragging == 1) {
			sat = Math.max(0f, Math.min(1f, (mouseX - svx) / (float) (svs - 1)));
			val = 1.0f - Math.max(0f, Math.min(1f, (mouseY - svy) / (float) (svs - 1)));
			apply();
		} else if (dragging == 2) {
			hue = Math.max(0f, Math.min(0.9999f, (mouseY - svy) / (float) (svs - 1)));
			apply();
		}
		wasDown = down;

		int cur = hsv(hue, sat, val);

		ctx.fill(0, 0, this.width, this.height, Hud.argb(0x000000, 0.55));
		Hud.round(ctx, px - 1, py - 1, PW + 2, PH + 2, Hud.argb(0xFFFFFF, 0.12), 6);
		Hud.round(ctx, px, py, PW, PH, solid(0x151A26), 6);

		ctx.drawTextWithShadow(tr, label, px + 12, py + 10, Hud.argb(0xFFFFFF, 1.0));
		String hex = String.format(Locale.ROOT, "#%06X", cur);
		ctx.drawTextWithShadow(tr, hex, px + PW - 12 - tr.getWidth(hex), py + 10, Hud.argb(Hud.ACCENT, 1.0));

		// Doygunluk / parlaklık karesi
		// Her sütun, üstteki renkten siyaha dikey bir geçiş (2500 yerine 50 çizim: telefonda FPS düşmesin)
		for (int x = 0; x < CELLS; x++) {
			int top = hsv(hue, x / (float) (CELLS - 1), 1.0f);
			ctx.fillGradient(svx + x * CELL, svy, svx + x * CELL + CELL, svy + CELLS * CELL, solid(top), solid(0x000000));
		}
		int mx = svx + Math.round(sat * (svs - 1));
		int my = svy + Math.round((1.0f - val) * (svs - 1));
		ctx.fill(mx - 4, my - 4, mx + 5, my + 5, solid(0x000000));
		ctx.fill(mx - 3, my - 3, mx + 4, my + 4, solid(0xFFFFFF));
		ctx.fill(mx - 2, my - 2, mx + 3, my + 3, solid(cur));

		// Ton çubuğu
		for (int y = 0; y < CELLS; y++) {
			ctx.fill(hx, svy + y * CELL, hx + 12, svy + y * CELL + CELL, solid(hsv(y / (float) CELLS, 1f, 1f)));
		}
		int hy = svy + Math.round(hue * (svs - 1));
		ctx.fill(hx - 2, hy - 1, hx + 14, hy + 2, solid(0xFFFFFF));

		// Önizleme: yeni / eski
		int half = rw / 2;
		ctx.fill(rx, svy, rx + half, svy + 24, solid(cur));
		ctx.fill(rx + half, svy, rx + rw, svy + 24, solid(original));
		ctx.drawTextWithShadow(tr, "Yeni", rx + 3, svy + 27, Hud.argb(0x9AA3B8, 1.0));
		ctx.drawTextWithShadow(tr, "Eski", rx + half + 3, svy + 27, Hud.argb(0x9AA3B8, 1.0));

		// Hazır renkler
		for (int i = 0; i < PRESETS.length; i++) {
			int cx = rx + (i % 4) * (rw / 4);
			int cy = svy + 34 + (i / 4) * 22;
			int w = (rw / 4) - 4;
			boolean hov = in(mouseX, mouseY, cx, cy, w, 18);
			Hud.round(ctx, cx - 1, cy - 1, w + 2, 20, Hud.argb(hov ? Hud.ACCENT : 0xFFFFFF, hov ? 0.9 : 0.15), 4);
			Hud.round(ctx, cx, cy, w, 18, solid(PRESETS[i]), 4);
		}

		button(ctx, tr, resetX, btnY, "Eski renk", mouseX, mouseY, 0x8A93AA);
		button(ctx, tr, doneX, btnY, "Bitti", mouseX, mouseY, Hud.ACCENT);
	}

	private void button(DrawContext ctx, TextRenderer tr, int x, int y, String text, int mx, int my, int color) {
		boolean hov = in(mx, my, x, y, 70, 16);
		Hud.round(ctx, x, y, 70, 16, Hud.argb(color, hov ? 0.95 : 0.7), 4);
		ctx.drawTextWithShadow(tr, text, x + (70 - tr.getWidth(text)) / 2, y + 4, Hud.argb(0xFFFFFF, 1.0));
	}
}
