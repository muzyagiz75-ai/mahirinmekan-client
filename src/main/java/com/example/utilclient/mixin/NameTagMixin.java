package com.example.utilclient.mixin;

import com.example.utilclient.ClientTag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client Etiketi: oyuncunun görünen adının (isim etiketi) önüne amblem ekler. */
@Mixin({Entity.class, PlayerEntity.class})
public abstract class NameTagMixin {
	@SuppressWarnings({"rawtypes", "unchecked"})
	@Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true, require = 0)
	private void mm$tag(CallbackInfoReturnable cir) {
		Object v = cir.getReturnValue();
		if (v instanceof Text t) {
			Text d = ClientTag.decorate(this, t);
			if (d != null) {
				cir.setReturnValue(d);
			}
		}
	}
}
