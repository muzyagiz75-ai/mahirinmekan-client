package com.example.utilclient;

import net.minecraft.client.resource.language.I18n;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Basit çeviri: oyun dili İngilizce ise Türkçe arayüz yazıları İngilizceye çevrilir (aksi halde olduğu gibi kalır). */
public final class Lang {
	private static final Map<String, String> EN = new HashMap<>();
	private static final List<String[]> SUB = new ArrayList<>();
	private static boolean loaded;
	private static boolean english;
	private static long checked;

	private Lang() {
	}

	private static void load() {
		loaded = true;
		try (InputStream in = Lang.class.getResourceAsStream("/assets/" + UtilClient.MOD_ID + "/lang_en_dict.txt")) {
			if (in == null) {
				return;
			}
			BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while ((line = r.readLine()) != null) {
				int t = line.indexOf('\t');
				if (t <= 0) {
					continue;
				}
				String k = line.substring(0, t).replace("\\\\", "\\");
				String v = line.substring(t + 1);
				EN.put(k, v);
				if (k.length() >= 4 && (k.endsWith(": ") || k.startsWith(" ") || k.endsWith(" "))) {
					SUB.add(new String[]{k, v});
				}
			}
			SUB.sort((a, b) -> b[0].length() - a[0].length());
		} catch (Throwable ignored) {
		}
	}

	/** Oyun dili İngilizce mi? (yarım saniyede bir kontrol edilir) */
	public static boolean isEnglish() {
		long now = System.currentTimeMillis();
		if (now - checked > 500L) {
			checked = now;
			try {
				String code = I18n.translate("language.code");
				english = code != null && code.toLowerCase(java.util.Locale.ROOT).startsWith("en");
			} catch (Throwable t) {
				english = false;
			}
		}
		return english;
	}

	/** Metni çevirir; İngilizce değilse veya karşılık yoksa aynen döner. */
	public static String t(String s) {
		if (s == null || s.isEmpty() || !isEnglish()) {
			return s;
		}
		if (!loaded) {
			load();
		}
		String v = EN.get(s);
		if (v != null) {
			return v;
		}
		String out = s;
		for (String[] p : SUB) {
			if (out.contains(p[0])) {
				out = out.replace(p[0], p[1]);
			}
		}
		if (out.contains("AÇIK") || out.contains("KAPALI")) {
			out = out.replace("AÇIK", "ON").replace("KAPALI", "OFF");
		}
		return out;
	}

	public static MutableText lit(String s) {
		return Text.literal(t(s));
	}
}
