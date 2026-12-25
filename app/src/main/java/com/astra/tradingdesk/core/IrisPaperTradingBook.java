package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.List;
import java.util.Locale;

/**
 * Persistent local-only paper trading adapter for IRIS signals.
 * No exchange client, API key, or real-order capability is present.
 */
public final class IrisPaperTradingBook {
    private static final String PREFS = "iris_paper_book";
    private static final String KEY_STATE = "state";
    private static final double STARTING_RISK_USDT = 1.0;
    private static final double MAX_NOTIONAL_USDT = 100.0;
    private static final double FEE_PERCENT = 0.10;
    private static final int MAX_OPEN_POSITIONS = 5;

    private final SharedPreferences prefs;
    private final PaperTradingEngine engine = new PaperTradingEngine();

    public IrisPaperTradingBook(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        engine.restoreState(prefs.getString(KEY_STATE, ""));
    }

    /** Apply a closed-candle signal to the local simulation only. */
    public synchronized String observe(String symbol, String verdict,
                                       double[] high, double[] low, double[] close) {
        if (symbol == null || close == null || close.length < 16
                || high == null || low == null || high.length != close.length || low.length != close.length)
            return "Demo: veri yetersiz; işlem açılmadı.";

        double price = close[close.length - 1];
        if (!Double.isFinite(price) || price <= 0) return "Demo: geçersiz fiyat; işlem açılmadı.";

        // Existing positions are marked and stop/target exits are processed first.
        List<PaperTradingEngine.Position> autoClosed = engine.updatePrice(symbol, price);
        boolean manuallyClosed = false;
        if ("SAT".equals(verdict)) {
            for (PaperTradingEngine.Position p : engine.getPositions()) {
                if (!p.isClosed() && p.symbol.equalsIgnoreCase(symbol)) {
                    engine.close(p, price);
                    manuallyClosed = true;
                }
            }
        }

        String action = "";
        if ("AL".equals(verdict) && !hasOpenPosition(symbol) && openCount() < MAX_OPEN_POSITIONS) {
            double atr = atr(high, low, close, 14);
            double stop = price - 1.5 * atr;
            double target = price + 3.0 * atr;
            if (Double.isFinite(atr) && atr > 0 && stop > 0 && target > price) {
                double riskSizedQty = STARTING_RISK_USDT / (price - stop);
                double notionalCappedQty = MAX_NOTIONAL_USDT / price;
                double quantity = Math.min(riskSizedQty, notionalCappedQty);
                if (Double.isFinite(quantity) && quantity > 0) {
                    engine.openLong(symbol, quantity, price, stop, target, FEE_PERCENT);
                    action = String.format(Locale.US,
                            "Demo AL açıldı: %s | giriş %.8f | stop %.8f | hedef %.8f | miktar %.8f | azami planlı risk %.2f USDT | komisyon %.2f%%.",
                            symbol, price, stop, target, quantity,
                            (price - stop) * quantity, FEE_PERCENT);
                }
            }
        } else if ("AL".equals(verdict) && openCount() >= MAX_OPEN_POSITIONS && !hasOpenPosition(symbol)) {
            action = "Demo AL atlandı: açık pozisyon sınırı dolu.";
        }

        persist();
        if (!action.isEmpty()) return action;
        if (!autoClosed.isEmpty()) return "Demo pozisyonu otomatik kapandı (stop/hedef): " + symbol;
        if (manuallyClosed) return "Demo SAT: " + symbol + " pozisyonu sinyalle kapatıldı.";
        return "";
    }

    public synchronized String getSummary() {
        int open = 0;
        double unrealized = 0;
        List<PaperTradingEngine.Position> positions = engine.getPositions();
        for (PaperTradingEngine.Position p : positions) {
            if (!p.isClosed()) { open++; unrealized += p.getUnrealizedPnl(); }
        }
        PaperPerformanceStats stats = PaperPerformanceStats.calculate(positions, 1000.0);
        String factor = Double.isInfinite(stats.profitFactor) ? "infinity"
                : String.format(Locale.US, "%.2f", stats.profitFactor);
        return String.format(Locale.US,
                "IRIS DEMO PORTFOYU (GERCEK EMIR YOK)\\nAcik pozisyon: %d/%d\\nKapanan demo islem: %d\\nGerceklesen demo K/Z: %+.4f USDT\\nAcik pozisyonlarin tahmini K/Z: %+.4f USDT\\nKazanma orani: %.1f%% (%d kazanc / %d kayip)\\nOrtalama kazanc: %+.4f USDT\\nOrtalama kayip: %+.4f USDT\\nKar faktoru: %s\\nIslem basi beklenti: %+.4f USDT\\nMaksimum dusus: %.2f%%\\nPerformans baslangic bakiyesi: 1000.00 USDT\\nSanal islem basi planli risk: %.2f USDT\\nAzami pozisyon buyuklugu: %.2f USDT\\nKomisyon varsayimi: %.2f%% (alis ve satis)",
                open, MAX_OPEN_POSITIONS, stats.closedTrades, engine.getRealizedTotal(), unrealized,
                stats.winRatePercent, stats.wins, stats.losses, stats.averageWin, stats.averageLoss,
                factor, stats.expectancy, stats.maxDrawdownPercent,
                STARTING_RISK_USDT, MAX_NOTIONAL_USDT, FEE_PERCENT);
    }

    private boolean hasOpenPosition(String symbol) {
        for (PaperTradingEngine.Position p : engine.getPositions())
            if (!p.isClosed() && p.symbol.equalsIgnoreCase(symbol)) return true;
        return false;
    }

    private int openCount() {
        int count = 0;
        for (PaperTradingEngine.Position p : engine.getPositions()) if (!p.isClosed()) count++;
        return count;
    }

    private void persist() {
        prefs.edit().putString(KEY_STATE, engine.exportState()).apply();
    }

    private static double atr(double[] high, double[] low, double[] close, int period) {
        int end = close.length - 1;
        int start = Math.max(1, end - period + 1);
        double sum = 0;
        int count = 0;
        for (int i = start; i <= end; i++) {
            double tr = Math.max(high[i] - low[i],
                    Math.max(Math.abs(high[i] - close[i - 1]), Math.abs(low[i] - close[i - 1])));
            if (!Double.isFinite(tr) || tr < 0) return Double.NaN;
            sum += tr;
            count++;
        }
        return count == 0 ? Double.NaN : sum / count;
    }
}
