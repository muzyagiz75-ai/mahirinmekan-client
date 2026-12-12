package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PvP göstergeleri: Combo, hedef bilgisi (isim + can), efektler ve eşya sayacı.
 * Hud.render() her karede sample() ve render() çağırır.
 */
public final class Pvp {
	private static int combo;
	private static long lastHitMs;
	private static long lastAttackMs;
	private static boolean lastAttack;
	private static int prevTargetHurt;
	private static int prevSelfHurt;
	/** Son vurmayı denediğimiz hedef (combo takibi için). */
	private static LivingEntity attacked;
	/** Hedef panelinde gösterilen varlık. */
	private static LivingEntity target;
	private static LivingEntity shownTarget;
	private static long targetSeenMs;

	private static double stackA;
	private static double comboA;
	private static double comboPop;
	private static double effA;
	private static int lastCombo;
	private static int shownCombo;
	private static final java.util.Map<String, Integer> maxDur = new java.util.HashMap<>();
	private static double targetA;
	private static double barShown = -1.0;
	private static long lastNanos;
	private static double dt = 16.0;

	private Pvp() {
	}

	private static void reset() {
		combo = 0;
		attacked = null;
		target = null;
		shownTarget = null;
		lastAttack = false;
	}

	private static double smooth(double cur, double to, double tauMs) {
		return cur + (to - cur) * (1.0 - Math.exp(-dt / tauMs));
	}

	/** Son isabetin mesafesi (göz -> hedef kutusunun en yakın noktası) ve zamanı. */
	public static double lastReach = -1;
	public static long lastReachMs;

	private static void noteReach(MinecraftClient mc, LivingEntity e) {
		try {
			var eye = mc.player.getEyePos();
			var b = e.getBoundingBox();
			double dx = Math.max(Math.max(b.minX - eye.x, 0.0), eye.x - b.maxX);
			double dy = Math.max(Math.max(b.minY - eye.y, 0.0), eye.y - b.maxY);
			double dz = Math.max(Math.max(b.minZ - eye.z, 0.0), eye.z - b.maxZ);
			lastReach = Math.sqrt(dx * dx + dy * dy + dz * dz);
			lastReachMs = System.currentTimeMillis();
		} catch (Throwable ignored) {
		}
	}

	// ---------------------------------------------------------------- takip (her kare)

	public static void sample(MinecraftClient mc) {
		if (mc.player == null || mc.world == null) {
			reset();
			return;
		}
		long ms = System.currentTimeMillis();
		boolean attack = mc.currentScreen == null && mc.options.attackKey.isPressed();

		LivingEntity looked = null;
		if (mc.crosshairTarget instanceof EntityHitResult ehr
			&& ehr.getEntity() instanceof LivingEntity le && le.isAlive()) {
			looked = le;
		}

		if (looked != null) {
			target = looked;
			targetSeenMs = ms;
		}
		if (attack && !lastAttack && looked instanceof PlayerEntity) {
			attacked = looked;
			lastAttackMs = ms;
			prevTargetHurt = looked.hurtTime;
		}
		lastAttack = attack;

		// Combo: vurduğumuz hedefin "hurtTime" değeri yükselince isabet say.
		if (attacked != null) {
			if (!attacked.isAlive()) {
				attacked = null;
			} else {
				int ht = attacked.hurtTime;
				if (ht > prevTargetHurt && ms - lastAttackMs < 700L) {
					combo++;
					lastHitMs = ms;
					noteReach(mc, attacked);
				}
				prevTargetHurt = ht;
			}
		}
		// Biz vurulursak combo biter; 2,5 sn isabet yoksa da biter.
		int self = mc.player.hurtTime;
		if (self > prevSelfHurt) {
			combo = 0;
		}
		prevSelfHurt = self;
		if (combo > 0 && ms - lastHitMs > 2500L) {
			combo = 0;
		}
	}

	// ---------------------------------------------------------------- çizim

	public static void render(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
							  boolean show, int sw, int sh) {
		long now = System.nanoTime();
		dt = lastNanos == 0 ? 16.0 : Math.min(100.0, (now - lastNanos) / 1_000_000.0);
		lastNanos = now;
		if (mc.player == null) {
			return;
		}

		combo(ctx, tr, c, show, sw, sh);
		effects(ctx, mc, tr, c, show, sw, sh);
		stack(ctx, mc, tr, c, show, sw, sh);
		targetPanel(ctx, tr, c, show, sw, sh);
	}

	// ---- Combo: kendi paneli, büyük sayı, vuruşta "pop" animasyonu, süre çubuğu

	private static void combo(DrawContext ctx, TextRenderer tr, Config c, boolean show, int sw, int sh) {
		if (combo != lastCombo) {
			if (combo > lastCombo) {
				comboPop = 1.0;
			}
			lastCombo = combo;
			if (combo > 0) {
				shownCombo = combo;
			}
		}
		comboPop = smooth(comboPop, 0.0, 140.0);
		boolean has = c.pvpEnabled && c.pvpCombo && show && combo > 0;
		comboA = smooth(comboA, has ? 1.0 : 0.0, 90.0);
		if (comboA < 0.05) {
			return;
		}

		String num = "x" + shownCombo;
		String label = "COMBO";
		int w = Math.max(54, (int) Math.round(tr.getWidth(num) * 1.8) + 18);
		int h = 38;
		HudLayout.seen("combo", w, h);
		int x = Hud.place(c.pvpComboX, sw, w);
		int y = Hud.place(c.pvpComboY, sh, h) + (int) Math.round((1.0 - comboA) * 8.0);

		Hud.panel(ctx, x, y, w, h, comboA, true);
		ctx.drawTextWithShadow(tr, label, x + (w - tr.getWidth(label)) / 2, y + 4, Hud.argb(0xB4B4C4, comboA));

		int col = shownCombo >= 10 ? 0xFF5555 : (shownCombo >= 5 ? Hud.ACCENT : 0xFFFFFF);
		float scale = (float) (1.8 + 0.7 * comboPop);
		var mat = ctx.getMatrices();
		mat.pushMatrix();
		mat.translate(x + w / 2.0f, y + 21.0f);
		mat.scale(scale, scale);
		ctx.drawTextWithShadow(tr, num, -tr.getWidth(num) / 2, -4, Hud.argb(col, comboA));
		mat.popMatrix();

		// Combo bitmeye kalan süre
		double left = 1.0 - Math.min(1.0, (System.currentTimeMillis() - lastHitMs) / 2500.0);
		int bw = (int) Math.round((w - 8) * left);
		ctx.fill(x + 4, y + h - 4, x + w - 4, y + h - 2, Hud.argb(0x000000, 0.45 * comboA));
		if (bw > 0 && combo > 0) {
			ctx.fill(x + 4, y + h - 4, x + 4 + bw, y + h - 2, Hud.argb(col, comboA));
		}
	}

	// ---- Efektler ("Status Effect" modu tarzı): oyunun efekt ikonu, isim + seviye, kalan süre, süre çubuğu

	private static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 1 && n <= 10 ? r[n] : String.valueOf(n);
	}

	private static void effects(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
								boolean show, int sw, int sh) {
		List<StatusEffectInstance> list = new ArrayList<>();
		if (c.pvpEffects) {
			for (StatusEffectInstance e : mc.player.getStatusEffects()) {
				if (list.size() >= 8) {
					break;
				}
				list.add(e);
			}
		}

		List<String> names = new ArrayList<>();
		List<String> times = new ArrayList<>();
		List<Identifier> icons = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		List<Double> fracs = new ArrayList<>();
		List<Boolean> low = new ArrayList<>();
		java.util.Set<String> present = new java.util.HashSet<>();
		for (StatusEffectInstance e : list) {
			String base = e.getEffectType().value().getName().getString();
			String name = e.getAmplifier() > 0 ? base + " " + roman(e.getAmplifier() + 1) : base;
			int d = e.getDuration();
			present.add(base);
			int max = Math.max(d, maxDur.getOrDefault(base, 0));
			maxDur.put(base, max);
			names.add(name);
			times.add(d < 0 ? "--" : String.format(Locale.ROOT, "%d:%02d", d / 1200, (d / 20) % 60));
			Identifier icon = null;
			var key = e.getEffectType().getKey();
			if (key.isPresent()) {
				Identifier id = key.get().getValue();
				icon = Identifier.of(id.getNamespace(), "mob_effect/" + id.getPath());
			}
			icons.add(icon);
			colors.add(e.getEffectType().value().getColor() & 0xFFFFFF);
			fracs.add(d < 0 || max <= 0 ? 1.0 : Math.max(0.0, Math.min(1.0, (double) d / max)));
			low.add(d >= 0 && d < 200);
		}
		maxDur.keySet().retainAll(present);

		effA = smooth(effA, c.pvpEnabled && c.pvpEffects && show && !names.isEmpty() ? 1.0 : 0.0, 90.0);
		if (effA < 0.05 || names.isEmpty()) {
			return;
		}

		int pad = 4;
		int rowH = 21;
		int iconS = 18;
		int tw = 0;
		for (int i = 0; i < names.size(); i++) {
			int t = c.pvpEffNames ? Math.max(tr.getWidth(names.get(i)), tr.getWidth(times.get(i)))
				: tr.getWidth(times.get(i));
			tw = Math.max(tw, t);
		}
		int w = pad * 2 + iconS + 5 + tw + 2;
		int h = names.size() * rowH + pad * 2 - 3;
		HudLayout.seen("effects", w, h);
		int x = Hud.place(c.pvpEffX, sw, w) + (int) Math.round((1.0 - effA) * 14.0);
		int y = Hud.place(c.pvpEffY, sh, h);

		Hud.panel(ctx, x, y, w, h, effA, true);
		boolean blink = (System.currentTimeMillis() / 350L) % 2L == 0L;
		for (int i = 0; i < names.size(); i++) {
			int ry = y + pad + i * rowH;
			int ix = x + pad;
			int col = colors.get(i);

			if (icons.get(i) != null) {
				ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, icons.get(i), ix, ry, iconS, iconS,
					Hud.argb(0xFFFFFF, effA));
			} else {
				ctx.fill(ix + 3, ry + 3, ix + iconS - 3, ry + iconS - 3, Hud.argb(col, effA));
			}

			int tx = ix + iconS + 5;
			int tcol = low.get(i) && blink ? 0xFF5555 : 0xD0D0DC;
			if (c.pvpEffNames) {
				ctx.drawTextWithShadow(tr, names.get(i), tx, ry + 1, Hud.argb(0xFFFFFF, effA));
				ctx.drawTextWithShadow(tr, times.get(i), tx, ry + 11, Hud.argb(tcol, effA));
			} else {
				ctx.drawTextWithShadow(tr, times.get(i), tx, ry + 5, Hud.argb(tcol, effA));
			}
		}
	}

	// ---- Eşya sayacı (totem, elma, inci, iksir, kristal)

	private static void stack(DrawContext ctx, MinecraftClient mc, TextRenderer tr, Config c,
							  boolean show, int sw, int sh) {
		List<String> lines = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();

		if (c.pvpItems) {
			int totem = 0;
			int apple = 0;
			int pearl = 0;
			int pot = 0;
			int crystal = 0;
			PlayerInventory inv = mc.player.getInventory();
			for (int i = 0; i < inv.size(); i++) {
				ItemStack st = inv.getStack(i);
				if (st.isEmpty()) {
					continue;
				}
				var it = st.getItem();
				if (it == Items.TOTEM_OF_UNDYING) {
					totem += st.getCount();
				} else if (it == Items.GOLDEN_APPLE || it == Items.ENCHANTED_GOLDEN_APPLE) {
					apple += st.getCount();
				} else if (it == Items.ENDER_PEARL) {
					pearl += st.getCount();
				} else if (it == Items.SPLASH_POTION) {
					pot += st.getCount();
				} else if (it == Items.END_CRYSTAL) {
					crystal += st.getCount();
				}
			}
			addCount(lines, colors, "Totem", totem);
			addCount(lines, colors, "Altın elma", apple);
			addCount(lines, colors, "İnci", pearl);
			addCount(lines, colors, "İksir", pot);
			addCount(lines, colors, "Kristal", crystal);
		}

		stackA = smooth(stackA, c.pvpEnabled && show && !lines.isEmpty() ? 1.0 : 0.0, 90.0);
		if (stackA < 0.05 || lines.isEmpty()) {
			return;
		}

		int pad = 4;
		int lh = 10;
		int tw = 0;
		for (String s : lines) {
			tw = Math.max(tw, tr.getWidth(s));
		}
		int w = tw + pad * 2 + 2;
		int h = lines.size() * lh + pad * 2 - 2;
		HudLayout.seen("items", w, h);
		int x = Hud.place(c.pvpX, sw, w) + (int) Math.round((1.0 - stackA) * 14.0);
		int y = Hud.place(c.pvpY, sh, h);

		Hud.panel(ctx, x, y, w, h, stackA, true);
		int ty = y + pad;
		for (int i = 0; i < lines.size(); i++) {
			ctx.drawTextWithShadow(tr, lines.get(i), x + pad + 2, ty, Hud.argb(colors.get(i), stackA));
			ty += lh;
		}
	}

	private static void addCount(List<String> lines, List<Integer> colors, String name, int n) {
		if (n > 0) {
			lines.add(name + ": " + n);
			colors.add(0xFFFFFF);
		}
	}

	private static void targetPanel(DrawContext ctx, TextRenderer tr, Config c, boolean show, int sw, int sh) {
		long ms = System.currentTimeMillis();
		boolean has = c.pvpEnabled && c.pvpTarget && show && target != null && target.isAlive()
			&& ms - targetSeenMs < 3000L;
		targetA = smooth(targetA, has ? 1.0 : 0.0, 100.0);
		if (targetA < 0.05 || target == null) {
			return;
		}

		float hp = target.getHealth();
		float max = Math.max(1.0f, target.getMaxHealth());
		double f = Math.max(0.0, Math.min(1.0, hp / max));
		if (shownTarget != target || barShown < 0) {
			barShown = f;
			shownTarget = target;
		}
		barShown = smooth(barShown, f, 120.0);

		String name = target.getName().getString();
		String hpText = String.format(Locale.ROOT, "%.1f", hp + target.getAbsorptionAmount());
		int w = Math.max(120, tr.getWidth(name) + tr.getWidth(hpText) + 24);
		int h = 28;
		int x = (sw - w) / 2;
		int y = sh / 2 + 24 + (int) Math.round((1.0 - targetA) * 8.0);

		Hud.panel(ctx, x, y, w, h, targetA, true);
		ctx.drawTextWithShadow(tr, name, x + 8, y + 5, Hud.argb(0xFFFFFF, targetA));
		ctx.drawTextWithShadow(tr, hpText, x + w - 6 - tr.getWidth(hpText), y + 5, Hud.argb(0xFFFFFF, targetA));

		int bx = x + 8;
		int by = y + 18;
		int bw = w - 14;
		ctx.fill(bx, by, bx + bw, by + 5, Hud.argb(0x000000, 0.55 * targetA));
		int fill = (int) Math.round(bw * Math.max(0.0, Math.min(1.0, barShown)));
		int col = f > 0.6 ? 0x55FF55 : (f > 0.3 ? 0xFFFF55 : 0xFF5555);
		if (fill > 0) {
			ctx.fill(bx, by, bx + fill, by + 5, Hud.argb(col, targetA));
		}
	}
}
