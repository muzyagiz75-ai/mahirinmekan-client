package com.example.utilclient.mixin;

import com.example.utilclient.Lang;
import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Çevrilen yazıların genişlik hesabı da çeviriye göre yapılsın (yerleşim bozulmasın). */
@Mixin(TextRenderer.class)
public abstract class TextWidthMixin {
	@ModifyVariable(method = "getWidth(Ljava/lang/String;)I", at = @At("HEAD"), argsOnly = true, require = 0)
	private String mm$width(String s) {
		return Lang.t(s);
	}

	@ModifyVariable(method = "trimToWidth(Ljava/lang/String;I)Ljava/lang/String;", at = @At("HEAD"), argsOnly = true, require = 0)
	private String mm$trim(String s) {
		return Lang.t(s);
	}
}
