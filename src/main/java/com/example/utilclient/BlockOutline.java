package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;

/** Blok çerçevesi rengi/kalınlığı. VertexRenderingMixin tarafından çağrılır. */
public final class BlockOutline {
	private BlockOutline() {
	}

	private static boolean lookingAtBlock() {
		HitResult hit = MinecraftClient.getInstance().crosshairTarget;
		return hit != null && hit.getType() == HitResult.Type.BLOCK;
	}

	public static int color(int vanilla) {
		Config c = Config.get();
		if (!c.outlineEnabled || !lookingAtBlock()) {
			return vanilla;
		}
		int base = ((int) c.outlineR << 16) | ((int) c.outlineG << 8) | (int) c.outlineB;
		double phase = (System.currentTimeMillis() % 100000L) / 1000.0 * c.outlineSpeed;
		int rgb;
		if (c.outlineRainbow) {
			rgb = hsvToRgb((float) ((phase / 4.0) % 1.0));
		} else if (c.outlineFade) {
			int other = ((int) c.outline2R << 16) | ((int) c.outline2G << 8) | (int) c.outline2B;
			rgb = mix(base, other, 0.5 - 0.5 * Math.cos(phase * Math.PI / 1.5));
		} else {
			rgb = base;
		}
		double alpha = c.outlineAlpha / 100.0;
		if (c.outlinePulse) {
			alpha *= 0.55 + 0.45 * (0.5 + 0.5 * Math.sin(phase * Math.PI * 1.2));
		}
		int a = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha)) * 255.0);
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	/** Baktığın bloğun içini saydam doldurur (çerçeve çizilirken çağrılır; hata olursa sessizce atlar). */
	private static boolean fillFailed;

	public static void drawFill(MatrixStack matrices, double cx, double cy, double cz) {
		try {
			Config c = Config.get();
			if (fillFailed || !c.outlineEnabled || c.outlineFill < 1.0) {
				return;
			}
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.world == null || !(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
				return;
			}
			BlockPos pos = hit.getBlockPos();
			Box b = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos).getBoundingBox();
			int argb = color(0);
			int rgb = argb & 0xFFFFFF;
			int outA = (argb >>> 24) & 255;
			int a = (int) Math.round(c.outlineFill / 100.0 * 255.0 * (outA / 255.0));
			if (a < 2) {
				return;
			}
			float e = 0.002f;
			float x0 = (float) (pos.getX() + b.minX - cx) - e;
			float y0 = (float) (pos.getY() + b.minY - cy) - e;
			float z0 = (float) (pos.getZ() + b.minZ - cz) - e;
			float x1 = (float) (pos.getX() + b.maxX - cx) + e;
			float y1 = (float) (pos.getY() + b.maxY - cy) + e;
			float z1 = (float) (pos.getZ() + b.maxZ - cz) + e;
			int r = (rgb >> 16) & 255;
			int g = (rgb >> 8) & 255;
			int bl = rgb & 255;
			Matrix4f m = matrices.peek().getPositionMatrix();
			RenderLayer layer = RenderLayers.debugQuads();
			// Kendi tamponumuz: oyunun ortak tamponlarına dokunmaz (çökme riskini azaltır).
			try (net.minecraft.client.util.BufferAllocator alloc = new net.minecraft.client.util.BufferAllocator(4096)) {
				net.minecraft.client.render.BufferBuilder vc =
					new net.minecraft.client.render.BufferBuilder(alloc, layer.getDrawMode(), layer.getVertexFormat());
				quad(vc, m, r, g, bl, a, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
				quad(vc, m, r, g, bl, a, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
				quad(vc, m, r, g, bl, a, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
				quad(vc, m, r, g, bl, a, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
				quad(vc, m, r, g, bl, a, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
				quad(vc, m, r, g, bl, a, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
				layer.draw(vc.end());
			}
		} catch (Throwable t) {
			fillFailed = true;
		}
	}

	/** Dörtgeni iki yönde de yazar (arka yüz çizimi kapalı olsa da görünsün). */
	private static void quad(VertexConsumer vc, Matrix4f m, int r, int g, int b, int a,
							 float ax, float ay, float az, float bx, float by, float bz,
							 float cx, float cy, float cz, float dx, float dy, float dz) {
		vc.vertex(m, ax, ay, az).color(r, g, b, a);
		vc.vertex(m, bx, by, bz).color(r, g, b, a);
		vc.vertex(m, cx, cy, cz).color(r, g, b, a);
		vc.vertex(m, dx, dy, dz).color(r, g, b, a);
		vc.vertex(m, dx, dy, dz).color(r, g, b, a);
		vc.vertex(m, cx, cy, cz).color(r, g, b, a);
		vc.vertex(m, bx, by, bz).color(r, g, b, a);
		vc.vertex(m, ax, ay, az).color(r, g, b, a);
	}

	public static float width(float vanilla) {
		Config c = Config.get();
		if (!c.outlineEnabled || !lookingAtBlock()) {
			return vanilla;
		}
		return (float) c.outlineWidth;
	}

	private static int mix(int a, int b, double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		int r = (int) Math.round(((a >> 16) & 255) * (1.0 - t) + ((b >> 16) & 255) * t);
		int g = (int) Math.round(((a >> 8) & 255) * (1.0 - t) + ((b >> 8) & 255) * t);
		int bl = (int) Math.round((a & 255) * (1.0 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	private static int hsvToRgb(float h) {
		float s = 0.75f;
		float v = 1.0f;
		float x = h * 6.0f;
		int i = (int) Math.floor(x);
		float f = x - i;
		float p = v * (1 - s);
		float q = v * (1 - s * f);
		float t = v * (1 - s * (1 - f));
		float r;
		float g;
		float b;
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
	}
}
