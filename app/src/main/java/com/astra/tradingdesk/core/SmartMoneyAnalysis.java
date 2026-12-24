package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Heuristic Smart Money Concepts analysis on oldest-to-newest OHLCV candles.
 * Only confirmed swing points (two bars on each side) are used.
 * This is a rule-based interpretation, not evidence of actual institutional orders.
 */
public final class SmartMoneyAnalysis {
    private SmartMoneyAnalysis() {}

    public static final class Result {
        public final String structure, liquidity, orderBlock, fairValueGap;
        public final boolean bullishBos, bearishBos, bullishChoch, bearishChoch;
        public final boolean bullishSweep, bearishSweep, bullishFvg, bearishFvg;
        public final double orderBlockLow, orderBlockHigh, fvgLow, fvgHigh;
        public final int score;
        public final List<String> reasons;
        private Result(String structure,String liquidity,String orderBlock,String fairValueGap,
                boolean bullishBos,boolean bearishBos,boolean bullishChoch,boolean bearishChoch,
                boolean bullishSweep,boolean bearishSweep,boolean bullishFvg,boolean bearishFvg,
                double orderBlockLow,double orderBlockHigh,double fvgLow,double fvgHigh,
                int score,List<String> reasons) {
            this.structure=structure;this.liquidity=liquidity;this.orderBlock=orderBlock;
            this.fairValueGap=fairValueGap;this.bullishBos=bullishBos;this.bearishBos=bearishBos;
            this.bullishChoch=bullishChoch;this.bearishChoch=bearishChoch;
            this.bullishSweep=bullishSweep;this.bearishSweep=bearishSweep;
            this.bullishFvg=bullishFvg;this.bearishFvg=bearishFvg;
            this.orderBlockLow=orderBlockLow;this.orderBlockHigh=orderBlockHigh;
            this.fvgLow=fvgLow;this.fvgHigh=fvgHigh;this.score=score;
            this.reasons=Collections.unmodifiableList(reasons);
        }
    }

    public static Result analyze(double[] open,double[] high,double[] low,double[] close,double[] volume) {
        validate(open,high,low,close,volume);
        int n=close.length,last=n-1,from=Math.max(0,n-120);
        int prevHigh=-1,prevLow=-1;
        double swingHigh=Double.NaN,swingLow=Double.NaN;
        for(int i=from+2;i<=last-2;i++) {
            if(pivotHigh(high,i)){prevHigh=i;swingHigh=high[i];}
            if(pivotLow(low,i)){prevLow=i;swingLow=low[i];}
        }
        boolean bullBos=prevHigh>=0 && close[last]>swingHigh && close[last-1]<=swingHigh;
        boolean bearBos=prevLow>=0 && close[last]<swingLow && close[last-1]>=swingLow;
        // A CHOCH is a break against the recent confirmed structure.
        String trend=recentTrend(high,low,from,last);
        boolean bullChoch=bullBos && trend.startsWith("BEAR");
        boolean bearChoch=bearBos && trend.startsWith("BULL");
        boolean bullSweep=false,bearSweep=false;
        double equalHigh=Double.NaN,equalLow=Double.NaN;
        int eh=-1,el=-1;
        for(int i=Math.max(from+2,last-40);i<=last-2;i++) {
            if(pivotHigh(high,i) && (eh<0 || Math.abs(high[i]-high[eh])/Math.max(high[i],high[eh])*100.0<=0.25)){eh=i;equalHigh=high[i];}
            if(pivotLow(low,i) && (el<0 || Math.abs(low[i]-low[el])/Math.max(low[i],low[el])*100.0<=0.25)){el=i;equalLow=low[i];}
        }
        if(eh>=0) for(int i=eh+1;i<last;i++) if(pivotHigh(high,i) && Math.abs(high[i]-equalHigh)/equalHigh*100.0<=0.25){equalHigh=(equalHigh+high[i])/2.0;eh=i;}
        if(el>=0) for(int i=el+1;i<last;i++) if(pivotLow(low,i) && Math.abs(low[i]-equalLow)/equalLow*100.0<=0.25){equalLow=(equalLow+low[i])/2.0;el=i;}
        bullSweep=Double.isFinite(equalLow)&&low[last]<equalLow&&close[last]>equalLow;
        bearSweep=Double.isFinite(equalHigh)&&high[last]>equalHigh&&close[last]<equalHigh;

        boolean bullFvg=last>=2 && low[last]>high[last-2];
        boolean bearFvg=last>=2 && high[last]<low[last-2];
        double fvgLow=bullFvg?high[last-2]:bearFvg?high[last]:0;
        double fvgHigh=bullFvg?low[last]:bearFvg?low[last-2]:0;

        double obLow=0,obHigh=0;String ob="Teyitli order block yok";
        if(bullBos) {
            for(int i=last-1;i>=Math.max(from,last-12);i--) if(close[i]<open[i]) {
                obLow=low[i];obHigh=high[i];ob="Boğa order block: "+fmt(obLow)+" – "+fmt(obHigh);break;
            }
        } else if(bearBos) {
            for(int i=last-1;i>=Math.max(from,last-12);i--) if(close[i]>open[i]) {
                obLow=low[i];obHigh=high[i];ob="Ayı order block: "+fmt(obLow)+" – "+fmt(obHigh);break;
            }
        }
        String structure=bullChoch?"BOĞA CHOCH":bearChoch?"AYI CHOCH":bullBos?"YUKARI BOS":bearBos?"AŞAĞI BOS":trend.equals("BULL")?"YÜKSELEN YAPI":trend.equals("BEAR")?"DÜŞEN YAPI":"YATAY / TEYİTSİZ";
        String liquidity=bullSweep?"EŞİT DİPLER ALTINDA LİKİDİTE SÜPÜRÜLDÜ":bearSweep?"EŞİT tepeler üzerinde likidite süpürüldü":"Belirgin eşit tepe/dip süpürmesi yok";
        String fvg=bullFvg?"BOĞA FVG: "+fmt(fvgLow)+" – "+fmt(fvgHigh):bearFvg?"AYI FVG: "+fmt(fvgLow)+" – "+fmt(fvgHigh):"Son üç mumda FVG yok";
        int score=(bullBos?2:0)-(bearBos?2:0)+(bullChoch?1:0)-(bearChoch?1:0)+(bullSweep?2:0)-(bearSweep?2:0)+(bullFvg?1:0)-(bearFvg?1:0);
        List<String> reasons=new ArrayList<>();
        if(bullBos)reasons.add("Onaylı swing tepesinin üzerinde kapanış: yukarı BOS");
        if(bearBos)reasons.add("Onaylı swing dibinin altında kapanış: aşağı BOS");
        if(bullChoch)reasons.add("Son düşüş yapısına karşı kırılım: olası boğa CHOCH");
        if(bearChoch)reasons.add("Son yükseliş yapısına karşı kırılım: olası ayı CHOCH");
        if(bullSweep)reasons.add("Önceki eşit diplerin altı süpürüldü ve fiyat geri kapandı");
        if(bearSweep)reasons.add("Önceki eşit tepelerin üstü süpürüldü ve fiyat geri kapandı");
        if(bullFvg)reasons.add("Üç mum kuralına göre boğa FVG oluştu");
        if(bearFvg)reasons.add("Üç mum kuralına göre ayı FVG oluştu");
        if(reasons.isEmpty())reasons.add("Son mumlarda teyitli SMC olayı bulunamadı");
        return new Result(structure,liquidity,ob,fvg,bullBos,bearBos,bullChoch,bearChoch,
                bullSweep,bearSweep,bullFvg,bearFvg,obLow,obHigh,fvgLow,fvgHigh,
                Math.max(-6,Math.min(6,score)),reasons);
    }
    private static String recentTrend(double[] h,double[] l,int from,int last) {
        int ph1=-1,ph2=-1,pl1=-1,pl2=-1;
        for(int i=from+2;i<=last-2;i++){
            if(pivotHigh(h,i)){ph1=ph2;ph2=i;}
            if(pivotLow(l,i)){pl1=pl2;pl2=i;}
        }
        if(ph1>=0&&ph2>=0&&pl1>=0&&pl2>=0) {
            if(h[ph2]>h[ph1]&&l[pl2]>l[pl1])return "BULL";
            if(h[ph2]<h[ph1]&&l[pl2]<l[pl1])return "BEAR";
        }
        return "RANGE";
    }
    private static boolean pivotHigh(double[] a,int i){return a[i]>a[i-1]&&a[i]>=a[i+1]&&a[i]>a[i-2]&&a[i]>=a[i+2];}
    private static boolean pivotLow(double[] a,int i){return a[i]<a[i-1]&&a[i]<=a[i+1]&&a[i]<a[i-2]&&a[i]<=a[i+2];}
    private static void validate(double[] o,double[] h,double[] l,double[] c,double[] v){
        if(o==null||h==null||l==null||c==null||v==null||c.length<20||o.length!=c.length||h.length!=c.length||l.length!=c.length||v.length!=c.length)throw new IllegalArgumentException("SMC için en az 20 eşleşen OHLCV mum gerekli.");
        for(int i=0;i<c.length;i++)if(!Double.isFinite(o[i])||!Double.isFinite(h[i])||!Double.isFinite(l[i])||!Double.isFinite(c[i])||!Double.isFinite(v[i])||o[i]<=0||h[i]<=0||l[i]<=0||c[i]<=0||v[i]<0||h[i]<l[i]||h[i]<o[i]||h[i]<c[i]||l[i]>o[i]||l[i]>c[i])throw new IllegalArgumentException("Geçersiz SMC mum verisi.");
    }
    private static String fmt(double x){return String.format(java.util.Locale.US,"%.6f",x);}
}