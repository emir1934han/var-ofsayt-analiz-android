# VAR Ofsayt Analiz (Android)

Maç ekran görüntüleri üzerinden ofsayt çizgisi oluşturma, santimetre bazlı mesafe hesaplama ve pozisyon inceleme uygulaması. Çizim ve ince ayar kolaylığı için tüm ekranlar yatay (landscape) olarak çalışır.

## Özellikler

- Galeriden maç fotoğrafı yükleme veya uygulama içi demo sahnesi ile test etme
- 2 paralel saha çizgisi (ufuk noktası) ve 4 köşe ceza sahası (homography) kalibrasyon modları
- Yeşil saha alanını ayıran çim maskeleme seçeneği
- İki parmakla yakınlaştırma ve kaydırma desteği
- Nokta sürüklerken ve 1 piksel ince ayar tuşlarını kullanırken otomatik açılan büyüteç
- Dikey omuz kılavuz çizgisi ve boy ayarı
- Hücum yönüne göre güncellenen 2D saha konum radarı
- Analiz sonuçlarını ve oluşturulan PNG raporunu SQLite veritabanına kaydetme
- Kayıtlı analizlerde rapor görselini tam ekran yakınlaştırarak inceleme ve PNG olarak indirme
- Rapor görsellerini QR kod ile paylaşma ve kamera üzerinden okuma
- Rastgele gelen pozisyonlarla oynanan VAR tahmin oyunu modu

## Kullanılan Teknolojiler

- Kotlin
- Android SDK (Custom View, Canvas, Matrix)
- SQLite
- ZXing (QR kod oluşturma ve okuma)

## Kurulum

Projeyi Android Studio ile açıp Gradle eşitlemesi tamamlandıktan sonra emülatör veya Android cihaz üzerinde doğrudan çalıştırabilirsiniz.