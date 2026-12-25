package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/**
 * Local signal journal for IRIS. It does not train model weights or place orders.
 * It records closed-candle decisions and evaluates AL/SELL direction after one hour
 * using the next observed closed-candle price. Statistics are descriptive, not predictive.
 */
public final class IrisLearningJournal {
    private static final String PREFS = "iris_learning_journal";
    private static final String KEY = "samples";
    private static final int MAX_SAMPLES = 500;
    private static final long HORIZON_MS = 60L * 60L * 1000L;
    private final SharedPreferences prefs;

    public IrisLearningJournal(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Record the current decision and mature prior observations for this symbol. */
    public synchronized String observe(String symbol, String verdict, double price, int score) {
        if (symbol == null || symbol.trim().isEmpty() || !positive(price)) return "";
        long now = System.currentTimeMillis();
        JSONArray old = read();
        JSONArray kept = new JSONArray();
        int evaluatedNow = 0;
        int wins = 0;
        int losses = 0;
        double sumReturn = 0.0;
        int completed = 0;

        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item == null) continue;
            String itemSymbol = item.optString("symbol", "");
            String decision = item.optString("decision", "");
            if (!item.optBoolean("evaluated", false)
                    && itemSymbol.equalsIgnoreCase(symbol)
                    && ("AL".equals(decision) || "SAT".equals(decision))
                    && now - item.optLong("time", now) >= HORIZON_MS) {
                double entry = item.optDouble("price", 0);
                double change = (price - entry) / entry * 100.0;
                double directional = "AL".equals(decision) ? change : -change;
                try {
                    item.put("evaluated", true);
                    item.put("returnPct", change);
                    item.put("directionalPct", directional);
                    item.put("evaluatedAt", now);
                    evaluatedNow++;
                } catch (org.json.JSONException ignored) { }
            }
            if (item.optBoolean("evaluated", false)
                    && ("AL".equals(item.optString("decision")) || "SAT".equals(item.optString("decision")))) {
                completed++;
                double directional = item.optDouble("directionalPct", 0);
                sumReturn += directional;
                if (directional > 0) wins++; else losses++;
            }
            kept.put(item);
        }

        JSONObject sample = new JSONObject();
        try {
            sample.put("symbol", symbol.toUpperCase(Locale.ROOT));
            sample.put("decision", verdict);
            sample.put("price", price);
            sample.put("score", score);
            sample.put("time", now);
            sample.put("evaluated", false);
            kept.put(sample);
        } catch (Exception ignored) { }

        JSONArray trimmed = new JSONArray();
        int start = Math.max(0, kept.length() - MAX_SAMPLES);
        for (int i = start; i < kept.length(); i++) trimmed.put(kept.opt(i));
        prefs.edit().putString(KEY, trimmed.toString()).apply();

        if (evaluatedNow == 0) return "";
        double winRate = completed == 0 ? 0 : wins * 100.0 / completed;
        double average = completed == 0 ? 0 : sumReturn / completed;
        return String.format(Locale.US,
                "%s: %d eski sinyal değerlendirildi. IRIS demo günlüğü (AL/SAT, %d örnek): yön doğru %d/%d (%.1f%%), ortalama yönsel hareket %+.3f%%. Bu geçmiş ölçümüdür; gelecek başarı olasılığı değildir.",
                symbol, evaluatedNow, completed, wins, completed, winRate, average);
    }

    public synchronized String getSummary() {
        JSONArray samples = read();
        int completed = 0, wins = 0, pending = 0, totalSignals = 0;
        double total = 0.0;
        for (int i = 0; i < samples.length(); i++) {
            JSONObject item = samples.optJSONObject(i);
            if (item == null) continue;
            String decision = item.optString("decision", "");
            if (!"AL".equals(decision) && !"SAT".equals(decision)) continue;
            totalSignals++;
            if (!item.optBoolean("evaluated", false)) pending++;
            else {
                completed++;
                double directional = item.optDouble("directionalPct", 0.0);
                total += directional;
                if (directional > 0) wins++;
            }
        }
        if (completed == 0) {
            return String.format(Locale.US,
                    "IRIS öğrenme günlüğünde %d AL/SAT örneği var; %d tanesi bir saatlik değerlendirme bekliyor. Henüz ölçülebilir sonuç yok. Yeni taramalarla kayıt birikecek.",
                    totalSignals, pending);
        }
        return String.format(Locale.US,
                "IRIS PAPER PERFORMANS\nDeğerlendirilen AL/SAT sinyali: %d\nYön doğru: %d/%d (%.1f%%)\nOrtalama yönsel fiyat hareketi: %+.3f%%\nDeğerlendirme bekleyen: %d\n\nBu istatistikler geçmiş gözlemlerdir; kalibre edilmiş başarı olasılığı veya kâr garantisi değildir. Komisyon/kayma dahil değildir.",
                completed, wins, completed, wins * 100.0 / completed, total / completed, pending);
    }

    public synchronized int getSampleCount() { return read().length(); }

    private JSONArray read() {
        try { return new JSONArray(prefs.getString(KEY, "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }

    private static boolean positive(double value) {
        return Double.isFinite(value) && value > 0;
    }
}
