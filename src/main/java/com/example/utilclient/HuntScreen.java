package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** İhale Araştır: öğrenilen ihale ve order fiyatlarından kâr fırsatlarını listeler. */
public class HuntScreen extends Screen {
	private final Screen parent;
	private List<Economy.Opp> opps = new ArrayList<>();
	private int page;

	public HuntScreen(Screen parent) {
		super(Lang.lit("İhale Araştır"));
		this.parent = parent;
	}

	private int perPage() {
		return Math.max(2, (this.height - 96) / 26);
	}

	@Override
	protected void init() {
		opps = Economy.opportunities();
		int pages = Math.max(1, (opps.size() + perPage() - 1) / perPage());
		page = Math.max(0, Math.min(page, pages - 1));
		this.addDrawableChild(ButtonWidget.builder(Lang.lit("< Geri"), b -> close())
			.dimensions(this.width / 2 - 150, this.height - 26, 70, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Lang.lit("Önceki"), b -> {
			if (page > 0) {
				page--;
			}
		}).dimensions(this.width / 2 - 40, this.height - 26, 60, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Lang.lit("Sonraki"), b -> {
			if ((page + 1) * perPage() < opps.size()) {
				page++;
			}
		}).dimensions(this.width / 2 + 25, this.height - 26, 60, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Lang.lit("Yenile"), b -> {
			opps = Economy.opportunities();
			page = 0;
		}).dimensions(this.width / 2 + 90, this.height - 26, 60, 20).build());
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.fill(0, 0, this.width, this.height, 0xE80B0E15);
		int x = this.width / 2 - 160;
		ctx.drawCenteredTextWithShadow(this.textRenderer, "İhale Araştır", this.width / 2, 8, 0xFFFF8C1A);
		boolean ah = Economy.hasAuctionData();
		boolean od = Economy.hasOrderData();
		String hint;
		if (!ah || !od) {
			hint = (ah ? "" : "İhale menüsünü aç") + (!ah && !od ? " ve " : "") + (od ? "" : "Order menüsünü aç")
				+ ": mod fiyatları kendisi öğrenir.";
		} else {
			hint = "Strateji: İhaleden ucuz al, order'a pahalı sat. (Komisyon/vergi hesaba katılmadı)";
		}
		ctx.drawCenteredTextWithShadow(this.textRenderer, hint, this.width / 2, 22, 0xFFB0B8C8);

		int top = 40;
		if (!opps.isEmpty()) {
			Economy.Opp best = null;
			for (Economy.Opp o : opps) {
				if (o.ah() > 0) {
					best = o;
					break;
				}
			}
			if (best != null) {
				ctx.drawCenteredTextWithShadow(this.textRenderer, "En iyi: " + name(best.id()) + "  +" + Economy.money(best.profit())
					+ " / adet (%" + Math.round(best.pct()) + ")  •  64 adet ≈ +" + Economy.money(best.profit() * 64),
					this.width / 2, 33, 0xFF66FF88);
			}
		}
		int n = perPage();
		int from = page * n;
		int y = top + 8;
		if (opps.isEmpty()) {
			ctx.drawCenteredTextWithShadow(this.textRenderer, "Henüz fırsat yok", this.width / 2, y + 20, 0xFFFFFFFF);
		}
		for (int i = from; i < Math.min(opps.size(), from + n); i++) {
			Economy.Opp o = opps.get(i);
			ctx.fill(x, y, x + 320, y + 24, 0x99222836);
			Item it = item(o.id());
			if (it != null) {
				ctx.drawItem(new ItemStack(it), x + 4, y + 4);
			}
			ctx.drawTextWithShadow(this.textRenderer, trim(name(o.id()), 120), x + 26, y + 3, 0xFFFFFFFF);
			if (o.ah() > 0) {
				ctx.drawTextWithShadow(this.textRenderer, "İhale " + Economy.money(o.ah()) + " → Order " + Economy.money(o.order()),
					x + 26, y + 13, 0xFFB0B8C8);
				String p = "+" + Economy.money(o.profit()) + " (%" + Math.round(o.pct()) + ")";
				ctx.drawTextWithShadow(this.textRenderer, p, x + 320 - this.textRenderer.getWidth(p) - 6, y + 8, 0xFF66FF88);
			} else {
				ctx.drawTextWithShadow(this.textRenderer, "Order " + Economy.money(o.order()) + " • ihalede yok: topla/üret",
					x + 26, y + 13, 0xFFFFD27A);
			}
			y += 26;
		}
		int pages = Math.max(1, (opps.size() + n - 1) / n);
		ctx.drawCenteredTextWithShadow(this.textRenderer, "Sayfa " + (page + 1) + " / " + pages, this.width / 2, this.height - 40, 0xFFFFFFFF);
		super.render(ctx, mouseX, mouseY, delta);
	}

	private static Item item(String id) {
		Identifier i = Identifier.tryParse(id);
		return i == null ? null : Registries.ITEM.get(i);
	}

	private static String name(String id) {
		Item it = item(id);
		return it == null ? id : it.getName().getString();
	}

	private String trim(String s, int w) {
		return this.textRenderer.getWidth(s) <= w ? s : this.textRenderer.trimToWidth(s, w - 8) + "...";
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent);
	}
}
