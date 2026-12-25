package com.astra.tradingdesk.core;

/** Closed-candle, heuristic USDT-M futures signal scorer. No exchange orders are placed. */
public final class FuturesSignalEngine {
    private FuturesSignalEngine() {}
    public static final class Result {
        public final String symbol,direction,reason;
        public final int score;
        public final double entry,stop,target,rewardRisk,rsi,volumeRatio,atr;
        private Result(String s,String d,int p,double e,double sl,double tp,double rr,double r,double vr,double a,String why){
            symbol=s;direction=d;score=p;entry=e;stop=sl;target=tp;rewardRisk=rr;rsi=r;volumeRatio=vr;atr=a;reason=why;
        }
    }
    public static Result analyze(String symbol,double[] open,double[] high,double[] low,double[] close,double[] volume){
        if(symbol==null||!symbol.matches("[A-Z0-9]{2,20}USDT")||open==null||high==null||low==null||close==null||volume==null||
                close.length<60||open.length!=close.length||high.length!=close.length||low.length!=close.length||volume.length!=close.length)
            throw new IllegalArgumentException("Geçerli USDT paritesi ve en az 60 kapanmış mum gerekli.");
        int n=close.length;
        for(int i=0;i<n;i++)if(!Double.isFinite(open[i])||!Double.isFinite(high[i])||!Double.isFinite(low[i])||
                !Double.isFinite(close[i])||!Double.isFinite(volume[i])||open[i]<=0||high[i]<Math.max(open[i],close[i])||
                low[i]>Math.min(open[i],close[i])||low[i]<=0||volume[i]<0)throw new IllegalArgumentException("OHLCV verisi geçersiz.");
        double e9=ema(close,9),e21=ema(close,21),rsi=rsi(close,14),atr=atr(high,low,close,14);
        double avgVol=0;for(int i=n-21;i<n-1;i++)avgVol+=volume[i];avgVol/=20.0;
        double vr=avgVol<=0?0:volume[n-1]/avgVol;
        int score=0;StringBuilder why=new StringBuilder();
        if(e9>e21){score++;why.append("EMA9>EMA21; ");}else if(e9<e21){score--;why.append("EMA9<EMA21; ");}
        if(close[n-1]>e21&&close[n-1]>close[n-3]){score++;why.append("fiyat ve momentum yukarı; ");}
        else if(close[n-1]<e21&&close[n-1]<close[n-3]){score--;why.append("fiyat ve momentum aşağı; ");}
        if(rsi>=52&&rsi<=70){score++;why.append("RSI pozitif; ");}
        else if(rsi<=48&&rsi>=30){score--;why.append("RSI negatif; ");}
        if(vr>=1.2){if(close[n-1]>open[n-1])score++;else if(close[n-1]<open[n-1])score--;why.append("hacim teyidi; ");}
        if(close[n-1]>open[n-1]&&close[n-1]>=high[n-1]-(high[n-1]-low[n-1])*0.25)score++;
        else if(close[n-1]<open[n-1]&&close[n-1]<=low[n-1]+(high[n-1]-low[n-1])*0.25)score--;
        if(Math.abs(score)<3||rsi>75||rsi<25||atr<=0)return null;
        boolean isLong=score>0;double entry=close[n-1],distance=Math.max(atr*1.25,entry*0.0025);
        double stop=isLong?entry-distance:entry+distance,target=isLong?entry+distance*1.8:entry-distance*1.8;
        if(stop<=0||target<=0)return null;
        return new Result(symbol,isLong?"LONG":"SHORT",score,entry,stop,target,1.8,rsi,vr,atr,why.toString());
    }
    static Result testSignal(String symbol,String direction,double entry,double stop,double target){
        return new Result(symbol,direction,4,entry,stop,target,1.8,55,1.5,1,"test");
    }
    private static double ema(double[] x,int p){double a=2.0/(p+1),v=x[0];for(int i=1;i<x.length;i++)v=a*x[i]+(1-a)*v;return v;}
    private static double rsi(double[] x,int p){double g=0,l=0;for(int i=x.length-p;i<x.length;i++){double d=x[i]-x[i-1];g+=Math.max(0,d);l+=Math.max(0,-d);}if(l==0)return g==0?50:100;return 100-100/(1+g/l);}
    private static double atr(double[] h,double[] l,double[] c,int p){double sum=0;for(int i=c.length-p;i<c.length;i++)sum+=Math.max(h[i]-l[i],Math.max(Math.abs(h[i]-c[i-1]),Math.abs(l[i]-c[i-1])));return sum/p;}
}
