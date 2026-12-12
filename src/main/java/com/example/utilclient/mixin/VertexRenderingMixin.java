package com.example.utilclient.mixin;

import com.example.utilclient.BlockOutline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Blok çerçevesinin rengini ve kalınlığını değiştirir. Hedef bulunamazsa sessizce devre dışı kalır. */
@Mixin(targets = "net.minecraft.client.render.VertexRendering")
public abstract class VertexRenderingMixin {
	@ModifyVariable(method = "drawOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private static int mm$color(int color) {
		return BlockOutline.color(color);
	}

	@ModifyVariable(method = "drawOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private static float mm$width(float width) {
		return BlockOutline.width(width);
	}
}
