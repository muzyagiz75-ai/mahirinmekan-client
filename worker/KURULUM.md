# Client Ağı kurulumu (ücretsiz, telefondan yapılabilir)

Amaç: Aynı modu kullananlar birbirinin skin/pelerinini görsün.
Gerekenler: ücretsiz bir Cloudflare hesabı (cloudflare.com). Kredi kartı gerekmez.

1. dash.cloudflare.com adresine gir, hesap aç/giriş yap.
2. Sol menü: **Workers & Pages → KV** → **Create a namespace** → adı `MM` yaz → Add.
3. **Workers & Pages → Create → Create Worker** → adı `mahirinmekan` yaz → **Deploy**.
4. Açılan sayfada **Edit code**'a gir, içindeki her şeyi sil, `worker.js` dosyasının tamamını yapıştır → **Deploy**.
5. Worker sayfasında **Settings → Bindings → Add → KV namespace**:
   Variable name: `MM`, KV namespace: az önce açtığın `MM` → Save/Deploy.
6. Worker'ın adresini kopyala (örnek: `https://mahirinmekan.KULLANICI.workers.dev`).
7. Oyunda: Ayarlar → Cosmetics → **Client Ağı**'nı aç, adresi kopyalıyken
   **Adresi panodan yapıştır**'a bas, sonra **Bağlantı durumu**'na bas ("Bağlı" yazmalı).
8. Aynı adresi arkadaşlarına da ver; onlar da aynı adımı yapsın.

Notlar:
- Ücretsiz plan günde 1000 yazma / 100 bin okuma verir; mod yazmayı sadece seçim değişince
  veya 6 saatte bir yapar, yani bu iş için fazlasıyla yeter.
- Kayıtlar 7 gün sonra kendiliğinden silinir.
- Servise kimlik doğrulama yok: adresi bilen biri, başkasının oyuncu kimliğiyle kayıt yazabilir.
  Adresi sadece güvendiklerinle paylaş.
