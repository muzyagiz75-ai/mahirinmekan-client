package com.example.utilclient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Taşınabilir HUD öğelerinin listesi (HUD düzenleyici için): konum ayarı, varsayılan konum ve son çizilen boyut. */
public final class HudLayout {
	public static final class Element {
		public final String id;
		public final String label;
		public final int defW;
		public final int defH;
		public final double defX;
		public final double defY;
		final DoubleSupplier getX;
		final DoubleConsumer setX;
		final DoubleSupplier getY;
		final DoubleConsumer setY;
		final BooleanSupplier enabled;

		Element(String id, String label, int defW, int defH, double defX, double defY,
				DoubleSupplier getX, DoubleConsumer setX, DoubleSupplier getY, DoubleConsumer setY,
				BooleanSupplier enabled) {
			this.id = id;
			this.label = label;
			this.defW = defW;
			this.defH = defH;
			this.defX = defX;
			this.defY = defY;
			this.getX = getX;
			this.setX = setX;
			this.getY = getY;
			this.setY = setY;
			this.enabled = enabled;
		}

		public double x() {
			return getX.getAsDouble();
		}

		public double y() {
			return getY.getAsDouble();
		}

		public void set(double x, double y) {
			setX.accept(x);
			setY.accept(y);
			Config.markDirty();
		}

		public boolean isEnabled() {
			return enabled.getAsBoolean();
		}

		public int w() {
			int[] s = SIZES.get(id);
			return (int) Math.round((s == null ? defW : s[0]) * Config.get().scaleOf(group(id)));
		}

		public int h() {
			int[] s = SIZES.get(id);
			return (int) Math.round((s == null ? defH : s[1]) * Config.get().scaleOf(group(id)));
		}
	}

	/** Öğenin boyut/saydamlık grubu: aynı gruptaki öğeler birlikte ölçeklenir. */
	public static String group(String id) {
		return switch (id) {
			case "items", "combo", "effects" -> "pvp";
			case "points", "nether" -> "smp";
			default -> id;
		};
	}

	public static String groupLabel(String id) {
		return switch (group(id)) {
			case "pvp" -> "PvP (tümü)";
			case "smp" -> "SMP (tümü)";
			default -> id;
		};
	}

	public static void adjustScale(String id, double delta) {
		Config c = Config.get();
		c.setScale(group(id), c.scaleOf(group(id)) + delta);
	}

	public static void adjustOpacity(String id, double delta) {
		Config c = Config.get();
		c.setOpacity(group(id), c.opacityOf(group(id)) + delta);
	}

	public static void resetStyle() {
		Config c = Config.get();
		c.hudScale.clear();
		c.hudOpacity.clear();
		Config.markDirty();
	}

	private static final Map<String, int[]> SIZES = new HashMap<>();

	private HudLayout() {
	}

	/** HUD çizilirken çağrılır: öğenin gerçek boyutunu kaydeder. */
	public static void seen(String id, int w, int h) {
		SIZES.put(id, new int[]{w, h});
	}

	public static List<Element> all() {
		Config c = Config.get();
		List<Element> l = new ArrayList<>();
		l.add(new Element("info", "Bilgi HUD", 100, 34, 1, 1,
			() -> c.hudX, v -> c.hudX = v, () -> c.hudY, v -> c.hudY = v, () -> c.hudEnabled));
		l.add(new Element("cps", "CPS", 70, 20, 1, 22,
			() -> c.cpsX, v -> c.cpsX = v, () -> c.cpsY, v -> c.cpsY = v, () -> c.cpsEnabled));
		l.add(new Element("reach", "Reach", 60, 20, 1, 30,
			() -> c.reachX, v -> c.reachX = v, () -> c.reachY, v -> c.reachY = v, () -> c.reachEnabled));
		l.add(new Element("mouse", "Mousestrokes", 40, 40, 1, 40,
			() -> c.mouseX, v -> c.mouseX = v, () -> c.mouseY, v -> c.mouseY = v, () -> c.mouseEnabled));
		l.add(new Element("keys", "Keystrokes", 72, 70, 1, 60,
			() -> c.keysX, v -> c.keysX = v, () -> c.keysY, v -> c.keysY = v, () -> c.keysEnabled));
		l.add(new Element("armor", "Zırh", 40, 90, 99, 45,
			() -> c.armorX, v -> c.armorX = v, () -> c.armorY, v -> c.armorY = v, () -> c.armorEnabled));
		l.add(new Element("items", "PvP Eşyalar", 70, 40, 99, 5,
			() -> c.pvpX, v -> c.pvpX = v, () -> c.pvpY, v -> c.pvpY = v, () -> c.pvpEnabled && c.pvpItems));
		l.add(new Element("combo", "Combo", 54, 38, 50, 36,
			() -> c.pvpComboX, v -> c.pvpComboX = v, () -> c.pvpComboY, v -> c.pvpComboY = v,
			() -> c.pvpEnabled && c.pvpCombo));
		l.add(new Element("effects", "Efektler", 80, 50, 99, 72,
			() -> c.pvpEffX, v -> c.pvpEffX = v, () -> c.pvpEffY, v -> c.pvpEffY = v,
			() -> c.pvpEnabled && c.pvpEffects));
		l.add(new Element("voice", "Voice Chat", 60, 20, 50, 2,
			() -> c.voiceX, v -> c.voiceX = v, () -> c.voiceY, v -> c.voiceY = v, () -> c.voiceEnabled));
		l.add(new Element("points", "Konum Noktaları", 90, 40, 1, 40,
			() -> c.smpPointsX, v -> c.smpPointsX = v, () -> c.smpPointsY, v -> c.smpPointsY = v,
			() -> c.smpPointsEnabled && c.smpPointsHud));
		l.add(new Element("nether", "Nether Koordinatı", 90, 14, 1, 32,
			() -> c.smpNetherX, v -> c.smpNetherX = v, () -> c.smpNetherY, v -> c.smpNetherY = v,
			() -> c.smpNether));
		for (MiniHud.Def d : MiniHud.DEFS) {
			final String id = d.id();
			l.add(new Element(d.gid(), d.label(), 80, 14, MiniHud.defX(id), MiniHud.defY(id),
				() -> MiniHud.x(id), v -> MiniHud.setX(id, v), () -> MiniHud.y(id), v -> MiniHud.setY(id, v),
				() -> MiniHud.on(id)));
		}
		return l;
	}
}
