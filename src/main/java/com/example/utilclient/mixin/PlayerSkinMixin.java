package com.example.utilclient.mixin;

import com.example.utilclient.SkinChanger;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skin modülü: yerel oyuncunun skin dokularını döndüren metot(lar)ın çıktısını değiştirir.
 * Metot adı bu sürümde farklıysa sessizce etkisiz kalır.
 */
@Mixin({AbstractClientPlayerEntity.class, PlayerListEntry.class})
public abstract class PlayerSkinMixin {
	@SuppressWarnings({"rawtypes", "unchecked"})
	@Inject(method = {"getSkinTextures", "getSkin"}, at = @At("RETURN"), cancellable = true, require = 0)
	private void mm$skin(CallbackInfoReturnable cir) {
		SkinTextures s = SkinChanger.apply(this, cir.getReturnValue());
		if (s != null) {
			cir.setReturnValue(s);
		}
	}
}
