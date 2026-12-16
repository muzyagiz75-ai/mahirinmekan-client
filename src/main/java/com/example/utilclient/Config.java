package com.example.utilclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Tüm modül ayarları. config/mahirinmekan.json dosyasına kaydedilir. */
public class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();
	private static boolean dirty;

	// HUD öğeleri: grup başına boyut (0.5-2.5) ve saydamlık (20-100). Grup yoksa boyut 1, saydamlık 100.
	public java.util.Map<String, Double> hudScale = new java.util.HashMap<>();
	public java.util.Map<String, Double> hudOpacity = new java.util.HashMap<>();

	// Bilgi HUD (konumlar ekranın yüzdesi: 0 = sol/üst, 100 = sağ/alt)
	public boolean hudEnabled = true;
	public boolean hudFps = true;
	public boolean hudCoords = true;
	public boolean hudDirection = true;
	public boolean hudPing = false;
	public boolean hudClock = false;
	public boolean hudSpeed = false;
	public boolean hudMemory = false;
	public boolean hudBackground = true;
	/** HUD paneli/tuş arka planı opaklığı, 0-100 (menüde "şeffaflık" olarak ters gösterilir). */
	public double hudBgAlpha = 45;
	public double hudX = 1;
	public double hudY = 1;

	// Reach Display / Mousestrokes / Toggle Sneak
	public boolean reachEnabled = false;
	public double reachX = 1;
	public double reachY = 30;
	public boolean mouseEnabled = false;
	public double mouseX = 1;
	public double mouseY = 40;
	public boolean sneakToggle = false;
	public boolean nickHide = false;
	public java.util.Map<String, Boolean> miniOn = new java.util.HashMap<>();
	public java.util.Map<String, Double> miniX = new java.util.HashMap<>();
	public java.util.Map<String, Double> miniY = new java.util.HashMap<>();
	public boolean chatEnabled = false;
	public boolean chatTime = true;
	public boolean chatMention = true;
	public boolean weatherEnabled = false;
	public int weatherMode = 0;
	public boolean fovEnabled = false;
	public double fovValue = 90;
	public boolean hhEnabled = false;
	public boolean hhScoreboard = true;
	public boolean hhBoss = false;
	public boolean hhSubtitles = false;
	public boolean hhTitle = false;
	public boolean hhHeld = false;
	public boolean tipsEnabled = false;
	public boolean tipsDurability = true;
	public boolean tipsId = false;
	public boolean tipsShulker = true;
	public boolean damageTintEnabled = false;
	public double damageTintPower = 60;
	public boolean behindEnabled = false;
	public int accentColor = 0xFF8C1A;
	public boolean lowHpEnabled = false;
	public double lowHpHearts = 4;
	public boolean lowHpPulse = true;
	public boolean noFire = false;
	public boolean invSneak = false;
	public boolean shieldRaiseEnabled = false;
	public double shieldRaiseDown = 0;
	public double shieldRaiseUp = 0;
	public boolean sideShieldEnabled = false;
	public double sideShieldDist = -30;
	public boolean tabMs = false;
	public boolean noPumpkin = false;
	public boolean bindEnabled = false;
	public String[] bindCmds = new String[]{"", "", "", ""};
	public int nickAlias = 0;
	// CPS
	public boolean cpsEnabled = true;
	public double cpsX = 1;
	public double cpsY = 22;

	// Keystrokes
	public boolean keysEnabled = true;
	public boolean keysMouse = true;
	public boolean keysCps = true;
	public boolean keysSpace = true;
	public double keysX = 1;
	public double keysY = 60;

	// Zırh durumu
	public boolean armorEnabled = true;
	public boolean armorDurability = true;
	public boolean armorPercent = false;
	public boolean armorMainHand = true;
	public boolean nearEnabled = false;
	public double nearRadius = 30;
	public boolean nearSound = true;
	public boolean afkEnabled = false;
	public double afkSeconds = 30;
	public boolean armorAlert = true;
	public double armorAlertPct = 15;
	public boolean armorAlertRepeat = true;
	public double armorX = 99;
	public double armorY = 45;

	// Crosshair (renkler 0-255; vuruş rengi hedefe bakarken/vururken uygulanır)
	public boolean crossEnabled = true;
	public boolean crossDot = false;
	public boolean crossShadow = true;
	public boolean crossHitOnly = false;
	public int crossStyle = 0;
	public boolean crossDynamic = true;
	public boolean crossHitMarker = true;
	public boolean crossCooldown = true;
	public boolean crossCooldownAlways = false;
	public double crossSize = 6;
	public double crossThick = 1;
	public double crossGap = 2;
	public double crossAlpha = 100;
	public double crossR = 255;
	public double crossG = 255;
	public double crossB = 255;
	public double crossHitR = 255;
	public double crossHitG = 60;
	public double crossHitB = 60;
	public boolean crossReady = true;
	public double crossReadyR = 85;
	public double crossReadyG = 255;
	public double crossReadyB = 119;

	// Performans modülleri (FPS Boost'tan bağımsız, her biri kendi seçeneklerini yönetir)
	public boolean flEnabled = false;
	public double flMax = 144;
	public boolean flVsync = true;
	public boolean distEnabled = false;
	public double distView = 10;
	public double distSim = 8;
	public double distEnt = 1.0;
	public boolean partEnabled = false;
	public boolean partMinimal = true;
	public double partWeather = 3;
	public boolean simpEnabled = false;
	public boolean simpShadows = true;
	public boolean simpAo = true;
	public boolean simpClouds = true;
	public boolean simpBlend = true;

	// Voice Chat göstergesi (Simple Voice Chat yüklüyse çalışır)
	public boolean voiceEnabled = true;
	public boolean voiceSelf = true;
	public boolean voiceMeter = true;
	public boolean voiceHeads = true;
	public double voiceMax = 6;
	public double voiceR = 80;
	public double voiceG = 255;
	public double voiceB = 120;
	public double voiceSelfR = 255;
	public double voiceSelfG = 140;
	public double voiceSelfB = 26;
	public double voiceX = 50;
	public double voiceY = 2;

	// Sky Changer (renkler 0-255; preset 6 = kendi renklerin)
	public boolean skyEnabled = false;
	public int skyPreset = 0;
	public double skyStrength = 100;
	public boolean skyClouds = true;
	public double skyCloudHeight = 0;
	public double skyZR = 35;
	public double skyZG = 115;
	public double skyZB = 255;
	public double skyHR = 150;
	public double skyHG = 205;
	public double skyHB = 255;
	public double skyGR = 255;
	public double skyGG = 200;
	public double skyGB = 130;

	// Cosmetics: Skin, Pelerin, Client Etiketi
	public boolean capeEnabled = false;
	public int capeChoice = 0;
	public double capePhysics = 1.0;
	public boolean capeSpring = true;
	public boolean cosEnabled = false;
	public int cosMask = 0;
	public boolean tagCape = true;
	public boolean tagSkin = false;
	public boolean syncEnabled = false;
	public String syncUrl = "";
	public boolean syncShow = true;
	public boolean tagEnabled = true;
	public boolean tagSelf = true;
	public java.util.List<String> tagList = new java.util.ArrayList<>();
	public boolean skinEnabled = false;
	public int skinChoice = 0;

	// SMP araçları
	public boolean smpPointsEnabled = true;
	public boolean smpPointsHud = true;
	public boolean smpDeath = true;
	public boolean smpMarkers = true;
	public boolean smpDeathAutoClear = false;
	public double smpPointsMax = 4;
	public double smpPointsX = 1;
	public double smpPointsY = 40;
	public java.util.List<String> smpPoints = new java.util.ArrayList<>();
	public boolean smpNether = false;
	public double smpNetherX = 1;
	public double smpNetherY = 32;
	public boolean smpWarnEnabled = true;
	public boolean smpWarnDur = true;
	public double smpWarnPct = 10;
	public boolean smpWarnInv = true;
	public boolean smpChatEnabled = true;
	public boolean smpChatSound = true;

	// Rendering (FPS kategorisi)
	public boolean rndEnabled = false;
	public boolean rndCloudLimit = true;
	public double rndCloudDist = 16;
	public boolean rndNoFade = true;
	public boolean rndNoVignette = true;
	public boolean rndNoTilt = false;
	public boolean rndNoGlint = false;

	// Economy (ihale fiyatları)
	public boolean ecoEnabled = true;
	public boolean ecoLearn = true;
	public boolean cullEnabled = false;
	public double cullDist = 64;
	public boolean cullNames = true;
	public boolean huntEnabled = true;
	public boolean huntDebug = false;

	// Temiz Görüş (sis kaldırma)
	public boolean cvEnabled = true;
	public boolean cvWater = true;
	public boolean cvLava = true;
	public boolean cvDarkness = true;
	public boolean cvSnow = true;

	// Hitbox rengi (F3+B ile açılan çizgiler; renkler 0-255)
	public boolean hbEnabled = true;
	public boolean hbCombat = false;
	public boolean hbPlayersOnly = true;
	public double hbR = 255;
	public double hbG = 140;
	public double hbB = 26;
	public double hbEyeR = 255;
	public double hbEyeG = 0;
	public double hbEyeB = 0;
	public double hbViewR = 0;
	public double hbViewG = 0;
	public double hbViewB = 255;

	// PvP göstergeleri
	public boolean pvpEnabled = true;
	public boolean pvpCombo = true;
	public boolean pvpTarget = true;
	public boolean pvpEffects = true;
	public boolean pvpNoExplosion = false;
	public double pvpTotemScale = 100;
	public boolean pvpItems = true;
	public double pvpX = 99;
	public double pvpY = 5;
	public double pvpComboX = 50;
	public double pvpComboY = 36;
	public boolean pvpEffNames = true;
	public double pvpEffX = 99;
	public double pvpEffY = 72;

	// Zoom
	public boolean zoomEnabled = true;
	public double zoomLevel = 4.0;
	public double zoomSmooth = 120.0;
	public boolean zoomToggle = false;
	public boolean zoomScroll = true;
	public boolean hileUnlocked = false;

	// Freelook
	public boolean freelookEnabled = true;
	public boolean freelookToggle = false;
	public boolean freelookThirdPerson = true;
	public boolean freelookInvertPitch = false;
	public double freelookSens = 1.0;

	// Blok çerçevesi
	public boolean outlineEnabled = true;
	public double outlineR = 255;
	public double outlineG = 140;
	public double outlineB = 26;
	public double outlineAlpha = 90;
	public double outlineWidth = 2.5;
	public boolean outlineRainbow = false;
	public boolean outlinePulse = false;
	public double outlineFill = 0;
	public boolean outlineFade = false;
	public double outline2R = 60;
	public double outline2G = 170;
	public double outline2B = 255;
	public double outlineSpeed = 1.0;

	// Ayar menüsü görünümü ve son seçilen modül (menü kapanınca kaydedilir)
	public double menuAlpha = 30;
	public double menuPhoto = 30;
	public boolean menuLogo = true;
	public boolean menuBlur = true;
	public double menuBlurLevel = 5;
	/** Ana menüde kendi arka plan fotoğrafı ve logo. */
	public boolean titleCustom = true;
	public double menuDim = 10;
	public int lastModule = 0;

	// Zaman değiştirici (sadece kendi ekranında; 6:00 = gün doğumu)
	public boolean timeEnabled = false;
	public double timeHour = 12;
	public double timeSpeed = 0;
	public boolean timeReal = false;

	// Diğer
	public boolean fullbright = false;
	public double fbGamma = 16;
	public boolean fbNightVision = false;
	public boolean autoSprint = false;

	// FPS Boost
	public boolean boostEnabled = false;
	public boolean boostAfk = true;
	public int boostLevel = 1;
	public boolean boostCull = false;
	public boolean boostKeepLook = true;
	public boolean boostExtra = true;
	public boolean boostAuto = true;
	public double boostTarget = 120;
	public double boostMinView = 5;
	public boolean boostUncap = true;
	public double boostHeatCap = 60;
	public boolean boostMenuCap = true;
	public boolean boostBlur = true;
	public boolean boostFx = false;
	/** Shader paketi (Iris/Oculus) açıkken shader'ı bozan ayarlara dokunma. */
	public boolean boostShaderSafe = true;

	public double scaleOf(String group) {
		Double v = hudScale == null ? null : hudScale.get(group);
		return v == null ? 1.0 : clamp(v, 0.5, 2.5);
	}

	public double opacityOf(String group) {
		Double v = hudOpacity == null ? null : hudOpacity.get(group);
		return v == null ? 100.0 : clamp(v, 20, 100);
	}

	public void setScale(String group, double v) {
		if (hudScale == null) {
			hudScale = new java.util.HashMap<>();
		}
		hudScale.put(group, Math.round(clamp(v, 0.5, 2.5) * 10.0) / 10.0);
		markDirty();
	}

	public void setOpacity(String group, double v) {
		if (hudOpacity == null) {
			hudOpacity = new java.util.HashMap<>();
		}
		hudOpacity.put(group, (double) Math.round(clamp(v, 20, 100)));
		markDirty();
	}

	public static Config get() {
		return instance;
	}

	public static void markDirty() {
		dirty = true;
	}

	public static boolean isDirty() {
		return dirty;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("mahirinmekan.json");
	}

	public static void load() {
		try {
			Path p = path();
			if (Files.exists(p)) {
				Config c = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), Config.class);
				if (c != null) {
					instance = c;
				}
			}
		} catch (Exception e) {
			System.err.println("[MahirinMekan] Ayar dosyası okunamadı, varsayılanlar kullanılıyor: " + e);
		}
		instance.sanitize();
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(instance), StandardCharsets.UTF_8);
			dirty = false;
		} catch (IOException e) {
			System.err.println("[MahirinMekan] Ayarlar kaydedilemedi: " + e);
		}
	}

	private static double clamp(double v, double min, double max) {
		return Math.max(min, Math.min(max, v));
	}

	/** Bozuk/elle düzenlenmiş değerlerden oyunun çökmesini engeller. */
	private void sanitize() {
		accentColor &= 0xFFFFFF;
		Hud.ACCENT = accentColor;
		if (hudScale == null) {
			hudScale = new java.util.HashMap<>();
		}
		if (hudOpacity == null) {
			hudOpacity = new java.util.HashMap<>();
		}
		hudX = clamp(hudX, 0, 100);
		hudY = clamp(hudY, 0, 100);
		nickAlias = Math.max(0, Math.min(3, nickAlias));
		if (miniOn == null) {
			miniOn = new java.util.HashMap<>();
		}
		if (miniX == null) {
			miniX = new java.util.HashMap<>();
		}
		if (miniY == null) {
			miniY = new java.util.HashMap<>();
		}
		weatherMode = Math.max(0, Math.min(2, weatherMode));
		lowHpHearts = clamp(Math.round(lowHpHearts), 1, 10);
		damageTintPower = Math.max(10, Math.min(100, damageTintPower));
		if (bindCmds == null || bindCmds.length != 4) {
			String[] n = new String[]{"", "", "", ""};
			if (bindCmds != null) {
				for (int i = 0; i < Math.min(4, bindCmds.length); i++) {
					n[i] = bindCmds[i] == null ? "" : bindCmds[i];
				}
			}
			bindCmds = n;
		}
		fovValue = clamp(fovValue, 30, 140);
		reachX = clamp(reachX, 0, 100);
		reachY = clamp(reachY, 0, 100);
		mouseX = clamp(mouseX, 0, 100);
		mouseY = clamp(mouseY, 0, 100);
		cpsX = clamp(cpsX, 0, 100);
		cpsY = clamp(cpsY, 0, 100);
		keysX = clamp(keysX, 0, 100);
		keysY = clamp(keysY, 0, 100);
		armorX = clamp(armorX, 0, 100);
		armorY = clamp(armorY, 0, 100);
		crossStyle = Math.max(0, Math.min(3, crossStyle));
		crossSize = clamp(crossSize, 1, 20);
		crossThick = clamp(crossThick, 1, 5);
		crossGap = clamp(crossGap, 0, 12);
		crossAlpha = clamp(crossAlpha, 10, 100);
		crossR = clamp(crossR, 0, 255);
		crossG = clamp(crossG, 0, 255);
		crossB = clamp(crossB, 0, 255);
		crossHitR = clamp(crossHitR, 0, 255);
		crossHitG = clamp(crossHitG, 0, 255);
		crossHitB = clamp(crossHitB, 0, 255);
		crossReadyR = clamp(crossReadyR, 0, 255);
		crossReadyG = clamp(crossReadyG, 0, 255);
		crossReadyB = clamp(crossReadyB, 0, 255);
		skyPreset = Math.max(0, Math.min(SkyChanger.NAMES.length - 1, skyPreset));
		skyStrength = clamp(skyStrength, 0, 100);
		skyCloudHeight = skyCloudHeight <= 0.5 ? 0 : clamp(skyCloudHeight, 80, 400);
		if (smpPoints == null) {
			smpPoints = new java.util.ArrayList<>();
		}
		skinChoice = Math.max(0, Math.min(SkinChanger.NAMES.length - 1, skinChoice));
		capeChoice = Math.max(0, Math.min(SkinChanger.CAPES.length - 1, capeChoice));
		capePhysics = clamp(capePhysics, 0.5, 3.0);
		cosMask = Cosmetics.sanitize(cosMask);
		if (syncUrl == null) {
			syncUrl = "";
		}
		if (tagList == null) {
			tagList = new java.util.ArrayList<>();
		}
		smpPointsMax = clamp(smpPointsMax, 1, 8);
		smpPointsX = clamp(smpPointsX, 0, 100);
		smpPointsY = clamp(smpPointsY, 0, 100);
		smpNetherX = clamp(smpNetherX, 0, 100);
		smpNetherY = clamp(smpNetherY, 0, 100);
		smpWarnPct = clamp(smpWarnPct, 1, 50);
		rndCloudDist = clamp(rndCloudDist, 2, 128);
		flMax = clamp(flMax, 30, 260);
		distView = clamp(distView, 2, 32);
		distSim = clamp(distSim, 5, 32);
		distEnt = clamp(distEnt, 0.5, 5);
		partWeather = clamp(partWeather, 0, 10);
		voiceMax = clamp(voiceMax, 2, 10);
		voiceR = clamp(voiceR, 0, 255);
		voiceG = clamp(voiceG, 0, 255);
		voiceB = clamp(voiceB, 0, 255);
		voiceSelfR = clamp(voiceSelfR, 0, 255);
		voiceSelfG = clamp(voiceSelfG, 0, 255);
		voiceSelfB = clamp(voiceSelfB, 0, 255);
		voiceX = clamp(voiceX, 0, 100);
		voiceY = clamp(voiceY, 0, 100);
		pvpX = clamp(pvpX, 0, 100);
		pvpY = clamp(pvpY, 0, 100);
		pvpComboX = clamp(pvpComboX, 0, 100);
		pvpComboY = clamp(pvpComboY, 0, 100);
		pvpEffX = clamp(pvpEffX, 0, 100);
		pvpEffY = clamp(pvpEffY, 0, 100);
		zoomLevel = clamp(zoomLevel, 1.1, 20);
		zoomSmooth = clamp(zoomSmooth, 0, 1000);
		freelookSens = clamp(freelookSens, 0.1, 5);
		outlineR = clamp(outlineR, 0, 255);
		outlineG = clamp(outlineG, 0, 255);
		outlineB = clamp(outlineB, 0, 255);
		outlineAlpha = clamp(outlineAlpha, 0, 100);
		outlineWidth = clamp(outlineWidth, 0.5, 10);
		outline2R = clamp(outline2R, 0, 255);
		outline2G = clamp(outline2G, 0, 255);
		outline2B = clamp(outline2B, 0, 255);
		outlineSpeed = clamp(outlineSpeed, 0.2, 4.0);
		outlineFill = clamp(outlineFill, 0, 60);
		boostLevel = Math.max(0, Math.min(4, boostLevel));
		cullDist = Math.max(16, Math.min(128, cullDist));
		boostHeatCap = Math.max(30, Math.min(260, boostHeatCap));
		nearRadius = Math.max(5, Math.min(100, nearRadius));
		afkSeconds = Math.max(10, Math.min(120, afkSeconds));
		armorAlertPct = Math.max(5, Math.min(50, armorAlertPct));
		pvpTotemScale = Math.max(20, Math.min(100, pvpTotemScale));
		boostTarget = clamp(boostTarget, 30, 240);
		boostMinView = clamp(boostMinView, 3, 16);
		menuAlpha = clamp(menuAlpha, 0, 90);
		fbGamma = clamp(fbGamma, 1, 1000);
		timeHour = clamp(timeHour, 0, 23);
		timeSpeed = clamp(timeSpeed, 0, 20);
		menuPhoto = clamp(menuPhoto, 0, 100);
		menuDim = clamp(menuDim, 0, 60);
		menuBlurLevel = clamp(menuBlurLevel, 1, 10);
		hudBgAlpha = clamp(hudBgAlpha, 0, 100);
		lastModule = Math.max(0, lastModule);
	}
}
