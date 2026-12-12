package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** PvP: patlama parçacıklarını gizler. Hedef bulunamazsa sessizce devre dışı. */
@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
	@Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
		at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$noExplosion(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
								CallbackInfoReturnable<Particle> cir) {
		Config c = Config.get();
		if (c.pvpEnabled && c.pvpNoExplosion) {
			var t = effect.getType();
			if (t == ParticleTypes.EXPLOSION || t == ParticleTypes.EXPLOSION_EMITTER) {
				cir.setReturnValue(null);
			}
		}
	}
}
