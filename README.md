# ASTRA TRADING DESK

Android tabanlı Binance Spot piyasa izleme ve teknik analiz terminali.

## Özellikler
- Binance public REST API ile canlı USDT spot piyasa verileri
- Hacme göre sıralı geniş piyasa listesi ve coin arama
- RSI(14), EMA(9/21/50), MACD(12/26/9), Bollinger Bands(20,2), hacim analizi
- AL / SAT / BEKLE karar motoru ve açıklanabilir puanlama
- Çoklu zaman dilimi seçimi (15m, 1h, 4h, 1d)
- İzleme listesi, sinyal geçmişi, alarm ve risk/pozisyon hesaplayıcı ekranları
- API anahtarı gerektirmeyen salt-okunur başlangıç modu

## Güvenlik
Bu sürüm gerçek emir göndermez ve API secret istemez. Sinyal puanı başarı olasılığı değildir; yatırım tavsiyesi veya getiri garantisi değildir. Kripto varlıklar yüksek risklidir.

## Derleme
Android Studio ile projeyi açın veya:
`gradle assembleDebug`

GitHub Actions, main dalına her push'ta debug APK üretip artifact olarak yükler.
