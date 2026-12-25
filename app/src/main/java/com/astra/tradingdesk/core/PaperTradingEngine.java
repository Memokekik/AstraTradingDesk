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
    private double realizedTotal;
    private long nextCloseSequence=1;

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
    }
    private static double fees(double entry,double exit,double qty,double rate){return (entry+exit)*qty*rate;}
    private static boolean positive(double v){return Double.isFinite(v)&&v>0;}
    public synchronized List<Position> getPositions(){return Collections.unmodifiableList(new ArrayList<>(positions));}
    public synchronized double getRealizedTotal(){return realizedTotal;}

    /** Compact local snapshot for SharedPreferences; no account or exchange credentials are stored. */
    public synchronized String exportState() {
        StringBuilder out=new StringBuilder();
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
        positions.clear();realizedTotal=0;nextCloseSequence=1;
        if(snapshot==null||snapshot.trim().isEmpty())return;
        for(String row:snapshot.split("\\n")) {
            try {
                String[] v=row.split("\\|",-1);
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
    }
}
