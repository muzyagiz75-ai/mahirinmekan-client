package com.example.utilclient.mixin;

import com.example.utilclient.BlockOutline;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blok çerçevesi (1.21.11): çerçeveyi çizen drawBlockOutline(..., int color, float lineWidth)
 * metodunun renk ve kalınlık parametrelerini değiştirir.
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
	@Inject(method = "drawBlockOutline", at = @At("HEAD"), require = 0)
	private void mm$fill(MatrixStack matrices, VertexConsumer consumer, double x, double y, double z,
						 OutlineRenderState state, int color, float lineWidth, CallbackInfo ci) {
		BlockOutline.drawFill(matrices, x, y, z);
	}

	@ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int mm$outlineColor(int color) {
		return BlockOutline.color(color);
	}

	@ModifyVariable(method = "drawBlockOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private float mm$outlineWidth(float width) {
		return BlockOutline.width(width);
	}
}
