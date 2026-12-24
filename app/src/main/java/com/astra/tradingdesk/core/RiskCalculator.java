package com.astra.tradingdesk.core;

/** Position sizing with explicit fee/slippage reserve. */
public final class RiskCalculator {
    private RiskCalculator() {}
    public static final class Result {
        public final double riskBudget, quantity, notional, stopDistancePercent;
        Result(double r,double q,double n,double p){riskBudget=r;quantity=q;notional=n;stopDistancePercent=p;}
    }
    public static Result calculate(double balance, double riskPercent, double entry,
                                   double stop, double feePercent, double slippagePercent) {
        if(!positive(balance)||!positive(entry)||!positive(stop)||!positive(riskPercent)
                ||riskPercent>5||feePercent<0||slippagePercent<0
                ||!Double.isFinite(feePercent)||!Double.isFinite(slippagePercent)
                ||entry==stop) throw new IllegalArgumentException("Risk parametrelerini kontrol edin. İşlem riski %5'i aşamaz.");
        double distance=Math.abs(entry-stop);
        double friction=(feePercent*2.0+slippagePercent)/100.0;
        double lossPerUnit=distance+entry*friction;
        double budget=balance*riskPercent/100.0;
        double quantity=budget/lossPerUnit;
        return new Result(budget,quantity,quantity*entry,distance/entry*100.0);
    }
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
}