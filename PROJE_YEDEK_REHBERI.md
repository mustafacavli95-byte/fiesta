# Fiesta OBD — Proje Yedek ve Geliştirme Rehberi (Sürüm 1.0.0)

**Hedef Araç:** 2011 Ford Fiesta 1.4 TDCi (Euro 4)  
**Hedef Telefon:** Xiaomi Redmi Note 10S (Android API 24–37)  
**Paket Kimliği (`applicationId`):** `com.aistudio.fiestaobd.tdckmx`  
**Ad Alanı (`namespace`):** `com.example`  
**Gizlilik:** %100 çevrimdışı, Türkçe, reklamsız, hesapsız, bulutsuz.

---

## 1. Tüm Aşamalar Özeti (Aşama 1 – 10)

| Aşama | İçerik | Durum |
|---|---|---|
| **Aşama 1** | Uygulama iskeleti, koyu yarı saydam tema, şeffaflık ayarları, izin istemeyen fotoğraf seçici, alt gezinme çubuğu | Tamamlandı |
| **Aşama 2** | Sürüş ekranının referans görsele göre Ford Fiesta Mk7 kokpit tasarımına dönüştürülmesi (canlı devir/hız göstergeleri, yan veri kutucukları, Fiesta ön görünüm) | Tamamlandı |
| **Aşama 3** | Klasik Bluetooth (SPP) ELM327 bağlantısı, yeniden bağlanma, yalıtılmış Deneme Modu (`SimulatorObdTransport`) ve temel canlı veri ayrıştırma | Tamamlandı |
| **Aşama 4** | Desteklenen ölçüm kodu taraması (`0100/0120/0140/0160`), desteklenmeyen değerlerde `Desteklenmiyor` gösterimi ve öncelikli sorgulama döngüsü | Tamamlandı |
| **Aşama 5** | Yakıt sekmesinden Yolculuk Sayacı oluşturma (mesafe, ortalama tüketim, ortalama/en yüksek hız, süre), uzun süreli yerel arşiv ve CSV / ZIP / JSON dışa aktarım | Tamamlandı |
| **Aşama 6** | Arıza kodları tarama (`Mod 03/07/0A`), Arıza Anı Kaydı (`Mod 02`), çift onaylı güvenlik kilitli silme (`Mod 04`), ekran kapalıyken kayıt için ön plan servisi | Tamamlandı |
| **Aşama 7** | Düzenlenebilir 6 kutucuklu sürüş panosu (dikey/yatay ayrı düzen), görsel ve sesli uyarı eşikleri (hararet, akü gerilimi, devir) | Tamamlandı |
| **Aşama 8** | Dizel tüketim hesabı, depo dolum kayıtları, düzeltme katsayısı, ham veri kaydı (Room v4), dönem analiz grafikleri, JSON yedekten geri yükleme, eski veri temizleme, şasi numarası gizli hata günlüğü dışa aktarımı | Tamamlandı |
| **Aşama 9** | Salt okunur Deneysel Mod 22 ve Özel Ölçüm Kodu oluşturucu (`01`, `09`, `22` serbest; yazma/silme komutları engelli) | Tamamlandı |
| **Türkçe Terim Düzeltmesi** | Tüm kullanıcı arayüzünde otomotiv literatürüne uygun Türkçe karşılıklar (`dev/dk`, `km/sa`, Ortak yakıt hattı basıncı, Hava akışmetre, Emme manifoldu mutlak basıncı, Turbo doldurma basıncı, Akü gerilimi, Arıza anı kaydı, Motor arıza lambası, Şasi numarası, Yolculuk sayacı, Deneme modu, Düzeltme katsayısı, Ölçüm kodu, Başarılı / Kod 31) | Tamamlandı |
| **Aşama 10** | Son izin/gizlilik kontrolleri, `1.0.0` yayın sürümü, birim testleri ve imzalı APK / kurulum rehberi | Tamamlandı |

---

## 2. Görseller ve Kaynak Dosyalar

Yedek alındığında aşağıdaki tüm görseller proje içinde yer alır:

- **Sürüş ekranı referans tasarım görseli:** `public/assets/aistudio/image_561e638f.png`
- **Mavi Ford Fiesta ön görünüm görseli:** `app/src/main/res/drawable/fiesta_car_clean.png`
- **Uygulama simgesi ana çizimi:** `app/src/main/res/drawable/ic_fiesta_obd_art.png`
- **Uyarlanabilir uygulama simgesi (XML):**
  - `app/src/main/res/drawable/ic_launcher_foreground.xml`
  - `app/src/main/res/drawable/ic_launcher_background.xml`
  - `app/src/main/res/mipmap-anydpi-v26/`
  - `app/src/main/res/mipmap-mdpi/` … `mipmap-xxxhdpi/`
- **Metin kaynakları:** `app/src/main/res/values/strings.xml`
- **Özel yazı tipleri:** `app/src/main/res/font/`

---

## 3. Kod Klasör Yapısı

- **`app/src/main/java/com/example/MainActivity.kt`** — Uygulama giriş noktası ve izin akışları.
- **`app/src/main/java/com/example/obd/`** — Bluetooth SPP ve Deneme Modu iletişim katmanı:
  - `BluetoothSppTransport.kt`, `SimulatorObdTransport.kt`, `ObdTransport.kt`
  - `ObdConnectionManager.kt`, `ObdModels.kt`, `ObdParser.kt`, `ObdPidCatalog.kt`
  - `DtcCatalog.kt`, `CustomPidModels.kt`
- **`app/src/main/java/com/example/data/`** — Room veritabanı, yolculuk sayaçları, yakıt, arıza geçmişi, yedekleme ve dışa aktarım:
  - `FiestaDatabase.kt`, `TripDao.kt`, `TripEntities.kt`, `TripRepository.kt`
  - `DtcEntities.kt`, `DtcRepository.kt`, `FuelEntities.kt`, `RawObdLogEntities.kt`
  - `DataExporter.kt`, `DataImporter.kt`
- **`app/src/main/java/com/example/service/`**
  - `ObdRecordingService.kt` — Ekran kapalıyken kayıt için ön plan servisi.
- **`app/src/main/java/com/example/settings/`** — DataStore ayarları:
  - `AppearanceModels.kt`, `AppearanceRepository.kt`
  - `ConnectionPreferences.kt`, `CustomPidPreferences.kt`
  - `DashboardModels.kt`, `DashboardRepository.kt`, `FuelPreferences.kt`, `PermissionHelper.kt`
- **`app/src/main/java/com/example/ui/`** — Ekranlar, göstergeler, tema ve `MainViewModel.kt`:
  - `screens/`: `DriveScreen.kt`, `LiveDataScreen.kt`, `DtcScreen.kt`, `HistoryScreen.kt`, `SettingsScreen.kt`, `ConnectionCard.kt`, `AlertSettingsCard.kt`, `FuelSectionCards.kt`, `TripMeterCards.kt`, `AnalyticsCards.kt`, `ExperimentalPidSection.kt`
  - `components/`: `CockpitGauges.kt`, `CommonComponents.kt`, `DashboardEditorDialogs.kt`, `EditableMetricPod.kt`
- **`app/src/test/java/com/example/`** — Birim testleri:
  - `ObdParserTest.kt`, `TripAndExportTest.kt`, `DtcParserTest.kt`, `DashboardConfigTest.kt`, `FuelMathTest.kt`, `Stage8ArchiveTest.kt`, `Stage9CustomPidTest.kt`

---

## 4. İzinler ve Güvenlik Kuralları

- **İstenmeyen izinler:** İnternet, geniş depolama (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`), konum (`ACCESS_FINE_LOCATION`) ve reklam izinleri yoktur.
- **Kullanılan izinler:**
  - Android 11 ve altı: `BLUETOOTH`, `BLUETOOTH_ADMIN`
  - Android 12 ve üzeri: `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (`neverForLocation`)
  - Arka plan kaydı ve uyarılar: `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`
- **Arıza silme kilidi (`Mod 04`):** Yalnızca araç dururken (`0 km/sa`) ve motor kapalıyken (`0 dev/dk`), iki aşamalı onayla çalışır.
- **Özel ölçüm kodu güvenliği:** Yalnızca salt okunur `Mod 01`, `09`, `22` komutlarına izin verilir; yazma/silme/sıfırlama komutları engellenir.

---

## 5. İleride Düzenleme ve Yeniden Derleme

1. **GitHub veya ZIP üzerinden yedekleme:**
   - GitHub’a gönderdiğinde tüm kodlar, testler, simgeler ve `public/assets/aistudio/` görselleri sürüm geçmişiyle birlikte saklanır.
   - AI Studio menüsünden **ZIP olarak indir** seçeneğiyle de tüm projeyi bilgisayarına alabilirsin.
2. **Android Studio’da düzenleme:**
   - Klasörü Android Studio ile aç (`build.gradle.kts`, `settings.gradle.kts` ve `gradle/` dahil).
   - Testleri çalıştırmak için: `./gradlew :app:testDebugUnitTest`
   - İmzalı APK almak için: `Build › Generate Signed App Bundle / APK` (kendi `.jks` anahtarını ve şifresini güvenli sakla).
3. **Xiaomi Redmi Note 10S ayarları:**
   - Telefon Bluetooth ayarlarından `ELM327` adaptörünü eşleştir.
   - *Ayarlar › Uygulamalar › Fiesta OBD › Pil tasarrufu › Kısıtlama yok* seçeneğini aç.
