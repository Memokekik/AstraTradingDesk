package com.astra.tradingdesk.core;

/** Conservative retrospective evidence score; never a forecast or live-trading permission. */
public final class FuturesEvidenceScorer {
    private FuturesEvidenceScorer() {}
    public static final class Evaluation {
        public final boolean ready;
        public final int score, trades;
        public final String explanation;
        private Evaluation(boolean ready,int score,int trades,String explanation){
            this.ready=ready;this.score=score;this.trades=trades;this.explanation=explanation;
        }
    }

    /** Arrays must be ordered 30, 60, 90 days and contain the latest directional snapshots. */
    public static Evaluation evaluate(int observationDays,int[] tradeCounts,double[] netPnl,
            double[] profitFactors,double[] winRates,double[] drawdowns) {
        if(tradeCounts==null||netPnl==null||profitFactors==null||winRates==null||drawdowns==null
                ||tradeCounts.length!=3||netPnl.length!=3||profitFactors.length!=3
                ||winRates.length!=3||drawdowns.length!=3)
            throw new IllegalArgumentException("30/60/90 günlük üç dönem verisi gerekli.");
        int[] minimum={5,8,10},windows={30,60,90};
        int totalTrades=0,positiveWindows=0;
        double pf=0,wr=0,dd=0;
        for(int i=0;i<3;i++){
            if(tradeCounts[i]<0||!Double.isFinite(netPnl[i])||!Double.isFinite(profitFactors[i])
                    ||!Double.isFinite(winRates[i])||!Double.isFinite(drawdowns[i])
                    ||profitFactors[i]<0||winRates[i]<0||winRates[i]>100||drawdowns[i]<0)
                throw new IllegalArgumentException("Araştırma ölçümleri geçersiz.");
            if(tradeCounts[i]<minimum[i])return new Evaluation(false,0,totalTrades+tradeCounts[i],
                    windows[i]+" günlük pencerede yeterli işlem örneği yok.");
            totalTrades+=tradeCounts[i];
            if(netPnl[i]>0)positiveWindows++;
            pf+=Math.min(3.0,profitFactors[i]);
            wr+=winRates[i];dd+=drawdowns[i];
        }
        if(observationDays<5)return new Evaluation(false,0,totalTrades,
                "Güven puanı için en az 5 farklı takvim gününde tekrar araştırma gerekli.");
        pf/=3.0;wr/=3.0;dd/=3.0;
        double pfPoints=Math.max(0,Math.min(40,(pf-0.8)/0.7*40));
        double winPoints=Math.max(0,Math.min(25,(wr-35.0)/25.0*25));
        double ddPoints=Math.max(0,Math.min(20,(20.0-dd)/15.0*20));
        int score=(int)Math.round(pfPoints+winPoints+ddPoints+positiveWindows*5);
        return new Evaluation(true,Math.max(0,Math.min(100,score)),totalTrades,
                "Ön değerlendirme • "+positiveWindows+"/3 dönem pozitif • "+totalTrades
                        +" işlem • "+observationDays+" araştırma günü. Gelecek getiri olasılığı değildir.");
    }
}
