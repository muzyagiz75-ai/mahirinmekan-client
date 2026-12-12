package com.example.utilclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class UtilClient implements ClientModInitializer {
	public static final String MOD_ID = "utilclient";

	public static KeyBinding menuKey;
	public static KeyBinding hudKey;
	public static KeyBinding zoomKey;
	public static KeyBinding brightKey;
	public static KeyBinding boostKey;
	public static KeyBinding freelookKey;
	public static KeyBinding behindKey;
	public static final KeyBinding[] bindKeys = new KeyBinding[4];

	private static boolean zoomToggled;
	private static boolean fullbrightApplied;
	private static boolean sprintApplied;
	private static boolean sneakOn;
	private static boolean sneakApplied;
	private static int saveCooldown;

	@Override
	public void onInitializeClient() {
		Config.load();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
		menuKey = register("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
		hudKey = register("hud", GLFW.GLFW_KEY_H, category);
		zoomKey = register("zoom", GLFW.GLFW_KEY_Z, category);
		brightKey = register("fullbright", GLFW.GLFW_KEY_B, category);
		boostKey = register("boost", GLFW.GLFW_KEY_N, category);
		freelookKey = register("freelook", GLFW.GLFW_KEY_V, category);
		behindKey = register("behind", GLFW.GLFW_KEY_UNKNOWN, category);
		for (int i = 0; i < 4; i++) {
			bindKeys[i] = register("bind" + (i + 1), GLFW.GLFW_KEY_UNKNOWN, category);
		}

		Economy.init();
		Cosmetics.init();
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> {
			try {
				ItemTips.add(stack, lines);
			} catch (Throwable ignored) {
			}
		});
		hideVanilla("SCOREBOARD", () -> Config.get().hhEnabled && Config.get().hhScoreboard);
		hideVanilla("BOSS_BAR", () -> Config.get().hhEnabled && Config.get().hhBoss);
		hideVanilla("SUBTITLES", () -> Config.get().hhEnabled && Config.get().hhSubtitles);
		hideVanilla("TITLE_AND_SUBTITLE", () -> Config.get().hhEnabled && Config.get().hhTitle);
		hideVanilla("HELD_ITEM_TOOLTIP", () -> Config.get().hhEnabled && Config.get().hhHeld);
		Smp.init();
		ClientTickEvents.END_CLIENT_TICK.register(UtilClient::tick);
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (screen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>) {
				net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((sc, ctx, mx, my, dt) ->
					Economy.drawNotice(ctx, client));
			}
			if (screen instanceof net.minecraft.client.gui.screen.TitleScreen) {
				net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(
					net.minecraft.client.gui.widget.ButtonWidget.builder(com.example.utilclient.Lang.lit("Mod Yükle"),
						b -> client.setScreen(new ModBrowserScreen(screen))).dimensions(4, h - 34, 90, 20).build());
			}
		});

		// Vanilla crosshair'i özel crosshair ile değiştir (modül kapalıysa vanilla çizilir).
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (context, tickCounter) -> {
			if (Config.get().crossEnabled) {
				Crosshair.render(context, MinecraftClient.getInstance());
			} else {
				original.render(context, tickCounter);
			}
		});

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
			Identifier.of(MOD_ID, "info_hud"),
			(context, tickCounter) -> Hud.render(context, MinecraftClient.getInstance()));

		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			FpsBoost.restore(client);
			PerfModules.restore(client);
			CleanView.restore(client);
			Fullbright.restore(client);
			Config.save();
			Economy.save();
		});
	}

	/** Vanilla HUD öğesini (alan adı VanillaHudElements içinde) koşul doğruysa çizme. Alan yoksa sessizce atlanır. */
	private static void hideVanilla(String field, java.util.function.BooleanSupplier hide) {
		try {
			Identifier id = (Identifier) VanillaHudElements.class.getField(field).get(null);
			HudElementRegistry.replaceElement(id, original -> (context, tickCounter) -> {
				if (!hide.getAsBoolean()) {
					original.render(context, tickCounter);
				}
			});
		} catch (Throwable ignored) {
		}
	}

	private static void weather(MinecraftClient mc) {
		Config c = Config.get();
		if (!c.weatherEnabled || mc.world == null) {
			return;
		}
		try {
			mc.world.setRainGradient(c.weatherMode == 0 ? 0f : 1f);
			mc.world.setThunderGradient(c.weatherMode == 2 ? 1f : 0f);
		} catch (Throwable ignored) {
		}
	}

	private static KeyBinding register(String id, int key, KeyBinding.Category category) {
		return KeyBindingHelper.registerKeyBinding(
			new KeyBinding("key.utilclient." + id, InputUtil.Type.KEYSYM, key, category));
	}

	/** Zoom şu an aktif mi? (tuş basılı veya aç/kapa modu açık) */
	public static boolean zoomActive() {
		Config c = Config.get();
		return c.zoomEnabled && (c.zoomToggle ? zoomToggled : zoomKey.isPressed());
	}

	private static void tick(MinecraftClient mc) {
		Config c = Config.get();

		for (int i = 0; i < 4; i++) {
			while (bindKeys[i].wasPressed()) {
				if (c.bindEnabled && mc.currentScreen == null && mc.player != null && c.bindCmds[i] != null) {
					String cmd = c.bindCmds[i].trim();
					if (!cmd.isEmpty()) {
						try {
							if (cmd.startsWith("/")) {
								mc.player.networkHandler.sendChatCommand(cmd.substring(1));
							} else {
								mc.player.networkHandler.sendChatMessage(cmd);
							}
						} catch (Throwable ignored) {
						}
					}
				}
			}
		}

		while (menuKey.wasPressed()) {
			mc.setScreen(new SettingsScreen());
		}
		while (hudKey.wasPressed()) {
			c.hudEnabled = !c.hudEnabled;
			Config.markDirty();
		}
		while (brightKey.wasPressed()) {
			c.fullbright = !c.fullbright;
			Config.markDirty();
		}
		while (boostKey.wasPressed()) {
			FpsBoost.set(mc, !c.boostEnabled);
		}
		while (zoomKey.wasPressed()) {
			if (c.zoomToggle) {
				zoomToggled = !zoomToggled;
			}
		}
		if (!c.zoomToggle) {
			zoomToggled = false;
		}

		Freelook.tick(mc);
		BehindYou.tick(mc);
		Fullbright.tick(mc);
		FpsBoost.ensureApplied(mc);
		ArmorAlert.tick(mc);
		PerfModules.tick(mc);
		CleanView.tick(mc);
		TimeChanger.tick(mc);
		Economy.tick(mc);
		Smp.tick(mc);
		SmpExtras.tick(mc);
		SyncService.tick(mc);
		Culling.tick(mc);
		weather(mc);

		if (mc.player != null) {
			// Fullbright: sadece istemci tarafında gece görüşü efekti
			if (c.fullbright && c.fbNightVision) {
				mc.player.addStatusEffect(
					new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false));
				fullbrightApplied = true;
			} else if (fullbrightApplied) {
				mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
				fullbrightApplied = false;
			}

			// Toggle Sneak: tuşa her basış eğilmeyi açıp kapatır
			if (c.sneakToggle && mc.currentScreen == null) {
				while (mc.options.sneakKey.wasPressed()) {
					sneakOn = !sneakOn;
				}
				mc.options.sneakKey.setPressed(sneakOn);
				sneakApplied = true;
			} else if (sneakApplied) {
				mc.options.sneakKey.setPressed(false);
				sneakOn = false;
				sneakApplied = false;
			}

			// Otomatik koşu: ileri tuşu basılıyken koşu tuşunu basılı tut
			if (c.autoSprint) {
				mc.options.sprintKey.setPressed(mc.options.forwardKey.isPressed() && !mc.options.sneakKey.isPressed());
				sprintApplied = true;
			} else if (sprintApplied) {
				mc.options.sprintKey.setPressed(false);
				sprintApplied = false;
			}
		}

		// Ayarlar menüsü açıkken diske yazma, kapanınca kaydet
		if (Config.isDirty() && !(mc.currentScreen instanceof SettingsScreen) && ++saveCooldown > 20) {
			Config.save();
			Economy.save();
			saveCooldown = 0;
		}
	}
}
