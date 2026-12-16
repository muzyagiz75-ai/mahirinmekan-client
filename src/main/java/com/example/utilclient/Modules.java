package com.example.utilclient;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Ayar ekranında görünen modüllerin ve ayarlarının tanımı. */
public final class Modules {
	private Modules() {
	}

	// ---------------------------------------------------------------- tipler

	public interface Setting {
		/** Girdiyi (tıklama/sürükleme) alan görünmez widget. Çizimi SettingsScreen yapar. */
		ClickableWidget create(int x, int y, int w, int h);

		String name();

		boolean isBool();

		/** Renk ayarıysa önizleme rengi (RGB), değilse -1. */
		default int swatch() {
			return -1;
		}

		/** Basınca bir iş yapan düğme (Uygula, Geri al gibi). */
		default boolean isButton() {
			return false;
		}

		boolean boolValue();

		/** Kaydırıcı doluluğu, 0..1. */
		double progress();

		/** Menüde gösterilen metin (kaydırıcı için "Ad: değer"). */
		String valueText();
	}

	public static final class Module {
		public final String name;
		public final String desc;
		private final BooleanSupplier getter;
		private final Consumer<Boolean> setter;
		public final List<Setting> settings = new ArrayList<>();
		/** false ise menüde açma/kapama anahtarı gösterilmez (örn. Menü Görünümü). */
		public boolean toggleable = true;

		Module(String name, String desc, BooleanSupplier getter, Consumer<Boolean> setter) {
			this.name = name;
			this.desc = desc;
			this.getter = getter;
			this.setter = setter;
		}

		Module add(Setting s) {
			settings.add(s);
			return this;
		}

		Module fixed() {
			toggleable = false;
			return this;
		}

		public boolean isEnabled() {
			return getter.getAsBoolean();
		}

		public void setEnabled(boolean v) {
			setter.accept(v);
			Config.markDirty();
		}
	}

	private record BoolSetting(String name, BooleanSupplier getter, Consumer<Boolean> setter) implements Setting {
		@Override
		public ClickableWidget create(int x, int y, int w, int h) {
			return ButtonWidget.builder(Text.empty(), b -> {
				setter.accept(!getter.getAsBoolean());
				Config.markDirty();
			}).dimensions(x, y, w, h).build();
		}

		@Override
		public boolean isBool() {
			return true;
		}

		@Override
		public boolean boolValue() {
			return getter.getAsBoolean();
		}

		@Override
		public double progress() {
			return 0.0;
		}

		@Override
		public String valueText() {
			return name;
		}
	}

	private record ButtonSetting(String name, Runnable action) implements Setting {
		@Override
		public ClickableWidget create(int x, int y, int w, int h) {
			return ButtonWidget.builder(Text.empty(), b -> action.run()).dimensions(x, y, w, h).build();
		}

		@Override
		public boolean isBool() {
			return false;
		}

		@Override
		public boolean isButton() {
			return true;
		}

		@Override
		public boolean boolValue() {
			return false;
		}

		@Override
		public double progress() {
			return 0.0;
		}

		@Override
		public String valueText() {
			return name;
		}
	}

	/** Basınca bir sonraki seçeneğe geçen düğme; yazısı her karede etiketten okunur (örn. "Hava: Parlak Mavi"). */
	private record CycleSetting(Supplier<String> label, Runnable action) implements Setting {
		@Override
		public ClickableWidget create(int x, int y, int w, int h) {
			return ButtonWidget.builder(Text.empty(), b -> action.run()).dimensions(x, y, w, h).build();
		}

		@Override
		public String name() {
			return label.get();
		}

		@Override
		public boolean isBool() {
			return false;
		}

		@Override
		public boolean isButton() {
			return true;
		}

		@Override
		public boolean boolValue() {
			return false;
		}

		@Override
		public double progress() {
			return 0.0;
		}

		@Override
		public String valueText() {
			return label.get();
		}
	}

	/** Renk seçici düğmesi: basınca ColorPickerScreen açılır, yanında güncel renk kutusu görünür. */
	private record ColorSetting(String name, IntSupplier get, IntConsumer set) implements Setting {
		@Override
		public ClickableWidget create(int x, int y, int w, int h) {
			return ButtonWidget.builder(Text.empty(), b -> {
				MinecraftClient mc = MinecraftClient.getInstance();
				mc.setScreen(new ColorPickerScreen(mc.currentScreen, name, get, set));
			}).dimensions(x, y, w, h).build();
		}

		@Override
		public boolean isBool() {
			return false;
		}

		@Override
		public boolean isButton() {
			return true;
		}

		@Override
		public int swatch() {
			return get.getAsInt() & 0xFFFFFF;
		}

		@Override
		public boolean boolValue() {
			return false;
		}

		@Override
		public double progress() {
			return 0.0;
		}

		@Override
		public String valueText() {
			return name;
		}
	}

	private record NumSetting(String name, double min, double max, double step, String unit,
							  DoubleSupplier getter, DoubleConsumer setter) implements Setting {
		@Override
		public ClickableWidget create(int x, int y, int w, int h) {
			return new Slider(x, y, w, h, this);
		}

		@Override
		public boolean isBool() {
			return false;
		}

		@Override
		public boolean boolValue() {
			return false;
		}

		@Override
		public double progress() {
			double p = (getter.getAsDouble() - min) / (max - min);
			return Math.max(0.0, Math.min(1.0, p));
		}

		@Override
		public String valueText() {
			return format(getter.getAsDouble());
		}

		String format(double v) {
			return name + ": " + String.format(Locale.ROOT, step >= 1.0 ? "%.0f" : "%.2f", v) + unit;
		}
	}

	private static final class Slider extends SliderWidget {
		private final NumSetting setting;

		Slider(int x, int y, int w, int h, NumSetting st) {
			super(x, y, w, h, Text.empty(),
				Math.max(0.0, Math.min(1.0, (st.getter().getAsDouble() - st.min()) / (st.max() - st.min()))));
			this.setting = st;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			if (setting == null) {
				return;
			}
			double v = setting.min() + this.value * (setting.max() - setting.min());
			setMessage(Lang.lit(setting.format(snap(v))));
		}

		@Override
		protected void applyValue() {
			double v = snap(setting.min() + this.value * (setting.max() - setting.min()));
			setting.setter().accept(v);
			Config.markDirty();
		}

		private double snap(double v) {
			double s = setting.step();
			double r = Math.round(v / s) * s;
			return Math.max(setting.min(), Math.min(setting.max(), r));
		}
	}

	// ---------------------------------------------------------------- ipuçları

	private static final java.util.Map<String, String> HINTS = new java.util.HashMap<>();

	static {
			HINTS.put("3. şahıs kamera", "Freelook sırasında kamerayı 3. şahıs görünümüne alır.");
			HINTS.put("Bulut tonu", "Bulutları seçili havanın rengine uydurur (gün batımında pembe/turuncu, kasvette gri).");
			HINTS.put("Bulut yüksekliği", "Bulutların yüksekliği. 0 = vanilla; 100-150 gibi düşük değerler bulutları daha yakın ve gerçekçi gösterir.");
			HINTS.put("Motion Blur X'i indir", "Modrinth'ten Motion Blur X modunu indirir (mods klasörüne). Sonra oyunu yeniden başlat.");
			HINTS.put("Aç/kapa eğilme (Toggle Sneak)", "Eğilme tuşuna bir kez basınca eğilmeye devam eder, tekrar basınca bırakır.");
			HINTS.put("Saat damgası", "Her sohbet satırının başına [SS:DD] saatini ekler.");
			HINTS.put("Adım geçince işaretle", "Adının geçtiği mesajın başına ★ koyar (sunucunun sohbet biçimine göre değişebilir).");
			HINTS.put("Hava durumu: ", "Basınca sıradaki hava durumuna geçer: Açık, Yağmur, Fırtına (sadece senin ekranında).");
			HINTS.put("FOV", "Görüş açısı. Vanilla 30-110 arası; burada 140'a kadar.");
			HINTS.put("Skor tablosu", "Sağdaki sunucu skor tablosunu gizler.");
			HINTS.put("Boss bar", "Üstteki boss can çubuğunu gizler.");
			HINTS.put("Altyazılar", "Ses altyazılarını gizler.");
			HINTS.put("Başlık yazıları", "Ekran ortasında çıkan büyük başlık yazılarını gizler.");
			HINTS.put("Eşya adı yazısı", "Eşya değiştirince hotbar üstünde çıkan adı gizler.");
			HINTS.put("Dayanıklılık satırı", "Eşya ipucuna kalan dayanıklılığı ekler.");
			HINTS.put("Eşya kimliği", "Eşya ipucuna minecraft:eşya_adı satırını ekler.");
			HINTS.put("Kalp eşiği", "Can bu kalp sayısının altına inince uyarı çıkar (1 kalp = 2 can).");
			HINTS.put("Nabız (yanıp sönme)", "Kırmızı çerçeve kalp atışı gibi yanıp söner.");
			HINTS.put("Komutları düzenle", "4 komut/mesaj yazarsın; tuşlarını Kontroller menüsünden atarsın.");
			HINTS.put("Shulker içeriği (Shift)", "Shulker kutusunun üzerine gelip Shift'e basınca tüm içeriğin özetini gösterir.");
			HINTS.put("Gamma", "Parlaklık seviyesi (1-1000). 16 genelde tam aydınlıktır; daha yüksek değerler görüntüyü beyazlatabilir.");
			HINTS.put("Gece görüşü efekti (yedek)", "Gamma yazılamazsa kullan: gece görüşü efekti ekler (HUD'da efekt simgesi çıkabilir).");
			HINTS.put("Tekerlek ile ayarla", "Zoom sırasında fare tekerleği yakınlaştırmayı artırır/azaltır.");
			HINTS.put("Gerçek saati kullan", "Oyun saatini bilgisayarının gerçek saatine eşitler.");
			HINTS.put("Hız", "Bilgi panelinde yatay hızını (blok/s) gösterir.");
			HINTS.put("Bellek", "Bilgi panelinde kullanılan RAM miktarını gösterir.");
			HINTS.put("Yüzde göster", "Zırh dayanıklılığını sayı yerine yüzde olarak gösterir.");
			HINTS.put("Akış hızı", "Saatin ne kadar hızlı aktığı. 0 = sabit kalır.");
			HINTS.put("Ana menü arka planı", "Oyun açılışında kendi fotoğraf arka planını ve logonu gösterir.");
			HINTS.put("Arka plan", "HUD panellerinin arkasına yarı saydam koyu zemin koyar.");
			HINTS.put("Bulanıklık gücü", "Ayar menüsünün arkasındaki bulanıklığın gücü. FPS Boost menü bulanıklığını kapatsa bile bu menüde çalışır.");
			HINTS.put("Arka plan bulanık", "Menü açıkken oyun görüntüsünü bulanıklaştırır.");
			HINTS.put("Arka plan şeffaflığı", "HUD panel zemininin ne kadar koyu/saydam olacağı.");
			HINTS.put("Aç/kapa modu", "Tuşu basılı tutmak yerine bir kez basıp açıp kapatırsın.");
			HINTS.put("Baktığım oyuncunun etiketini kaldır", "Nişangahta olan oyuncuyu etiket listesinden çıkarır.");
			HINTS.put("Baktığım oyuncuyu etiketle", "Nişangahta olan oyuncunun adının önüne amblem koyar.");
			HINTS.put("Bakış çizgisi rengi", "F3+B hitbox görünümünde oyuncunun baktığı yönü gösteren çizginin rengi.");
			HINTS.put("Biyom geçişi kapalı", "Biyom renk yumuşatmasını kapatır; FPS artar, geçişler sert görünür.");
			HINTS.put("Boyut", "Crosshair kollarının uzunluğu.");
			HINTS.put("Boşluk", "Crosshair merkezindeki boşluk.");
			HINTS.put("Boşluk tuşu", "Keystrokes panelinde SPACE tuşunu da göster.");
			HINTS.put("Bu sunucunun fiyatlarını sil", "Bu sunucu için öğrenilmiş ihale fiyatlarını siler.");
			HINTS.put("Bulut mesafesi", "Bulutların çizildiği en uzak mesafe. Düşük değer FPS artırır.");
			HINTS.put("Bulut mesafesini sınırla", "Bulutları yakın mesafeyle sınırlar.");
			HINTS.put("Bulutlar kapalı", "Bulutları hiç çizmez; FPS artar.");
			HINTS.put("Büyü parıltısını kapat", "Büyülü eşyalardaki mor parıltıyı kapatır.");
			HINTS.put("Chunk geçiş animasyonunu kapat", "Yeni chunk'ların yavaşça belirmesini kapatır.");
			HINTS.put("Combo", "Üst üste kaç vuruş yaptığını gösterir (sadece oyunculara).");
			HINTS.put("Crosshair rengi", "Normal crosshair rengi. Tıkla, renk seçiciyi aç.");
			HINTS.put("Darkness efekti", "Warden/Darkness efektinin karartmasını kaldırır.");
			HINTS.put("Dayanıklılık", "Zırh ve eldeki eşyanın kalan dayanıklılığını yazar.");
			HINTS.put("Dayanıklılık uyarısı", "Eşya eşiğin altına düşünce uyarır ve ses çalar.");
			HINTS.put("Efekt isimleri", "Efekt listesinde isimleri ve seviyeyi (I, II) gösterir.");
			HINTS.put("Efektler", "Aktif iksir efektlerini ikon ve süreyle listeler.");
			HINTS.put("Ekran karartma", "Menü açılınca arkadaki oyunun ne kadar kararacağı.");
			HINTS.put("Eldeki eşya", "Zırh panelinde eldeki eşyayı da göster.");
			HINTS.put("En düşük görüş mesafesi", "Otomatik FPS görüş mesafesini bunun altına indirmez.");
			HINTS.put("Envanter dolu uyarısı", "Envanterde boş yer kalmayınca uyarır.");
			HINTS.put("Etiket listesini temizle", "Etiketlenen tüm oyuncuları listeden siler.");
			HINTS.put("Etiketlilere pelerinimi giydir", "Listendeki oyunculara senin pelerinini (sadece senin ekranında) giydirir.");
			HINTS.put("Etiketlilere skinimi giydir", "Listendeki oyunculara senin skin'ini (sadece senin ekranında) giydirir.");
			HINTS.put("Eşya sayacı", "Totem, altın elma, ender inci, iksir ve kristal sayısını gösterir.");
			HINTS.put("FPS", "Bilgi panelinde FPS göster.");
			HINTS.put("FPS limiti", "Oyunun çıkaracağı en yüksek FPS. 260 = sınırsız.");
			HINTS.put("FPS sınırını ayarla (VSync kapalı)", "VSync'i kapatır ve FPS sınırını aşağıdaki değere çeker. Açık olunca 'Isı için FPS sınırı' geçerli olur.");
			HINTS.put("Isı için FPS sınırı", "Telefonun ısınmasını azaltır: FPS'i bu değerle sınırlar (60 önerilir). 260 = sınırsız ama çok ısıtır.");
			HINTS.put("Menüde 30 FPS (serin)", "Envanter, menü ve duraklatma ekranındayken FPS'i 30'a düşürür; gereksiz ısınma olmaz.");
			HINTS.put("Fare tuşları", "Keystrokes panelinde sol/sağ tık kutuları.");
			HINTS.put("Fiyatları öğren", "İhale menüsünü açınca fiyatları otomatik kaydeder.");
			HINTS.put("Geri al", "Son 'Uygula'daki ayarlara döner.");
			HINTS.put("Gökkuşağı", "Çerçeve rengi sürekli renk değiştirir.");
			HINTS.put("Gölge", "Crosshair'in arkasına koyu gölge çizer.");
			HINTS.put("Gölgeler kapalı", "Entity gölgelerini kapatır; FPS artar.");
			HINTS.put("Gösterilen nokta", "HUD'da aynı anda kaç konum noktası görünsün.");
			HINTS.put("Göz çizgisi rengi", "F3+B hitbox görünümünde göz hizasını gösteren çizginin rengi.");
			HINTS.put("Güç", "Efektin ne kadar uygulanacağı (100 = tam).");
			HINTS.put("HUD'da göster", "Kayıtlı noktaları ekranda mesafe ve yönle göster.");
			HINTS.put("HUD'u taşı", "HUD düzenleyiciyi açar; öğeleri fareyle sürükleyip bırak.");
			HINTS.put("Hareket efektleri kapalı", "Koşma/hız FOV bozulması ve hasar sallanmasını kapatır.");
			HINTS.put("Hasar sallanmasını kapat", "Hasar alınca kameranın sallanmasını kapatır.");
			HINTS.put("Hassasiyet", "Freelook kamera dönüş hızı.");
			HINTS.put("Hedef FPS", "Otomatik FPS bu değeri tutmaya çalışır.");
			HINTS.put("Hedef bilgisi", "Vurduğun oyuncunun canını ve zırhını gösterir.");
			HINTS.put("Hepsini sil", "Tüm kayıtlı konum noktalarını siler.");
			HINTS.put("Kalınlık", "Çizgi kalınlığı.");
			HINTS.put("Kendi adımda göster", "Kendi adının önünde de amblem göster.");
			HINTS.put("Kendi mikrofon rengi", "Sen konuşurken HUD'daki rengin.");
			HINTS.put("Kendi mikrofonum", "Sen konuşurken seni de listede göster.");
			HINTS.put("Konuşan rengi", "Konuşan oyuncuların HUD'daki rengi.");
			HINTS.put("Koordinat", "Bilgi panelinde X, Y, Z göster.");
			HINTS.put("Patlama efektini gizle", "Kristal/TNT/creeper patlamalarının ekranı kaplayan duman ve parlama parçacıklarını çizmez; FPS'i de korur.");
			HINTS.put("Totem animasyonu boyutu", "Totem patlayınca ekran ortasında çıkan büyük animasyonu küçültür. %100 = vanilla.");
			HINTS.put("Düşük zırh uyarısı", "Zırh parçasının dayanıklılığı eşiğin altına düşünce ses çalar ve ekranda hangi parçanın azaldığını yazar.");
			HINTS.put("Uyarı eşiği", "Dayanıklılık bu yüzdenin altına inince uyarı verir (örn. %15).");
			HINTS.put("Uyarıyı tekrarla", "Zırh düşük kaldıkça 15 saniyede bir tekrar uyarır.");
			HINTS.put("Diğerlerinin kıyafetini göster", "Aynı servisi kullanan oyuncuların seçtiği skin/pelerini sende de gösterir.");
			HINTS.put("Adresi panodan yapıştır", "Servis adresini kopyala, sonra buna bas: adres kaydedilir.");
			HINTS.put("Bağlantı durumu", "Servise bağlı mı? Sonucu ekranın altında yazar.");
			HINTS.put("Kâr fırsatlarını aç", "Öğrenilen ihale ve order fiyatlarından kâr listesini açar. Önce /ah ve order menülerini bir kez aç.");
			HINTS.put("Teşhis (menü başlığını göster)", "Menü açınca sağda başlığını, tanınıp tanınmadığını ve ilk fiyat satırını gösterir. Okuma çalışmazsa ekran görüntüsü almak için aç.");
			HINTS.put("Duvar arkasını çizme (Entity Culling indir)", "Duvarın/zeminin arkasında kalan oyuncu ve mobları çizmez (adlar görünür kalır), sadece baktığın yerleri çizer. Modrinth'ten Entity Culling modunu indirir; oyunu yeniden başlat.");
			HINTS.put("Gizlenenlerin adı görünsün", "Duvar arkasında çizilmeyen oyuncuların adı ekranda vanilla'daki gibi görünmeye devam eder.");
			HINTS.put("Aralık", "Anti-AFK hareketinin kaç saniyede bir yapılacağı.");
			HINTS.put("Mesafe", "Uyarı ya da işlemin geçerli olduğu mesafe (blok).");
			HINTS.put("Görüntü kalitesine dokunma", "Açıkken yaprak, şeffaflık, AO, biyom geçişi, chunk geçişi ve vinyet gibi görüntüyü değiştiren ayarlara dokunulmaz. Görüntü bozuluyorsa açık tut.");
			HINTS.put("Akıllı Render otomatik (duvar arkasını çizme)", "Boost açıkken Akıllı Render'ı sen açmasan da kullanır: duvar/zemin arkasındaki canlılar çizilmez. PC seviyesinde kapalı kalır.");
			HINTS.put("Ek render ayarları (şimşek, parıltı)", "Şimşek parlamasını, büyü parıltısını (Maksimum ve üstü) ve kayıt göstergesini kısar. Kapatınca eski haline döner.");
			HINTS.put("Blok içi dolgu", "Baktığın bloğun yüzeylerini çerçeve renginde saydam doldurur. 0 = kapalı.");
			HINTS.put("İki renk geçişi", "Çerçeve, ilk renk ile ikinci renk arasında yumuşakça geçiş yapar.");
			HINTS.put("İkinci renk", "İki renk geçişi açıkken kullanılan ikinci renk.");
			HINTS.put("Nabız (yanıp sönme)", "Çerçevenin saydamlığı yavaşça nefes alır gibi değişir.");
			HINTS.put("Animasyon hızı", "Gökkuşağı, renk geçişi ve nabız hızı.");
			HINTS.put("Seviye", "FPS Boost'un ne kadar agresif olacağı.");
			HINTS.put("Uyarıyla ses çal", "Yakın oyuncu uyarısıyla birlikte ses de çalar.");
			HINTS.put("Kutu rengi", "F3+B hitbox kutusunun rengi.");
			HINTS.put("Lav sisi", "Lavın içindeyken görüşü açar.");
			HINTS.put("Logo", "Menü kenar çubuğunda logo göster.");
			HINTS.put("Menü bulanıklığı kapalı", "Menü arka planındaki bulanıklığı kapatır; FPS artar.");
			HINTS.put("Minimum parçacık", "Parçacıkları en aza indirir.");
			HINTS.put("Orijinale dön", "FPS Boost'u kapatıp tüm ayarları eski haline getirir.");
			HINTS.put("Orta nokta", "Crosshair'in tam ortasına nokta koyar.");
			HINTS.put("Otomatik FPS (mesafe ayarı)", "FPS hedefin altına düşünce görüş mesafesini kendi azaltır, bol olunca artırır.");
			HINTS.put("Panel koyuluğu", "Menü panelinin koyuluğu.");
			HINTS.put("Yaylı pelerin fiziği", "Pelerin yay gibi geriden gelir ve hafifçe sallanıp oturur.");
			HINTS.put("Pelerin fiziği", "Pelerinin sallanma gücü. 1x = oyunun normali.");
			HINTS.put("Ping", "Bilgi panelinde ping göster.");
			HINTS.put("Render mesafesi", "Kaç chunk uzağı çizilsin. Düşük değer FPS'i en çok artıran ayardır.");
			HINTS.put("Saat", "Bilgi panelinde gerçek saati göster.");
			HINTS.put("Sadece vururken", "Crosshair rengi sadece vurmaya basarken değişir.");
			HINTS.put("Saydamlık", "Crosshair saydamlığı.");
			HINTS.put("Ses çal", "Uyarıyla birlikte ses de çalar.");
			HINTS.put("Shader uyumlu", "Shader açıkken shader'ın çizdiği ayarlara dokunmaz.");
			HINTS.put("Simülasyon", "Etrafında oyunun hesapladığı mesafe (yalnızca tek kişilik dünya).");
			HINTS.put("Son noktayı sil", "En son kaydedilen noktayı siler.");
			HINTS.put("Su altı sisi", "Suyun altında görüşü açar.");
			HINTS.put("Ters dikey", "Freelook'ta yukarı/aşağı bakışı ters çevirir.");
			HINTS.put("Toz kar sisi", "Toz karın içinde görüşü açar.");
			HINTS.put("Tuşta CPS", "Fare tuşu kutularında CPS'i de yaz.");
			HINTS.put("Uyarı eşiği", "Dayanıklılık bu yüzdenin altına düşünce uyarı verir.");
			HINTS.put("Uygula", "Seçili ayarları kaydedip hemen uygular.");
			HINTS.put("VSync kapalı", "VSync'i kapatır; FPS sınırı kalkar, görüntü yırtılabilir.");
			HINTS.put("Varlık mesafesi", "Entity'lerin (mob, oyuncu) çizilme mesafe çarpanı.");
			HINTS.put("Vinyeti kapat", "Ekran kenarlarındaki koyulaşmayı kapatır.");
			HINTS.put("Vuruş rengi", "Hedefe bakarken/vururken crosshair rengi.");
			HINTS.put("Yakındaki oyuncuları etiketle", "Çevrendeki tüm oyuncuları etiket listesine ekler.");
			HINTS.put("Yağmur yarıçapı", "Yağmur/kar efektinin çizildiği alan. Düşük = FPS artar.");
			HINTS.put("Yumuşak ışık kapalı", "Yumuşak ışık (AO) kapanır; FPS artar.");
			HINTS.put("Yumuşaklık", "Zoom'un ne kadar yavaş/yumuşak yapıldığı (ms).");
			HINTS.put("Yön", "Bilgi panelinde baktığın yönü göster.");
			HINTS.put("Çerçeve rengi", "Baktığın bloğun çerçeve rengi.");
			HINTS.put("Ölüm noktasını kaydet", "Ölünce konum otomatik 'Ölüm' diye kaydedilir.");
			HINTS.put("Özel gökyüzü rengi", "'Kendi Rengim' havasında gökyüzünün tepe rengi.");
			HINTS.put("Özel ufuk rengi", "'Kendi Rengim' havasında ufuk/sis rengi.");
			HINTS.put("Özel ışıma rengi", "'Kendi Rengim' havasında gün batımı ışıması.");
			HINTS.put("Şu anki konumu kaydet", "Bulunduğun konumu 'Nokta N' adıyla kaydeder.");
			HINTS.put("HUD boyutu", "Bu HUD öğesinin büyüklüğü. HUD Düzenle'de de ayarlanır.");
			HINTS.put("HUD saydamlığı", "Bu HUD öğesinin (yazılar dahil) saydamlığı.");
			HINTS.put("Stil: ", "Basınca imleç stili değişir: artı, nokta, kare, daire.");
		HINTS.put("Dinamik boşluk", "Hareket, koşu ve havadayken imleç açılır (nişan yayılması gibi).");
		HINTS.put("Vuruş işaretçisi", "Hedefe vurunca imlecin çevresinde kısa süre X işareti belirir.");
		HINTS.put("Saldırı çubuğu", "Saldırı bekleme süresini imlecin altında çubukla gösterir; hazır olunca yeşil.");
		HINTS.put("Çubuk hep görünsün", "Çubuk dolu olduğunda da ekranda kalır.");
		HINTS.put("Hava: ", "Basınca bir sonraki hava ön ayarına geçer.");
			HINTS.put("Kıyafet: ", "Basınca bir sonraki kıyafete geçer.");
			HINTS.put("Pelerin: ", "Basınca bir sonraki pelerine geçer.");
			HINTS.put("Seviye: ", "Basınca bir sonraki FPS Boost seviyesine geçer: Dengeli, Yüksek, Maksimum, Patates (zayıf telefon/PC için en agresif), PC (güçlü bilgisayar: görüş mesafesi ve görüntü kalitesi kalır, FPS sınırı kalkar).");
			HINTS.put("Durum: ", "FPS Boost'un şu anki durumu.");
	}

	/** Ayarın üzerine gelince gösterilen açıklama; yoksa null. Etiketi değişen düğmeler için önek eşleşmesi yapılır. */
	public static String hint(String settingName) {
		String h = HINTS.get(settingName);
		if (h != null) {
			return h;
		}
		for (java.util.Map.Entry<String, String> e : HINTS.entrySet()) {
			if (e.getKey().endsWith(": ") && settingName.startsWith(e.getKey())) {
				return e.getValue();
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- kısayollar

	private static Setting bool(String name, BooleanSupplier g, Consumer<Boolean> s) {
		return new BoolSetting(name, g, s);
	}

	/** HUD düzenleyiciyi açar; kapanınca ayar menüsüne döner. */
	/** mods klasöründe bir motion blur modu var mı? (Açma düğmesi bunu gösterir.) */
	static boolean motionBlurInstalled() {
		try {
			java.nio.file.Path dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("mods");
			try (var s = java.nio.file.Files.list(dir)) {
				return s.anyMatch(p -> {
					String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
					return n.endsWith(".jar") && (n.contains("motion") && n.contains("blur") || n.contains("lunablur"));
				});
			}
		} catch (Throwable t) {
			return false;
		}
	}

	static void openEditor() {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.setScreen(new HudEditorScreen(mc.currentScreen));
	}

	private static double cfg(String field) {
		try {
			return Config.class.getField(field).getDouble(Config.get());
		} catch (ReflectiveOperationException e) {
			return 0.0;
		}
	}

	private static void cfgSet(String field, double v) {
		try {
			Config.class.getField(field).setDouble(Config.get(), v);
		} catch (ReflectiveOperationException ignored) {
			// alan yoksa renk değişmez
		}
	}

	/** Config'teki prefix+R / prefix+G / prefix+B alanlarını tek renk seçiciye bağlar. */
	private static Setting color(String name, String prefix) {
		return new ColorSetting(name,
			() -> ((int) cfg(prefix + "R") << 16) | ((int) cfg(prefix + "G") << 8) | (int) cfg(prefix + "B"),
			v -> {
				cfgSet(prefix + "R", (v >> 16) & 255);
				cfgSet(prefix + "G", (v >> 8) & 255);
				cfgSet(prefix + "B", v & 255);
				Config.markDirty();
			});
	}

	private static Setting cycle(Supplier<String> label, Runnable r) {
		return new CycleSetting(label, r);
	}

	private static Setting button(String name, Runnable r) {
		return new ButtonSetting(name, r);
	}

	private static Setting num(String name, double min, double max, double step, String unit,
							   DoubleSupplier g, DoubleConsumer s) {
		return new NumSetting(name, min, max, step, unit, g, s);
	}

	// ---------------------------------------------------------------- modül listesi

	public static List<Module> all() {
		List<Module> list = new ArrayList<>();

		list.add(new Module("Bilgi HUD", "FPS, koordinat, yön, ping ve saat paneli.",
			() -> Config.get().hudEnabled, v -> Config.get().hudEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("info"), v -> Config.get().setScale("info", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("info"), v -> Config.get().setOpacity("info", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			.add(bool("FPS", () -> Config.get().hudFps, v -> Config.get().hudFps = v))
			.add(bool("Koordinat", () -> Config.get().hudCoords, v -> Config.get().hudCoords = v))
			.add(bool("Yön", () -> Config.get().hudDirection, v -> Config.get().hudDirection = v))
			.add(bool("Ping", () -> Config.get().hudPing, v -> Config.get().hudPing = v))
			.add(bool("Saat", () -> Config.get().hudClock, v -> Config.get().hudClock = v))
			.add(bool("Hız", () -> Config.get().hudSpeed, v -> Config.get().hudSpeed = v))
			.add(bool("Bellek", () -> Config.get().hudMemory, v -> Config.get().hudMemory = v))
			.add(bool("Arka plan", () -> Config.get().hudBackground, v -> Config.get().hudBackground = v))
			.add(num("Arka plan şeffaflığı", 0, 100, 5, "%", () -> 100.0 - Config.get().hudBgAlpha,
				v -> Config.get().hudBgAlpha = 100.0 - v))
			
			);

		list.add(new Module("Reach", "Son isabetinin mesafesini gösterir (3.00'ın üstü turuncu).",
			() -> Config.get().reachEnabled, v -> Config.get().reachEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("reach"), v -> Config.get().setScale("reach", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("reach"), v -> Config.get().setOpacity("reach", v)))
			.add(button("HUD'u taşı", Modules::openEditor)));

		list.add(new Module("Mousestrokes", "Fare hareketini küçük bir kutuda nokta olarak gösterir.",
			() -> Config.get().mouseEnabled, v -> Config.get().mouseEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("mouse"), v -> Config.get().setScale("mouse", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("mouse"), v -> Config.get().setOpacity("mouse", v)))
			.add(button("HUD'u taşı", Modules::openEditor)));

		for (MiniHud.Def d : MiniHud.DEFS) {
			final String id = d.id();
			final String g = d.gid();
			list.add(new Module(d.label(), d.desc(), () -> MiniHud.on(id), v -> MiniHud.set(id, v))
				.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf(g), v -> Config.get().setScale(g, v)))
				.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf(g), v -> Config.get().setOpacity(g, v)))
				.add(button("HUD'u taşı", Modules::openEditor)));
		}

		list.add(new Module("Sohbet Geliştirme", "Sohbet mesajlarına saat ekler ve adının geçtiği mesajları ★ ile işaretler (sadece senin ekranında).",
			() -> Config.get().chatEnabled, v -> Config.get().chatEnabled = v)
			.add(bool("Saat damgası", () -> Config.get().chatTime, v -> Config.get().chatTime = v))
			.add(bool("Adım geçince işaretle", () -> Config.get().chatMention, v -> Config.get().chatMention = v)));

		list.add(new Module("Hava Değiştirici", "Sadece senin ekranında yağmuru/fırtınayı kaldırır veya zorla başlatır.",
			() -> Config.get().weatherEnabled, v -> Config.get().weatherEnabled = v)
			.add(cycle(() -> "Hava durumu: " + new String[]{"Açık", "Yağmur", "Fırtına"}[Config.get().weatherMode],
				() -> { Config.get().weatherMode = (Config.get().weatherMode + 1) % 3; Config.markDirty(); })));

		list.add(new Module("FOV Ayarı", "Görüş açısını sabitler (koşarken/efektlerle değişmez); 110'un üstüne de çıkabilir.",
			() -> Config.get().fovEnabled, v -> Config.get().fovEnabled = v)
			.add(num("FOV", 30, 140, 1, "", () -> Config.get().fovValue, v -> Config.get().fovValue = v)));

		list.add(new Module("HUD Gizleme", "Seçtiğin vanilla ekran öğelerini gizler (skor tablosu, boss bar vb.).",
			() -> Config.get().hhEnabled, v -> Config.get().hhEnabled = v)
			.add(bool("Skor tablosu", () -> Config.get().hhScoreboard, v -> Config.get().hhScoreboard = v))
			.add(bool("Boss bar", () -> Config.get().hhBoss, v -> Config.get().hhBoss = v))
			.add(bool("Altyazılar", () -> Config.get().hhSubtitles, v -> Config.get().hhSubtitles = v))
			.add(bool("Başlık yazıları", () -> Config.get().hhTitle, v -> Config.get().hhTitle = v))
			.add(bool("Eşya adı yazısı", () -> Config.get().hhHeld, v -> Config.get().hhHeld = v)));

		list.add(new Module("Low Health", "Canın azalınca ekran kenarlarında kırmızı, nabız gibi atan bir uyarı çerçevesi gösterir.",
			() -> Config.get().lowHpEnabled, v -> Config.get().lowHpEnabled = v)
			.add(num("Kalp eşiği", 1, 10, 1, "", () -> Config.get().lowHpHearts, v -> Config.get().lowHpHearts = v))
			.add(bool("Nabız (yanıp sönme)", () -> Config.get().lowHpPulse, v -> Config.get().lowHpPulse = v)));

		list.add(new Module("Damage Tint", "Hasar alınca ekran kısa süre kırmızıya döner ve yavaşça normale döner.",
			() -> Config.get().damageTintEnabled, v -> Config.get().damageTintEnabled = v)
			.add(num("Güç", 10, 100, 5, "%", () -> Config.get().damageTintPower, v -> Config.get().damageTintPower = v)));

		list.add(new Module("BehindYou", "Kontroller'den atadığın tuşu basılı tutunca kamera karakterin önüne geçer (arkana bakarsın); bırakınca eski görünüme döner.",
			() -> Config.get().behindEnabled, v -> Config.get().behindEnabled = v));

		list.add(new Module("Tab MS", "Oyuncu listesinde (Tab) ping çubuğu yerine renkli ms sayısını gösterir.",
			() -> Config.get().tabMs, v -> Config.get().tabMs = v));

		list.add(new Module("Low Fire", "Yanarken ekranı kaplayan ateş katmanını gizler.",
			() -> Config.get().noFire, v -> Config.get().noFire = v));

		list.add(new Module("Inventory Sneak", "Envanterde Shift'e basılı tutunca karakter önizlemesi eğilir.",
			() -> Config.get().invSneak, v -> Config.get().invSneak = v));

		list.add(new Module("Shield Raise", "Kalkanın birinci şahıs görünümde yüksekliğini ayarlar (sadece görüntü).",
			() -> Config.get().shieldRaiseEnabled, v -> Config.get().shieldRaiseEnabled = v)
			.add(num("Kalkık değilken yükseklik", -100, 100, 5, "%", () -> Config.get().shieldRaiseDown, v -> Config.get().shieldRaiseDown = v))
			.add(num("Kalkıkken yükseklik", -100, 100, 5, "%", () -> Config.get().shieldRaiseUp, v -> Config.get().shieldRaiseUp = v)));

		list.add(new Module("Side Shield", "Bloklamıyorken kalkanı yana çeker.",
			() -> Config.get().sideShieldEnabled, v -> Config.get().sideShieldEnabled = v)
			.add(num("Merkezden uzaklık", -100, 100, 5, "%", () -> Config.get().sideShieldDist, v -> Config.get().sideShieldDist = v)));

		list.add(new Module("No Pumpkin Blur", "Kabak başındayken ekranı kaplayan bulanık kabak katmanını gizler.",
			() -> Config.get().noPumpkin, v -> Config.get().noPumpkin = v));

		list.add(new Module("Komut Tuşları", "Bir tuşa komut veya mesaj bağla (örn. /spawn). Tuşları Ayarlar > Kontroller'den atarsın.",
			() -> Config.get().bindEnabled, v -> Config.get().bindEnabled = v)
			.add(button("Komutları düzenle", () -> MinecraftClient.getInstance().setScreen(
				new BindCommandsScreen(MinecraftClient.getInstance().currentScreen)))));

		list.add(new Module("Eşya İpuçları", "Eşyanın üzerine gelince dayanıklılık ve eşya kimliği satırı ekler.",
			() -> Config.get().tipsEnabled, v -> Config.get().tipsEnabled = v)
			.add(bool("Dayanıklılık satırı", () -> Config.get().tipsDurability, v -> Config.get().tipsDurability = v))
			.add(bool("Shulker içeriği (Shift)", () -> Config.get().tipsShulker, v -> Config.get().tipsShulker = v))
			.add(bool("Eşya kimliği", () -> Config.get().tipsId, v -> Config.get().tipsId = v)));

		list.add(new Module("Nick Hider", "Sohbette kendi adını takma adla değiştirir (sadece senin ekranında; yayın/ekran görüntüsü için).",
			() -> Config.get().nickHide, v -> Config.get().nickHide = v)
			.add(cycle(() -> "Takma ad: " + NickHider.alias(), NickHider::nextAlias)));

		list.add(new Module("CPS", "Saniyedeki sol | sağ tık sayısı.",
			() -> Config.get().cpsEnabled, v -> Config.get().cpsEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("cps"), v -> Config.get().setScale("cps", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("cps"), v -> Config.get().setOpacity("cps", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			
			);

		list.add(new Module("Keystrokes", "WASD, fare ve boşluk tuşlarını gösterir.",
			() -> Config.get().keysEnabled, v -> Config.get().keysEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("keys"), v -> Config.get().setScale("keys", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("keys"), v -> Config.get().setOpacity("keys", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			.add(bool("Fare tuşları", () -> Config.get().keysMouse, v -> Config.get().keysMouse = v))
			.add(bool("Tuşta CPS", () -> Config.get().keysCps, v -> Config.get().keysCps = v))
			.add(bool("Boşluk tuşu", () -> Config.get().keysSpace, v -> Config.get().keysSpace = v))
			
			);

		list.add(new Module("Zırh Durumu", "Zırh ve eldeki eşyanın dayanıklılığı.",
			() -> Config.get().armorEnabled, v -> Config.get().armorEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("armor"), v -> Config.get().setScale("armor", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("armor"), v -> Config.get().setOpacity("armor", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			.add(bool("Dayanıklılık", () -> Config.get().armorDurability, v -> Config.get().armorDurability = v))
			.add(bool("Yüzde göster", () -> Config.get().armorPercent, v -> Config.get().armorPercent = v))
			.add(bool("Eldeki eşya", () -> Config.get().armorMainHand, v -> Config.get().armorMainHand = v))
			.add(bool("Düşük zırh uyarısı", () -> Config.get().armorAlert, v -> Config.get().armorAlert = v))
			.add(num("Uyarı eşiği", 5, 50, 5, "%", () -> Config.get().armorAlertPct, v -> Config.get().armorAlertPct = v))
			.add(bool("Uyarıyı tekrarla", () -> Config.get().armorAlertRepeat, v -> Config.get().armorAlertRepeat = v))
			
			);

		list.add(new Module("Crosshair", "Özel imleç: 4 stil (artı, nokta, kare, daire), dinamik boşluk, vuruş işaretçisi ve saldırı bekleme çubuğu.",
			() -> Config.get().crossEnabled, v -> Config.get().crossEnabled = v)
			.add(cycle(() -> "Stil: " + Crosshair.STYLES[Math.max(0, Math.min(3, Config.get().crossStyle))],
				() -> { Config.get().crossStyle = (Config.get().crossStyle + 1) % 4; Config.markDirty(); }))
			.add(bool("Dinamik boşluk", () -> Config.get().crossDynamic, v -> Config.get().crossDynamic = v))
			.add(bool("Vuruş işaretçisi", () -> Config.get().crossHitMarker, v -> Config.get().crossHitMarker = v))
			.add(bool("Saldırı çubuğu", () -> Config.get().crossCooldown, v -> Config.get().crossCooldown = v))
			.add(bool("Çubuk hep görünsün", () -> Config.get().crossCooldownAlways, v -> Config.get().crossCooldownAlways = v))
			.add(bool("Orta nokta", () -> Config.get().crossDot, v -> Config.get().crossDot = v))
			.add(bool("Gölge", () -> Config.get().crossShadow, v -> Config.get().crossShadow = v))
			.add(bool("Sadece vururken", () -> Config.get().crossHitOnly, v -> Config.get().crossHitOnly = v))
			.add(num("Boyut", 1, 20, 1, "", () -> Config.get().crossSize, v -> Config.get().crossSize = v))
			.add(num("Kalınlık", 1, 5, 1, "", () -> Config.get().crossThick, v -> Config.get().crossThick = v))
			.add(num("Boşluk", 0, 12, 1, "", () -> Config.get().crossGap, v -> Config.get().crossGap = v))
			.add(num("Saydamlık", 10, 100, 5, "%", () -> Config.get().crossAlpha, v -> Config.get().crossAlpha = v))
			.add(color("Crosshair rengi", "cross"))
			.add(color("Vuruş rengi", "crossHit"))
			.add(bool("Tam vurabilirken renk", () -> Config.get().crossReady, v -> Config.get().crossReady = v))
			.add(color("Hazır rengi", "crossReady")));

		list.add(new Module("Hitbox", "F3+B ile açılan hitbox çizgilerinin rengi (kutu, göz ve bakış çizgisi).",
			() -> Config.get().hbEnabled, v -> Config.get().hbEnabled = v)
			.add(color("Kutu rengi", "hb"))
			.add(color("Göz çizgisi rengi", "hbEye"))
			.add(color("Bakış çizgisi rengi", "hbView")));

		list.add(new Module("PvP", "Ayrı Combo paneli, hedef canı, efekt listesi ve eşya sayacı.",
			() -> Config.get().pvpEnabled, v -> Config.get().pvpEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("pvp"), v -> Config.get().setScale("pvp", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("pvp"), v -> Config.get().setOpacity("pvp", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			.add(bool("Combo", () -> Config.get().pvpCombo, v -> Config.get().pvpCombo = v))
			.add(bool("Hedef bilgisi", () -> Config.get().pvpTarget, v -> Config.get().pvpTarget = v))
			.add(bool("Efektler", () -> Config.get().pvpEffects, v -> Config.get().pvpEffects = v))
			.add(bool("Efekt isimleri", () -> Config.get().pvpEffNames, v -> Config.get().pvpEffNames = v))
			.add(bool("Eşya sayacı", () -> Config.get().pvpItems, v -> Config.get().pvpItems = v))
			.add(bool("Patlama efektini gizle", () -> Config.get().pvpNoExplosion, v -> Config.get().pvpNoExplosion = v))
			.add(num("Totem animasyonu boyutu", 20, 100, 10, "%", () -> Config.get().pvpTotemScale, v -> Config.get().pvpTotemScale = v))
			
			
			
			
			
			);

		list.add(new Module("Zoom", "Tuşa basılı tutunca yakınlaştırır (varsayılan: Z).",
			() -> Config.get().zoomEnabled, v -> Config.get().zoomEnabled = v)
			.add(num("Seviye", 1.5, 10, 0.5, "x", () -> Config.get().zoomLevel, v -> Config.get().zoomLevel = v))
			.add(num("Yumuşaklık", 0, 400, 10, " ms", () -> Config.get().zoomSmooth, v -> Config.get().zoomSmooth = v))
			.add(bool("Aç/kapa modu", () -> Config.get().zoomToggle, v -> Config.get().zoomToggle = v))
			.add(bool("Tekerlek ile ayarla", () -> Config.get().zoomScroll, v -> Config.get().zoomScroll = v)));

		list.add(new Module("Freelook", "Tuşa basılıyken kamerayı oyuncudan bağımsız çevirir (varsayılan: V).",
			() -> Config.get().freelookEnabled, v -> Config.get().freelookEnabled = v)
			.add(bool("Aç/kapa modu", () -> Config.get().freelookToggle, v -> Config.get().freelookToggle = v))
			.add(bool("3. şahıs kamera", () -> Config.get().freelookThirdPerson, v -> Config.get().freelookThirdPerson = v))
			.add(bool("Ters dikey", () -> Config.get().freelookInvertPitch, v -> Config.get().freelookInvertPitch = v))
			.add(num("Hassasiyet", 0.2, 3, 0.1, "x", () -> Config.get().freelookSens, v -> Config.get().freelookSens = v)));

		list.add(new Module("Blok Çerçevesi", "Baktığın bloğun çerçevesinin rengi ve kalınlığı.",
			() -> Config.get().outlineEnabled, v -> Config.get().outlineEnabled = v)
			.add(color("Çerçeve rengi", "outline"))
			.add(num("Saydamlık", 0, 100, 5, "%", () -> Config.get().outlineAlpha, v -> Config.get().outlineAlpha = v))
			.add(num("Kalınlık", 0.5, 8, 0.5, "", () -> Config.get().outlineWidth, v -> Config.get().outlineWidth = v))
			.add(bool("Gökkuşağı", () -> Config.get().outlineRainbow, v -> Config.get().outlineRainbow = v))
			.add(bool("İki renk geçişi", () -> Config.get().outlineFade, v -> Config.get().outlineFade = v))
			.add(color("İkinci renk", "outline2"))
			.add(bool("Nabız (yanıp sönme)", () -> Config.get().outlinePulse, v -> Config.get().outlinePulse = v))
			.add(num("Blok içi dolgu", 0, 60, 5, "%", () -> Config.get().outlineFill, v -> Config.get().outlineFill = v))
			.add(num("Animasyon hızı", 0.2, 4.0, 0.2, "x", () -> Config.get().outlineSpeed, v -> Config.get().outlineSpeed = v)));

		list.add(new Module("Voice Chat", "Simple Voice Chat kuruluysa kimin konuştuğunu gösterir; renkleri senin seçtiğin.",
			() -> Config.get().voiceEnabled, v -> Config.get().voiceEnabled = v)
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("voice"), v -> Config.get().setScale("voice", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("voice"), v -> Config.get().setOpacity("voice", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			.add(bool("Oyuncu başları", () -> Config.get().voiceHeads, v -> Config.get().voiceHeads = v))
			.add(bool("Ses seviyesi çubuğu", () -> Config.get().voiceMeter, v -> Config.get().voiceMeter = v))
			.add(num("En fazla satır", 2, 10, 1, "", () -> Config.get().voiceMax, v -> Config.get().voiceMax = v))
			.add(bool("Kendi mikrofonum", () -> Config.get().voiceSelf, v -> Config.get().voiceSelf = v))
			.add(color("Konuşan rengi", "voice"))
			.add(color("Kendi mikrofon rengi", "voiceSelf"))
			
			);

		list.add(new Module("Sky Changer", "Gökyüzünü istediğin havaya çevir: parlak mavi, gün batımı, mor gece... ya da kendi renklerin.",
			() -> Config.get().skyEnabled, v -> Config.get().skyEnabled = v)
			.add(button("Gökyüzü seç (resimli)", PickerScreen::sky))
			.add(cycle(() -> "Hava: " + SkyChanger.presetName(), SkyChanger::nextPreset))
			.add(num("Güç", 0, 100, 5, "%", () -> Config.get().skyStrength, v -> Config.get().skyStrength = v))
			.add(bool("Bulut tonu", () -> Config.get().skyClouds, v -> Config.get().skyClouds = v))
			.add(num("Bulut yüksekliği", 0, 400, 10, "", () -> Config.get().skyCloudHeight, v -> Config.get().skyCloudHeight = v))
			.add(color("Özel gökyüzü rengi", "skyZ"))
			.add(color("Özel ufuk rengi", "skyH"))
			.add(color("Özel ışıma rengi", "skyG")));

		list.add(new Module("Temiz Görüş", "Su altı, lav, toz kar ve Darkness (Warden) sisini kaldırır; her yeri net görürsün.",
			() -> Config.get().cvEnabled, v -> Config.get().cvEnabled = v)
			.add(bool("Su altı sisi", () -> Config.get().cvWater, v -> Config.get().cvWater = v))
			.add(bool("Lav sisi", () -> Config.get().cvLava, v -> Config.get().cvLava = v))
			.add(bool("Toz kar sisi", () -> Config.get().cvSnow, v -> Config.get().cvSnow = v))
			.add(bool("Darkness efekti", () -> Config.get().cvDarkness, v -> Config.get().cvDarkness = v)));

		list.add(new Module("Fullbright", "Gamma modu: parlaklığı (gamma) yükselterek karanlıkta tam aydınlık görüş (varsayılan: B).",
			() -> Config.get().fullbright, v -> Config.get().fullbright = v)
			.add(num("Gamma", 1, 1000, 1, "", () -> Config.get().fbGamma, v -> Config.get().fbGamma = v))
			.add(bool("Gece görüşü efekti (yedek)", () -> Config.get().fbNightVision, v -> Config.get().fbNightVision = v)));

		list.add(new Module("Motion Blur", "Hareket bulanıklığı. Hafif (düşük FPS maliyetli) Motion Blur X modunu Modrinth'ten indirir; kurulunca kendi ayarını kullanır.",
			Modules::motionBlurInstalled, v -> {
				if (v && !motionBlurInstalled()) {
					ModBrowserScreen.quickInstall("motion-blur-x", "Motion Blur X");
				}
			})
			.add(button("Motion Blur X'i indir", () -> ModBrowserScreen.quickInstall("motion-blur-x", "Motion Blur X"))));

		list.add(new Module("Zaman Değiştirici", "Sadece senin ekranında günün saatini değiştirir (0 hız = sabit).",
			() -> Config.get().timeEnabled, v -> Config.get().timeEnabled = v)
			.add(num("Saat", 0, 23, 1, ":00", () -> Config.get().timeHour, v -> Config.get().timeHour = v))
			.add(num("Akış hızı", 0, 20, 1, "x", () -> Config.get().timeSpeed, v -> Config.get().timeSpeed = v))
			.add(bool("Gerçek saati kullan", () -> Config.get().timeReal, v -> Config.get().timeReal = v)));

		list.add(new Module("Rendering", "Ek görsel yük azaltma: bulut mesafesi, chunk geçiş animasyonu, vinyet, hasar sallanması ve büyü parıltısı. Kapatınca eski ayarlar geri gelir.",
			() -> Config.get().rndEnabled, v -> Config.get().rndEnabled = v)
			.add(bool("Bulut mesafesini sınırla", () -> Config.get().rndCloudLimit, v -> Config.get().rndCloudLimit = v))
			.add(num("Bulut mesafesi", 2, 128, 2, "", () -> Config.get().rndCloudDist, v -> Config.get().rndCloudDist = v))
			.add(bool("Chunk geçiş animasyonunu kapat", () -> Config.get().rndNoFade, v -> Config.get().rndNoFade = v))
			.add(bool("Vinyeti kapat", () -> Config.get().rndNoVignette, v -> Config.get().rndNoVignette = v))
			.add(bool("Hasar sallanmasını kapat", () -> Config.get().rndNoTilt, v -> Config.get().rndNoTilt = v))
			.add(bool("Büyü parıltısını kapat", () -> Config.get().rndNoGlint, v -> Config.get().rndNoGlint = v)));

		list.add(new Module("Konum Noktaları", "Konumlarını kaydet (üs, çiftlik...). Ölünce ölüm noktası otomatik kaydedilir. HUD'da mesafe ve yön görünür (K/G/D/B).",
			() -> Config.get().smpPointsEnabled, v -> Config.get().smpPointsEnabled = v)
			.add(button("Şu anki konumu kaydet", Smp::saveHere))
			.add(button("Son noktayı sil", Smp::deleteLast))
			.add(button("Ölüm noktalarını sil", Smp::deleteDeaths))
			.add(bool("Ölüm noktasına varınca sil", () -> Config.get().smpDeathAutoClear, v -> Config.get().smpDeathAutoClear = v))
			.add(button("Hepsini sil", Smp::deleteAll))
			.add(num("HUD boyutu", 0.5, 2.5, 0.1, "x", () -> Config.get().scaleOf("smp"), v -> Config.get().setScale("smp", v)))
			.add(num("HUD saydamlığı", 20, 100, 5, "%", () -> Config.get().opacityOf("smp"), v -> Config.get().setOpacity("smp", v)))
			.add(button("HUD'u taşı", Modules::openEditor))
			.add(bool("HUD'da göster", () -> Config.get().smpPointsHud, v -> Config.get().smpPointsHud = v))
			.add(bool("Ölüm noktasını kaydet", () -> Config.get().smpDeath, v -> Config.get().smpDeath = v))
			.add(bool("Ekranda nokta işareti (waypoint)", () -> Config.get().smpMarkers, v -> Config.get().smpMarkers = v))
			.add(num("Gösterilen nokta", 1, 8, 1, "", () -> Config.get().smpPointsMax, v -> Config.get().smpPointsMax = v)));

		list.add(new Module("Nether Çevirici", "Overworld'deyken Nether koordinatını (x/8), Nether'deyken Overworld koordinatını (x*8) gösterir. Portal kurmak için.",
			() -> Config.get().smpNether, v -> Config.get().smpNether = v)
			.add(button("HUD'u taşı", Modules::openEditor)));

		list.add(new Module("Eşya Uyarısı", "Zırh/alet dayanıklılığı azalınca veya envanter dolunca ekranın altında uyarır ve ses çalar.",
			() -> Config.get().smpWarnEnabled, v -> Config.get().smpWarnEnabled = v)
			.add(bool("Dayanıklılık uyarısı", () -> Config.get().smpWarnDur, v -> Config.get().smpWarnDur = v))
			.add(num("Uyarı eşiği", 1, 50, 1, "%", () -> Config.get().smpWarnPct, v -> Config.get().smpWarnPct = v))
			.add(bool("Envanter dolu uyarısı", () -> Config.get().smpWarnInv, v -> Config.get().smpWarnInv = v)));

		list.add(new Module("Sohbet Uyarısı", "Sohbette adın geçince uyarı gösterir ve ses çalar (kendi yazdığın mesajlar sayılmaz).",
			() -> Config.get().smpChatEnabled, v -> Config.get().smpChatEnabled = v)
			.add(bool("Ses çal", () -> Config.get().smpChatSound, v -> Config.get().smpChatSound = v)));

		list.add(new Module("Yakın Oyuncu Uyarısı", "Belirlediğin mesafeye başka bir oyuncu yaklaşınca ekranda uyarır ve ses çalar (baskın/hırsız uyarısı).",
			() -> Config.get().nearEnabled, v -> Config.get().nearEnabled = v)
			.add(num("Mesafe", 5, 100, 5, " blok", () -> Config.get().nearRadius, v -> Config.get().nearRadius = v))
			.add(bool("Uyarıyla ses çal", () -> Config.get().nearSound, v -> Config.get().nearSound = v)));

		list.add(new Module("Anti-AFK", "AFK atılmamak için belirli aralıkla küçük zıplama ve hafif bakış hareketi yapar. Menü açıkken çalışmaz.",
			() -> Config.get().afkEnabled, v -> Config.get().afkEnabled = v)
			.add(num("Aralık", 10, 120, 5, " sn", () -> Config.get().afkSeconds, v -> Config.get().afkSeconds = v)));

		list.add(new Module("Economy", "SMP ihale menüsünü açınca fiyatları öğrenir; eşyanın üstüne gelince ihale fiyatını yazar. İhalede görülmemişse Bilinmiyor yazar. Sadece ihalesi olan sunucularda çalışır.",
			() -> Config.get().ecoEnabled, v -> Config.get().ecoEnabled = v)
			.add(bool("Fiyatları öğren", () -> Config.get().ecoLearn, v -> Config.get().ecoLearn = v))
			.add(button("Bu sunucunun fiyatlarını sil", Economy::clearCurrent)));

		list.add(new Module("İhale Araştır", "İhale ve order menülerini açınca fiyatları öğrenir; hangi eşyayı ihaleden alıp order'a satarak kâr edeceğini listeler. Eşyanın üstüne gelince order fiyatı ve kârı da yazar.",
			() -> Config.get().huntEnabled, v -> Config.get().huntEnabled = v)
			.add(bool("Teşhis (menü başlığını göster)", () -> Config.get().huntDebug, v -> Config.get().huntDebug = v))
			.add(button("Kâr fırsatlarını aç", () -> MinecraftClient.getInstance().setScreen(new HuntScreen(MinecraftClient.getInstance().currentScreen))))
			.add(button("Bu sunucunun fiyatlarını sil", Economy::clearCurrent)));

		list.add(new Module("Skin", "Kendi karakterinin kıyafetini değiştirir (cerrah önlüğü veya logolu takım). Sadece sen görürsün, hesabının skin'i değişmez.",
			() -> Config.get().skinEnabled, v -> Config.get().skinEnabled = v)
			.add(button("Kıyafet seç (önizlemeli)", PickerScreen::skin))
			.add(cycle(() -> "Kıyafet: " + SkinChanger.name(), SkinChanger::next)));

		list.add(new Module("Pelerin", "Kendi karakterine pelerin ekler (turuncu, mavi, siyah, mor, fotoğraflı, kırmızı netherite mızraklı ve logo). Sadece sen görürsün; elytra'da da aynı doku.",
			() -> Config.get().capeEnabled, v -> Config.get().capeEnabled = v)
			.add(button("Pelerin seç (önizlemeli)", PickerScreen::cape))
			.add(cycle(() -> "Pelerin: " + SkinChanger.capeName(), SkinChanger::nextCape))
			.add(bool("Yaylı pelerin fiziği", () -> Config.get().capeSpring, v -> Config.get().capeSpring = v))
			.add(num("Pelerin fiziği", 0.5, 3.0, 0.1, "x", () -> Config.get().capePhysics, v -> Config.get().capePhysics = v)));

		list.add(new Module("Kozmetik", "Lunar tarzı 3D kozmetikler: bandana, halo, taç, silindir şapka, kedi kulağı, güneş gözlüğü, kanat ve kuyruk. Client Ağı açıksa aynı modu kullananlar da görür.",
			() -> Config.get().cosEnabled, v -> Config.get().cosEnabled = v)
			.add(button("Kozmetik seç (önizlemeli)", CosmeticScreen::open)));

		list.add(new Module("Client Etiketi", "Oyuncu adının önüne M amblemi koyar. Kendi adın ve elle eklediğin oyuncular etiketlenir (sunucudan otomatik tanıma yok).",
			() -> Config.get().tagEnabled, v -> Config.get().tagEnabled = v)
			.add(bool("Kendi adımda göster", () -> Config.get().tagSelf, v -> Config.get().tagSelf = v))
			.add(bool("Etiketlilere pelerinimi giydir", () -> Config.get().tagCape, v -> Config.get().tagCape = v))
			.add(bool("Etiketlilere skinimi giydir", () -> Config.get().tagSkin, v -> Config.get().tagSkin = v))
			.add(button("Baktığım oyuncuyu etiketle", ClientTag::addLooked))
			.add(button("Baktığım oyuncunun etiketini kaldır", ClientTag::removeLooked))
			.add(button("Yakındaki oyuncuları etiketle", ClientTag::addNearby))
			.add(button("Etiket listesini temizle", ClientTag::clear)));

		list.add(new Module("Client Ağı", "Aynı modu kullananlar birbirinin seçtiği skin ve pelerini görür, adlarının yanında M amblemi çıkar. Kendi kurduğun küçük ücretsiz bir servis gerekir (worker/KURULUM.md).",
			() -> Config.get().syncEnabled, v -> Config.get().syncEnabled = v)
			.add(bool("Diğerlerinin kıyafetini göster", () -> Config.get().syncShow, v -> Config.get().syncShow = v))
			.add(button("Adresi panodan yapıştır", SyncService::pasteUrl))
			.add(button("Bağlantı durumu", SyncService::showStatus)));

		list.add(new Module("Otomatik Koşu", "İleri tuşuna basınca otomatik koşar; isteğe bağlı olarak eğilmeyi (sneak) tuşa basılı tutmadan aç/kapa yapar.",
			() -> Config.get().autoSprint, v -> Config.get().autoSprint = v)
			.add(bool("Aç/kapa eğilme (Toggle Sneak)", () -> Config.get().sneakToggle, v -> Config.get().sneakToggle = v)));

		list.add(new Module("FPS Boost", "Tek tuşla toplu FPS artışı: 5 seviye (Dengeli, Yüksek, Maksimum, Patates = zayıf cihazlar, PC = güçlü bilgisayarlar) + otomatik görüş mesafesi. Ayarlarını sadece düşürür, kapatınca hepsi eski haline döner. Kendi modülü açık olan ayarlara dokunmaz.",
			() -> Config.get().boostEnabled, v -> FpsBoost.set(MinecraftClient.getInstance(), v))
			.add(cycle(FpsBoost::status, () -> { }))
			.add(cycle(() -> "Seviye: " + FpsBoost.levelName(), FpsBoost::nextLevel))
			.add(button("Akıllı seç (FPS'ine göre)", () -> FpsBoost.recommend(MinecraftClient.getInstance())))
			.add(bool("Otomatik FPS (mesafe ayarı)", () -> Config.get().boostAuto, v -> Config.get().boostAuto = v))
			.add(num("Hedef FPS", 30, 240, 10, "", () -> Config.get().boostTarget, v -> Config.get().boostTarget = v))
			.add(num("En düşük görüş mesafesi", 3, 16, 1, "", () -> Config.get().boostMinView, v -> Config.get().boostMinView = v))
			.add(bool("FPS sınırını ayarla (VSync kapalı)", () -> Config.get().boostUncap, v -> Config.get().boostUncap = v))
			.add(num("Isı için FPS sınırı", 30, 260, 10, "", () -> Config.get().boostHeatCap, v -> Config.get().boostHeatCap = v))
			.add(bool("Menüde 30 FPS (serin)", () -> Config.get().boostMenuCap, v -> Config.get().boostMenuCap = v))
			.add(bool("Boştayken FPS düşür", () -> Config.get().boostAfk, v -> Config.get().boostAfk = v))
			.add(bool("Hareket efektleri kapalı", () -> Config.get().boostFx, v -> Config.get().boostFx = v))
			.add(bool("Menü bulanıklığı kapalı", () -> Config.get().boostBlur, v -> Config.get().boostBlur = v))
			.add(bool("Görüntü kalitesine dokunma", () -> Config.get().boostKeepLook, v -> Config.get().boostKeepLook = v))
			.add(bool("Akıllı Render otomatik (duvar arkasını çizme)", () -> Config.get().boostCull, v -> Config.get().boostCull = v))
			.add(bool("Ek render ayarları (şimşek, parıltı)", () -> Config.get().boostExtra, v -> Config.get().boostExtra = v))
			.add(bool("Shader uyumlu", () -> Config.get().boostShaderSafe, v -> Config.get().boostShaderSafe = v))
			.add(button("Duvar arkasını çizme (Entity Culling indir)", () -> ModBrowserScreen.quickInstall("entityculling", "Entity Culling")))
			.add(button("Uygula", () -> FpsBoost.apply(MinecraftClient.getInstance())))
			.add(button("Geri al", () -> FpsBoost.undo(MinecraftClient.getInstance())))
			.add(button("Orijinale dön", () -> FpsBoost.set(MinecraftClient.getInstance(), false))));

		list.add(new Module("Akıllı Render", "Duvarın/zeminin arkasında kalan oyuncu ve mobları çizmez, sadece görüş hattındakileri çizer (FPS artar). Oyuncu adları duvar arkasında da görünür kalır.",
			() -> Config.get().cullEnabled, v -> Config.get().cullEnabled = v)
			.add(num("Mesafe", 16, 128, 8, " blok", () -> Config.get().cullDist, v -> Config.get().cullDist = v))
			.add(bool("Gizlenenlerin adı görünsün", () -> Config.get().cullNames, v -> Config.get().cullNames = v)));

		list.add(new Module("FPS Sınırı", "FPS'i istediğin değerde sınırlar; 260 = sınırsız. VSync'i de kapatabilir.",
			() -> Config.get().flEnabled, v -> Config.get().flEnabled = v)
			.add(num("FPS limiti", 30, 260, 10, "", () -> Config.get().flMax, v -> Config.get().flMax = v))
			.add(bool("VSync kapalı", () -> Config.get().flVsync, v -> Config.get().flVsync = v)));

		list.add(new Module("Mesafe Ayarı", "Render, simülasyon ve varlık mesafesini tek yerden ayarla (hemen etki eder).",
			() -> Config.get().distEnabled, v -> Config.get().distEnabled = v)
			.add(num("Render mesafesi", 2, 32, 1, "", () -> Config.get().distView, v -> Config.get().distView = v))
			.add(num("Simülasyon", 5, 32, 1, "", () -> Config.get().distSim, v -> Config.get().distSim = v))
			.add(num("Varlık mesafesi", 0.5, 5, 0.5, "x", () -> Config.get().distEnt, v -> Config.get().distEnt = v)));

		list.add(new Module("Parçacık & Hava", "Parçacıkları ve yağmur/kar yarıçapını azaltır.",
			() -> Config.get().partEnabled, v -> Config.get().partEnabled = v)
			.add(bool("Minimum parçacık", () -> Config.get().partMinimal, v -> Config.get().partMinimal = v))
			.add(num("Yağmur yarıçapı", 0, 10, 1, "", () -> Config.get().partWeather, v -> Config.get().partWeather = v)));

		list.add(new Module("Sade Grafik", "Gölge, yumuşak ışık, bulut ve biyom geçişini kapatır (shader açıkken dokunmaz).",
			() -> Config.get().simpEnabled, v -> Config.get().simpEnabled = v)
			.add(bool("Gölgeler kapalı", () -> Config.get().simpShadows, v -> Config.get().simpShadows = v))
			.add(bool("Yumuşak ışık kapalı", () -> Config.get().simpAo, v -> Config.get().simpAo = v))
			.add(bool("Bulutlar kapalı", () -> Config.get().simpClouds, v -> Config.get().simpClouds = v))
			.add(bool("Biyom geçişi kapalı", () -> Config.get().simpBlend, v -> Config.get().simpBlend = v)));

		list.add(new Module("Menü Görünümü", "Bu ayar menüsünün şeffaflığı, logosu ve ana menü görünümü.",
			() -> true, v -> { })
			.add(new ColorSetting("Tema rengi", () -> Config.get().accentColor, v -> {
				Config.get().accentColor = v & 0xFFFFFF;
				Hud.ACCENT = v & 0xFFFFFF;
				Config.markDirty();
			}))
			.add(button("Tema rengini sıfırla", () -> {
				Config.get().accentColor = 0xFF8C1A;
				Hud.ACCENT = 0xFF8C1A;
				Config.markDirty();
			}))
			.add(bool("Logo", () -> Config.get().menuLogo, v -> Config.get().menuLogo = v))
			.add(bool("Ana menü arka planı", () -> Config.get().titleCustom, v -> Config.get().titleCustom = v))
			.add(bool("Arka plan bulanık", () -> Config.get().menuBlur, v -> Config.get().menuBlur = v))
			.add(num("Bulanıklık gücü", 1, 10, 1, "", () -> Config.get().menuBlurLevel, v -> Config.get().menuBlurLevel = v))
			.add(num("Panel koyuluğu", 0, 90, 5, "%", () -> Config.get().menuAlpha, v -> Config.get().menuAlpha = v))
			.add(num("Ekran karartma", 0, 60, 5, "%", () -> Config.get().menuDim, v -> Config.get().menuDim = v))
			.fixed());

		return list;
	}
}
