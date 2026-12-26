# X Gemini (Android)

Kotlin ve Jetpack Compose (Material 3) ile geliştirilmiş, **X API v2** ve **Gemini Interactions API** (`gemini-helium`) kullanan gerçek zamanlı Android uygulaması. Tüm sahte/örnek veriler ve çevrimdışı demo modları kaldırıldı; uygulama doğrudan kendi X hesabınızın canlı verileriyle ve doğrulanan Gemini API anahtarınızla çalışır.

## APK İndir

- **Doğrudan indir (Debug APK v1.2.0):** [x-gemini-android-v1.2.0-debug.apk](https://github.com/oknncelik/x-gemini-android/raw/main/apk/x-gemini-android-v1.2.0-debug.apk)
- **GitHub dosya sayfası:** [apk/x-gemini-android-v1.2.0-debug.apk](https://github.com/oknncelik/x-gemini-android/blob/main/apk/x-gemini-android-v1.2.0-debug.apk)
- **Sürüm sayfası:** [v1.2.0 Release](https://github.com/oknncelik/x-gemini-android/releases/tag/v1.2.0)
- **Önceki sürümler:** [v1.1.0](https://github.com/oknncelik/x-gemini-android/releases/tag/v1.1.0) · [v1.0.0](https://github.com/oknncelik/x-gemini-android/releases/tag/v1.0.0)

## Açılış Girişi ve X Console Kurulumu

Uygulama açıldığında **2 adımlı gerçek oturum açma ekranı** gelir:

1. **X Hesabı (OAuth 2.0 PKCE):**
   - `https://console.x.com` üzerinden uygulamanızı açın ve **OAuth 2.0** ayarını etkinleştirin.
   - **Callback / Redirect URI** olarak şunu ekleyin: `xgemini://auth/x/callback`
   - **Native App** (Public Client) kullanıyorsanız yalnızca `X Client ID` girmeniz yeterlidir.
   - **Web App / Confidential Client** kullanıyorsanız opsiyonel `X Client Secret` alanını doldurun (istekler `Authorization: Basic` ile gönderilir).
   - İstenen izinler (`scope`): `tweet.read tweet.write users.read bookmark.read bookmark.write offline.access`
   - **Not:** X API v2 erişimi `console.x.com` üzerinde kredi / pay-per-use paketi gerektirir. Erişim token'ı 2 saatte bir dolduğunda uygulama `refresh_token` ile otomatik olarak yenileyip isteği tekrarlar.
2. **Gemini Bağlantısı (`gemini-helium`):**
   - `https://aistudio.google.com/apikey` adresinden API anahtarınızı alın.
   - **Doğrula ve Bağlan** ile anahtar `gemini-helium` üzerinde canlı olarak doğrulanır.

## Özellikler

- **Canlı X API v2 Akışı (Sıfır Dummy Veri):**
  - `Ana Akış` (`/2/users/{id}/timelines/reverse_chronological`)
  - `Gönderilerim` (`/2/users/{id}/tweets`)
  - `Yer İmleri` (`/2/users/{id}/bookmarks`)
  - Aşağı çekerek yenileme (`PullToRefreshBox`), yenileme düğmesi, `pagination_token` ile *"Daha fazla yükle"* sayfalama ve hata/yeniden dene ekranları.
- **Gerçek X İşlemleri:**
  - Yeni gönderi paylaşma (`POST /2/tweets`)
  - Yeniden paylaşım / geri alma (`POST` / `DELETE /2/users/{id}/retweets`)
  - Yer imine ekleme / çıkarma (`POST` / `DELETE /2/users/{id}/bookmarks`)
  - Beğeni düğmesi self-serve X API kısıtı nedeniyle sahte sayaç güncellemez; dürüst bilgi mesajı gösterir.
- **Otomatik OAuth 2.0 Token Yenileme:** HTTP `401` alındığında `grant_type=refresh_token` ile token döndürülür, kaydedilir ve istek tek seferliğine otomatik tekrarlanır.
- **Gönderi üstünde ve orta sekmede "Gemini'ye sor":** Gerçek X gönderi bağlamıyla çok turlu sohbet (`POST /v1/interactions`, `previous_interaction_id`).
- **Genişletilebilir sekmeler:** `Keşfet`, `Bildirimler` ve `Mesajlar` sekmeleri ileride kendi özelliklerinizi eklemeniz için hazır yer tutucu ekranlardır.

## Klasör Yapısı

```text
XGeminiApp/
├── app/src/main/java/com/example/xgemini/
│   ├── MainActivity.kt                  # Edge-to-edge, Custom Tabs, OAuth callback deep-link
│   ├── model/
│   │   ├── AppTab.kt                    # Alt gezinme ve HomeFeedTab sekmeleri
│   │   ├── AuthModels.kt                # XAccountSession, GeminiAuthMode, PendingXOAuthRequest
│   │   ├── Post.kt                      # Gerçek X API v2 gönderi modeli
│   │   └── GeminiMessage.kt             # Sohbet mesajı ve rol modeli
│   ├── data/
│   │   ├── ApiKeyStore.kt               # GEMINI_API_KEY okuma/saklama
│   │   ├── AuthSessionStore.kt          # X OAuth oturumu, Client ID/Secret ve Gemini durumu
│   │   ├── XOAuthPkce.kt                # PKCE S256 ve OAuth URL/callback yardımcısı
│   │   ├── XOAuthClient.kt              # X API v2 timeline, tweets, bookmarks, writes ve refresh
│   │   ├── GeminiRepository.kt          # Repository arayüzü ve sonuç modelleri
│   │   └── GeminiApiClient.kt           # POST /v1/interactions (gemini-helium) istemcisi
│   ├── viewmodel/
│   │   └── XAppViewModel.kt             # Uygulama durumu, akış, token refresh ve Gemini sohbetleri
│   └── ui/
│       ├── XGeminiApp.kt                # Açılış kapısı, Scaffold ve modal yönetimi
│       ├── theme/                       # Color.kt, Type.kt, Theme.kt
│       ├── components/                  # PostCard, AskGeminiBottomSheet, ComposePostDialog, AccountDialog, ApiKeyDialog
│       └── screens/
│           ├── StartupLoginScreen.kt    # 2 adımlı X OAuth + Gemini giriş ekranı
│           ├── HomeFeedScreen.kt        # Canlı 3 sekmeli X akışı (PullToRefresh + sayfalama)
│           ├── AskGeminiScreen.kt       # "Gemini'ye sor" sekmesi
│           └── PlaceholderTabScreen.kt  # Yeni ekranlar için yer tutucu
└── app/src/test/java/com/example/xgemini/
    ├── data/GeminiApiClientTest.kt
    ├── data/XOAuthClientTest.kt
    ├── data/XOAuthPkceTest.kt
    └── viewmodel/XAppViewModelTest.kt
```

## Derleme Zamanı Yapılandırması (`local.properties`)

İsteğe bağlı olarak proje kökündeki `local.properties` dosyasına (`.gitignore` ile hariç tutulur) ekleyebilirsiniz:

```properties
GEMINI_API_KEY=BURAYA_GEMINI_API_ANAHTARINIZ
X_CLIENT_ID=BURAYA_X_OAUTH2_CLIENT_ID
X_CLIENT_SECRET=YALNIZCA_CONFIDENTIAL_CLIENT_ISE
```

Örnek şablon için `local.properties.example` dosyasına bakabilirsiniz.

## Derleme ve Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK çıktısı: `app/build/outputs/apk/debug/app-debug.apk`
