package com.astra.tradingdesk.core;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * N stage: persistent forward-only paper-trade evidence.
 * Only closed local demo outcomes are accepted; observations are deduplicated by trade id.
 */
public final class IrisForwardDemoValidator {
    public static final int MIN_TRADES = 30;
    public static final int MIN_DISTINCT_DAYS = 10;
    public static final double MIN_WIN_RATE_PERCENT = 50.0;
    public static final double MAX_DRAWDOWN_PERCENT = 3.0;

    public static final class Report {
        public final int trades, wins, distinctDays;
        public final double netPnl, winRatePercent, maxDrawdownPercent;
        public final boolean eligible;
        public final String explanation;
        private Report(int trades,int wins,int distinctDays,double netPnl,double winRate,
                double maxDrawdown,boolean eligible,String explanation) {
            this.trades=trades;this.wins=wins;this.distinctDays=distinctDays;
            this.netPnl=netPnl;this.winRatePercent=winRate;this.maxDrawdownPercent=maxDrawdown;
            this.eligible=eligible;this.explanation=explanation;
        }
    }

    private static final class Observation {
        final String id,day,market,direction;
        final double pnl,costs,equity;
        Observation(String id,String day,String market,String direction,double pnl,double costs,double equity) {
            this.id=id;this.day=day;this.market=market;this.direction=direction;
            this.pnl=pnl;this.costs=costs;this.equity=equity;
        }
    }

    private final LinkedHashMap<String,Observation> observations = new LinkedHashMap<>();
    private final double startingEquity;

    public IrisForwardDemoValidator(double startingEquity) {
        if(!positive(startingEquity))throw new IllegalArgumentException("Başlangıç özkaynağı geçersiz.");
        this.startingEquity=startingEquity;
    }

    public synchronized boolean record(String id,String day,String market,String direction,
            double netPnl,double costs,double equityAfter) {
        if(id==null||id.trim().isEmpty()||day==null||day.trim().isEmpty()
                ||!("SPOT".equals(market)||"FUTURES".equals(market))
                ||!("LONG".equals(direction)||"SHORT".equals(direction))
                ||!Double.isFinite(netPnl)||!Double.isFinite(costs)||costs<0||!positive(equityAfter))
            return false;
        String key=id.trim();
        if(observations.containsKey(key))return false;
        observations.put(key,new Observation(key,day.trim(),market,direction,netPnl,costs,equityAfter));
        while(observations.size()>500)observations.remove(observations.keySet().iterator().next());
        return true;
    }

    public synchronized Report report() {
        int wins=0;double net=0,peak=startingEquity,maxDd=0;
        Set<String> days=new LinkedHashSet<>();
        for(Observation o:observations.values()){
            if(o.pnl>0)wins++;
            net+=o.pnl;days.add(o.day);
            if(o.equity>peak)peak=o.equity;
            if(peak>0)maxDd=Math.max(maxDd,(peak-o.equity)/peak*100.0);
        }
        int count=observations.size(),dayCount=days.size();
        double winRate=count==0?0:100.0*wins/count;
        boolean enough=count>=MIN_TRADES&&dayCount>=MIN_DISTINCT_DAYS;
        boolean eligible=enough&&net>0&&winRate>=MIN_WIN_RATE_PERCENT&&maxDd<=MAX_DRAWDOWN_PERCENT;
        String reason;
        if(!enough)reason="İleri demo kanıtı bekleniyor: en az "+MIN_TRADES+" kapanmış işlem ve "+MIN_DISTINCT_DAYS+" farklı gün gerekli.";
        else if(net<=0)reason="İleri demo net sonucu pozitif değil; otomatik giriş kapalı.";
        else if(winRate<MIN_WIN_RATE_PERCENT)reason="Pozitif işlem oranı %50 eşiğinin altında; otomatik giriş kapalı.";
        else if(maxDd>MAX_DRAWDOWN_PERCENT)reason="İleri demo düşüşü %3 sınırını aşıyor; otomatik giriş kapalı.";
        else reason="İleri demo kanıtı eşikleri sağlandı. Bu sonuç kârlılık garantisi değildir.";
        return new Report(count,wins,dayCount,net,winRate,maxDd,eligible,reason);
    }

    /** Compact, versioned local snapshot. Invalid input is ignored without enabling a gate. */
    public synchronized String exportState() {
        StringBuilder out=new StringBuilder("N1");
        for(Observation o:observations.values()) {
            out.append('\n').append(enc(o.id)).append('|').append(enc(o.day)).append('|')
                    .append(o.market).append('|').append(o.direction).append('|')
                    .append(o.pnl).append('|').append(o.costs).append('|').append(o.equity);
        }
        return out.toString();
    }

    public synchronized void restoreState(String snapshot) {
        observations.clear();
        if(snapshot==null||!snapshot.startsWith("N1"))return;
        String[] rows=snapshot.split("\\n");
        for(int i=1;i<rows.length;i++) {
            try {
                String[] v=rows[i].split("\\|",-1);
                if(v.length!=7)continue;
                record(dec(v[0]),dec(v[1]),v[2],v[3],Double.parseDouble(v[4]),
                        Double.parseDouble(v[5]),Double.parseDouble(v[6]));
            } catch(RuntimeException ignored) { /* Skip malformed row; never trust it as evidence. */ }
        }
    }

    private static String enc(String value){return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));}
    private static String dec(String value){return new String(Base64.getUrlDecoder().decode(value),StandardCharsets.UTF_8);}
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
}
