package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Retrospective daily research health monitor. Never changes trading behavior. */
public final class IrisPerformanceHealthMonitor {
    public static final int MIN_DAYS = 10;
    public static final int WINDOW_DAYS = 5;
    public static final double MIN_NET_DROP_USDT = 0.25;
    public static final double MIN_WIN_RATE_DROP_PP = 10.0;
    public static final double MIN_DRAWDOWN_RISE_PP = 1.0;

    public static final class Observation {
        public final String symbol, direction;
        public final double netPnl, drawdownPct;
        public final long testedAt;
        public Observation(String symbol, String direction, double netPnl, double drawdownPct, long testedAt) {
            this.symbol=clean(symbol); this.direction=clean(direction);
            this.netPnl=netPnl; this.drawdownPct=drawdownPct; this.testedAt=testedAt;
        }
    }
    private static final class Metrics {
        int count, positive; double net, drawdown;
        void add(Observation o) { count++; if(o.netPnl>0)positive++; net+=o.netPnl; drawdown+=o.drawdownPct; }
        double avgNet(){return count==0?0:net/count;}
        double winRate(){return count==0?0:100.0*positive/count;}
        double avgDrawdown(){return count==0?0:drawdown/count;}
    }
    private IrisPerformanceHealthMonitor(){}

    public static String summarize(List<Observation> source) {
        Map<String,Map<Long,Observation>> groups=new HashMap<>();
        if(source!=null) for(Observation o:source) {
            if(!valid(o))continue;
            String key=o.symbol+"|"+o.direction;
            long day=Math.floorDiv(o.testedAt,86400000L);
            Map<Long,Observation> byDay=groups.get(key);
            if(byDay==null){byDay=new HashMap<>();groups.put(key,byDay);}
            Observation prior=byDay.get(day);
            if(prior==null||o.testedAt>prior.testedAt)byDay.put(day,o);
        }
        if(groups.isEmpty())return "IRIS PERFORMANS SAĞLIK KONTROLÜ\nHenüz karşılaştırılabilir 30 günlük araştırma kaydı yok.";
        ArrayList<String> keys=new ArrayList<>(groups.keySet()); Collections.sort(keys);
        ArrayList<String> lines=new ArrayList<>();
        for(String key:keys) {
            ArrayList<Observation> ordered=new ArrayList<>(groups.get(key).values());
            Collections.sort(ordered,Comparator.comparingLong(o->o.testedAt));
            if(ordered.size()<MIN_DAYS)continue;
            Metrics previous=new Metrics(),recent=new Metrics();
            int split=ordered.size()-WINDOW_DAYS;
            for(int i=split-WINDOW_DAYS;i<split;i++)previous.add(ordered.get(i));
            for(int i=split;i<ordered.size();i++)recent.add(ordered.get(i));
            double netDrop=previous.avgNet()-recent.avgNet();
            double winDrop=previous.winRate()-recent.winRate();
            double ddRise=recent.avgDrawdown()-previous.avgDrawdown();
            boolean degraded=(netDrop>=MIN_NET_DROP_USDT&&winDrop>=MIN_WIN_RATE_DROP_PP)
                    ||(netDrop>=MIN_NET_DROP_USDT&&ddRise>=MIN_DRAWDOWN_RISE_PP)
                    ||(winDrop>=MIN_WIN_RATE_DROP_PP&&ddRise>=MIN_DRAWDOWN_RISE_PP);
            String label=key.replace("|"," ")+" • önceki 5g ort. "+
                    String.format(Locale.US,"%+.2f USDT",previous.avgNet())+" → son 5g "+
                    String.format(Locale.US,"%+.2f USDT",recent.avgNet())+" • pozitif test "+
                    String.format(Locale.US,"%.0f%% → %.0f%%",previous.winRate(),recent.winRate())+
                    " • ort. DD "+String.format(Locale.US,"%.2f%% → %.2f%%",previous.avgDrawdown(),recent.avgDrawdown());
            lines.add((degraded?"BOZULMA İŞARETİ: ":"BELİRGİN BOZULMA EŞİĞİ YOK: ")+label);
        }
        StringBuilder out=new StringBuilder("IRIS PERFORMANS SAĞLIK KONTROLÜ\n");
        if(lines.isEmpty())out.append("Karşılaştırma için her sembol/yön grubunda en az 10 farklı araştırma günü gerekiyor.");
        else for(String line:lines)out.append(line).append("\n");
        out.append("Son 5 farklı araştırma günü, önceki 5 günle karşılaştırılır. Eşikler: net ortalama düşüş ≥ ")
                .append(String.format(Locale.US,"%.2f USDT",MIN_NET_DROP_USDT))
                .append(" ve doğruluk düşüşü ≥ ").append(String.format(Locale.US,"%.0f puan",MIN_WIN_RATE_DROP_PP))
                .append(" veya ortalama DD artışı ≥ ").append(String.format(Locale.US,"%.1f puan",MIN_DRAWDOWN_RISE_PP))
                .append(". Yalnızca geçmiş simülasyonlarda erken uyarıdır; gelecek tahmini değildir. Otomatik işlem veya parametre değişikliği yapmaz.");
        return out.toString();
    }
    private static boolean valid(Observation o) {
        return o!=null&&o.symbol.matches("[A-Z0-9]{2,20}USDT")
                &&("LONG".equals(o.direction)||"SHORT".equals(o.direction))
                &&Double.isFinite(o.netPnl)&&Double.isFinite(o.drawdownPct)&&o.drawdownPct>=0&&o.testedAt>0;
    }
    private static String clean(String value){return value==null?"":value.trim().toUpperCase(Locale.ROOT);}
}
