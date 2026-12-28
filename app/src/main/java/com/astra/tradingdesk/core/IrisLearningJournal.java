package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/**
 * Local signal journal for IRIS. It does not train model weights or place orders.
 * Records closed-candle decisions and evaluates their direction after at least one hour.
 * All reported metrics are retrospective observations, not predictive probabilities.
 */
public final class IrisLearningJournal {
    private static final String PREFS = "iris_learning_journal";
    private static final String KEY = "samples";
    private static final int MAX_SAMPLES = 500;
    private static final long HORIZON_MS = 60L * 60L * 1000L;
    // Approximate round-trip fee assumption matching the paper book (0.10% per side).
    private static final double ROUND_TRIP_FEE_PCT = 0.20;
    private final SharedPreferences prefs;

    public IrisLearningJournal(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Record one decision per closed candle and evaluate it at the first available
     * closed candle at or after its one-hour horizon. This avoids scoring old signals
     * against an arbitrarily late scan price.
     */
    public synchronized String observe(String symbol, String verdict, double[] closes,
                                       long[] candleCloseTimes, int score) {
        if (symbol == null || symbol.trim().isEmpty() || closes == null
                || candleCloseTimes == null || closes.length == 0
                || closes.length != candleCloseTimes.length
                || (!"AL".equals(verdict) && !"SAT".equals(verdict))) return "";
        int last = closes.length - 1;
        double currentPrice = closes[last];
        long currentCandleTime = candleCloseTimes[last];
        if (!positive(currentPrice) || currentCandleTime <= 0) return "";

        JSONArray old = read();
        JSONArray kept = new JSONArray();
        int evaluatedNow = 0;
        long wallNow = System.currentTimeMillis();

        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item == null) continue;
            String itemSymbol = item.optString("symbol", "");
            String decision = item.optString("decision", "");
            if (!item.optBoolean("evaluated", false)
                    && itemSymbol.equalsIgnoreCase(symbol)
                    && ("AL".equals(decision) || "SAT".equals(decision))) {
                long entryCandleTime = item.optLong("candleTime", -1L);
                double exitPrice = 0.0;
                long exitCandleTime = 0L;
                if (entryCandleTime > 0) {
                    long horizon = entryCandleTime + HORIZON_MS;
                    int exitIndex = findFirstEligibleExitIndex(candleCloseTimes, closes, horizon);
                    if (exitIndex >= 0) {
                        exitPrice = closes[exitIndex];
                        exitCandleTime = candleCloseTimes[exitIndex];
                    }
                } else if (wallNow - item.optLong("time", wallNow) >= HORIZON_MS) {
                    // Legacy journal entries did not store candle timestamps.
                    exitPrice = currentPrice;
                    exitCandleTime = currentCandleTime;
                }
                double entryPrice = item.optDouble("price", 0.0);
                if (positive(entryPrice) && positive(exitPrice)) {
                    double rawReturn = (exitPrice - entryPrice) / entryPrice * 100.0;
                    double directional = "AL".equals(decision) ? rawReturn : -rawReturn;
                    try {
                        item.put("evaluated", true);
                        item.put("returnPct", rawReturn);
                        item.put("directionalPct", directional);
                        item.put("netDirectionalPct", directional - ROUND_TRIP_FEE_PCT);
                        item.put("evaluatedAt", wallNow);
                        item.put("exitPrice", exitPrice);
                        item.put("exitCandleTime", exitCandleTime);
                        evaluatedNow++;
                    } catch (org.json.JSONException ignored) { }
                }
            }
            kept.put(item);
        }

        boolean duplicateCandle = false;
        for (int i = 0; i < kept.length(); i++) {
            JSONObject prior = kept.optJSONObject(i);
            if (prior != null
                    && symbol.equalsIgnoreCase(prior.optString("symbol", ""))
                    && prior.optLong("candleTime", -1L) == currentCandleTime) {
                duplicateCandle = true;
                break;
            }
        }

        if (!duplicateCandle) {
            JSONObject sample = new JSONObject();
            try {
                sample.put("symbol", symbol.toUpperCase(Locale.ROOT));
                sample.put("decision", verdict);
                sample.put("price", currentPrice);
                sample.put("score", score);
                sample.put("time", wallNow);
                sample.put("candleTime", currentCandleTime);
                sample.put("evaluated", false);
                kept.put(sample);
            } catch (org.json.JSONException ignored) { }
        }

        JSONArray trimmed = new JSONArray();
        int first = Math.max(0, kept.length() - MAX_SAMPLES);
        for (int i = first; i < kept.length(); i++) trimmed.put(kept.opt(i));
        prefs.edit().putString(KEY, trimmed.toString()).apply();

        if (evaluatedNow == 0) return "";
        return String.format(Locale.US,
                "%s: %d eski sinyal, ilk uygun 1 saatlik kapanış fiyatıyla değerlendirildi. Ayrıntı için 'öğrenme performansı' komutunu kullan.",
                symbol, evaluatedNow);
    }

    public synchronized String getSummary() {
        JSONArray samples = read();
        int completed = 0, pending = 0, totalSignals = 0, grossWins = 0, netWins = 0;
        double grossSum = 0, netSum = 0, grossProfit = 0, grossLoss = 0;
        double bestNet = Double.NEGATIVE_INFINITY, worstNet = Double.POSITIVE_INFINITY;
        int weakN = 0, mediumN = 0, strongN = 0;
        double weakNet = 0, mediumNet = 0, strongNet = 0;
        int weakWins = 0, mediumWins = 0, strongWins = 0;

        for (int i = 0; i < samples.length(); i++) {
            JSONObject item = samples.optJSONObject(i);
            if (item == null) continue;
            String decision = item.optString("decision", "");
            if (!"AL".equals(decision) && !"SAT".equals(decision)) continue;
            totalSignals++;
            if (!item.optBoolean("evaluated", false)) { pending++; continue; }

            completed++;
            double gross = item.optDouble("directionalPct", 0.0);
            // Backward-compatible fallback for observations created before net metrics existed.
            double net = item.has("netDirectionalPct")
                    ? item.optDouble("netDirectionalPct", gross - ROUND_TRIP_FEE_PCT)
                    : gross - ROUND_TRIP_FEE_PCT;
            grossSum += gross;
            netSum += net;
            if (gross > 0) grossWins++;
            if (net > 0) { netWins++; grossProfit += net; }
            else grossLoss += Math.abs(net);
            bestNet = Math.max(bestNet, net);
            worstNet = Math.min(worstNet, net);

            int strength = Math.abs(item.optInt("score", 0));
            if (strength < 30) {
                weakN++; weakNet += net; if (net > 0) weakWins++;
            } else if (strength < 40) {
                mediumN++; mediumNet += net; if (net > 0) mediumWins++;
            } else {
                strongN++; strongNet += net; if (net > 0) strongWins++;
            }
        }

        if (completed == 0) {
            return String.format(Locale.US,
                    "IRIS ÖĞRENME GÜNLÜĞÜ\nKaydedilen AL/SAT sinyali: %d\nDeğerlendirme bekleyen: %d\nHenüz ölçülebilir sonuç yok. Sinyaller her kapanmış mum için bir kez kaydedilir ve en az 1 saat sonraki kapanmış mumda değerlendirilir.",
                    totalSignals, pending);
        }

        String profitFactor = grossLoss > 0
                ? String.format(Locale.US, "%.2f", grossProfit / grossLoss)
                : (grossProfit > 0 ? "zarar yok" : "—");
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.US,
                "IRIS PAPER PERFORMANS\nDeğerlendirilen AL/SAT: %d / Bekleyen: %d\n"
                        + "Brüt yön doğruluğu: %d/%d (%.1f%%)\n"
                        + "Varsayımsal komisyon sonrası yön doğruluğu: %d/%d (%.1f%%)\n"
                        + "Ortalama brüt yönsel hareket: %+.3f%%\n"
                        + "Ortalama net yönsel hareket: %+.3f%%\n"
                        + "Net kâr faktörü (yönsel): %s\n"
                        + "En iyi / en kötü net gözlem: %+.3f%% / %+.3f%%\n"
                        + "Komisyon varsayımı: %.2f%% gidiş-dönüş; kayma ve spread hariç.\n\n"
                        + "PUAN GÜCÜNE GÖRE\n"
                        + "Temel (|puan| 22-29): %d örnek, net ort. %+.3f%%, pozitif %d/%d\n"
                        + "Orta (|puan| 30-39): %d örnek, net ort. %+.3f%%, pozitif %d/%d\n"
                        + "Güçlü (|puan| 40+): %d örnek, net ort. %+.3f%%, pozitif %d/%d\n\n"
                        + "Bu veriler geçmiş sinyal gözlemleridir; kalibre edilmiş başarı olasılığı veya gerçek portföy getirisi değildir. Yeterli örnek oluşmadan gruplar karşılaştırılmamalıdır.",
                completed, pending,
                grossWins, completed, grossWins * 100.0 / completed,
                netWins, completed, netWins * 100.0 / completed,
                grossSum / completed, netSum / completed, profitFactor,
                bestNet, worstNet, ROUND_TRIP_FEE_PCT,
                weakN, average(weakNet, weakN), weakWins, weakN,
                mediumN, average(mediumNet, mediumN), mediumWins, mediumN,
                strongN, average(strongNet, strongN), strongWins, strongN));
        return out.toString();
    }

    public synchronized int getSampleCount() { return read().length(); }

    private JSONArray read() {
        try { return new JSONArray(prefs.getString(KEY, "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }

    /** Returns the first chronological closed candle at/after the horizon with a valid price. */
    static int findFirstEligibleExitIndex(long[] candleCloseTimes, double[] closes, long horizon) {
        if (candleCloseTimes == null || closes == null || candleCloseTimes.length != closes.length
                || horizon <= 0) return -1;
        for (int i = 0; i < candleCloseTimes.length; i++) {
            if (candleCloseTimes[i] >= horizon && positive(closes[i])) return i;
        }
        return -1;
    }

    private static double average(double sum, int count) {
        return count == 0 ? 0.0 : sum / count;
    }

    private static boolean positive(double value) {
        return Double.isFinite(value) && value > 0;
    }
}
