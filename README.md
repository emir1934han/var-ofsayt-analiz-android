# Match Analyzer (Android)

Futbol maç kesitlerinden oyuncu koşu hızı, şut hızı ve 2D taktik radar verilerini görüntüleyen Kotlin tabanlı Android istemci uygulaması. Görüntü işleme analizleri `match-vision-backend` servisi üzerinden yürütülür.

## Mimari ve Ekranlar
- `MainActivity` / `HomeFragment`: Ana menü ve ekran yönlendirmeleri.
- `AnalyzeActivity`: Video kesiti seçimi, analiz sonuçları ve 2D radar görünümü.
- `HistoryActivity`: Kayıtlı analiz geçmişinin listelenmesi.
- `QRReadActivity`: Paylaşılan analiz özetlerinin QR kod üzerinden okunması.
- `model/MatchAnalysis.kt`: Analiz verileri için temel veri modeli.

## Gereksinimler
- Android Studio (Kotlin DSL)
- Android SDK API 24+