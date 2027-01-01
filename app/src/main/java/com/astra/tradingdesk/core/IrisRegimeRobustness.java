package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

/**
 * Research-only robustness check across historical market regimes.
 * Regimes are classified retrospectively in non-overlapping 7-day blocks.
 * Each block is traded only after its start; earlier candles are warm-up.
 */
public final class IrisRegimeRobustness {
    private static final long HOUR=60L*60L*1000L, DAY=24L*HOUR, BLOCK=7L*DAY;
    private IrisRegimeRobustness() {}

    public enum Regime { YUKSELEN, DUSEN, YATAY, YUKSEK_VOLATILITE }

    public static final class RegimeResult {
        public final Regime regime;
        public final int blocks, trades;
        public final double basePnl, stressedPnl, maxDrawdownPct;
        private RegimeResult(Regime regime,int blocks,int trades,double basePnl,
                double stressedPnl,double maxDrawdownPct) {
            this.regime=regime;this.blocks=blocks;this.trades=trades;
            this.basePnl=basePnl;this.stressedPnl=stressedPnl;
            this.maxDrawdownPct=maxDrawdownPct;
        }
    }

    public static final class Report {
        public final String symbol;
        public final List<RegimeResult> regimes;
        public final int classifiedBlocks, skippedBlocks;
        private Report(String symbol,List<RegimeResult> regimes,int classified,int skipped) {
            this.symbol=symbol;this.regimes=Collections.unmodifiableList(regimes);
            this.classifiedBlocks=classified;this.skippedBlocks=skipped;
        }
    }

    private static final class Accumulator {
        int blocks,trades;double base,stress,dd;
        RegimeResult freeze(Regime r){return new RegimeResult(r,blocks,trades,base,stress,dd);}
    }

    public static Report run(FuturesHistoricalDataProvider.Dataset snapshot) {
        if(snapshot==null)throw new IllegalArgumentException("90 günlük Binance veri seti gerekli.");
        if(snapshot.toTime()-snapshot.fromTime()<80L*DAY)
            throw new IllegalArgumentException("Piyasa rejimi testi için en az 80 günlük veri gerekli.");
        EnumMap<Regime,Accumulator> totals=new EnumMap<>(Regime.class);
        for(Regime r:Regime.values())totals.put(r,new Accumulator());
        int classified=0,skipped=0;
        long origin=snapshot.fromTime();
        FuturesBacktestEngine.Config base=new FuturesBacktestEngine.Config(1000.0,0.50,0.05,0.05,0.01,10.0);
        FuturesBacktestEngine.Config stress=new FuturesBacktestEngine.Config(1000.0,0.50,0.08,0.10,0.01,5.0);
        // Keep the first week as indicator warm-up; assess subsequent non-overlapping weeks.
        for(long start=origin+7L*DAY;start+BLOCK<=snapshot.toTime()-BLOCK;start+=BLOCK){
            long end=start+BLOCK;
            Regime regime=classify(snapshot.oneHour,start,end);
            if(regime==null){skipped++;continue;}
            FuturesBacktestEngine.Result normal=snapshot.runBacktestFrom(start,end,base);
            FuturesBacktestEngine.Result stressed=snapshot.runBacktestFrom(start,end,stress);
            Accumulator a=totals.get(regime);a.blocks++;a.trades+=normal.trades.size();
            a.base+=normal.netPnl;a.stress+=stressed.netPnl;
            a.dd=Math.max(a.dd,Math.max(normal.maxDrawdownPct,stressed.maxDrawdownPct));
            classified++;
        }
        ArrayList<RegimeResult> results=new ArrayList<>();
        for(Regime r:Regime.values())results.add(totals.get(r).freeze(r));
        return new Report(snapshot.symbol,results,classified,skipped);
    }

    /** Classifies the most recent seven-day market regime; kept separate from historical evidence blocks. */
    public static Regime classifyLatest(List<FuturesBacktestEngine.Candle> candles,long endTime) {
        return classify(candles,endTime-BLOCK,endTime);
    }

    static Regime classify(List<FuturesBacktestEngine.Candle> candles,long start,long end) {
        ArrayList<Double> closes=new ArrayList<>();
        for(FuturesBacktestEngine.Candle c:candles)
            if(c.closeTime>start&&c.closeTime<=end)closes.add(c.close);
        if(closes.size()<120)return null;
        double first=closes.get(0),last=closes.get(closes.size()-1);
        if(!(first>0)||!(last>0))return null;
        double sum=0,sumSq=0;int n=0;
        for(int i=1;i<closes.size();i++){
            double r=Math.log(closes.get(i)/closes.get(i-1));
            sum+=r;sumSq+=r*r;n++;
        }
        double variance=n<2?0:Math.max(0,(sumSq-sum*sum/n)/(n-1));
        double hourlyVolPct=Math.sqrt(variance)*100.0;
        double trendPct=(last/first-1.0)*100.0;
        if(hourlyVolPct>=0.85)return Regime.YUKSEK_VOLATILITE;
        if(trendPct>=2.5)return Regime.YUKSELEN;
        if(trendPct<=-2.5)return Regime.DUSEN;
        return Regime.YATAY;
    }

    public static String label(Regime regime) {
        switch(regime){
            case YUKSELEN:return "YÜKSELEN";
            case DUSEN:return "DÜŞEN";
            case YATAY:return "YATAY";
            default:return "YÜKSEK VOLATİLİTE";
        }
    }
}
