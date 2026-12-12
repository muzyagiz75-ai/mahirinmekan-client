package com.example.utilclient.mixin;

import com.example.utilclient.NickHider;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Nick Hider: sohbete eklenen her satırda oyuncu adını takma adla değiştirir. Hedef bulunamazsa devre dışı. */
@Mixin(targets = "net.minecraft.client.gui.hud.ChatHud")
public abstract class ChatNickMixin {
	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
	private Text mm$nick(Text message) {
		return com.example.utilclient.ChatTweaks.apply(message, NickHider.hide(message));
	}
}
