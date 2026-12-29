package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Local-only long spot paper trading. It never submits exchange orders. */
public final class PaperTradingEngine {
    public static final class Position {
        public final String symbol;
        public final double quantity, entryPrice, stopPrice, targetPrice, feeRate;
        private double markPrice;
        private boolean closed;
        private double realizedPnl;
        private String exitReason = "";
        private long closedSequence;
        private Position(String symbol,double quantity,double entry,double stop,double target,double feeRate) {
            this.symbol=symbol;this.quantity=quantity;this.entryPrice=entry;this.stopPrice=stop;
            this.targetPrice=target;this.feeRate=feeRate;this.markPrice=entry;
        }
        public double getMarkPrice(){return markPrice;}
        public boolean isClosed(){return closed;}
        public double getUnrealizedPnl(){return closed?0:(markPrice-entryPrice)*quantity-fees(entryPrice,markPrice,quantity,feeRate);}
        public double getRealizedPnl(){return realizedPnl;}
        public String getExitReason(){return exitReason;}
        public long getClosedSequence(){return closedSequence;}
    }

    private final List<Position> positions=new ArrayList<>();
    private double initialBalance=1000.0;
    private double availableBalance=1000.0;
    private double realizedTotal;
    private long nextCloseSequence=1;
    private static final int MAX_OPEN_POSITIONS=5;
    private static final double MAX_RISK_PER_POSITION_PERCENT=2.0;

    public synchronized Position openLong(String symbol,double quantity,double entry,double stop,
                                           double target,double feePercent) {
        if(symbol==null||symbol.trim().isEmpty()||!positive(quantity)||!positive(entry)
                ||!positive(stop)||!positive(target)||stop>=entry||target<=entry
                ||!Double.isFinite(feePercent)||feePercent<0||feePercent>2)
            throw new IllegalArgumentException("Demo pozisyon parametreleri geçersiz.");
        int openCount=0;
        for(Position existing:positions)if(!existing.closed)openCount++;
        if(openCount>=MAX_OPEN_POSITIONS)
            throw new IllegalArgumentException("En fazla "+MAX_OPEN_POSITIONS+" açık demo Spot pozisyonu tutulabilir.");
        double feeRate=feePercent/100.0;
        double required=quantity*entry*(1.0+feeRate);
        if(!Double.isFinite(required)||required>availableBalance+1e-8)
            throw new IllegalArgumentException("Demo bakiyesi yetersiz. Kullanılabilir bakiye: "+availableBalance+" USDT.");
        double plannedRisk=(entry-stop)*quantity+fees(entry,stop,quantity,feeRate);
        if(!Double.isFinite(plannedRisk)||plannedRisk>initialBalance*MAX_RISK_PER_POSITION_PERCENT/100.0+1e-8)
            throw new IllegalArgumentException("İşlem riski başlangıç sanal bakiyesinin %2 sınırını aşıyor.");
        Position p=new Position(symbol.trim().toUpperCase(),quantity,entry,stop,target,feeRate);
        availableBalance-=required;
        positions.add(p);return p;
    }

    /** Updates a simulated market price and triggers stop/target exits. */
    public synchronized List<Position> updatePrice(String symbol,double price) {
        if(symbol==null||symbol.trim().isEmpty()||!positive(price))
            throw new IllegalArgumentException("Fiyat veya parite geçersiz.");
        List<Position> closedNow=new ArrayList<>();
        for(Position p:positions) {
            if(!p.closed&&p.symbol.equalsIgnoreCase(symbol)) {
                p.markPrice=price;
                if(price<=p.stopPrice)closeInternal(p,price,"STOP");
                else if(price>=p.targetPrice)closeInternal(p,price,"HEDEF");
                if(p.closed)closedNow.add(p);
            }
        }
        return Collections.unmodifiableList(closedNow);
    }

    public synchronized double close(Position p,double price) {
        if(p==null||!positions.contains(p)||p.closed||!positive(price))
            throw new IllegalArgumentException("Kapatılacak açık demo pozisyon bulunamadı.");
        closeInternal(p,price,"MANUEL");
        return p.realizedPnl;
    }

    private void closeInternal(Position p,double price,String reason) {
        p.markPrice=price;p.realizedPnl=(price-p.entryPrice)*p.quantity
                -fees(p.entryPrice,price,p.quantity,p.feeRate);
        p.exitReason=reason;p.closed=true;p.closedSequence=nextCloseSequence++;realizedTotal+=p.realizedPnl;
        availableBalance+=price*p.quantity*(1.0-p.feeRate);
    }
    private static double fees(double entry,double exit,double qty,double rate){return (entry+exit)*qty*rate;}
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
    public synchronized List<Position> getPositions(){return Collections.unmodifiableList(new ArrayList<>(positions));}
    public synchronized double getRealizedTotal(){return realizedTotal;}
    public synchronized double getInitialBalance(){return initialBalance;}
    public synchronized double getAvailableBalance(){return availableBalance;}
    /** Align the Spot engine cash gate with the unified Spot/Futures demo ledger before opening. */
    public synchronized void syncAvailableBalanceFromSharedWallet(double sharedAvailableBalance){
        if(!Double.isFinite(sharedAvailableBalance)||sharedAvailableBalance<0)
            throw new IllegalArgumentException("Ortak demo kasa bakiyesi geçersiz.");
        availableBalance=sharedAvailableBalance;
    }
    public synchronized double getUnrealizedTotal(){double total=0;for(Position p:positions)if(!p.closed)total+=p.getUnrealizedPnl();return total;}
    public synchronized double getEquity(){double total=availableBalance;for(Position p:positions)if(!p.closed)total+=p.markPrice*p.quantity*(1.0-p.feeRate);return total;}
    /** Remove closed Spot history while preserving shared-wallet accounting and open positions. */
    public synchronized void clearClosedHistory(){
        for(int i=positions.size()-1;i>=0;i--)if(positions.get(i).closed)positions.remove(i);
    }

    /** Reset the local demo wallet. Open positions must be closed first. */
    public synchronized void resetWallet(double balance){
        if(!positive(balance)||balance>1_000_000_000.0)throw new IllegalArgumentException("Demo bakiye 0 ile 1.000.000.000 USDT arasında olmalı.");
        for(Position p:positions)if(!p.closed)throw new IllegalStateException("Önce açık demo pozisyonlarını kapatın.");
        positions.clear();initialBalance=balance;availableBalance=balance;realizedTotal=0;nextCloseSequence=1;
    }

    /** Compact local snapshot for SharedPreferences; no account or exchange credentials are stored. */
    public synchronized String exportState() {
        StringBuilder out=new StringBuilder();
        out.append("@WALLET|").append(initialBalance).append('|').append(availableBalance).append('|').append(realizedTotal);
        for(Position p:positions) {
            if(out.length()>0)out.append("\n");
            out.append(p.symbol).append('|').append(p.quantity).append('|').append(p.entryPrice).append('|')
                    .append(p.stopPrice).append('|').append(p.targetPrice).append('|').append(p.feeRate).append('|')
                    .append(p.markPrice).append('|').append(p.closed).append('|').append(p.realizedPnl).append('|')
                    .append(p.exitReason).append('|').append(p.closedSequence);
        }
        return out.toString();
    }

    /** Restore only structurally and financially valid local records. */
    public synchronized void restoreState(String snapshot) {
        positions.clear();realizedTotal=0;nextCloseSequence=1;initialBalance=1000.0;availableBalance=1000.0;
        if(snapshot==null||snapshot.trim().isEmpty())return;
        boolean walletFound=false, realizedHeaderFound=false;
        double headerRealized=0;
        for(String row:snapshot.split("\\n")) {
            try {
                String[] v=row.split("\\|",-1);
                if((v.length==3||v.length==4)&&"@WALLET".equals(v[0])){
                    double initial=Double.parseDouble(v[1]),available=Double.parseDouble(v[2]);
                    double headerPnl=v.length==4?Double.parseDouble(v[3]):0;
                    if(positive(initial)&&initial<=1_000_000_000.0&&Double.isFinite(available)&&available>=0
                            &&Double.isFinite(headerPnl)){
                        initialBalance=initial;availableBalance=available;walletFound=true;
                        if(v.length==4){headerRealized=headerPnl;realizedHeaderFound=true;}
                    }
                    continue;
                }
                if((v.length!=10&&v.length!=11)||v[0].trim().isEmpty()
                        ||!("true".equalsIgnoreCase(v[7])||"false".equalsIgnoreCase(v[7])))continue;
                double quantity=Double.parseDouble(v[1]),entry=Double.parseDouble(v[2]);
                double stop=Double.parseDouble(v[3]),target=Double.parseDouble(v[4]);
                double feeRate=Double.parseDouble(v[5]),mark=Double.parseDouble(v[6]);
                boolean closed=Boolean.parseBoolean(v[7]);
                double pnl=Double.parseDouble(v[8]);
                if(!positive(quantity)||!positive(entry)||!positive(stop)||!positive(target)||!positive(mark)
                        ||stop>=entry||target<=entry||!Double.isFinite(feeRate)||feeRate<0||feeRate>0.02
                        ||!Double.isFinite(pnl))continue;
                Position p=new Position(v[0].trim().toUpperCase(),quantity,entry,stop,target,feeRate);
                p.markPrice=mark;p.closed=closed;p.realizedPnl=pnl;p.exitReason=v[9];
                if(closed){long sequence=v.length==11?Long.parseLong(v[10]):nextCloseSequence;
                    if(sequence<1)continue;p.closedSequence=sequence;nextCloseSequence=Math.max(nextCloseSequence,sequence+1);}
                if(closed&&p.exitReason.trim().isEmpty())continue;
                if(!closed&&(!p.exitReason.isEmpty()||p.realizedPnl!=0.0))continue;
                positions.add(p);if(p.closed)realizedTotal+=p.realizedPnl;
            } catch(Exception ignored) { /* Ignore malformed local records, keep valid ones. */ }
        }
        if(realizedHeaderFound)realizedTotal=headerRealized;
        double calculatedAvailable=initialBalance+realizedTotal;
        for(Position p:positions)if(!p.closed)calculatedAvailable-=p.quantity*p.entryPrice*(1.0+p.feeRate);
        if(!Double.isFinite(calculatedAvailable)||calculatedAvailable<0)calculatedAvailable=0;
        double tolerance=Math.max(0.01,initialBalance*1e-8);
        if(!walletFound||Math.abs(availableBalance-calculatedAvailable)>tolerance)
            availableBalance=calculatedAvailable;
    }
}
