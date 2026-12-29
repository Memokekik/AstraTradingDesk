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
        // One observation per symbol/direction/window/run timestamp.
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
        out.append("Son kayıt: ").append(latest > 0 ? latest : 0).append("\n")
                .append("Not: Sonuçlar geçmiş simülasyonlardır; ileriye dönük başarı garantisi değildir. Otomatik strateji değişimi için henüz yeterli bağımsız örnek şartı uygulanıyor.");
        return out.toString();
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
        int[] minTrades={5,8,10};
        int totalTrades=0,positiveWindows=0;
        double pf=0,wr=0,dd=0;
        int[] windows={30,60,90};
        for(int i=0;i<3;i++){
            if(latest[i]==null) return new EvidenceScore(false,0,days.size(),totalTrades,
                    "30/60/90 günlük yön verisi henüz tamamlanmadı.");
            int count=latest[i].optInt("trades",0);
            if(count<minTrades[i]) return new EvidenceScore(false,0,days.size(),totalTrades+count,
                    windows[i]+" günlük pencerede yeterli işlem örneği yok.");
            totalTrades+=count;
            double net=latest[i].optDouble("netPnl",0);
            if(net>0)positiveWindows++;
            double rowPf=latest[i].optDouble("profitFactor",-1);
            pf+=rowPf<0?2.0:Math.min(3.0,rowPf);
            wr+=latest[i].optDouble("winRatePct",0);
            dd+=latest[i].optDouble("maxDrawdownPct",100);
        }
        if(days.size()<5) return new EvidenceScore(false,0,days.size(),totalTrades,
                "Güven puanı için en az 5 farklı takvim gününde tekrar araştırma gerekli.");
        pf/=3.0; wr/=3.0; dd/=3.0;
        double pfPoints=Math.max(0,Math.min(40,(pf-0.8)/0.7*40));
        double winPoints=Math.max(0,Math.min(25,(wr-35.0)/25.0*25));
        double ddPoints=Math.max(0,Math.min(20,(20.0-dd)/15.0*20));
        int consistencyPoints=positiveWindows*5;
        int score=(int)Math.round(pfPoints+winPoints+ddPoints+consistencyPoints);
        return new EvidenceScore(true,Math.max(0,Math.min(100,score)),days.size(),totalTrades,
                "Ön değerlendirme • "+positiveWindows+"/3 dönem pozitif • "+totalTrades+" işlem • "+days.size()+" araştırma günü. Gelecek getiri olasılığı değildir.");
    }

    private JSONArray read() {
        try { return new JSONArray(prefs.getString(KEY, "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }
}
