package com.astra.tradingdesk.core;

import java.util.Locale;

/** Descriptive consistency index for chronological out-of-sample folds, not a profit probability. */
public final class IrisWalkForwardAssessment {
    private IrisWalkForwardAssessment() {}
    public static final class Result {
        public final int score,totalTrades,positiveFolds,totalFolds;
        public final double totalNetPnl,averageFoldPnl,worstFoldPnl,worstFoldDrawdownPct;
        public final boolean sufficientSample;
        public final String label,explanation;
        private Result(int score,int totalTrades,int positiveFolds,int totalFolds,double totalNetPnl,
                double averageFoldPnl,double worstFoldPnl,double worstFoldDrawdownPct,
                boolean sufficientSample,String label,String explanation) {
            this.score=score;this.totalTrades=totalTrades;this.positiveFolds=positiveFolds;
            this.totalFolds=totalFolds;this.totalNetPnl=totalNetPnl;this.averageFoldPnl=averageFoldPnl;
            this.worstFoldPnl=worstFoldPnl;this.worstFoldDrawdownPct=worstFoldDrawdownPct;
            this.sufficientSample=sufficientSample;this.label=label;this.explanation=explanation;
        }
    }
    public static Result evaluate(IrisWalkForwardValidator.ProfileResult profile) {
        if(profile==null)throw new IllegalArgumentException("Walk-forward profili gerekli.");
        int[] trades=new int[profile.folds.size()];double[] pnl=new double[trades.length],dd=new double[trades.length];
        for(int i=0;i<trades.length;i++){IrisWalkForwardValidator.FoldResult f=profile.folds.get(i);trades[i]=f.trades;pnl[i]=f.netPnl;dd[i]=f.maxDrawdownPct;}
        return assess(profile.totalTrades,profile.totalNetPnl,trades,pnl,dd);
    }
    static Result assess(int totalTrades,double totalNetPnl,int[] foldTrades,double[] foldPnl,double[] foldDd) {
        if(totalTrades<0||!Double.isFinite(totalNetPnl)||foldTrades==null||foldPnl==null||foldDd==null
                ||foldTrades.length==0||foldTrades.length!=foldPnl.length||foldPnl.length!=foldDd.length)
            throw new IllegalArgumentException("İleri test ölçümleri geçersiz.");
        int positive=0,minTrades=Integer.MAX_VALUE;double worst=Double.POSITIVE_INFINITY,sum=0,worstDd=0;
        for(int i=0;i<foldTrades.length;i++){
            if(foldTrades[i]<0||!Double.isFinite(foldPnl[i])||!Double.isFinite(foldDd[i])||foldDd[i]<0)
                throw new IllegalArgumentException("Pencere ölçümleri geçersiz.");
            minTrades=Math.min(minTrades,foldTrades[i]);if(foldPnl[i]>0)positive++;
            worst=Math.min(worst,foldPnl[i]);sum+=foldPnl[i];worstDd=Math.max(worstDd,foldDd[i]);
        }
        boolean enough=totalTrades>=20&&minTrades>=5;double avg=sum/foldPnl.length;
        int score=(int)Math.round(40.0*positive/foldPnl.length);
        if(totalNetPnl>0)score+=20;if(worst>0)score+=20;if(worstDd<=3.0)score+=20;
        if(!enough)score=Math.min(score,39);
        String label=!enough?"YETERSİZ ÖRNEK":score>=80?"TUTARLI ARAŞTIRMA SİNYALİ":
                score>=60?"KARMA / İZLE":"ZAYIF / REVİZYON GEREKLİ";
        String explanation="Pencere tutarlılığı "+positive+"/"+foldPnl.length+" pozitif • en kötü pencere "
                +String.format(Locale.US,"%+.2f",worst)+" USDT • en yüksek pencere DD "
                +String.format(Locale.US,"%.2f",worstDd)+"%";
        if(!enough)explanation+=" • yorum için toplam en az 20 ve her pencerede en az 5 işlem gerekli";
        return new Result(score,totalTrades,positive,foldPnl.length,totalNetPnl,avg,worst,worstDd,enough,label,explanation);
    }
}
