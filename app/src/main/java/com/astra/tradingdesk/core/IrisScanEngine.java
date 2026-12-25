package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Unified, deterministic 1h spot scan core.
 * Inputs are oldest-to-newest CLOSED OHLCV candles only.
 * Scores are heuristic ranking points, never probabilities.
 */
public final class IrisScanEngine {
    private IrisScanEngine() {}

    public static final class Result {
        public final String symbol, verdict;
        public final int score, technicalScore, priceActionScore, smartMoneyScore, patternScore;
        public final double price, rsi, volumeRatio;
        public final boolean overbought, overextended;
        public final List<String> reasons;
        public final List<PatternDetector.Result> patterns;

        private Result(String symbol, String verdict, int score, int technicalScore,
                int priceActionScore, int smartMoneyScore, int patternScore,
                double price, double rsi, double volumeRatio, boolean overbought,
                boolean overextended, List<String> reasons, List<PatternDetector.Result> patterns) {
            this.symbol=symbol; this.verdict=verdict; this.score=score;
            this.technicalScore=technicalScore; this.priceActionScore=priceActionScore;
            this.smartMoneyScore=smartMoneyScore; this.patternScore=patternScore;
            this.price=price; this.rsi=rsi; this.volumeRatio=volumeRatio;
            this.overbought=overbought; this.overextended=overextended;
            this.reasons=Collections.unmodifiableList(reasons);
            this.patterns=Collections.unmodifiableList(patterns);
        }
    }

    public static Result analyze(String symbol, double[] open, double[] high, double[] low,
                                 double[] close, double[] volume) {
        validate(symbol, open, high, low, close, volume);
        TechnicalAnalysis.Result ta=TechnicalAnalysis.analyze(close, volume);
        PriceActionAnalysis.Result pa=PriceActionAnalysis.analyze(open, high, low, close, volume);
        SmartMoneyAnalysis.Result smc=SmartMoneyAnalysis.analyze(open, high, low, close, volume);
        List<PatternDetector.Result> patterns=PatternDetector.detectAll(high, low, close, 1.5, 3.0);

        int taPart=clamp(ta.score,-6,6)*4;
        int paPart=clamp(pa.score,-8,8)*3;
        int smcPart=clamp(smc.score,-6,6)*2;
        int patternPart=0;
        ArrayList<String> reasons=new ArrayList<>();
        reasons.addAll(ta.reasons);
        reasons.addAll(pa.reasons);
        reasons.addAll(smc.reasons);
        for(PatternDetector.Result pattern:patterns) {
            if(pattern.confirmed) {
                int direction="POZİTİF".equals(pattern.bias)?1:"NEGATİF".equals(pattern.bias)?-1:0;
                if(direction!=0) {
                    patternPart+=direction*5;
                    reasons.add(pattern.name+" teyitli kırılım: puana dahil edildi");
                }
            }
        }
        patternPart=clamp(patternPart,-10,10);
        int score=taPart+paPart+smcPart+patternPart;
        boolean overbought=ta.rsi14>=78.0;
        boolean overextended=ta.lastPrice>ta.bollingerUpper;
        boolean bearishPattern=false, bullishPattern=false;
        for(PatternDetector.Result pattern:patterns) if(pattern.confirmed) {
            bearishPattern|="NEGATİF".equals(pattern.bias);
            bullishPattern|="POZİTİF".equals(pattern.bias);
        }
        if(overbought) reasons.add("RSI 78 veya üzerinde: yeni AL sinyali engellendi");
        if(overextended&&!pa.bullishBreakout) reasons.add("Üst Bollinger bandı üzerinde: kovalamaca filtresi");
        if(bearishPattern&&pa.score<=0) reasons.add("Teyitli negatif formasyon: AL sinyali engellendi");
        if(bullishPattern&&pa.score>=0) reasons.add("Teyitli pozitif formasyon: SAT sinyali engellendi");

        String verdict=(score>=22&&!overbought&&!(overextended&&!pa.bullishBreakout)&&!(bearishPattern&&pa.score<=0))?"AL":
                (score<=-22&&!(bullishPattern&&pa.score>=0))?"SAT":"BEKLE";
        if(reasons.isEmpty()) reasons.add("Yeterli yönsel teyit yok; bekle ve izle.");
        return new Result(symbol,verdict,score,taPart,paPart,smcPart,patternPart,
                ta.lastPrice,ta.rsi14,ta.volumeRatio,overbought,overextended,reasons,patterns);
    }

    /** Stable deterministic order: strongest directional score, then relative volume, then symbol. */
    public static void rank(List<Result> results) {
        if(results==null) throw new IllegalArgumentException("Sonuç listesi boş olamaz.");
        Collections.sort(results,new Comparator<Result>() {
            @Override public int compare(Result a,Result b) {
                int c=Integer.compare(b.score,a.score);
                if(c!=0)return c;
                c=Double.compare(b.volumeRatio,a.volumeRatio);
                if(c!=0)return c;
                return a.symbol.compareTo(b.symbol);
            }
        });
    }

    private static void validate(String symbol,double[] o,double[] h,double[] l,double[] c,double[] v) {
        if(symbol==null||!symbol.matches("[A-Z0-9]{2,20}USDT")||o==null||h==null||l==null||c==null||v==null||
                c.length<60||o.length!=c.length||h.length!=c.length||l.length!=c.length||v.length!=c.length)
            throw new IllegalArgumentException("Geçerli USDT paritesi ve en az 60 eşleşen kapanmış OHLCV mumu gerekli.");
        for(int i=0;i<c.length;i++) {
            if(!Double.isFinite(o[i])||!Double.isFinite(h[i])||!Double.isFinite(l[i])||
                    !Double.isFinite(c[i])||!Double.isFinite(v[i])||o[i]<=0||h[i]<=0||
                    l[i]<=0||c[i]<=0||v[i]<0||h[i]<l[i]||h[i]<Math.max(o[i],c[i])||
                    l[i]>Math.min(o[i],c[i]))
                throw new IllegalArgumentException("OHLCV verisi geçersiz.");
        }
    }
    private static int clamp(int x,int min,int max){return Math.max(min,Math.min(max,x));}
}
