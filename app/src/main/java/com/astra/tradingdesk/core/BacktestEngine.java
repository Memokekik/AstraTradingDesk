package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Long-only spot backtester. Signals are known at candle close and executed
 * at the next candle open. If stop and target are both touched in one candle,
 * stop is assumed first (conservative). Fees and adverse slippage are charged
 * on both sides. This is a research simulator, not a prediction engine.
 */
public final class BacktestEngine {
    private BacktestEngine() {}

    public static final class Trade {
        public final int entryIndex, exitIndex;
        public final double entryPrice, exitPrice, quantity, netPnl, rMultiple;
        public final String exitReason;
        private Trade(int ei,int xi,double ep,double xp,double q,double pnl,double r,String reason) {
            entryIndex=ei;exitIndex=xi;entryPrice=ep;exitPrice=xp;quantity=q;
            netPnl=pnl;rMultiple=r;exitReason=reason;
        }
    }
    public static final class Result {
        public final double initialCapital, finalCapital, netReturnPercent, winRatePercent;
        public final double profitFactor, maxDrawdownPercent, grossProfit, grossLoss;
        public final int trades, wins, losses;
        public final List<Trade> tradeList;
        private Result(double initial,double fin,double winRate,double pf,double dd,
                       double gp,double gl,int wins,int losses,List<Trade> list) {
            initialCapital=initial;finalCapital=fin;netReturnPercent=(fin/initial-1)*100;
            winRatePercent=winRate;profitFactor=pf;maxDrawdownPercent=dd;
            grossProfit=gp;grossLoss=gl;this.wins=wins;this.losses=losses;
            trades=list.size();tradeList=Collections.unmodifiableList(list);
        }
    }
    private static final class Position {
        int entryIndex; double entry,stop,target,qty,entryFee,riskCash;
    }

    /**
     * signals[i] is evaluated after candle i closes: 1=enter, -1=exit, 0=hold.
     * stopPercent is distance below entry; targetR is target distance / stop distance.
     */
    public static Result run(double[] open,double[] high,double[] low,double[] close,int[] signals,
                             double initialCapital,double riskPercent,double stopPercent,double targetR,
                             double feePercent,double slippagePercent) {
        validate(open,high,low,close,signals,initialCapital,riskPercent,stopPercent,targetR,feePercent,slippagePercent);
        double cash=initialCapital,peak=initialCapital,maxDd=0,gp=0,gl=0;
        int wins=0,losses=0; Position p=null; List<Trade> trades=new ArrayList<>();
        for(int i=0;i<close.length;i++) {
            boolean exitedThisCandle=false;
            if(p!=null) {
                double exit=Double.NaN; String reason="";
                if(open[i]<=p.stop){exit=open[i]*(1-slippagePercent/100);reason="STOP_GAP";}
                else if(open[i]>=p.target){exit=p.target*(1-slippagePercent/100);reason="TARGET";}
                else if(low[i]<=p.stop){exit=p.stop*(1-slippagePercent/100);reason="STOP";}
                else if(high[i]>=p.target){exit=p.target*(1-slippagePercent/100);reason="TARGET";}
                else if(i>0&&signals[i-1]<0){exit=open[i]*(1-slippagePercent/100);reason="SIGNAL";}
                if(Double.isFinite(exit)) {
                    double gross=(exit-p.entry)*p.qty,exitFee=exit*p.qty*feePercent/100;
                    double pnl=gross-p.entryFee-exitFee;
                    cash+=p.qty*exit-exitFee;
                    double r=p.riskCash==0?0:pnl/p.riskCash;
                    trades.add(new Trade(p.entryIndex,i,p.entry,exit,p.qty,pnl,r,reason));
                    if(pnl>0){wins++;gp+=pnl;}else{losses++;gl+=-pnl;}
                    p=null;
                    exitedThisCandle=true;
                }
            }
            // Never re-enter on the same candle after an intrabar exit.
            if(p==null&&!exitedThisCandle&&i>0&&signals[i-1]>0&&cash>0) {
                double entry=open[i]*(1+slippagePercent/100);
                double stop=entry*(1-stopPercent/100),target=entry*(1+stopPercent/100*targetR);
                double riskCash=cash*riskPercent/100;
                double perUnitRisk=entry-stop+entry*(2*feePercent+slippagePercent)/100;
                double qty=Math.min(riskCash/perUnitRisk,cash/(entry*(1+feePercent/100)));
                if(Double.isFinite(qty)&&qty>0) {
                    double cost=qty*entry,fee=cost*feePercent/100;
                    cash-=cost+fee;
                    p=new Position();p.entryIndex=i;p.entry=entry;p.stop=stop;p.target=target;
                    p.qty=qty;p.entryFee=fee;p.riskCash=riskCash;
                }
            }
            double equity=cash+(p==null?0:p.qty*close[i]);
            peak=Math.max(peak,equity);
            if(peak>0)maxDd=Math.max(maxDd,(peak-equity)/peak*100);
        }
        if(p!=null) {
            int i=close.length-1;double exit=close[i]*(1-slippagePercent/100);
            double gross=(exit-p.entry)*p.qty,fee=exit*p.qty*feePercent/100,pnl=gross-p.entryFee-fee;
            cash+=p.qty*exit-fee;
            trades.add(new Trade(p.entryIndex,i,p.entry,exit,p.qty,pnl,p.riskCash==0?0:pnl/p.riskCash,"END_OF_DATA"));
            if(pnl>0){wins++;gp+=pnl;}else{losses++;gl+=-pnl;}
        }
        double finalCapital=cash;
        double pf=gl==0?(gp>0?Double.POSITIVE_INFINITY:0):gp/gl;
        return new Result(initialCapital,finalCapital,trades.isEmpty()?0:wins*100.0/trades.size(),
                pf,maxDd,gp,gl,wins,losses,trades);
    }

    private static void validate(double[] o,double[] h,double[] l,double[] c,int[] s,
                                 double capital,double risk,double stop,double target,double fee,double slip) {
        if(o==null||h==null||l==null||c==null||s==null||o.length<3||o.length!=h.length
                ||h.length!=l.length||l.length!=c.length||c.length!=s.length)
            throw new IllegalArgumentException("Backtest için eşit uzunlukta OHLC ve sinyal dizileri gerekli.");
        if(!positive(capital)||!positive(risk)||risk>5||!positive(stop)||stop>=50
                ||!positive(target)||target>20||!Double.isFinite(fee)||fee<0||fee>2
                ||!Double.isFinite(slip)||slip<0||slip>5)
            throw new IllegalArgumentException("Backtest risk, stop, hedef, komisyon veya kayma parametresi geçersiz.");
        for(int i=0;i<c.length;i++)if(!positive(o[i])||!positive(h[i])||!positive(l[i])||!positive(c[i])
                ||h[i]<Math.max(o[i],c[i])||l[i]>Math.min(o[i],c[i])||h[i]<l[i])
            throw new IllegalArgumentException("OHLC mum verisi geçersiz.");
    }
    private static boolean positive(double x){return Double.isFinite(x)&&x>0;}
}