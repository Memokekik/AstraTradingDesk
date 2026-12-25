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

    /** Record the current decision and mature prior observations for this symbol. */
    public synchronized String observe(String symbol, String verdict, double price, int score, long candleCloseTime) {
        if (symbol == null || symbol.trim().isEmpty() || !positive(price)
                || candleCloseTime <= 0
                || (!"AL".equals(verdict) && !"SAT".equals(verdict))) return "";
        long now = candleCloseTime;
        JSONArray old = read();
        JSONArray kept = new JSONArray();
        int evaluatedNow = 0;

        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item == null) continue;
            String itemSymbol = item.optString("symbol", "");
            String decision = item.optString("decision", "");
            long storedCandleTime = item.optLong("candleTime", -1L);
            long ageMs = storedCandleTime > 0
                    ? now - storedCandleTime
                    : System.currentTimeMillis() - item.optLong("time", System.currentTimeMillis());
            if (!item.optBoolean("evaluated", false)
                    && itemSymbol.equalsIgnoreCase(symbol)
                    && ("AL".equals(decision) || "SAT".equals(decision))
                    && ageMs >= HORIZON_MS) {
                double entry = item.optDouble("price", 0);
                if (positive(entry)) {
                    double change = (price - entry) / entry * 100.0;
                    double directional = "AL".equals(decision) ? change : -change;
                    try {
                        item.put("evaluated", true);
                        item.put("returnPct", change);
                        item.put("directionalPct", directional);
                        item.put("netDirectionalPct", directional - ROUND_TRIP_FEE_PCT);
                        item.put("evaluatedAt", now);
                        evaluatedNow++;
                    } catch (org.json.JSONException ignored) { }
                }
            }
            kept.put(item);
        }

        JSONObject sample = new JSONObject();
        try {
            sample.put("symbol", symbol.toUpperCase(Locale.ROOT));
            sample.put("decision", verdict);
            sample.put("price", price);
            sample.put("score", score);
            sample.put("time", System.currentTimeMillis());
            sample.put("candleTime", candleCloseTime);
            sample.put("evaluated", false);
            // One observation per symbol per closed candle; repeated scans cannot duplicate it.
            boolean duplicateCandle = false;
            for (int i = 0; i < kept.length(); i++) {
                JSONObject prior = kept.optJSONObject(i);
                if (prior != null
                        && symbol.equalsIgnoreCase(prior.optString("symbol", ""))
                        && prior.optLong("candleTime", -1L) == candleCloseTime) {
                    duplicateCandle = true;
                    break;
                }
            }
            if (!duplicateCandle) kept.put(sample);
        } catch (Exception ignored) { }

        JSONArray trimmed = new JSONArray();
        int start = Math.max(0, kept.length() - MAX_SAMPLES);
        for (int i = start; i < kept.length(); i++) trimmed.put(kept.opt(i));
        prefs.edit().putString(KEY, trimmed.toString()).apply();

        if (evaluatedNow == 0) return "";
        return String.format(Locale.US,
                "%s: %d eski sinyal değerlendirildi. Ayrıntı için 'öğrenme performansı' komutunu kullan.",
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
            if (strength < 4) {
                weakN++; weakNet += net; if (net > 0) weakWins++;
            } else if (strength < 8) {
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
                        + "Zayıf (|puan| 0-3): %d örnek, net ort. %+.3f%%, pozitif %d/%d\n"
                        + "Orta (|puan| 4-7): %d örnek, net ort. %+.3f%%, pozitif %d/%d\n"
                        + "Güçlü (|puan| 8+): %d örnek, net ort. %+.3f%%, pozitif %d/%d\n\n"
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

    private static double average(double sum, int count) {
        return count == 0 ? 0.0 : sum / count;
    }

    private static boolean positive(double value) {
        return Double.isFinite(value) && value > 0;
    }
}
