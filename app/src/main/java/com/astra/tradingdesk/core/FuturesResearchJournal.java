package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.HashSet;
import java.util.Set;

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
        // Keep only the latest observation per symbol/direction/window/calendar day.
        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item == null) continue;
            if (symbol.equals(item.optString("symbol"))
                    && direction.equals(item.optString("direction"))
                    && days == item.optInt("days")
                    && utcDay(testedAt) == utcDay(item.optLong("testedAt"))) continue;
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
        out.append("Son kayıt: ").append(latest > 0 ? new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US).format(new Date(latest)) : "—").append("\n")
                .append("Not: Sonuçlar geçmiş simülasyonlardır; ileriye dönük başarı garantisi değildir. Otomatik strateji değişimi için henüz yeterli bağımsız örnek şartı uygulanıyor.");
        return out.toString();
    }



    /**
     * Human-readable, retrospective 30-day directional diagnostics.
     * Requires at least five distinct research days and 25 trades before labeling a side.
     * This is advisory only and never changes signal generation or trading permissions.
     */
    public synchronized String getDirectionalInsights() {
        JSONArray rows = read();
        class Aggregate {
            int observations, trades, positive, negative;
            double net, drawdown;
            final Set<Long> days = new HashSet<>();
        }
        java.util.Map<String, Aggregate> grouped = new java.util.HashMap<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || row.optInt("days") != 30) continue;
            String symbol = row.optString("symbol", "");
            String direction = row.optString("direction", "");
            if (symbol.isEmpty() || (!"LONG".equals(direction) && !"SHORT".equals(direction))) continue;
            String key = symbol + "|" + direction;
            Aggregate a = grouped.get(key);
            if (a == null) { a = new Aggregate(); grouped.put(key, a); }
            double pnl = row.optDouble("netPnl", 0);
            a.observations++;
            a.trades += Math.max(0, row.optInt("trades", 0));
            a.net += pnl;
            a.drawdown += row.optDouble("maxDrawdownPct", 0);
            if (pnl > 0) a.positive++; else if (pnl < 0) a.negative++;
            long ts = row.optLong("testedAt", 0);
            if (ts > 0) a.days.add(utcDay(ts));
        }
        java.util.List<String> weak = new java.util.ArrayList<>();
        java.util.List<String> strong = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, Aggregate> entry : grouped.entrySet()) {
            Aggregate a = entry.getValue();
            if (a.days.size() < 5 || a.trades < 25) continue;
            double positiveRatio = a.observations == 0 ? 0 : (double) a.positive / a.observations;
            String label = entry.getKey() + " • ort. " + String.format(Locale.US, "%+.2f", a.net / a.observations)
                    + " USDT/test • " + a.trades + " işlem • " + a.days.size() + " gün";
            if (a.net < 0 && positiveRatio < 0.5) weak.add(label);
            else if (a.net > 0 && positiveRatio >= 0.6) strong.add(label);
        }
        weak.sort((x, y) -> Double.compare(parseInsightPnl(x), parseInsightPnl(y)));
        strong.sort((x, y) -> Double.compare(parseInsightPnl(y), parseInsightPnl(x)));
        StringBuilder out = new StringBuilder("YÖNSEL ÖĞRENME NOTLARI (30g)\n");
        if (weak.isEmpty() && strong.isEmpty()) {
            return out.append("Henüz sınıflandırma için yeterli bağımsız gün/işlem yok. En az 5 farklı gün ve 25 işlem bekleniyor.").toString();
        }
        if (!weak.isEmpty()) {
            out.append("ZAYIF GEÇMİŞ • ").append(String.join(" | ", weak.subList(0, Math.min(3, weak.size())))).append("\n");
        }
        if (!strong.isEmpty()) {
            out.append("OLUMLU GEÇMİŞ • ").append(String.join(" | ", strong.subList(0, Math.min(3, strong.size())))).append("\n");
        }
        return out.append("Bu notlar geçmiş 30g simülasyonlarını özetler; sinyalleri otomatik değiştirmez ve gelecek performansı göstermez.").toString();
    }

    private static double parseInsightPnl(String label) {
        try {
            int start = label.indexOf("ort. ") + 5;
            int end = label.indexOf(" USDT/test");
            return Double.parseDouble(label.substring(start, end).replace("+", ""));
        } catch (Exception ignored) { return 0; }
    }

    /** Compares the latest five 30-day research observations with the preceding five distinct days. */
    public synchronized String getPerformanceHealthSummary() {
        JSONArray rows = read();
        java.util.ArrayList<IrisPerformanceHealthMonitor.Observation> observations =
                new java.util.ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null || row.optInt("days") != 30) continue;
            observations.add(new IrisPerformanceHealthMonitor.Observation(
                    row.optString("symbol", ""), row.optString("direction", ""),
                    row.optDouble("netPnl", Double.NaN),
                    row.optDouble("maxDrawdownPct", Double.NaN), row.optLong("testedAt", 0)));
        }
        return IrisPerformanceHealthMonitor.summarize(observations);
    }

    private static long utcDay(long millis) { return Math.floorDiv(millis, 86400000L); }

    public static final class EvidenceScore {
        public final boolean ready;
        public final int score, observationDays, trades;
        public final String explanation;
        private EvidenceScore(boolean ready, int score, int days, int trades, String explanation) {
            this.ready=ready; this.score=score; this.observationDays=days;
            this.trades=trades; this.explanation=explanation;
        }
    }

    /**
     * Conservative retrospective score. Uses the latest 30/60/90-day directional
     * snapshots, requires repeated calendar-day observations and minimum trade counts.
     * It is not a probability of future profit and must not directly enable live trading.
     */
    public synchronized EvidenceScore getEvidenceScore(String symbol, String direction) {
        JSONArray rows=read();
        JSONObject[] latest=new JSONObject[3];
        Set<Long> days=new HashSet<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null||!symbol.equals(row.optString("symbol"))
                    ||!direction.equals(row.optString("direction"))) continue;
            long ts=row.optLong("testedAt",0);
            if(ts>0)days.add(utcDay(ts));
            int index=row.optInt("days")==30?0:row.optInt("days")==60?1:row.optInt("days")==90?2:-1;
            if(index>=0&&(latest[index]==null||ts>latest[index].optLong("testedAt",0)))latest[index]=row;
        }
        int[] counts=new int[3];
        double[] pnl=new double[3],pf=new double[3],wr=new double[3],dd=new double[3];
        for(int i=0;i<3;i++){
            if(latest[i]==null)return new EvidenceScore(false,0,days.size(),0,
                    "30/60/90 günlük yön verisi henüz tamamlanmadı.");
            counts[i]=latest[i].optInt("trades",0);
            pnl[i]=latest[i].optDouble("netPnl",0);
            pf[i]=latest[i].optDouble("profitFactor",-1);
            if(pf[i]<0)pf[i]=3.0;
            wr[i]=latest[i].optDouble("winRatePct",0);
            dd[i]=latest[i].optDouble("maxDrawdownPct",100);
        }
        FuturesEvidenceScorer.Evaluation evaluation=FuturesEvidenceScorer.evaluate(
                days.size(),counts,pnl,pf,wr,dd);
        return new EvidenceScore(evaluation.ready,evaluation.score,days.size(),
                evaluation.trades,evaluation.explanation);
    }

    /** Cross-window retrospective consistency notes for supported symbol/direction groups. */
    public synchronized String getAdvisorInsights() {
        JSONArray rows=read();
        java.util.ArrayList<IrisResearchAdvisor.Observation> observations=new java.util.ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null)continue;
            observations.add(new IrisResearchAdvisor.Observation(
                    row.optString("symbol",""),row.optString("direction",""),
                    row.optInt("days",0),row.optInt("trades",0),
                    row.optDouble("netPnl",Double.NaN),
                    row.optDouble("maxDrawdownPct",Double.NaN),
                    row.optLong("testedAt",0L)));
        }
        return IrisResearchAdvisor.summarize(observations);
    }

    private JSONArray read() {
        try { return new JSONArray(prefs.getString(KEY, "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }
}
