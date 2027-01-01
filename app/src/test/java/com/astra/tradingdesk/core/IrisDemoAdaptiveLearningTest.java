package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class IrisDemoAdaptiveLearningTest {
    private IrisDemoAdaptiveLearning.Trade trade(String id, double pnl) {
        return new IrisDemoAdaptiveLearning.Trade(id, "SPOT", "LONG", "STOP", pnl, 0.1, 1.0);
    }

    @Test public void waitsForFiveSamplesBeforeGivingGroupFeedback() {
        String report = IrisDemoAdaptiveLearning.summarize(Arrays.asList(
                trade("1", -1), trade("2", -1), trade("3", 1), trade("4", 1)));
        assertTrue(report.contains("en az 5 kapanmış örnek"));
        assertFalse(report.contains("Bu grupta yeni demo riskini gözden geçir"));
    }

    @Test public void losingGroupSuggestsReviewButNeverClaimsAutomaticChange() {
        String report = IrisDemoAdaptiveLearning.summarize(Arrays.asList(
                trade("1", -1), trade("2", -1), trade("3", -1), trade("4", -1), trade("5", -1)));
        assertTrue(report.contains("risk büyüklüğünü yarıya indir"));
        assertTrue(report.contains("Otomatik uygulanmadı"));
        assertTrue(report.contains("Canlı strateji"));
    }

    @Test public void positiveGroupDoesNotRecommendIncreasingRisk() {
        String report = IrisDemoAdaptiveLearning.summarize(Arrays.asList(
                trade("1", 1), trade("2", 1), trade("3", 1), trade("4", 1), trade("5", 1)));
        assertTrue(report.contains("Mevcut demo riskini artırma"));
        assertFalse(report.contains("risk büyüklüğünü artır"));
    }

    @Test public void duplicateTradeIdsAreCountedOnce() {
        String report = IrisDemoAdaptiveLearning.summarize(Arrays.asList(
                trade("same", 2), trade("same", 2), trade("other", -1)));
        assertTrue(report.contains("Kapanan demo: 2"));
    }

    @Test public void rejectsInvalidTradeMeasurements() {
        IrisDemoAdaptiveLearning.Trade invalid = new IrisDemoAdaptiveLearning.Trade(
                "bad", "SPOT", "LONG", "STOP", Double.NaN, -1, 1);
        String report = IrisDemoAdaptiveLearning.summarize(Arrays.asList(invalid));
        assertTrue(report.contains("Henüz kapanmış demo işlemi yok"));
    }
}
