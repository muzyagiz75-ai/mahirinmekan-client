package com.example.utilclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Sohbet geliştirme: mesajlara saat ekler, adın geçen mesajları işaretler (sadece senin ekranında). */
public final class ChatTweaks {
	private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm");

	private ChatTweaks() {
	}

	/** orig: orijinal mesaj (ad değişmeden), cur: Nick Hider sonrası mesaj. */
	public static Text apply(Text orig, Text cur) {
		try {
			Config c = Config.get();
			if (!c.chatEnabled || cur == null) {
				return cur;
			}
			String s = cur.getString();
			if (s.startsWith("\u2605 ") || s.matches("^\\[\\d\\d:\\d\\d\\] .*")) {
				return cur; // addMessage zincirinde ikinci kez gelirse tekrar ekleme
			}
			MutableText out = Text.empty();
			if (c.chatTime) {
				out.append(Text.literal("[" + LocalTime.now().format(FMT) + "] ").formatted(Formatting.GRAY));
			}
			if (c.chatMention && orig != null) {
				String name = MinecraftClient.getInstance().getSession().getUsername();
				String o = orig.getString();
				if (name != null && !name.isEmpty() && o.contains(name) && !o.contains("<" + name + ">")) {
					out.append(Text.literal("\u2605 ").formatted(Formatting.GOLD));
				}
			}
			if (out.getSiblings().isEmpty()) {
				return cur;
			}
			out.append(cur);
			return out;
		} catch (Throwable e) {
			return cur;
		}
	}
}
