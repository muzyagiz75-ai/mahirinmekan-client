package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Kozmetik seçici: soldaki listeden aç/kapa, sağda karakterin canlı önizlemesi (fareyi takip eder). */
public final class CosmeticScreen extends Screen {
	private static final Item[] ICONS = {Items.RED_DYE, Items.GLOWSTONE_DUST, Items.GOLDEN_HELMET, Items.NETHERITE_HELMET,
		Items.COD, Items.SPYGLASS, Items.ELYTRA, Items.LEAD,
		Items.AMETHYST_SHARD, Items.BLAZE_POWDER, Items.NOTE_BLOCK, Items.RABBIT_FOOT, Items.RED_CARPET, Items.CHEST, Items.BLACK_DYE};

	private final Screen parent;
	private final List<ButtonWidget> rows = new ArrayList<>();
	private ButtonWidget doneBtn;
	private ButtonWidget allBtn;
	private ButtonWidget offBtn;
	private ButtonWidget prevBtn;
	private ButtonWidget nextBtn;
	private int page;
	private final long openStart = System.currentTimeMillis();

	private CosmeticScreen(Screen parent) {
		super(Lang.lit("Kozmetik"));
		this.parent = parent;
	}

	public static void open() {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.setScreen(new CosmeticScreen(mc.currentScreen));
	}

	private ButtonWidget invisible(Runnable r) {
		ButtonWidget b = ButtonWidget.builder(Text.empty(), bt -> r.run()).dimensions(0, 0, 10, 10).build();
		this.addSelectableChild(b);
		return b;
	}

	@Override
	protected void init() {
		rows.clear();
		for (int i = 0; i < Cosmetics.COUNT; i++) {
			final int idx = i;
			rows.add(invisible(() -> Cosmetics.toggle(idx)));
		}
		doneBtn = invisible(this::close);
		allBtn = invisible(() -> {
			Config c = Config.get();
			c.cosMask = Cosmetics.sanitize(-1);
			c.cosEnabled = true;
			Config.markDirty();
		});
		prevBtn = invisible(() -> page = Math.max(0, page - 1));
		nextBtn = invisible(() -> page++);
		offBtn = invisible(() -> {
			Config.get().cosMask = 0;
			Config.markDirty();
		});
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void pill(DrawContext ctx, int x, int y, int w, int h, int color, boolean hover, String label, double a) {
		int col = hover ? Hud.ACCENT : color;
		Hud.round(ctx, x, y, w, h, Hud.argb(col, (hover ? 0.95 : 0.85) * a), 5);
		ctx.drawTextWithShadow(this.textRenderer, label, x + (w - this.textRenderer.getWidth(label)) / 2, y + (h - 8) / 2,
			Hud.argb(0xFFFFFF, a));
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		double open = Math.min(1.0, (System.currentTimeMillis() - openStart) / 280.0);
		open = 1.0 - Math.pow(1.0 - open, 3.0);
		ctx.fill(0, 0, this.width, this.height, Hud.argb(0x0B0E15, 0.88 * open));
		int pw = Math.min(520, this.width - 16);
		int ph = this.height - 16;
		int px = (this.width - pw) / 2;
		int py = 8;
		Hud.round(ctx, px, py, pw, ph, Hud.argb(0x151A26, 0.97 * open), 8);
		ctx.drawTextWithShadow(this.textRenderer, Lang.t("Kozmetik"), px + 12, py + 12, Hud.argb(0xFFFFFF, open));
		Config cfg = Config.get();
		String st = Lang.t(cfg.cosEnabled ? "Modül: AÇIK" : "Modül: KAPALI");
		ctx.drawTextWithShadow(this.textRenderer, st, px + pw - 12 - this.textRenderer.getWidth(st), py + 12,
			Hud.argb(cfg.cosEnabled ? 0x8FE3A0 : 0x9AA3B8, open));

		int listW = Math.max(150, pw / 2 - 10);
		int rowH = 22;
		int ly = py + 34;
		int perPage = Math.max(3, (ph - 34 - 40) / (rowH + 3));
		int pages = Math.max(1, (Cosmetics.COUNT + perPage - 1) / perPage);
		page = Math.max(0, Math.min(pages - 1, page));
		for (int i = 0; i < Cosmetics.COUNT; i++) {
			if (i / perPage != page) {
				ButtonWidget hide = rows.get(i);
				hide.setPosition(-300, -300);
				continue;
			}
			int ry = ly + (i % perPage) * (rowH + 3);
			boolean on = Cosmetics.has(cfg.cosMask, i);
			boolean hov = in(mouseX, mouseY, px + 10, ry, listW, rowH);
			Hud.round(ctx, px + 10, ry, listW, rowH,
				Hud.argb(on ? 0x2E5D40 : (hov ? 0x2C3446 : 0x222836), open), 5);
			try {
				ctx.drawItem(new ItemStack(ICONS[Math.min(i, ICONS.length - 1)]), px + 16, ry + (rowH - 16) / 2);
			} catch (Throwable ignored) {
			}
			ctx.drawTextWithShadow(this.textRenderer, Lang.t(Cosmetics.name(i)), px + 38, ry + (rowH - 8) / 2,
				Hud.argb(0xFFFFFF, open));
			String tag = Lang.t(on ? "Açık" : "Kapalı");
			ctx.drawTextWithShadow(this.textRenderer, tag, px + 10 + listW - 8 - this.textRenderer.getWidth(tag),
				ry + (rowH - 8) / 2, Hud.argb(on ? 0x8FE3A0 : 0x7C869C, open));
			ButtonWidget b = rows.get(i);
			b.setPosition(px + 10, ry);
			b.setWidth(listW);
			b.setHeight(rowH);
		}

		// önizleme
		int vx = px + 10 + listW + 10;
		int vw = px + pw - 10 - vx;
		int vh = ph - 34 - 38;
		Hud.round(ctx, vx, ly, vw, vh, Hud.argb(0x0F131D, 0.9 * open), 6);
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.player != null && vw > 30) {
				int size = Math.max(30, Math.min(vh / 2 - 8, vw / 2 - 8));
				InventoryScreen.drawEntity(ctx, vx, ly, vx + vw, ly + vh, size, 0.0625f, (float) mouseX, (float) mouseY, mc.player);
			}
		} catch (Throwable ignored) {
		}

		int fy = py + ph - 28;
		boolean h1 = in(mouseX, mouseY, px + 10, fy, 90, 20);
		pill(ctx, px + 10, fy, 90, 20, 0x2E7D4F, h1, Lang.t("Hepsini aç"), open);
		allBtn.setPosition(px + 10, fy);
		allBtn.setWidth(90);
		allBtn.setHeight(20);
		boolean h2 = in(mouseX, mouseY, px + 106, fy, 90, 20);
		pill(ctx, px + 106, fy, 90, 20, 0x3A4258, h2, Lang.t("Hepsini kapat"), open);
		offBtn.setPosition(px + 106, fy);
		offBtn.setWidth(90);
		offBtn.setHeight(20);
		prevBtn.setPosition(-300, -300);
		nextBtn.setPosition(-300, -300);
		if (pages > 1) {
			int bx = px + 202;
			boolean hp = in(mouseX, mouseY, bx, fy, 24, 20);
			pill(ctx, bx, fy, 24, 20, 0x3A4258, hp, "<", open);
			prevBtn.setPosition(bx, fy);
			prevBtn.setWidth(24);
			prevBtn.setHeight(20);
			String pg = (page + 1) + "/" + pages;
			ctx.drawTextWithShadow(this.textRenderer, pg, bx + 28 + (36 - this.textRenderer.getWidth(pg)) / 2, fy + 6, Hud.argb(0xFFFFFF, open));
			boolean hn = in(mouseX, mouseY, bx + 68, fy, 24, 20);
			pill(ctx, bx + 68, fy, 24, 20, 0x3A4258, hn, ">", open);
			nextBtn.setPosition(bx + 68, fy);
			nextBtn.setWidth(24);
			nextBtn.setHeight(20);
		}
		boolean h3 = in(mouseX, mouseY, px + pw - 90, fy, 80, 20);
		pill(ctx, px + pw - 90, fy, 80, 20, Hud.ACCENT, h3, Lang.t("Tamam"), open);
		doneBtn.setPosition(px + pw - 90, fy);
		doneBtn.setWidth(80);
		doneBtn.setHeight(20);

		super.render(ctx, mouseX, mouseY, delta);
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
