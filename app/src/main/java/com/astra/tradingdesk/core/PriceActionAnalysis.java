package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Price-action engine for closed OHLCV candles (oldest to newest).
 * Uses confirmed swing points, structure, candle rejection/engulfing,
 * ATR-normalized breakouts and liquidity sweeps. It is a heuristic, not a forecast.
 */
public final class PriceActionAnalysis {
    private PriceActionAnalysis() {}

    public static final class Result {
        public final int score;
        public final String structure, candleSignal, event;
        public final double atr, support, resistance, swingHigh, swingLow;
        public final boolean bullishSweep, bearishSweep, bullishBreakout, bearishBreakout;
        public final List<String> reasons;
        private Result(int score, String structure, String candleSignal, String event,
                       double atr, double support, double resistance, double swingHigh,
                       double swingLow, boolean bullishSweep, boolean bearishSweep,
                       boolean bullishBreakout, boolean bearishBreakout, List<String> reasons) {
            this.score=score; this.structure=structure; this.candleSignal=candleSignal;
            this.event=event; this.atr=atr; this.support=support; this.resistance=resistance;
            this.swingHigh=swingHigh; this.swingLow=swingLow;
            this.bullishSweep=bullishSweep; this.bearishSweep=bearishSweep;
            this.bullishBreakout=bullishBreakout; this.bearishBreakout=bearishBreakout;
            this.reasons=Collections.unmodifiableList(reasons);
        }
    }

    public static Result analyze(double[] open, double[] high, double[] low, double[] close, double[] volume) {
        validate(open, high, low, close, volume);
        int n=close.length, last=n-1;
        double atr=atr(high,low,close,14);
        int from=Math.max(0,n-60);
        double support=Double.NEGATIVE_INFINITY, resistance=Double.POSITIVE_INFINITY;
        for(int i=from;i<last;i++) {
            if(isPivotLow(low,i,2,2)&&low[i]<close[last]) support=Math.max(support,low[i]);
            if(isPivotHigh(high,i,2,2)&&high[i]>close[last]) resistance=Math.min(resistance,high[i]);
        }
        if(!Double.isFinite(support)) support=min(low,from,last);
        if(!Double.isFinite(resistance)) resistance=max(high,from,last);
        double swingHigh=max(high,Math.max(from,last-20),last);
        double swingLow=min(low,Math.max(from,last-20),last);

        int score=0;
        List<String> reasons=new ArrayList<>();
        String structure=structure(high,low,from,last);
        if("YÜKSELEN (HH/HL)".equals(structure)){score+=2;reasons.add("Piyasa yapısı HH/HL: yükselen tepe ve dipler");}
        else if("DÜŞEN (LH/LL)".equals(structure)){score-=2;reasons.add("Piyasa yapısı LH/LL: düşen tepe ve dipler");}
        else reasons.add("Piyasa yapısı yatay veya teyitsiz");

        double range=high[last]-low[last], body=Math.abs(close[last]-open[last]);
        double lowerWick=Math.min(open[last],close[last])-low[last];
        double upperWick=high[last]-Math.max(open[last],close[last]);
        String candle="Belirgin mum formasyonu yok";
        if(range>0 && lowerWick>=body*2.0 && lowerWick>=range*0.45 && close[last]>low[last]+range*0.55) {
            candle="BOĞA PIN BAR"; score+=2; reasons.add("Alt fitil reddi: boğa pin bar");
        } else if(range>0 && upperWick>=body*2.0 && upperWick>=range*0.45 && close[last]<low[last]+range*0.45) {
            candle="AYI PIN BAR"; score-=2; reasons.add("Üst fitil reddi: ayı pin bar");
        } else if(last>0 && close[last]>open[last] && close[last-1]<open[last-1]
                && close[last]>=open[last-1] && open[last]<=close[last-1]) {
            candle="BOĞA YUTMASI"; score+=2; reasons.add("Boğa yutması: önceki mum gövdesi aşıldı");
        } else if(last>0 && close[last]<open[last] && close[last-1]>open[last-1]
                && close[last]<=open[last-1] && open[last]>=close[last-1]) {
            candle="AYI YUTMASI"; score-=2; reasons.add("Ayı yutması: önceki mum gövdesi aşağı kırıldı");
        } else if(last>0 && high[last]<high[last-1] && low[last]>low[last-1]) {
            candle="INSIDE BAR"; reasons.add("Inside bar: sıkışma, kırılım beklenmeli");
        }

        boolean bullishSweep=low[last]<support && close[last]>support && close[last]>open[last];
        boolean bearishSweep=high[last]>resistance && close[last]<resistance && close[last]<open[last];
        if(bullishSweep){score+=2;reasons.add("Destek altı likidite süpürülüp seviye geri alındı");}
        if(bearishSweep){score-=2;reasons.add("Direnç üstü likidite süpürülüp seviye kaybedildi");}

        double priorHigh=max(high,Math.max(from,last-20),last-1);
        double priorLow=min(low,Math.max(from,last-20),last-1);
        boolean bullishBreakout=close[last]>priorHigh+atr*0.05 && close[last-1]<=priorHigh;
        boolean bearishBreakout=close[last]<priorLow-atr*0.05 && close[last-1]>=priorLow;
        if(bullishBreakout){score+=2;reasons.add("Önceki 20 mum tepesinin üzerinde kapanış: yukarı BOS");}
        if(bearishBreakout){score-=2;reasons.add("Önceki 20 mum dibinin altında kapanış: aşağı BOS");}

        double avgVol=0;
        int vFrom=Math.max(0,last-20);
        for(int i=vFrom;i<last;i++)avgVol+=volume[i];
        avgVol/=Math.max(1,last-vFrom);
        if(avgVol>0 && volume[last]>=avgVol*1.5 && (bullishBreakout||bearishBreakout)) {
            int delta=bullishBreakout?1:-1; score+=delta; reasons.add("Kırılım 1.5x hacimle destekleniyor");
        }
        if(atr>0 && range>atr*2.5){score-=close[last]>open[last]?1:-1;reasons.add("Aşırı geniş mum: volatilite/kovalama riski");}

        String event=bullishSweep?"BOĞA LİKİDİTE SÜPÜRMESİ":bearishSweep?"AYI LİKİDİTE SÜPÜRMESİ":
                bullishBreakout?"YUKARI KIRILIM / BOS":bearishBreakout?"AŞAĞI KIRILIM / BOS":"Net kırılım veya süpürme yok";
        return new Result(clamp(score,-8,8),structure,candle,event,atr,support,resistance,
                swingHigh,swingLow,bullishSweep,bearishSweep,bullishBreakout,bearishBreakout,reasons);
    }

    private static String structure(double[] h,double[] l,int from,int last) {
        double h1=Double.NaN,h2=Double.NaN,l1=Double.NaN,l2=Double.NaN;
        for(int i=Math.max(from+2,last-40);i<last-2;i++) {
            if(isPivotHigh(h,i,2,2)){h1=h2;h2=h[i];}
            if(isPivotLow(l,i,2,2)){l1=l2;l2=l[i];}
        }
        if(!Double.isFinite(h1)||!Double.isFinite(h2)||!Double.isFinite(l1)||!Double.isFinite(l2))return "YATAY / TEYİTSİZ";
        if(h2>h1 && l2>l1)return "YÜKSELEN (HH/HL)";
        if(h2<h1 && l2<l1)return "DÜŞEN (LH/LL)";
        return "YATAY / TEYİTSİZ";
    }
    private static boolean isPivotHigh(double[] a,int i,int left,int right){
        if(i<left||i+right>=a.length)return false;
        for(int j=i-left;j<=i+right;j++)if(j!=i&&a[j]>=a[i])return false;
        return true;
    }
    private static boolean isPivotLow(double[] a,int i,int left,int right){
        if(i<left||i+right>=a.length)return false;
        for(int j=i-left;j<=i+right;j++)if(j!=i&&a[j]<=a[i])return false;
        return true;
    }
    private static double atr(double[] h,double[] l,double[] c,int p){
        int start=Math.max(1,c.length-p);double sum=0;
        for(int i=start;i<c.length;i++)sum+=Math.max(h[i]-l[i],Math.max(Math.abs(h[i]-c[i-1]),Math.abs(l[i]-c[i-1])));
        return sum/Math.max(1,c.length-start);
    }
    private static double max(double[] a,int s,int e){double v=Double.NEGATIVE_INFINITY;for(int i=s;i<=e;i++)v=Math.max(v,a[i]);return v;}
    private static double min(double[] a,int s,int e){double v=Double.POSITIVE_INFINITY;for(int i=s;i<=e;i++)v=Math.min(v,a[i]);return v;}
    private static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
    private static void validate(double[] o,double[] h,double[] l,double[] c,double[] v){
        if(o==null||h==null||l==null||c==null||v==null||o.length!=h.length||h.length!=l.length||l.length!=c.length||c.length!=v.length||c.length<30)
            throw new IllegalArgumentException("Price Action için en az 30 eşleşen OHLCV mumu gerekli.");
        for(int i=0;i<c.length;i++)if(!Double.isFinite(o[i])||!Double.isFinite(h[i])||!Double.isFinite(l[i])||!Double.isFinite(c[i])||!Double.isFinite(v[i])||o[i]<=0||h[i]<=0||l[i]<=0||c[i]<=0||v[i]<0||h[i]<l[i]||h[i]<Math.max(o[i],c[i])||l[i]>Math.min(o[i],c[i]))
            throw new IllegalArgumentException("OHLCV mum verisi geçersiz.");
    }
}