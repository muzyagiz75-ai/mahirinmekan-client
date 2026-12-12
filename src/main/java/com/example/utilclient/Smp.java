package com.example.utilclient;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * SMP araçları: konum noktaları (ölüm noktası dahil), Nether koordinat çevirici,
 * eşya dayanıklılığı ve envanter dolu uyarısı, sohbette adın anılınca uyarı.
 * Noktalar Config.smpPoints içinde "ad|x|y|z|boyut" olarak tutulur (boyut: o/n/e).
 */
public final class Smp {
	private static final String[] DIRS = {"K", "KD", "D", "GD", "G", "GB", "B", "KB"};
	private static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
		EquipmentSlot.FEET, EquipmentSlot.MAINHAND};

	private static boolean wasDead;
	private static boolean invWarned;
	private static int poll;
	private static long lastWarnMs;
	private static long lastMentionMs;
	private static final Set<Integer> durWarned = new HashSet<>();

	private Smp() {
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) {
				mention(message);
			}
		});
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) -> mention(message));
	}

	// ------------------------------------------------------------ yardımcılar

	private static void note(MinecraftClient mc, String msg, boolean sound) {
		if (mc.player == null) {
			return;
		}
		mc.player.sendMessage(Lang.lit(msg), true);
		if (sound) {
			mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
		}
	}

	private static String dim(MinecraftClient mc) {
		if (mc.world == null) {
			return "o";
		}
		if (mc.world.getRegistryKey() == World.NETHER) {
			return "n";
		}
		if (mc.world.getRegistryKey() == World.END) {
			return "e";
		}
		return "o";
	}

	private static String dimName(String d) {
		return switch (d) {
			case "n" -> "Nether";
			case "e" -> "End";
			default -> "Overworld";
		};
	}

	private record Point(String name, int x, int y, int z, String dim) {
		static Point parse(String s) {
			try {
				String[] p = s.split("\\|");
				return new Point(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]),
					p.length > 4 ? p[4] : "o");
			} catch (RuntimeException e) {
				return null;
			}
		}

		String pack() {
			return name.replace("|", "/") + "|" + x + "|" + y + "|" + z + "|" + dim;
		}
	}

	private static List<Point> points() {
		List<Point> l = new ArrayList<>();
		for (String s : Config.get().smpPoints) {
			Point p = Point.parse(s);
			if (p != null) {
				l.add(p);
			}
		}
		return l;
	}

	private static void put(String name, MinecraftClient mc) {
		if (mc.player == null) {
			return;
		}
		Point p = new Point(name, (int) Math.floor(mc.player.getX()), (int) Math.floor(mc.player.getY()),
			(int) Math.floor(mc.player.getZ()), dim(mc));
		List<String> list = Config.get().smpPoints;
		list.removeIf(s -> s.startsWith(name + "|"));
		list.add(p.pack());
		while (list.size() > 24) {
			list.remove(0);
		}
		Config.markDirty();
	}

	// ------------------------------------------------------------ menü düğmeleri

	public static void saveHere() {
		MinecraftClient mc = MinecraftClient.getInstance();
		int n = 1;
		for (Point p : points()) {
			if (p.name().startsWith("Nokta ")) {
				try {
					n = Math.max(n, Integer.parseInt(p.name().substring(6)) + 1);
				} catch (NumberFormatException ignored) {
					// başka isimli nokta
				}
			}
		}
		put("Nokta " + n, mc);
		note(mc, "Konum kaydedildi: Nokta " + n, false);
	}

	public static void deleteLast() {
		List<String> l = Config.get().smpPoints;
		if (!l.isEmpty()) {
			l.remove(l.size() - 1);
			Config.markDirty();
		}
	}

	public static void deleteDeaths() {
		boolean ch = Config.get().smpPoints.removeIf(p -> p.startsWith("Ölüm|"));
		if (ch) {
			Config.markDirty();
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) {
			mc.player.sendMessage(Lang.lit(ch ? "Ölüm noktaları silindi" : "Kayıtlı ölüm noktası yok"), true);
		}
	}

	public static void deleteAll() {
		Config.get().smpPoints.clear();
		Config.markDirty();
	}

	// ------------------------------------------------------------ tick (ölüm, uyarılar)

	public static void tick(MinecraftClient mc) {
		Config c = Config.get();
		if (mc.player == null || mc.world == null) {
			wasDead = false;
			return;
		}
		boolean dead = mc.player.getHealth() <= 0.0f;
		if (dead && !wasDead && c.smpPointsEnabled && c.smpDeath) {
			put("Ölüm", mc);
		}
		wasDead = dead;
		if (dead || ++poll < 20) {
			return;
		}
		poll = 0;
		long now = System.currentTimeMillis();

		if (c.smpWarnEnabled) {
			if (c.smpWarnDur) {
				for (int i = 0; i < GEAR.length; i++) {
					ItemStack st = mc.player.getEquippedStack(GEAR[i]);
					if (st.isEmpty() || !st.isDamageable() || st.getMaxDamage() <= 0) {
						durWarned.remove(i);
						continue;
					}
					double left = (st.getMaxDamage() - st.getDamage()) * 100.0 / st.getMaxDamage();
					if (left <= c.smpWarnPct) {
						if (durWarned.add(i) && now - lastWarnMs > 3000L) {
							lastWarnMs = now;
							note(mc, "Dikkat: " + st.getName().getString() + " dayanıklılığı %" + Math.round(left), true);
						}
					} else {
						durWarned.remove(i);
					}
				}
			}
			if (c.smpWarnInv) {
				PlayerInventory inv = mc.player.getInventory();
				boolean full = true;
				for (int i = 0; i < 36 && i < inv.size(); i++) {
					if (inv.getStack(i).isEmpty()) {
						full = false;
						break;
					}
				}
				if (full && !invWarned) {
					invWarned = true;
					note(mc, "Envanterin dolu!", true);
				} else if (!full) {
					invWarned = false;
				}
			}
		}
	}

	// ------------------------------------------------------------ sohbet

	private static void mention(Text message) {
		Config c = Config.get();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!c.smpChatEnabled || mc.player == null || message == null) {
			return;
		}
		String name = mc.player.getName().getString();
		String text = message.getString();
		if (name.isEmpty() || !text.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))) {
			return;
		}
		// Kendi yazdığın mesajı ("<Ben> ..." / "[Rütbe] Ben » ...") sayma
		Pattern self = Pattern.compile("(?i)^\\s*(\\[[^\\]]*\\]\\s*)*[<\\[]?\\s*" + Pattern.quote(name) + "\\s*[>\\]»:]");
		if (self.matcher(text).find()) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now - lastMentionMs < 1500L) {
			return;
		}
		lastMentionMs = now;
		mc.execute(() -> note(mc, "Sohbette adın anıldı!", c.smpChatSound));
	}

	// ------------------------------------------------------------ HUD

	public static void render(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
							  boolean show, int sw, int sh) {
		if (mc.player == null || mc.world == null || !show) {
			return;
		}
		String cur = dim(mc);
		double px = mc.player.getX();
		double pz = mc.player.getZ();

		if (c.smpPointsEnabled && c.smpPointsHud) {
			List<Point> pts = points();
			pts.sort((a, b) -> Double.compare(dist(a, cur, px, pz), dist(b, cur, px, pz)));
			List<String> lines = new ArrayList<>();
			for (Point p : pts) {
				if (lines.size() >= (int) c.smpPointsMax) {
					break;
				}
				if (!p.dim().equals(cur)) {
					lines.add(p.name() + "  (" + dimName(p.dim()) + ")");
					continue;
				}
				double dx = p.x() + 0.5 - px;
				double dz = p.z() + 0.5 - pz;
				double d = Math.sqrt(dx * dx + dz * dz);
				double ang = Math.toDegrees(Math.atan2(dx, -dz));
				int idx = ((int) Math.round(ang / 45.0) % 8 + 8) % 8;
				lines.add(p.name() + "  " + Math.round(d) + "m  " + DIRS[idx]);
			}
			if (!lines.isEmpty()) {
				drawLines(ctx, tr, "points", lines, c.smpPointsX, c.smpPointsY, sw, sh);
			} else {
				HudLayout.seen("points", 80, 14);
			}
		}

		if (c.smpPointsEnabled && c.smpDeathAutoClear && mc.player.getHealth() > 0.0f) {
			for (String ps : new ArrayList<>(c.smpPoints)) {
				Point p = Point.parse(ps);
				if (p != null && p.name().equals("Ölüm") && p.dim().equals(cur)) {
					double dx = p.x() + 0.5 - px, dz = p.z() + 0.5 - pz, dy = p.y() - mc.player.getY();
					if (dx * dx + dz * dz < 9.0 && Math.abs(dy) < 4.0) {
						c.smpPoints.remove(ps);
						Config.markDirty();
					}
				}
			}
		}

		if (c.smpPointsEnabled && c.smpMarkers) {
			try {
				drawMarkers(ctx, mc, tr, c, cur, sw, sh);
			} catch (Throwable ignored) {
			}
		}

		if (c.smpNether && !cur.equals("e")) {
			String line;
			if (cur.equals("o")) {
				line = String.format(Locale.ROOT, "Nether: %d / %d", Math.round(px / 8.0), Math.round(pz / 8.0));
			} else {
				line = String.format(Locale.ROOT, "Overworld: %d / %d", Math.round(px * 8.0), Math.round(pz * 8.0));
			}
			drawLines(ctx, tr, "nether", List.of(line), c.smpNetherX, c.smpNetherY, sw, sh);
		}

	}

	private static double dist(Point p, String cur, double px, double pz) {
		if (!p.dim().equals(cur)) {
			return 1.0E9;
		}
		double dx = p.x() - px;
		double dz = p.z() - pz;
		return dx * dx + dz * dz;
	}

	private static void drawLines(DrawContext ctx, TextRenderer tr, String id, List<String> lines,
								  double xPct, double yPct, int sw, int sh) {
		int pad = 4;
		int tw = 0;
		for (String l : lines) {
			tw = Math.max(tw, tr.getWidth(l));
		}
		int w = tw + pad * 2;
		int h = lines.size() * 10 + pad * 2 - 2;
		HudLayout.seen(id, w, h);
		int x = Hud.place(xPct, sw, w);
		int y = Hud.place(yPct, sh, h);
		Hud.panel(ctx, x, y, w, h, 1.0, Config.get().hudBackground);
		for (int i = 0; i < lines.size(); i++) {
			ctx.drawTextWithShadow(tr, lines.get(i), x + pad, y + pad + i * 10, Hud.argb(0xFFFFFF, 1.0));
		}
	}

	/** Kayıtlı noktaları ekranda işaretler (ölüm noktası kırmızı). Ekran dışındaysa kenarda ok gibi durur. */
	private static void drawMarkers(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c, String cur, int sw, int sh) {
		double ex = mc.player.getX();
		double ey = mc.player.getEyeY();
		double ez = mc.player.getZ();
		double yaw = Math.toRadians(mc.player.getYaw());
		double pit = Math.toRadians(mc.player.getPitch());
		double fx = -Math.sin(yaw) * Math.cos(pit), fy = -Math.sin(pit), fz = Math.cos(yaw) * Math.cos(pit);
		double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
		double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		double vfov = Math.toRadians(Math.max(30, mc.options.getFov().getValue()));
		double tv = Math.tan(vfov / 2.0);
		double th = tv * sw / (double) sh;

		List<Point> pts = points();
		pts.removeIf(p -> !p.dim().equals(cur));
		pts.sort((a, b) -> Double.compare(dist(a, cur, ex, ez), dist(b, cur, ex, ez)));
		int shown = 0;
		for (Point p : pts) {
			if (shown >= (int) c.smpPointsMax) {
				break;
			}
			shown++;
			double dx = p.x() + 0.5 - ex, dy = p.y() + 1.0 - ey, dz = p.z() + 0.5 - ez;
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (dist < 3.0) {
				continue;
			}
			double zf = dx * fx + dy * fy + dz * fz;
			double xr = dx * rx + dy * ry + dz * rz;
			double yu = dx * ux + dy * uy + dz * uz;
			double sx, sy;
			boolean edge = false;
			if (zf > 0.05) {
				sx = sw / 2.0 + (xr / zf) / th * (sw / 2.0);
				sy = sh / 2.0 - (yu / zf) / tv * (sh / 2.0);
			} else {
				double len = Math.max(1.0E-6, Math.hypot(xr, yu));
				sx = sw / 2.0 + xr / len * sw;
				sy = sh / 2.0 - yu / len * sh;
				edge = true;
			}
			double m = 14;
			double cx = Math.max(m, Math.min(sw - m, sx));
			double cy = Math.max(m + 10, Math.min(sh - m - 10, sy));
			if (cx != sx || cy != sy) {
				edge = true;
			}
			boolean death = p.name().equals("Ölüm");
			int col = death ? 0xFF4D4D : 0x4DB8FF;
			int ix = (int) cx, iy = (int) cy;
			Hud.round(ctx, ix - 6, iy - 6, 12, 12, Hud.argb(0x000000, 0.65), 3);
			Hud.round(ctx, ix - 4, iy - 4, 8, 8, Hud.argb(col, edge ? 0.7 : 1.0), 2);
			String label = p.name() + "  " + Math.round(dist) + "m";
			ctx.drawTextWithShadow(tr, label, ix - tr.getWidth(label) / 2, iy - 18, Hud.argb(col, 1.0));
		}
	}
}
