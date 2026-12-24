package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Rule-based chart-pattern candidates; confirmation requires a closing-price breakout. */
public final class PatternDetector {
    private PatternDetector() {}
    public static final class Result {
        public final String name,bias,status;
        public final int firstPivot,secondPivot;
        public final double similarityPercent,neckline;
        public final boolean confirmed;
        private Result(String name,String bias,int first,int second,double similarity,double neckline,boolean confirmed){
            this.name=name;this.bias=bias;this.firstPivot=first;this.secondPivot=second;
            this.similarityPercent=similarity;this.neckline=neckline;this.confirmed=confirmed;
            this.status=confirmed?"KIRILIM TEYİTLİ":"OLASI / TEYİT BEKLİYOR";
        }
    }
    public static Result detect(double[] high,double[] low,double tolerancePercent,double minSwingPercent){
        List<Result> all=detectAll(high,low,closeFromMid(high,low),tolerancePercent,minSwingPercent);
        return all.isEmpty()?null:all.get(0);
    }
    public static List<Result> detectAll(double[] high,double[] low,double[] close,double tolerancePercent,double minSwingPercent){
        validate(high,low,close,tolerancePercent,minSwingPercent);
        int n=high.length,from=Math.max(0,n-60);
        ArrayList<Result> out=new ArrayList<>();
        // Double top / bottom, using separated local pivots and a meaningful intervening swing.
        for(int j=Math.max(6,n-30);j<n-2;j++) if(pivotHigh(high,j))
            for(int i=Math.max(from+2,j-25);i<j-4;i++) if(pivotHigh(high,i)){
                double avg=(high[i]+high[j])/2,diff=Math.abs(high[i]-high[j])/avg*100,trough=Double.MAX_VALUE;
                for(int k=i+2;k<j-1;k++)trough=Math.min(trough,low[k]);
                if(diff<=tolerancePercent&&(avg-trough)/avg*100>=minSwingPercent)
                    add(out,new Result("ÇİFT TEPE","NEGATİF",i,j,similarity(diff,tolerancePercent),trough,close[n-1]<trough));
            }
        for(int j=Math.max(6,n-30);j<n-2;j++) if(pivotLow(low,j))
            for(int i=Math.max(from+2,j-25);i<j-4;i++) if(pivotLow(low,i)){
                double avg=(low[i]+low[j])/2,diff=Math.abs(low[i]-low[j])/avg*100,peak=0;
                for(int k=i+2;k<j-1;k++)peak=Math.max(peak,high[k]);
                if(diff<=tolerancePercent&&(peak-avg)/avg*100>=minSwingPercent)
                    add(out,new Result("ÇİFT DİP","POZİTİF",i,j,similarity(diff,tolerancePercent),peak,close[n-1]>peak));
            }
        // Head and shoulders / inverse: three confirmed pivots, central head protrudes.
        ArrayList<Integer> highs=pivots(high,true,from),lows=pivots(low,false,from);
        for(int z=2;z<highs.size();z++){
            int a=highs.get(z-2),b=highs.get(z-1),c=highs.get(z);
            double shoulders=(high[a]+high[c])/2,head=high[b];
            double diff=Math.abs(high[a]-high[c])/shoulders*100;
            if(b-a>=3&&c-b>=3&&head>shoulders&&diff<=Math.max(4,tolerancePercent*2)){
                double neck=Math.min(min(low,a,b),min(low,b,c));
                add(out,new Result("OMUZ-BAŞ-OMUZ","NEGATİF",a,c,similarity(diff,Math.max(4,tolerancePercent*2)),neck,close[n-1]<neck));
            }
        }
        for(int z=2;z<lows.size();z++){
            int a=lows.get(z-2),b=lows.get(z-1),c=lows.get(z);
            double shoulders=(low[a]+low[c])/2,head=low[b];
            double diff=Math.abs(low[a]-low[c])/shoulders*100;
            if(b-a>=3&&c-b>=3&&head<shoulders&&diff<=Math.max(4,tolerancePercent*2)){
                double neck=Math.max(max(high,a,b),max(high,b,c));
                add(out,new Result("TERS OBO","POZİTİF",a,c,similarity(diff,Math.max(4,tolerancePercent*2)),neck,close[n-1]>neck));
            }
        }
        // Sloping resistance/support over recent confirmed swing points.
        if(highs.size()>=2&&lows.size()>=2){
            int h0=highs.get(highs.size()-2),h1=highs.get(highs.size()-1);
            int l0=lows.get(lows.size()-2),l1=lows.get(lows.size()-1);
            double hs=(high[h1]-high[h0])/Math.max(1,h1-h0),ls=(low[l1]-low[l0])/Math.max(1,l1-l0);
            double scale=close[n-1];
            double flat=scale*0.0008;
            String name=null,bias="NÖTR";double boundary=0;boolean confirmed=false;
            if(Math.abs(hs)<=flat&&ls>flat){name="YÜKSELEN ÜÇGEN";bias="POZİTİF";boundary=(high[h0]+high[h1])/2;confirmed=close[n-1]>boundary;}
            else if(hs< -flat&&Math.abs(ls)<=flat){name="ALÇALAN ÜÇGEN";bias="NEGATİF";boundary=(low[l0]+low[l1])/2;confirmed=close[n-1]<boundary;}
            else if(hs< -flat&&ls>flat){name="SİMETRİK ÜÇGEN";bias="NÖTR";boundary=(high[h1]+low[l1])/2;}
            else if(hs>flat&&ls>flat&&hs>ls){name="YÜKSELEN TAKOZ";bias="NEGATİF";boundary=low[l1];}
            else if(hs< -flat&&ls< -flat&&hs<ls){name="DÜŞEN TAKOZ";bias="POZİTİF";boundary=high[h1];}
            if(name!=null)add(out,new Result(name,bias,h0,l1,70,boundary,confirmed));
        }
        // Impulse followed by a compact, contracting range: flag/pennant candidate.
        int impulseStart=Math.max(from,n-24),conStart=Math.max(impulseStart+5,n-10);
        if(n-conStart>=5){
            double impulse=(close[conStart-1]-close[impulseStart])/close[impulseStart]*100;
            double rangeHigh=max(high,conStart,n),rangeLow=min(low,conStart,n);
            double priorHigh=max(high,impulseStart,conStart),priorLow=min(low,impulseStart,conStart);
            double contraction=(rangeHigh-rangeLow)/Math.max(1e-12,priorHigh-priorLow);
            if(Math.abs(impulse)>=4&&contraction<0.75){
                String bias=impulse>0?"POZİTİF":"NEGATİF";
                boolean confirmed=impulse>0?close[n-1]>rangeHigh:close[n-1]<rangeLow;
                String type=contraction<0.45?"FLAMA":"BAYRAK";
                add(out,new Result((impulse>0?"BOĞA ":"AYI ")+type,bias,impulseStart,n-1,Math.min(99,60+Math.abs(impulse)*2),impulse>0?rangeHigh:rangeLow,confirmed));
            }
        }
        Collections.sort(out,(a,b)->{if(a.confirmed!=b.confirmed)return a.confirmed?-1:1;return Double.compare(b.similarityPercent,a.similarityPercent);});
        return Collections.unmodifiableList(out);
    }
    private static void add(List<Result> list,Result r){for(Result x:list)if(x.name.equals(r.name))return;list.add(r);}
    private static ArrayList<Integer> pivots(double[] a,boolean high,int from){ArrayList<Integer> p=new ArrayList<>();for(int i=Math.max(2,from+2);i<a.length-2;i++)if(high?pivotHigh(a,i):pivotLow(a,i))p.add(i);return p;}
    private static boolean pivotHigh(double[] a,int i){return a[i]>a[i-1]&&a[i]>=a[i+1]&&a[i]>a[i-2]&&a[i]>=a[i+2];}
    private static boolean pivotLow(double[] a,int i){return a[i]<a[i-1]&&a[i]<=a[i+1]&&a[i]<a[i-2]&&a[i]<=a[i+2];}
    private static double min(double[] a,int x,int y){double v=Double.MAX_VALUE;for(int i=x+1;i<y;i++)v=Math.min(v,a[i]);return v==Double.MAX_VALUE?a[x]:v;}
    private static double max(double[] a,int x,int y){double v=-Double.MAX_VALUE;for(int i=x+1;i<y;i++)v=Math.max(v,a[i]);return v==-Double.MAX_VALUE?a[x]:v;}
    private static double min(double[] a,int from,int to,boolean ignored){return min(a,from,to);}
    private static double min(double[] a,int from,int to){double v=Double.MAX_VALUE;for(int i=from;i<to;i++)v=Math.min(v,a[i]);return v;}
    private static double max(double[] a,int from,int to){double v=-Double.MAX_VALUE;for(int i=from;i<to;i++)v=Math.max(v,a[i]);return v;}
    private static double similarity(double diff,double tolerance){return Math.max(0,100.0-diff/Math.max(0.0001,tolerance)*100.0);}
    private static double[] closeFromMid(double[] h,double[] l){double[] c=new double[h.length];for(int i=0;i<c.length;i++)c[i]=(h[i]+l[i])/2;return c;}
    private static void validate(double[] h,double[] l,double[] c,double tol,double swing){
        if(h==null||l==null||c==null||h.length!=l.length||h.length!=c.length||h.length<20||!Double.isFinite(tol)||tol<=0||tol>5||!Double.isFinite(swing)||swing<=0||swing>20)throw new IllegalArgumentException("Formasyon girdileri geçersiz.");
        for(int i=0;i<h.length;i++)if(!Double.isFinite(h[i])||!Double.isFinite(l[i])||!Double.isFinite(c[i])||h[i]<=0||l[i]<=0||c[i]<=0||h[i]<l[i]||c[i]>h[i]||c[i]<l[i])throw new IllegalArgumentException("Mum verisi geçersiz.");
    }
}