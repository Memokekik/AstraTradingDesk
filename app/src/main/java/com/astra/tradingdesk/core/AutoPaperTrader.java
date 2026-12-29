package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Rule-based autonomous paper trader. It only creates local PaperTradingEngine positions. */
public final class AutoPaperTrader {
    private AutoPaperTrader() {}

    public static final class Opportunity {
        public final String symbol, verdict;
        public final int score;
        public final double price, atr;
        public Opportunity(String symbol,String verdict,int score,double price,double atr) {
            this.symbol=symbol;this.verdict=verdict;this.score=score;this.price=price;this.atr=atr;
        }
    }

    public static final class Result {
        public final int opened, skipped;
        public final List<String> messages;
        private Result(int opened,int skipped,List<String> messages) {
            this.opened=opened;this.skipped=skipped;
            this.messages=Collections.unmodifiableList(messages);
        }
    }

    /**
     * Opens at most maxOpen long paper positions. Risk and exposure are capped per trade;
     * dailyLoss is the realized P/L since the caller's local-day baseline.
     */
    public static Result execute(PaperTradingEngine engine,List<Opportunity> opportunities,
            double equity,double availableCapital,double dailyLoss,double initialCapital,
            double riskPercent,double dailyLossLimitPercent,int maxOpen,double maxExposurePercent,
            double feePercent) {
        if(engine==null||opportunities==null||!positive(equity)||!positive(availableCapital)||
                !positive(initialCapital)||!positive(riskPercent)||riskPercent>2||
                !positive(dailyLossLimitPercent)||dailyLossLimitPercent>10||
                maxOpen<1||maxOpen>10||!positive(maxExposurePercent)||maxExposurePercent>1||
                !Double.isFinite(dailyLoss)||!Double.isFinite(feePercent)||feePercent<0||feePercent>0.5)
            throw new IllegalArgumentException("Otonom demo risk ayarları geçersiz.");

        ArrayList<String> messages=new ArrayList<>();
        int openCount=0;
        double usedExposure=0;
        List<PaperTradingEngine.Position> positions=engine.getPositions();
        for(PaperTradingEngine.Position p:positions) if(!p.isClosed()) {
            openCount++;
            usedExposure+=p.quantity*p.entryPrice;
        }
        if(dailyLoss<=-(initialCapital*dailyLossLimitPercent/100.0)) {
            messages.add("Günlük zarar limiti doldu; yeni demo işlemleri durduruldu.");
            return new Result(0,opportunities.size(),messages);
        }

        int opened=0,skipped=0,alSignals=0,qualifiedSignals=0,bestScore=Integer.MIN_VALUE,bestAlScore=Integer.MIN_VALUE;
        double remainingCash=availableCapital;
        for(Opportunity o:opportunities) {
            if(o!=null){bestScore=Math.max(bestScore,o.score);if("AL".equals(o.verdict)){alSignals++;bestAlScore=Math.max(bestAlScore,o.score);if(o.score>=22)qualifiedSignals++;}}
            if(openCount>=maxOpen) { skipped++; continue; }
            if(o==null||!"AL".equals(o.verdict)||o.score<22||!validSymbol(o.symbol)||
                    !positive(o.price)||!positive(o.atr)) { skipped++; continue; }
            boolean exists=false;
            for(PaperTradingEngine.Position p:positions)
                if(!p.isClosed()&&p.symbol.equalsIgnoreCase(o.symbol)){exists=true;break;}
            if(exists) { skipped++; continue; }

            double stopDistance=Math.max(o.atr*1.5,o.price*0.01);
            if(!Double.isFinite(stopDistance)||stopDistance>=o.price*0.25){skipped++;continue;}
            double stop=o.price-stopDistance;
            double target=o.price+stopDistance*2.0;
            double riskBudget=equity*riskPercent/100.0;
            double feePerUnit=(o.price+stop)*(feePercent/100.0);
            double qtyByRisk=riskBudget/(stopDistance+feePerUnit);
            double remaining=Math.min(remainingCash,equity*maxExposurePercent-usedExposure);
            // Spread the portfolio exposure ceiling across the configured position slots.
            // Otherwise the first trade can consume the entire 30% portfolio exposure budget.
            double perPositionExposure=equity*maxExposurePercent/maxOpen;
            double qtyByCapital=Math.min(remaining,perPositionExposure)/o.price;
            double quantity=Math.min(qtyByRisk,qtyByCapital);
            if(!positive(quantity)||quantity*o.price<5.0){skipped++;continue;}
            try {
                engine.openLong(o.symbol,quantity,o.price,stop,target,feePercent);
                usedExposure+=quantity*o.price;remainingCash-=quantity*o.price*(1.0+feePercent/100.0);openCount++;opened++;
                messages.add(o.symbol+" sanal AL • risk "+String.format(java.util.Locale.US,"%.2f",riskBudget)+" USDT");
            } catch(IllegalArgumentException ex) { skipped++; }
        }
        if(opened==0&&messages.isEmpty()){
            if(alSignals==0)messages.add("İşlem yok: taranan ilk 10 adayda AL sinyali bulunmadı. En yüksek puan: "+(bestScore==Integer.MIN_VALUE?"yok":bestScore)+".");
            else if(qualifiedSignals==0)messages.add("İşlem yok: AL sinyali var ancak 22 puan eşiğini geçen yok. En yüksek AL puanı: "+bestAlScore+".");
            else messages.add("Sinyal koşulu sağlandı; ancak açık pozisyon, sermaye, minimum emir veya risk sınırı yeni işlemi engelledi.");
        }
        return new Result(opened,skipped,messages);
    }

    private static boolean validSymbol(String s){return s!=null&&s.matches("[A-Z0-9]{2,20}USDT");}
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
}
