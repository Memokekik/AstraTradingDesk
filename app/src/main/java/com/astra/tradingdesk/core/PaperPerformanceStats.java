package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Performance metrics for the local paper-trading ledger; never used for live orders. */
public final class PaperPerformanceStats {
    public final int closedTrades, wins, losses;
    public final double netPnl, winRatePercent, averageWin, averageLoss;
    public final double profitFactor, expectancy, maxDrawdownPercent;

    private PaperPerformanceStats(int trades, int wins, int losses, double netPnl,
                                  double winRate, double averageWin, double averageLoss,
                                  double profitFactor, double expectancy, double maxDrawdown) {
        this.closedTrades=trades;this.wins=wins;this.losses=losses;this.netPnl=netPnl;
        this.winRatePercent=winRate;this.averageWin=averageWin;this.averageLoss=averageLoss;
        this.profitFactor=profitFactor;this.expectancy=expectancy;this.maxDrawdownPercent=maxDrawdown;
    }

    public static PaperPerformanceStats calculate(List<PaperTradingEngine.Position> positions,
                                                   double startingCapital) {
        if(positions==null||!Double.isFinite(startingCapital)||startingCapital<=0)
            throw new IllegalArgumentException("Başlangıç sermayesi ve işlem listesi geçerli olmalı.");
        List<PaperTradingEngine.Position> closed=new ArrayList<>();
        for(PaperTradingEngine.Position p:positions)if(p!=null&&p.isClosed())closed.add(p);
        Collections.sort(closed, Comparator.comparingLong(PaperTradingEngine.Position::getClosedSequence));
        int wins=0,losses=0;double grossProfit=0,grossLoss=0,net=0,avgWinSum=0,avgLossSum=0;
        double equity=startingCapital,peak=startingCapital,maxDd=0;
        for(PaperTradingEngine.Position p:closed) {
            double pnl=p.getRealizedPnl();
            if(!Double.isFinite(pnl))continue;
            net+=pnl;equity+=pnl;
            if(pnl>0){wins++;grossProfit+=pnl;avgWinSum+=pnl;}
            else if(pnl<0){losses++;grossLoss+=-pnl;avgLossSum+=pnl;}
            peak=Math.max(peak,equity);
            if(peak>0)maxDd=Math.max(maxDd,(peak-equity)/peak*100.0);
        }
        int count=wins+losses;
        double winRate=count==0?0:wins*100.0/count;
        double avgWin=wins==0?0:avgWinSum/wins;
        double avgLoss=losses==0?0:avgLossSum/losses;
        double factor=grossLoss==0?(grossProfit>0?Double.POSITIVE_INFINITY:0):grossProfit/grossLoss;
        double expectancy=count==0?0:net/count;
        return new PaperPerformanceStats(count,wins,losses,net,winRate,avgWin,avgLoss,factor,expectancy,maxDd);
    }
}
