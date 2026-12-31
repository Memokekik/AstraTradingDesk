package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class IrisPerformanceHealthMonitorTest {
    private static ArrayList<IrisPerformanceHealthMonitor.Observation> series(double[] pnl,double[] dd) {
        ArrayList<IrisPerformanceHealthMonitor.Observation> rows=new ArrayList<>();
        for(int i=0;i<pnl.length;i++)rows.add(new IrisPerformanceHealthMonitor.Observation(
                "BTCUSDT","LONG",pnl[i],dd[i],(i+1L)*86400000L));
        return rows;
    }
    @Test public void waitsForTenIndependentResearchDays() {
        String report=IrisPerformanceHealthMonitor.summarize(series(
                new double[]{1,1,1,1,1,0,0,0,0},new double[]{2,2,2,2,2,2,2,2,2}));
        assertTrue(report.contains("en az 10 farklı araştırma günü"));
    }
    @Test public void flagsCombinedNetAndWinRateDeterioration() {
        String report=IrisPerformanceHealthMonitor.summarize(series(
                new double[]{2,2,2,2,2,-1,-1,-1,-1,-1},new double[]{2,2,2,2,2,2,2,2,2,2}));
        assertTrue(report.contains("BOZULMA İŞARETİ"));
        assertTrue(report.contains("BTCUSDT LONG"));
    }
    @Test public void reportsStableHistoryWithoutFalseAlert() {
        String report=IrisPerformanceHealthMonitor.summarize(series(
                new double[]{1,1,1,1,1,1.1,1.1,1.1,1.1,1.1},new double[]{2,2,2,2,2,2,2,2,2,2}));
        assertTrue(report.contains("BELİRGİN BOZULMA EŞİĞİ YOK"));
        assertFalse(report.contains("BOZULMA İŞARETİ:"));
    }
    @Test public void usesLatestObservationPerCalendarDay() {
        ArrayList<IrisPerformanceHealthMonitor.Observation> rows=series(
                new double[]{1,1,1,1,1,1,1,1,1},new double[]{1,1,1,1,1,1,1,1,1});
        rows.add(new IrisPerformanceHealthMonitor.Observation("BTCUSDT","LONG",-2,8,10L*86400000L-1000L));
        assertTrue(IrisPerformanceHealthMonitor.summarize(rows).contains("en az 10 farklı araştırma günü"));
    }
}
