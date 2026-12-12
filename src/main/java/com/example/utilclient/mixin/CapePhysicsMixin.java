package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.HashMap;
import java.util.Map;

/**
 * Pelerin fiziği: oyunun hesapladığı pelerin açıları (kanat çırpma, ileri/yan yatma) bir yay-sönümleyici
 * modelinden geçirilir; pelerin hareketi biraz geriden takip eder, hafifçe sallanıp yerine oturur.
 * Hedef bulunamazsa sessizce etkisiz kalır.
 */
@Mixin(PlayerEntityRenderer.class)
public abstract class CapePhysicsMixin {
	private static final Map<Integer, float[]> MM_SPRING = new HashMap<>();

	@ModifyVariable(method = "method_62604", at = @At("TAIL"), argsOnly = true, ordinal = 0, require = 0)
	private PlayerEntityRenderState mm$cape(PlayerEntityRenderState state) {
		try {
			Config c = Config.get();
			float k = (float) c.capePhysics;
			float t0 = state.field_53536 * k;
			float t1 = state.field_53537 * k;
			float t2 = state.field_53538 * k;
			if (!c.capeSpring) {
				if (Math.abs(k - 1.0f) > 0.01f) {
					state.field_53536 = t0;
					state.field_53537 = t1;
					state.field_53538 = t2;
				}
				return state;
			}
			long now = System.nanoTime();
			float[] s = MM_SPRING.get(state.id);
			if (s == null) {
				if (MM_SPRING.size() > 64) {
					MM_SPRING.clear();
				}
				s = new float[]{t0, t1, t2, 0f, 0f, 0f, now};
				MM_SPRING.put(state.id, s);
			}
			float dt = (float) ((now - (long) s[6]) / 1.0e9);
			if (dt > 0.0005f) {
				dt = Math.min(dt, 0.05f);
				s[6] = now;
				float[] target = {t0, t1, t2};
				int steps = 3;
				float h = dt / steps;
				for (int n = 0; n < steps; n++) {
					for (int i = 0; i < 3; i++) {
						float acc = (target[i] - s[i]) * 90.0f - s[3 + i] * 9.0f;
						s[3 + i] += acc * h;
						s[i] += s[3 + i] * h;
					}
				}
			}
			for (int i = 0; i < 3; i++) {
				if (Float.isNaN(s[i]) || Math.abs(s[i]) > 400f) {
					s[i] = target(i, t0, t1, t2);
					s[3 + i] = 0f;
				}
			}
			state.field_53536 = s[0];
			state.field_53537 = s[1];
			state.field_53538 = s[2];
		} catch (Throwable ignored) {
		}
		return state;
	}

	private static float target(int i, float a, float b, float c) {
		return i == 0 ? a : i == 1 ? b : c;
	}
}
