package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class DemoTradeLearningAnalyzerTest {
    @Test public void refusesDirectionalConclusionBelowMinimumSample(){
        ArrayList<DemoTradeLearningAnalyzer.Trade> trades=new ArrayList<>();
        for(int i=0;i<4;i++)trades.add(new DemoTradeLearningAnalyzer.Trade("FUTURES","SHORT","HEDEF",2,0.2));
        String report=DemoTradeLearningAnalyzer.summarize(trades);
        assertTrue(report.contains("4/4"));
        assertTrue(report.contains("en az 5"));
    }

    @Test public void separatesMarketAndDirectionAndReportsOnlySupportedGroups(){
        ArrayList<DemoTradeLearningAnalyzer.Trade> trades=new ArrayList<>();
        for(int i=0;i<5;i++)trades.add(new DemoTradeLearningAnalyzer.Trade("FUTURES","LONG","HEDEF",2,0.2));
        for(int i=0;i<2;i++)trades.add(new DemoTradeLearningAnalyzer.Trade("SPOT","LONG","STOP",-1,0.1));
        String report=DemoTradeLearningAnalyzer.summarize(trades);
        assertTrue(report.contains("FUTURES LONG: 5 işlem"));
        assertFalse(report.contains("SPOT LONG:"));
        assertTrue(report.contains("Geçmiş örneklem pozitif"));
    }

    @Test public void emptyHistoryDoesNotInventPerformance(){
        assertTrue(DemoTradeLearningAnalyzer.summarize(null).contains("Henüz kapanmış"));
    }
}
