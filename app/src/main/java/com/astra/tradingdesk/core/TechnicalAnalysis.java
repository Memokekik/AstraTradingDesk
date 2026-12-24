package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Deterministic indicator engine. Input arrays must be oldest-to-newest closed candles. */
public final class TechnicalAnalysis {
    private TechnicalAnalysis() {}

    public static final class Result {
        public final double lastPrice, rsi14, ema9, ema21, ema50, macd, macdSignal;
        public final double bollingerUpper, bollingerMiddle, bollingerLower, volumeRatio;
        public final int score;
        public final String verdict;
        public final List<String> reasons;

        private Result(double price, double rsi, double e9, double e21, double e50,
                       double macd, double signal, double upper, double middle,
                       double lower, double volumeRatio, int score, List<String> reasons) {
            this.lastPrice=price; this.rsi14=rsi; this.ema9=e9; this.ema21=e21; this.ema50=e50;
            this.macd=macd; this.macdSignal=signal; this.bollingerUpper=upper;
            this.bollingerMiddle=middle; this.bollingerLower=lower;
            this.volumeRatio=volumeRatio; this.score=score;
            this.verdict=score >= 3 ? "AL" : score <= -3 ? "SAT" : "BEKLE";
            this.reasons=Collections.unmodifiableList(reasons);
        }
    }

    public static Result analyze(double[] close, double[] volume) {
        if (close == null || volume == null || close.length != volume.length || close.length < 60)
            throw new IllegalArgumentException("En az 60 eşleşen kapanış ve hacim verisi gerekli.");
        for (int i=0;i<close.length;i++) {
            if (!Double.isFinite(close[i]) || close[i] <= 0 || !Double.isFinite(volume[i]) || volume[i] < 0)
                throw new IllegalArgumentException("Fiyat veya hacim verisi geçersiz.");
        }
        int n=close.length;
        double e9=ema(close,9), e21=ema(close,21), e50=ema(close,50);
        double rsi=rsiWilder(close,14);
        double[] macdLine=new double[n];
        for(int i=0;i<n;i++) {
            double[] prefix=new double[i+1];
            System.arraycopy(close,0,prefix,0,i+1);
            macdLine[i]=ema(prefix,12)-ema(prefix,26);
        }
        double signal=ema(macdLine,9);
        double mean=0, volMean=0;
        for(int i=n-20;i<n;i++) mean+=close[i];
        mean/=20.0;
        for(int i=n-20;i<n-1;i++) volMean+=volume[i];
        volMean/=19.0;
        double variance=0;
        for(int i=n-20;i<n;i++) variance+=Math.pow(close[i]-mean,2);
        double sd=Math.sqrt(variance/20.0);
        double ratio=volMean==0 ? 0 : volume[n-1]/volMean;
        int score=0;
        List<String> why=new ArrayList<>();
        if(e9>e21 && e21>e50){score+=2;why.add("EMA 9/21/50 yükseliş diziliminde");}
        else if(e9<e21 && e21<e50){score-=2;why.add("EMA 9/21/50 düşüş diziliminde");}
        if(rsi>=50 && rsi<=68){score++;why.add("RSI pozitif momentum bölgesinde");}
        else if(rsi<40){score--;why.add("RSI zayıf momentum gösteriyor");}
        else if(rsi>75){score--;why.add("RSI aşırı alım bölgesinde");}
        if(macdLine[n-1]>signal){score++;why.add("MACD sinyal çizgisinin üzerinde");}
        else {score--;why.add("MACD sinyal çizgisinin altında");}
        if(close[n-1]>mean+2*sd){score++;why.add("Fiyat üst Bollinger bandının üzerinde");}
        else if(close[n-1]<mean-2*sd){score--;why.add("Fiyat alt Bollinger bandının altında");}
        if(ratio>=1.5){score += close[n-1]>=close[n-2] ? 1 : -1;why.add("Hacim 19 mum ortalamasının en az 1.5 katı");}
        return new Result(close[n-1],rsi,e9,e21,e50,macdLine[n-1],signal,
                mean+2*sd,mean,mean-2*sd,ratio,score,why);
    }

    public static double ema(double[] values, int period) {
        if(values==null || period<1 || values.length==0) throw new IllegalArgumentException("EMA girdisi geçersiz.");
        double alpha=2.0/(period+1.0), value=values[0];
        for(int i=1;i<values.length;i++) value=alpha*values[i]+(1-alpha)*value;
        return value;
    }

    public static double rsiWilder(double[] close, int period) {
        if(close==null || period<2 || close.length<=period) throw new IllegalArgumentException("RSI için veri yetersiz.");
        double gain=0, loss=0;
        for(int i=1;i<=period;i++){double d=close[i]-close[i-1];if(d>0)gain+=d;else loss-=d;}
        double avgGain=gain/period, avgLoss=loss/period;
        for(int i=period+1;i<close.length;i++){
            double d=close[i]-close[i-1];
            avgGain=(avgGain*(period-1)+Math.max(d,0))/period;
            avgLoss=(avgLoss*(period-1)+Math.max(-d,0))/period;
        }
        if(avgLoss==0) return avgGain==0 ? 50 : 100;
        return 100.0-(100.0/(1.0+avgGain/avgLoss));
    }
}