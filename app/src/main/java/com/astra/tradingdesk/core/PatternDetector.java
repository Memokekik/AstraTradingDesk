package com.astra.tradingdesk.core;

/** Conservative, rule-based detection of simple double-top and double-bottom structures. */
public final class PatternDetector {
    private PatternDetector() {}
    public static final class Result {
        public final String name, bias;
        public final int firstPivot, secondPivot;
        public final double similarityPercent, neckline;
        private Result(String name,String bias,int first,int second,double similarity,double neckline){
            this.name=name;this.bias=bias;this.firstPivot=first;this.secondPivot=second;
            this.similarityPercent=similarity;this.neckline=neckline;
        }
    }

    public static Result detect(double[] high,double[] low,double tolerancePercent,double minSwingPercent) {
        if(high==null||low==null||high.length!=low.length||high.length<15
                ||!Double.isFinite(tolerancePercent)||tolerancePercent<=0||tolerancePercent>5
                ||!Double.isFinite(minSwingPercent)||minSwingPercent<=0||minSwingPercent>20)
            throw new IllegalArgumentException("Formasyon girdileri geçersiz.");
        int n=high.length;
        for(int i=0;i<n;i++)if(!Double.isFinite(high[i])||!Double.isFinite(low[i])||high[i]<=0||low[i]<=0||high[i]<low[i])
            throw new IllegalArgumentException("Mum verisi geçersiz.");
        int a=-1,b=-1;double best=Double.MAX_VALUE,bestNeck=0;
        for(int j=Math.max(6,n-30);j<n-3;j++) {
            if(!pivotHigh(high,j))continue;
            for(int i=Math.max(2,j-25);i<j-4;i++) {
                if(!pivotHigh(high,i))continue;
                double avg=(high[i]+high[j])/2.0;
                double diff=Math.abs(high[i]-high[j])/avg*100.0;
                if(diff>tolerancePercent||diff>=best)continue;
                double trough=Double.MAX_VALUE;
                for(int k=i+2;k<j-1;k++)trough=Math.min(trough,low[k]);
                double depth=(avg-trough)/avg*100.0;
                if(depth>=minSwingPercent){a=i;b=j;best=diff;bestNeck=trough;}
            }
        }
        if(a>=0)return new Result("ÇİFT TEPE","NEGATİF",a,b,best,bestNeck);
        a=-1;b=-1;best=Double.MAX_VALUE;bestNeck=0;
        for(int j=Math.max(6,n-30);j<n-3;j++) {
            if(!pivotLow(low,j))continue;
            for(int i=Math.max(2,j-25);i<j-4;i++) {
                if(!pivotLow(low,i))continue;
                double avg=(low[i]+low[j])/2.0;
                double diff=Math.abs(low[i]-low[j])/avg*100.0;
                if(diff>tolerancePercent||diff>=best)continue;
                double peak=0;
                for(int k=i+2;k<j-1;k++)peak=Math.max(peak,high[k]);
                double height=(peak-avg)/avg*100.0;
                if(height>=minSwingPercent){a=i;b=j;best=diff;bestNeck=peak;}
            }
        }
        if(a>=0)return new Result("ÇİFT DİP","POZİTİF",a,b,best,bestNeck);
        return null;
    }
    private static boolean pivotHigh(double[] x,int i){return x[i]>x[i-1]&&x[i]>=x[i+1];}
    private static boolean pivotLow(double[] x,int i){return x[i]<x[i-1]&&x[i]<=x[i+1];}
}
