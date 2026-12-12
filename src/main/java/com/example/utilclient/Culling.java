package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Akıllı Render (occlusion culling): duvarın/zeminin arkasında kalan canlıları çizmez, sadece görüş hattı olanları çizer.
 * Oyuncuların adı vanilla'daki gibi duvar arkasında da görünür kalır (ekrana yansıtılarak çizilir).
 * Kontroller her tick'te sınırlı sayıda canlı için yapılır (FPS'e yük bindirmez); ışın birden çok noktaya atılır, yarı görünenler çizilmeye devam eder.
 */
public final class Culling {
	private static final Set<Integer> HIDDEN = ConcurrentHashMap.newKeySet();
	private static final Map<Integer, Integer> STREAK = new HashMap<>();
	private static int cursor;
	private static final int BUDGET = 14;

	private Culling() {
	}

	/** Render kancası burayı çağırır: bu canlı çizilmesin mi? */
	public static boolean isHidden(int entityId) {
		return !HIDDEN.isEmpty() && HIDDEN.contains(entityId);
	}

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		if (!(c.cullEnabled || FpsBoost.cullActive()) || mc.world == null || mc.player == null || !mc.options.getPerspective().isFirstPerson()) {
			if (!HIDDEN.isEmpty()) {
				HIDDEN.clear();
				STREAK.clear();
			}
			return;
		}
		double range = c.cullEnabled ? c.cullDist : FpsBoost.cullRange();
		Box area = mc.player.getBoundingBox().expand(range);
		List<LivingEntity> list = new ArrayList<>(mc.world.getEntitiesByClass(LivingEntity.class, area, e -> e != mc.player));
		// Artık listede olmayanları temizle
		java.util.Set<Integer> present = new java.util.HashSet<>();
		for (LivingEntity e : list) {
			present.add(e.getId());
		}
		HIDDEN.retainAll(present);
		STREAK.keySet().retainAll(present);
		if (list.isEmpty()) {
			return;
		}
		Vec3d eye = mc.player.getEyePos();
		int n = list.size();
		int checks = Math.min(BUDGET, n);
		for (int k = 0; k < checks; k++) {
			cursor = (cursor + 1) % n;
			LivingEntity e = list.get(cursor);
			evaluate(mc, e, eye);
		}
	}

	private static void evaluate(MinecraftClient mc, LivingEntity e, Vec3d eye) {
		int id = e.getId();
		Box b = e.getBoundingBox();
		boolean exempt = e.squaredDistanceTo(mc.player) < 25.0 || e.isGlowing() || e.hasVehicle() || e.hasPassengers()
			|| b.getLengthX() > 3.5 || b.getLengthY() > 5.0 || e.isSpectator();
		if (exempt) {
			HIDDEN.remove(id);
			STREAK.remove(id);
			return;
		}
		double cx = (b.minX + b.maxX) / 2.0;
		double cz = (b.minZ + b.maxZ) / 2.0;
		double cy = (b.minY + b.maxY) / 2.0;
		double hx = b.getLengthX() * 0.4;
		double hz = b.getLengthZ() * 0.4;
		Vec3d[] pts = {
			new Vec3d(cx, cy, cz),
			new Vec3d(cx, b.maxY - 0.1, cz),
			new Vec3d(cx, b.minY + 0.1, cz),
			new Vec3d(cx + hx, cy, cz + hz),
			new Vec3d(cx - hx, cy, cz - hz),
			new Vec3d(cx + hx, cy, cz - hz),
			new Vec3d(cx - hx, cy, cz + hz)
		};
		boolean visible = false;
		for (Vec3d p : pts) {
			RaycastContext ctx = new RaycastContext(eye, p, RaycastContext.ShapeType.VISUAL,
				RaycastContext.FluidHandling.NONE, mc.player);
			if (mc.world.raycast(ctx).getType() == HitResult.Type.MISS) {
				visible = true;
				break;
			}
		}
		if (visible) {
			HIDDEN.remove(id);
			STREAK.remove(id);
		} else {
			int s = STREAK.merge(id, 1, Integer::sum);
			if (s >= 2) {
				HIDDEN.add(id);
			}
		}
	}

	/** Gizlenen oyuncuların adını duvar arkasında ekrana yansıtarak çizer (vanilla'da da adlar duvardan görünür). */
	public static void drawNames(DrawContext ctx, MinecraftClient mc) {
		Config c = Config.get();
		if (!(c.cullEnabled || FpsBoost.cullActive()) || (c.cullEnabled && !c.cullNames) || HIDDEN.isEmpty() || mc.world == null || mc.player == null
			|| !mc.options.getPerspective().isFirstPerson()) {
			return;
		}
		int sw = mc.getWindow().getScaledWidth();
		int sh = mc.getWindow().getScaledHeight();
		double yaw = Math.toRadians(mc.player.getYaw());
		double pitch = Math.toRadians(mc.player.getPitch());
		double cp = Math.cos(pitch);
		double[] f = {-Math.sin(yaw) * cp, -Math.sin(pitch), Math.cos(yaw) * cp};
		double[] r = {-Math.cos(yaw), 0, -Math.sin(yaw)};
		double[] u = {r[1] * f[2] - r[2] * f[1], r[2] * f[0] - r[0] * f[2], r[0] * f[1] - r[1] * f[0]};
		double fov = Math.toRadians(mc.options.getFov().getValue());
		double th = Math.tan(fov / 2.0);
		double aspect = sw / (double) sh;
		Vec3d eye = mc.player.getEyePos();
		TextRenderer tr = mc.textRenderer;
		int drawn = 0;
		for (int id : HIDDEN) {
			Entity e = mc.world.getEntityById(id);
			if (!(e instanceof PlayerEntity p) || p.isSneaking() || p.isInvisible() || drawn >= 24) {
				continue;
			}
			Vec3d t = new Vec3d(p.getX(), p.getY() + p.getHeight() + 0.5, p.getZ());
			double dx = t.x - eye.x;
			double dy = t.y - eye.y;
			double dz = t.z - eye.z;
			double depth = dx * f[0] + dy * f[1] + dz * f[2];
			if (depth < 0.3) {
				continue;
			}
			double nx = (dx * r[0] + dy * r[1] + dz * r[2]) / depth / (th * aspect);
			double ny = (dx * u[0] + dy * u[1] + dz * u[2]) / depth / th;
			if (Math.abs(nx) > 1.05 || Math.abs(ny) > 1.05) {
				continue;
			}
			int px = (int) Math.round(sw / 2.0 * (1.0 + nx));
			int py = (int) Math.round(sh / 2.0 * (1.0 - ny));
			String name = p.getName().getString();
			int w = tr.getWidth(name) + 6;
			Hud.round(ctx, px - w / 2, py - 5, w, 11, 0x66000000, 2);
			ctx.drawTextWithShadow(tr, name, px - w / 2 + 3, py - 3, 0xE0FFFFFF);
			drawn++;
		}
	}
}
