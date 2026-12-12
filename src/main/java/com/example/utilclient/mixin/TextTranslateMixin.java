package com.example.utilclient.mixin;

import com.example.utilclient.Lang;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Oyun dili İngilizceyse mod yazılarını (String çizimleri) çevirir. Hedef bulunamazsa sessizce devre dışı. */
@Mixin(DrawContext.class)
public abstract class TextTranslateMixin {
	@ModifyVariable(method = "drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V",
		at = @At("HEAD"), argsOnly = true, require = 0)
	private String mm$shadow(String s) {
		return Lang.t(s);
	}

	@ModifyVariable(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;IIIZ)V",
		at = @At("HEAD"), argsOnly = true, require = 0)
	private String mm$text(String s) {
		return Lang.t(s);
	}

	@ModifyVariable(method = "drawCenteredTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V",
		at = @At("HEAD"), argsOnly = true, require = 0)
	private String mm$centered(String s) {
		return Lang.t(s);
	}
}
