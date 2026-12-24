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
        private Position(String symbol,double quantity,double entry,double stop,double target,double feeRate) {
            this.symbol=symbol;this.quantity=quantity;this.entryPrice=entry;this.stopPrice=stop;
            this.targetPrice=target;this.feeRate=feeRate;this.markPrice=entry;
        }
        public double getMarkPrice(){return markPrice;}
        public boolean isClosed(){return closed;}
        public double getUnrealizedPnl(){return closed?0:(markPrice-entryPrice)*quantity-fees(entryPrice,markPrice,quantity,feeRate);}
        public double getRealizedPnl(){return realizedPnl;}
        public String getExitReason(){return exitReason;}
    }

    private final List<Position> positions=new ArrayList<>();
    private double realizedTotal;

    public synchronized Position openLong(String symbol,double quantity,double entry,double stop,
                                           double target,double feePercent) {
        if(symbol==null||symbol.trim().isEmpty()||!positive(quantity)||!positive(entry)
                ||!positive(stop)||!positive(target)||stop>=entry||target<=entry
                ||!Double.isFinite(feePercent)||feePercent<0||feePercent>2)
            throw new IllegalArgumentException("Demo pozisyon parametreleri geçersiz.");
        Position p=new Position(symbol.trim().toUpperCase(),quantity,entry,stop,target,feePercent/100.0);
        positions.add(p);return p;
    }

    /** Updates a simulated market price and triggers stop/target exits. */
    public synchronized List<Position> updatePrice(String symbol,double price) {
        if(!positive(price))throw new IllegalArgumentException("Fiyat geçersiz.");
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
        p.exitReason=reason;p.closed=true;realizedTotal+=p.realizedPnl;
    }
    private static double fees(double entry,double exit,double qty,double rate){return (entry+exit)*qty*rate;}
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
    public synchronized List<Position> getPositions(){return Collections.unmodifiableList(new ArrayList<>(positions));}
    public synchronized double getRealizedTotal(){return realizedTotal;}
}
