# X Gemini (Android)

Kotlin ve Jetpack Compose (Material 3) ile geliştirilmiş, **X (Twitter)** tarzı temel Android uygulaması. Bu iskelette X'teki **"Grok'a sor"** deneyimi, hem her gönderinin sağ üstündeki düğmede hem de alt gezinme çubuğunun orta sekmesinde **"Gemini'ye sor"** olarak değiştirildi.

Uygulama, **Gemini Interactions API** (`gemini-helium`) ile doğrudan çalışır. API anahtarı girilmediğinde çevrimdışı **Demo Modu** devreye girer ve arayüzü hemen test edebilirsiniz.

## APK İndir

- **Doğrudan indir (Debug APK v1.1.0):** [x-gemini-android-v1.1.0-debug.apk](https://github.com/oknncelik/x-gemini-android/raw/main/apk/x-gemini-android-v1.1.0-debug.apk)
- **GitHub dosya sayfası:** [apk/x-gemini-android-v1.1.0-debug.apk](https://github.com/oknncelik/x-gemini-android/blob/main/apk/x-gemini-android-v1.1.0-debug.apk)
- **Sürüm sayfası:** [v1.1.0 Release](https://github.com/oknncelik/x-gemini-android/releases/tag/v1.1.0)
- **Önceki sürüm (v1.0.0):** [v1.0.0 Release](https://github.com/oknncelik/x-gemini-android/releases/tag/v1.0.0)

## Açılış Girişi (X ve Gemini)

Uygulama ilk açıldığında kalıcı **2 adımlı giriş ekranı** açılır:

1. **X Hesabı:**
   - **X OAuth 2.0 (PKCE):** X Developer Portal uygulamanızdan aldığınız `Client ID` ile gerçek X hesabınızla giriş yapın (`Callback URI`: `xgemini://auth/x/callback`). İsterseniz `local.properties` dosyasına `X_CLIENT_ID=...` ekleyerek derleme zamanında önceden tanımlayabilirsiniz. Oturum açıldığında profiliniz çekilir ve API paketiniz izin verirse canlı X ana akışınız yüklenir (kısıtlı paketlerde bilgi notuyla örnek gönderiler gösterilir).
   - **Yerel Hesap:** Developer Portal olmadan görünen ad, `@kullaniciadi` ve en az 4 karakterli şifreyle uygulama içi oturum açabilirsiniz.
2. **Gemini Bağlantısı:**
   - **Canlı API Anahtarı:** Google AI Studio'dan (`https://aistudio.google.com/apikey`) aldığınız anahtarı girip **Doğrula ve Bağlan** ile `gemini-helium` üzerinde canlı olarak doğrulayın.
   - **Demo Modu:** Anahtar girmeden arayüzü denemek için **Şimdilik Demo Modu ile devam et** seçeneğini kullanabilirsiniz.

Giriş tamamlandıktan sonra sonraki açılışlarda doğrudan Ana Akış açılır; sol üstteki profil avatarına dokunarak hesap bilgilerinizi, X akışı yenilemeyi, API anahtarı değişimini ve çıkış seçeneklerini yönetebilirsiniz.

## Özellikler

- **X koyu tema** (`#000000` saf siyah zemin, `#16181C` yüzeyler, `#1D9BF0` vurgu rengi)
- **Açılışta X & Gemini girişi**: OAuth 2.0 PKCE + yerel hesap seçeneği, canlı Gemini anahtar doğrulaması ve hesap yönetim penceresi
- **Ana Akış**: `Sana Özel` ve `Takip Edilenler` sekmeleri, beğeni, yeniden paylaşım, yer imi ve yeni gönderi oluşturma penceresi
- **Gönderi üstünde "Gemini'ye sor"**: Her gönderideki `Gemini'ye sor` düğmesiyle açılan alt pencere (bottom sheet); hazır sorular (*Bu gönderiyi açıkla*, *Kısaca özetle*, *İddiayı kontrol et*, *Yanıt öner*) ve çok turlu sohbet
- **Orta sekmede "Gemini'ye sor"**: Genel amaçlı sohbet ekranı, başlangıç kartları, yeni sohbet başlatma ve çok turlu bağlam takibi (`previous_interaction_id`)
- **Genişletilebilir sekmeler**: `Keşfet`, `Bildirimler` ve `Mesajlar` sekmeleri ileride kendi özelliklerinizi eklemeniz için temiz yer tutucu ekranlar olarak hazırlandı

## Klasör Yapısı

```text
XGeminiApp/
├── app/src/main/java/com/example/xgemini/
│   ├── MainActivity.kt                  # Edge-to-edge kurulumu ve bağımlılık bağlantısı
│   ├── model/
│   │   ├── AppTab.kt                    # Alt gezinme sekmeleri
│   │   ├── Post.kt                      # Gönderi modeli
│   │   └── GeminiMessage.kt             # Sohbet mesajı ve rol modeli
│   ├── data/
│   │   ├── SamplePosts.kt               # Örnek Türkçe akış gönderileri (API bağlanacak yer)
│   │   ├── ApiKeyStore.kt               # GEMINI_API_KEY okuma/saklama (SharedPreferences + BuildConfig)
│   │   ├── GeminiRepository.kt          # Repository arayüzü ve sonuç modeli
│   │   └── GeminiApiClient.kt           # POST /v1/interactions (gemini-helium) istemcisi + Demo Modu
│   ├── viewmodel/
│   │   └── XAppViewModel.kt             # Ekran durumu, akış ve Gemini sohbet oturumları
│   └── ui/
│       ├── XGeminiApp.kt                # Scaffold, alt gezinme çubuğu ve diyalog/sheet yönetimi
│       ├── theme/                       # Color.kt, Type.kt, Theme.kt
│       ├── components/                  # PostCard, AskGeminiBottomSheet, ComposePostDialog, ApiKeyDialog, ikonlar
│       └── screens/
│           ├── HomeFeedScreen.kt        # Ana akış ekranı
│           ├── AskGeminiScreen.kt       # "Gemini'ye sor" sekmesi
│           └── PlaceholderTabScreen.kt  # Yeni ekranlarınızı ekleyeceğiniz başlangıç ekranları
└── app/src/test/java/com/example/xgemini/
    ├── data/GeminiApiClientTest.kt
    └── viewmodel/XAppViewModelTest.kt
```

## `GEMINI_API_KEY` Tanımlama

İki kolay yöntemden birini kullanabilirsiniz:

1. **Uygulama içinden**: Üst çubuktaki **anahtar simgesine** dokunup Google AI Studio'dan aldığınız Gemini API anahtarını yapıştırın ve **Kaydet**'e basın.
2. **Derleme zamanında (`local.properties`)**: Proje kökündeki `local.properties` dosyasına (`.gitignore` tarafından hariç tutulur) şu satırı ekleyin:

   ```properties
   GEMINI_API_KEY=BURAYA_API_ANAHTARINIZ
   ```

   Örnek şablon için `local.properties.example` dosyasına bakabilirsiniz.

## Derleme ve Test

Proje Android Studio'da doğrudan açılabilir. Komut satırından çalıştırmak için:

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK çıktısı:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## İleride Ekleme Yapmak İçin İpuçları

- **Gerçek backend / veritabanı**: `SamplePosts.kt` yerine Retrofit, Firebase Firestore veya Room tabanlı bir `PostRepository` bağlayabilirsiniz.
- **Keşfet, Bildirimler ve Mesajlar**: `PlaceholderTabScreen.kt` yerine `ui/screens/` altında yeni composable ekranlar ekleyip `XGeminiApp.kt` içindeki `when (state.selectedTab)` bloğunda değiştirmeniz yeterlidir.
- **Güvenlik notu**: Uygulamayı yayınlamadan önce API anahtarını istemci yerine kendi backend sunucunuz üzerinden proxy'lemeniz önerilir.
