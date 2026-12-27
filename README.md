# IRIS TRADING DESK

Android tabanlı Binance Spot piyasa izleme ve teknik analiz terminali.

## Mevcut özellikler
- Binance public REST API üzerinden USDT spot paritelerini hacme göre sıralama (en fazla 500 gösterim)
- Piyasa arama ve 30 saniyelik fiyat yenileme
- RSI(14), EMA(9/21/50), MACD(12/26/9), Bollinger Bands(20,2) ve hacim oranı
- Kapanmış mumlarla analiz; açık olan son mum hesaplamaya dahil edilmez
- AL / SAT / BEKLE teknik puanı; puan başarı olasılığı değildir
- 15m, 1h, 4h ve 1d zaman dilimi seçimi
- Hacme göre ilk 20 USDT paritesini sırayla analiz eden tarayıcı
- Kural tabanlı çift tepe / çift dip formasyon uyarısı
- Cihazda saklanan izleme listesi ve demo portföy
- Sanal spot pozisyon, stop/hedef tetikleme, tahmini net P/L ve manuel kapatma
- Komisyon/kayma payı içeren pozisyon boyutlandırma
- Android bildirim izni verilirse analiz ekranında üretilen AL/SAT sinyalleri için bildirim

## Sınırlar
- Uygulama gerçek emir göndermez; API key veya secret istemez.
- Demo işlemler sanaldır. Fiyatlar, uygulama açıkken 30 saniyelik piyasa yenilemesiyle güncellenir.
- Tarama, hacme göre ilk 20 USDT paritesiyle sınırlıdır; 500 paritenin tamamına mum isteği göndermez.
- Bildirimler şu an uygulama açıkken analiz başlatıldığında üretilir; arka plan tarama servisi bulunmaz.
- Çift tepe/dip tespiti kural tabanlıdır ve kesin formasyon/gelecek fiyat garantisi değildir.
- Teknik puanlar yatırım tavsiyesi, başarı yüzdesi veya getiri garantisi değildir. Kripto varlıklar yüksek risklidir.

## IRIS-AI hesap güvenliği
- IRIS-AI hesabı kullanıcı adı ve parola ile açılır; yeni hesap kaydı sunucu kayıt anahtarı ister.
- Parola uygulamada saklanmaz. Sunucudan alınan kısa ömürlü erişim token'ı Android Keystore ile şifrelenir.
- Sohbet istekleri kullanıcıya ait Bearer token ile doğrulanır; eski ortak sunucu anahtarı Android istemcisinde hesap kimliği yerine kullanılmaz.
- Erişim token'ı 15 dakika geçerlidir. Süresi dolduğunda kullanıcı yeniden giriş yapmalıdır; otomatik yenileme/şifre sıfırlama henüz sunucu tarafında bulunmaz.
- Güvenli hesap sürümüne geçiş, IRIS-AI sunucusunun kimlik doğrulama kodu ile birlikte yapılmalıdır. Sunucu güncellenmeden bu Android dalını dağıtma.
- Oturum kapatma token'ı cihazdan siler; sunucu tarafı oturum iptali henüz desteklenmez.

## Derleme ve test
`gradle testDebugUnitTest`
`gradle assembleDebug`

GitHub Actions her yeni commit'te testleri çalıştırır ve başarılıysa debug APK artifact'i üretir.


## Research and validation
- The Price Action engine analyzes closed OHLCV candles; it is heuristic and does not predict returns.
- The backtest engine is long-only spot, enters at the next candle open after a close-confirmed signal, charges fees/slippage, and assumes stop-first if stop and target are both touched in one candle.
- Backtest results are historical simulations, not forecasts. Use realistic exchange fees, slippage, and out-of-sample data.
- Run unit tests with `gradle testDebugUnitTest` and build with `gradle assembleDebug`.


## Son arayüz güncellemesi (2026-12-24)
- Backtest sonuçlarına işlem bazlı sermaye eğrisi ve son işlemler listesi eklendi.
- Backtest yalnızca kapanmış Binance mumlarını kullanır.
- Android adaptive launcher icon yapılandırıldı.
- Gerçek borsa emirleri bu sürümde devre dışıdır; demo işlemler yereldir.
