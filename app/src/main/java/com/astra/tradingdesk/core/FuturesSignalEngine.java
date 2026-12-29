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
    /**
     * Multi-timeframe confirmation: 1h establishes market bias, 15m confirms
     * structure direction, and 5m supplies the closed-candle entry trigger.
     * Every timeframe must contain closed, aligned OHLCV candles.
     */
    public static Result analyzeMultiTimeframe(String symbol,
            double[] h1Open,double[] h1High,double[] h1Low,double[] h1Close,double[] h1Volume,
            double[] m15Open,double[] m15High,double[] m15Low,double[] m15Close,double[] m15Volume,
            double[] m5Open,double[] m5High,double[] m5Low,double[] m5Close,double[] m5Volume) {
        validate(symbol,h1Open,h1High,h1Low,h1Close,h1Volume,60);
        validate(symbol,m15Open,m15High,m15Low,m15Close,m15Volume,60);
        Result entry=analyze(symbol,m5Open,m5High,m5Low,m5Close,m5Volume);
        if(entry==null)return null;
        int bias=trend(h1Close,21,50);
        int structure=trend(m15Close,9,21);
        int direction="LONG".equals(entry.direction)?1:-1;
        if(bias==0||structure==0||bias!=structure||bias!=direction)return null;

        int n=m5Close.length;
        double swingLow=Double.POSITIVE_INFINITY,swingHigh=0;
        for(int i=Math.max(0,n-12);i<n;i++){
            swingLow=Math.min(swingLow,m5Low[i]);
            swingHigh=Math.max(swingHigh,m5High[i]);
        }
        double entryPrice=m5Close[n-1];
        double atr=atr(m5High,m5Low,m5Close,14);
        double minDistance=Math.max(atr*1.25,entryPrice*0.0025);
        double maxDistance=atr*4.0;
        double stopDistance=direction>0?entryPrice-swingLow:swingHigh-entryPrice;
        stopDistance=Math.max(stopDistance,minDistance);
        if(!Double.isFinite(stopDistance)||stopDistance>maxDistance)return null;

        // Estimate round-trip fee + slippage at 0.10% per side.
        double estimatedCost=entryPrice*0.002;
        double netReward=stopDistance*2.0-estimatedCost;
        double netRisk=stopDistance+estimatedCost;
        double netRr=netReward/netRisk;
        if(netRr<1.5)return null;
        double stop=direction>0?entryPrice-stopDistance:entryPrice+stopDistance;
        double target=direction>0?entryPrice+stopDistance*2.0:entryPrice-stopDistance*2.0;
        if(stop<=0||target<=0)return null;
        String reason="1h trend + 15m structure + 5m entry confirmed; "+entry.reason;
        return new Result(symbol,entry.direction,entry.score+direction*2,entryPrice,stop,target,
                netRr,entry.rsi,entry.volumeRatio,atr,reason);
    }

    private static int trend(double[] close,int fast,int slow){
        if(close==null||close.length<Math.max(60,slow+2))return 0;
        double fastNow=ema(close,fast),slowNow=ema(close,slow);
        double fastPrev=emaPrefix(close,fast,close.length-2);
        if(fastNow>slowNow&&fastNow>fastPrev&&close[close.length-1]>slowNow)return 1;
        if(fastNow<slowNow&&fastNow<fastPrev&&close[close.length-1]<slowNow)return -1;
        return 0;
    }
    private static double emaPrefix(double[] values,int period,int endExclusive){
        double a=2.0/(period+1),value=values[0];
        for(int i=1;i<endExclusive;i++)value=a*values[i]+(1-a)*value;
        return value;
    }
    private static void validate(String symbol,double[] open,double[] high,double[] low,
            double[] close,double[] volume,int minimum){
        if(symbol==null||!symbol.matches("[A-Z0-9]{2,20}USDT")||open==null||high==null
                ||low==null||close==null||volume==null||close.length<minimum
                ||open.length!=close.length||high.length!=close.length||low.length!=close.length
                ||volume.length!=close.length)
            throw new IllegalArgumentException("Geçerli sembol ve yeterli kapanmış OHLCV mumları gerekli.");
        for(int i=0;i<close.length;i++)if(!Double.isFinite(open[i])||!Double.isFinite(high[i])
                ||!Double.isFinite(low[i])||!Double.isFinite(close[i])||!Double.isFinite(volume[i])
                ||open[i]<=0||high[i]<Math.max(open[i],close[i])||low[i]>Math.min(open[i],close[i])
                ||low[i]<=0||volume[i]<0)throw new IllegalArgumentException("OHLCV verisi geçersiz.");
    }

    static Result testSignal(String symbol,String direction,double entry,double stop,double target){
        return new Result(symbol,direction,4,entry,stop,target,1.8,55,1.5,1,"test");
    }
    private static double ema(double[] x,int p){double a=2.0/(p+1),v=x[0];for(int i=1;i<x.length;i++)v=a*x[i]+(1-a)*v;return v;}
    private static double rsi(double[] x,int p){double g=0,l=0;for(int i=x.length-p;i<x.length;i++){double d=x[i]-x[i-1];g+=Math.max(0,d);l+=Math.max(0,-d);}if(l==0)return g==0?50:100;return 100-100/(1+g/l);}
    private static double atr(double[] h,double[] l,double[] c,int p){double sum=0;for(int i=c.length-p;i<c.length;i++)sum+=Math.max(h[i]-l[i],Math.max(Math.abs(h[i]-c[i-1]),Math.abs(l[i]-c[i-1])));return sum/p;}
}
