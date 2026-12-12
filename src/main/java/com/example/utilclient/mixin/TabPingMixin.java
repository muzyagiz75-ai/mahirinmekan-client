package com.example.utilclient.mixin;

import com.example.utilclient.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tab MS: oyuncu listesinde ping çubuğu yerine renkli ms sayısı gösterir. Metot bulunamazsa sessizce atlanır. */
@Mixin(PlayerListHud.class)
public abstract class TabPingMixin {
	@Inject(method = "renderLatencyIcon(Lnet/minecraft/client/gui/DrawContext;IIILnet/minecraft/client/network/PlayerListEntry;)V",
		at = @At("HEAD"), cancellable = true, require = 0)
	private void mm$tabMs(DrawContext ctx, int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
		if (!Config.get().tabMs) {
			return;
		}
		try {
			int ms = entry.getLatency();
			int col = ms <= 0 ? 0xAAAAAA : ms < 80 ? 0x55FF55 : ms < 150 ? 0xFFFF55 : ms < 300 ? 0xFFAA00 : 0xFF5555;
			String s = ms <= 0 ? "-" : String.valueOf(ms);
			var tr = MinecraftClient.getInstance().textRenderer;
			ctx.drawTextWithShadow(tr, s, x + width - tr.getWidth(s) - 1, y, 0xFF000000 | col);
			ci.cancel();
		} catch (Throwable ignored) {
		}
	}
}
