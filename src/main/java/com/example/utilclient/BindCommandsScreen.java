package com.example.utilclient;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Komut Tuşları: 4 komut/mesaj yazılır; tuşlar Kontroller menüsünden atanır. */
public class BindCommandsScreen extends Screen {
	private final Screen parent;
	private final TextFieldWidget[] fields = new TextFieldWidget[4];

	public BindCommandsScreen(Screen parent) {
		super(Lang.lit("Komut Tuşları"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Config c = Config.get();
		int x = this.width / 2 - 120;
		for (int i = 0; i < 4; i++) {
			TextFieldWidget f = new TextFieldWidget(this.textRenderer, x + 20, 50 + i * 30, 220, 20, Text.empty());
			f.setMaxLength(100);
			f.setText(c.bindCmds[i] == null ? "" : c.bindCmds[i]);
			this.addDrawableChild(f);
			fields[i] = f;
		}
		this.addDrawableChild(ButtonWidget.builder(Lang.lit("Kaydet ve Geri"), b -> close())
			.dimensions(this.width / 2 - 60, 50 + 4 * 30 + 10, 120, 20).build());
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		ctx.drawCenteredTextWithShadow(this.textRenderer, "Komut Tuşları", this.width / 2, 14, 0xFFFFFF);
		ctx.drawCenteredTextWithShadow(this.textRenderer, "Örnek: /spawn  veya düz mesaj. Tuşu Ayarlar > Kontroller'den ata.", this.width / 2, 28, 0xA0A8B8);
		int x = this.width / 2 - 120;
		for (int i = 0; i < 4; i++) {
			ctx.drawTextWithShadow(this.textRenderer, (i + 1) + ".", x + 4, 56 + i * 30, 0xFFFFFF);
		}
	}

	@Override
	public void close() {
		Config c = Config.get();
		for (int i = 0; i < 4; i++) {
			c.bindCmds[i] = fields[i].getText().trim();
		}
		Config.markDirty();
		if (this.client != null) {
			this.client.setScreen(parent);
		}
	}
}
