package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class IrisLearningJournalTest {
    @Test public void selectsFirstClosedCandleAtOrAfterOneHourHorizon() {
        long horizon = 10_000L;
        long[] times = {8_000L, 9_999L, 10_000L, 11_000L};
        double[] closes = {100.0, 101.0, 102.0, 103.0};

        assertEquals(2, IrisLearningJournal.findFirstEligibleExitIndex(times, closes, horizon));
    }

    @Test public void skipsEligibleCandlesWithInvalidPrices() {
        long[] times = {10_000L, 11_000L, 12_000L};
        double[] closes = {Double.NaN, 0.0, 105.0};

        assertEquals(2, IrisLearningJournal.findFirstEligibleExitIndex(times, closes, 10_000L));
    }

    @Test public void returnsNoExitWhenNoEligibleClosedCandleExists() {
        long[] times = {7_000L, 8_000L, 9_999L};
        double[] closes = {100.0, 101.0, 102.0};

        assertEquals(-1, IrisLearningJournal.findFirstEligibleExitIndex(times, closes, 10_000L));
    }

    @Test public void rejectsMissingOrMismatchedCandleArraysAndInvalidHorizon() {
        assertEquals(-1, IrisLearningJournal.findFirstEligibleExitIndex(null, new double[]{1.0}, 1L));
        assertEquals(-1, IrisLearningJournal.findFirstEligibleExitIndex(new long[]{1L}, null, 1L));
        assertEquals(-1, IrisLearningJournal.findFirstEligibleExitIndex(new long[]{1L}, new double[]{1.0, 2.0}, 1L));
        assertEquals(-1, IrisLearningJournal.findFirstEligibleExitIndex(new long[]{1L}, new double[]{1.0}, 0L));
    }
}
