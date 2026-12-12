package com.example.utilclient.mixin;

import com.example.utilclient.SkyChanger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sky Changer: bulut rengi ve yüksekliği. Hedef bulunamazsa sessizce atlanır. */
@Mixin(targets = "net.minecraft.client.render.CloudRenderer")
public abstract class CloudMixin {
	@ModifyVariable(method = "renderClouds", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private int mm$cloudColor(int color) {
		return SkyChanger.cloud(color);
	}

	@ModifyVariable(method = "renderClouds", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private float mm$cloudHeight(float h) {
		return SkyChanger.cloudHeight(h);
	}
}
