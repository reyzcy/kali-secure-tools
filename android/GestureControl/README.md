# Gesture Control (Android)

Telefonun ön kamerasıyla eldeki hareketleri algılayıp ekrana dokunmadan
kaydırma (pan) ve yakınlaştırma/uzaklaştırma (zoom) yapan, tamamen telefon
üzerinde çalışan native Android uygulaması. `tools/gesture_control.py`
(masaüstü) ile aynı jest mantığını kullanır, ama Android'de sistem geneli
fare imleci olmadığı için PyAutoGUI yerine uygulama içindeki bir görüntüyü
(`PanZoomView`) kontrol eder.

## Jestler

- **Tek el**: işaret parmağı ucu ile başparmağı birbirine yaklaştır (pinch)
  ve eli hareket ettir — görüntü elinle birlikte kayar (sürükle-bırak gibi).
- **İki el**: iki elin işaret parmağı arasındaki mesafeyi aç/kapat —
  açmak yakınlaştırır (zoom in), kapatmak uzaklaştırır (zoom out). Iron
  Man'in hologramı elleriyle tutup çekmesi gibi.

Ekranda ayrıca küçük bir kamera önizlemesi gösterilir (elinizi kadrajda
tutmanız için), ama uygulamanın kendisi dokunmatik girdiyi kullanmaz.

## Mimari

- **CameraX** (`camera-core`/`camera-camera2`/`camera-lifecycle`/`camera-view`)
  ön kameradan kare akışı sağlar.
- **MediaPipe Tasks Vision `HandLandmarker`** (`LIVE_STREAM` modu) her kareyi
  işleyip 21 nokta el iskeleti çıkarır.
- **`GestureController`** iskelet noktalarından pan/zoom olaylarını üretir
  (masaüstü Python aracındaki mantığın birebir Kotlin karşılığı).
- **`PanZoomView`** dokunmatik girdiyi yok sayan, sadece `panBy()`/`zoomBy()`
  ile kontrol edilen özel bir `View`.
- **`ModelDownloader`** `hand_landmarker.task` modelini (~10 MB) ilk
  çalıştırmada Google'ın resmi MediaPipe model deposundan indirip
  `filesDir` içine önbelleğe alır — model APK/repo içine gömülü değildir.

## Hazır APK (Android Studio kurmadan)

`.github/workflows/android-build.yml` her `android/GestureControl/**`
değişikliğinde otomatik olarak debug APK derler. Kurmak için:

1. GitHub'da bu deponun **Actions** sekmesine gidin, en son **Android
   Build** çalıştırmasını açın.
2. **Artifacts** bölümünden `gesture-control-debug-apk` dosyasını indirin
   (bir `.zip` içinde `app-debug.apk` bulunur).
3. Telefonunuzda "Bilinmeyen kaynaklardan yükleme" iznini açıp APK'yı
   kurun.

## Android Studio ile derleme ve çalıştırma

1. Bu klasörü (`android/GestureControl`) Android Studio'da açın (Giraffe
   veya daha yeni bir sürüm önerilir). Studio, Gradle wrapper'ı otomatik
   ekleyip senkronize edecektir.
2. Telefonunuzu USB ile bağlayın (geliştirici seçenekleri + USB hata
   ayıklama açık) veya bir emülatör kullanın — **ön kameralı gerçek bir
   cihaz önerilir**, emülatörde el jestleri test edilemez.
3. Run ▶ ile yükleyin. İlk açılışta kamera izni istenir, ardından el
   algılama modeli indirilir (internet gerekir).
4. Elinizi ön kameraya gösterip jestleri deneyin.

> Not: Bu proje geliştirilen ortamda (bu sandbox) Android SDK/emülatör
> bulunmuyor, bu yüzden yerelde derlenip cihazda çalıştırılamadı. Ancak
> GitHub Actions üzerinde hem birim testleri hem de `assembleDebug` gerçek
> bir Android SDK ile başarıyla derlenip geçti (bkz. Actions sekmesi) —
> yani kod gerçekten derleniyor. Gerçek kamera/el jesti davranışı ise ancak
> fiziksel bir cihazda test edilebilir.

## Birim testleri

`GestureController` (pan/zoom karar mantığı) MediaPipe'ın kendi tiplerinden
bağımsız, sade `NormalizedPoint` listeleri üzerinde çalışacak şekilde
tasarlandı — böylece Android SDK/kamera olmadan, düz JUnit ile test
edilebiliyor. Testler `app/src/test/.../GestureControllerTest.kt` içinde:
pinch ile sürükleme, pinch olmadan sürüklememe, iki elle yakınlaştırma/
uzaklaştırma ve el sayısı değiştiğinde durumun sıfırlanması senaryolarını
kapsıyor. CI, APK'yı derlemeden önce `./gradlew testDebugUnitTest` ile bu
testleri çalıştırıyor; testler geçmezse APK üretilmiyor.

## Yapılandırılabilir parametreler

`GestureController` içindeki sabitler:

| Sabit | Açıklama | Varsayılan |
| --- | --- | --- |
| `SMOOTHING_ALPHA` | İmleç/pan yumuşatma katsayısı | `0.5f` |
| `PINCH_THRESHOLD` | Pinch/tıklama için normalize mesafe | `0.06f` |
| `ZOOM_DELTA_THRESHOLD` | Bir zoom adımını tetiklemek için gereken mesafe değişimi | `0.015f` |
| `ZOOM_SENSITIVITY` | Zoom hassasiyeti çarpanı | `4f` |
