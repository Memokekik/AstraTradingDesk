package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class IrisLearningIntelligenceTest {
    @Test public void waitsForFiveTradesBeforeDrawingMarketDirectionLesson() {
        ArrayList<IrisLearningIntelligence.Trade> rows = new ArrayList<>();
        for (int i=0;i<4;i++) rows.add(new IrisLearningIntelligence.Trade(
                "FUTURES","BTCUSDT","SHORT","STOP",-2,0.2));
        String report = IrisLearningIntelligence.summarize(rows);
        assertTrue(report.contains("grup başına en az 5"));
        assertFalse(report.contains("FUTURES SHORT:"));
    }

    @Test public void detectsRepeatedStopLossClusterOnlyWithEnoughEvidence() {
        ArrayList<IrisLearningIntelligence.Trade> rows = new ArrayList<>();
        for (int i=0;i<5;i++) rows.add(new IrisLearningIntelligence.Trade(
                "FUTURES","BTCUSDT","SHORT","STOP",-1,0.1));
        String report = IrisLearningIntelligence.summarize(rows);
        assertTrue(report.contains("Tekrarlayan stop-kayıp kümesi"));
        assertTrue(report.contains("FUTURES BTCUSDT SHORT"));
    }

    @Test public void separatesSpotAndFuturesAndKeepsCostsInformational() {
        ArrayList<IrisLearningIntelligence.Trade> rows = new ArrayList<>();
        for (int i=0;i<5;i++) rows.add(new IrisLearningIntelligence.Trade(
                "FUTURES","ETHUSDT","LONG","HEDEF",2,0.3));
        for (int i=0;i<5;i++) rows.add(new IrisLearningIntelligence.Trade(
                "SPOT","ETHUSDT","LONG","STOP",-1,0.2));
        String report = IrisLearningIntelligence.summarize(rows);
        assertTrue(report.contains("FUTURES LONG"));
        assertTrue(report.contains("SPOT LONG"));
        assertTrue(report.contains("Net P/L işlem maliyetlerini zaten içerir"));
        assertTrue(report.contains("Maliyet"));
    }

    @Test public void rejectsInvalidOrUnknownTrades() {
        ArrayList<IrisLearningIntelligence.Trade> rows = new ArrayList<>();
        rows.add(new IrisLearningIntelligence.Trade("MARGIN","BTCUSDT","LONG","STOP",-1,0.2));
        rows.add(new IrisLearningIntelligence.Trade("SPOT","BTCUSDT","LONG","STOP",Double.NaN,0.2));
        assertTrue(IrisLearningIntelligence.summarize(rows).contains("Henüz analiz edilecek"));
    }
}
