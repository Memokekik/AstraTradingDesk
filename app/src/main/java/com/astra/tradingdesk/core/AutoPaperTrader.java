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

        int opened=0,skipped=0;
        for(Opportunity o:opportunities) {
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
            double remaining=Math.min(availableCapital-usedExposure,equity*maxExposurePercent-usedExposure);
            double qtyByCapital=remaining/o.price;
            double quantity=Math.min(qtyByRisk,qtyByCapital);
            if(!positive(quantity)||quantity*o.price<5.0){skipped++;continue;}
            try {
                engine.openLong(o.symbol,quantity,o.price,stop,target,feePercent);
                usedExposure+=quantity*o.price;openCount++;opened++;
                messages.add(o.symbol+" sanal AL • risk "+String.format(java.util.Locale.US,"%.2f",riskBudget)+" USDT");
            } catch(IllegalArgumentException ex) { skipped++; }
        }
        if(opened==0&&messages.isEmpty())messages.add("Risk ve sinyal koşullarını karşılayan yeni fırsat bulunamadı.");
        return new Result(opened,skipped,messages);
    }

    private static boolean validSymbol(String s){return s!=null&&s.matches("[A-Z0-9]{2,20}USDT");}
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
}
