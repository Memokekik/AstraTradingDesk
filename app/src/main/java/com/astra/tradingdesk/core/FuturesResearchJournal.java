package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import java.util.Date;
import java.text.SimpleDateFormat;

/**
 * Persistent record of IRIS historical research runs.
 * This is an evidence log, not model-weight training or a profitability guarantee.
 */
public final class FuturesResearchJournal {
    private static final String PREFS = "iris_futures_research";
    private static final String KEY = "observations";
    private static final int MAX_OBSERVATIONS = 600;
    private final SharedPreferences prefs;

    public FuturesResearchJournal(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized void record(String symbol, String direction, int score, int days,
                                    int trades, double netPnl, double profitFactor,
                                    double maxDrawdownPct, double winRatePct, long testedAt) {
        if (symbol == null || !symbol.matches("[A-Z0-9]{2,20}USDT")
                || (!"LONG".equals(direction) && !"SHORT".equals(direction))
                || (days != 30 && days != 60 && days != 90)
                || trades < 0 || !Double.isFinite(netPnl)
                || !Double.isFinite(maxDrawdownPct) || maxDrawdownPct < 0
                || !Double.isFinite(winRatePct) || winRatePct < 0 || winRatePct > 100
                || testedAt <= 0) return;
        JSONArray old = read();
        JSONArray kept = new JSONArray();
        // One observation per symbol/direction/window/run timestamp.
        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item == null) continue;
            if (symbol.equals(item.optString("symbol"))
                    && direction.equals(item.optString("direction"))
                    && days == item.optInt("days")
                    && testedAt == item.optLong("testedAt")) continue;
            kept.put(item);
        }
        JSONObject sample = new JSONObject();
        try {
            sample.put("symbol", symbol);
            sample.put("direction", direction);
            sample.put("score", score);
            sample.put("days", days);
            sample.put("trades", trades);
            sample.put("netPnl", netPnl);
            sample.put("profitFactor", Double.isFinite(profitFactor) ? profitFactor : -1.0);
            sample.put("maxDrawdownPct", maxDrawdownPct);
            sample.put("winRatePct", winRatePct);
            sample.put("testedAt", testedAt);
            kept.put(sample);
        } catch (org.json.JSONException ignored) { return; }
        JSONArray trimmed = new JSONArray();
        int first = Math.max(0, kept.length() - MAX_OBSERVATIONS);
        for (int i = first; i < kept.length(); i++) trimmed.put(kept.opt(i));
        prefs.edit().putString(KEY, trimmed.toString()).apply();
    }

    public synchronized int getObservationCount() { return read().length(); }

    /** Returns retrospective summary grouped by 30/60/90-day windows. */
    public synchronized String getSummary() {
        JSONArray rows = read();
        if (rows.length() == 0) {
            return "Henüz kayıtlı tarihsel araştırma yok. IRIS her otomatik taramada sonuçları burada biriktirecek.";
        }
        int[] count = new int[3], positive = new int[3], negative = new int[3];
        double[] pnl = new double[3], drawdown = new double[3];
        long latest = 0;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            int index = row.optInt("days") == 30 ? 0 : row.optInt("days") == 60 ? 1 : row.optInt("days") == 90 ? 2 : -1;
            if (index < 0) continue;
            double net = row.optDouble("netPnl", 0);
            count[index]++;
            pnl[index] += net;
            drawdown[index] += row.optDouble("maxDrawdownPct", 0);
            if (net > 0) positive[index]++;
            else if (net < 0) negative[index]++;
            latest = Math.max(latest, row.optLong("testedAt", 0));
        }
        StringBuilder out = new StringBuilder("IRIS ARAŞTIRMA HAFIZASI\n");
        out.append("Kaydedilen dönem testi: ").append(rows.length()).append("\n");
        int[] windows = {30, 60, 90};
        for (int i = 0; i < windows.length; i++) {
            out.append(String.format(Locale.US, "%dg: %d test • ort. net %+.2f USDT • pozitif %d / negatif %d • ort. DD %.2f%%\n",
                    windows[i], count[i], count[i] == 0 ? 0 : pnl[i] / count[i],
                    positive[i], negative[i], count[i] == 0 ? 0 : drawdown[i] / count[i]));
        }
        out.append("Son kayıt: ").append(latest > 0 ? latest : 0).append("\n")
                .append("Not: Sonuçlar geçmiş simülasyonlardır; ileriye dönük başarı garantisi değildir. Otomatik strateji değişimi için henüz yeterli bağımsız örnek şartı uygulanıyor.");
        return out.toString();
    }

    private JSONArray read() {
        try { return new JSONArray(prefs.getString(KEY, "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }
}
