package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Retrospective analysis of closed demo trades. It never changes signals,
 * strategy parameters, risk limits, or order permissions.
 */
public final class DemoTradeLearningAnalyzer {
    public static final int MIN_GROUP_SAMPLES = 5;

    public static final class Trade {
        public final String market, direction, exitReason;
        public final double netPnl, estimatedCosts;
        public Trade(String market,String direction,String exitReason,double netPnl,double estimatedCosts){
            this.market=clean(market);this.direction=clean(direction);this.exitReason=clean(exitReason);
            this.netPnl=netPnl;this.estimatedCosts=estimatedCosts;
        }
    }

    private static final class Group {
        int count,wins;
        double pnl,costs;
        void add(Trade t){count++;if(t.netPnl>0)wins++;pnl+=t.netPnl;costs+=t.estimatedCosts;}
    }

    private DemoTradeLearningAnalyzer(){}

    public static String summarize(List<Trade> source){
        ArrayList<Trade> trades=new ArrayList<>();
        if(source!=null)for(Trade t:source)if(valid(t))trades.add(t);
        if(trades.isEmpty())return "Henüz kapanmış Spot/Futures demo işlemi yok. IRIS sonuçları işlem kapandıkça ayrı ayrı inceleyecek.";
        int wins=0;double net=0,costs=0,profit=0,loss=0;
        Map<String,Group> groups=new LinkedHashMap<>();
        for(Trade t:trades){
            if(t.netPnl>0){wins++;profit+=t.netPnl;}else loss+=Math.abs(t.netPnl);
            net+=t.netPnl;costs+=t.estimatedCosts;
            String key=t.market+" "+t.direction;
            groups.computeIfAbsent(key,k->new Group()).add(t);
        }
        StringBuilder out=new StringBuilder();
        out.append(String.format(Locale.US,
                "Kapanan demo: %d • Pozitif: %d/%d (%.1f%%) • Net P/L: %+.2f USDT • Tahmini maliyet: %.2f USDT\n",
                trades.size(),wins,trades.size(),100.0*wins/trades.size(),net,costs));
        out.append("YÖN / PİYASA KARŞILAŞTIRMASI\n");
        boolean enough=false;
        for(Map.Entry<String,Group> e:groups.entrySet()){
            Group g=e.getValue();
            if(g.count<MIN_GROUP_SAMPLES)continue;
            enough=true;
            out.append(String.format(Locale.US,"%s: %d işlem, ort. %+.2f USDT, pozitif %d/%d. ",
                    e.getKey(),g.count,g.pnl/g.count,g.wins,g.count));
            out.append(g.pnl>0?"Geçmiş örneklem pozitif.\n":g.pnl<0?"Zayıf geçmiş örneklem; dikkat.\n":"Geçmiş örneklem başa baş.\n");
        }
        if(!enough)out.append("Yön gruplarında henüz güvenilir karşılaştırma için en az 5 kapanmış işlem yok.\n");
        out.append("Bu rapor yalnızca geçmiş demo kayıtlarını özetler; tahmin, başarı garantisi veya otomatik strateji değişikliği değildir.");
        return out.toString();
    }

    private static boolean valid(Trade t){
        return t!=null&&("SPOT".equals(t.market)||"FUTURES".equals(t.market))
                &&("LONG".equals(t.direction)||"SHORT".equals(t.direction))
                &&Double.isFinite(t.netPnl)&&Double.isFinite(t.estimatedCosts)&&t.estimatedCosts>=0;
    }
    private static String clean(String s){return s==null?"":s.trim().toUpperCase(Locale.ROOT);}
}
