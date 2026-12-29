package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class FuturesEvidenceScorerTest {
    @Test public void withholdsScoreUntilRepeatedResearchDaysAndTradeSamplesExist() {
        FuturesEvidenceScorer.Evaluation tooFewDays=FuturesEvidenceScorer.evaluate(4,
                new int[]{8,12,16},new double[]{5,8,12},new double[]{1.4,1.4,1.4},
                new double[]{55,55,55},new double[]{8,8,8});
        assertFalse(tooFewDays.ready);
        FuturesEvidenceScorer.Evaluation tooFewTrades=FuturesEvidenceScorer.evaluate(10,
                new int[]{2,12,16},new double[]{5,8,12},new double[]{1.4,1.4,1.4},
                new double[]{55,55,55},new double[]{8,8,8});
        assertFalse(tooFewTrades.ready);
    }

    @Test public void rewardsConsistentPositiveEvidenceAndCapsAtOneHundred() {
        FuturesEvidenceScorer.Evaluation result=FuturesEvidenceScorer.evaluate(8,
                new int[]{8,12,16},new double[]{5,8,12},new double[]{2.0,2.0,2.0},
                new double[]{60,60,60},new double[]{5,5,5});
        assertTrue(result.ready);
        assertEquals(100,result.score);
        assertEquals(36,result.trades);
    }

    @Test public void negativeAndWeakHistoryCannotReceiveHighScore() {
        FuturesEvidenceScorer.Evaluation result=FuturesEvidenceScorer.evaluate(7,
                new int[]{8,12,16},new double[]{-5,-8,-12},new double[]{0.5,0.6,0.7},
                new double[]{30,32,34},new double[]{25,25,25});
        assertTrue(result.ready);
        assertTrue(result.score<20);
    }
}
