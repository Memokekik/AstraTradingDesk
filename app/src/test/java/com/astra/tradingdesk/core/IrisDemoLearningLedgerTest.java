package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class IrisDemoLearningLedgerTest {
    private IrisDemoAdaptiveLearning.Trade trade(String id, double pnl) {
        return new IrisDemoAdaptiveLearning.Trade(id, "SPOT", "LONG", "TAKE_PROFIT", pnl, 0.12, 1.0);
    }

    @Test public void persistsClosedTradesAcrossRestoreAndKeepsThemAfterVisibleHistoryIsCleared() {
        IrisDemoLearningLedger first = new IrisDemoLearningLedger();
        first.recordAll(Arrays.asList(trade("spot-1", 1.5), trade("spot-2", -0.5)));

        IrisDemoLearningLedger restored = new IrisDemoLearningLedger();
        restored.restoreState(first.exportState());

        assertEquals(2, restored.size());
        assertTrue(IrisDemoAdaptiveLearning.summarize(restored.getTrades()).contains("Kapanan demo: 2"));
    }

    @Test public void duplicateIdsDoNotInflateSamplesAndLatestSnapshotReplacesOldValue() {
        IrisDemoLearningLedger ledger = new IrisDemoLearningLedger();
        assertTrue(ledger.record(trade("same", 1)));
        assertFalse(ledger.record(trade("same", 2)));
        assertEquals(1, ledger.size());
        assertTrue(ledger.exportState().contains("2.0"));
    }

    @Test public void malformedAndInvalidRowsAreIgnoredWithoutLosingValidRows() {
        IrisDemoLearningLedger ledger = new IrisDemoLearningLedger();
        ledger.restoreState("broken-row\nvalid|SPOT|LONG|STOP|-1.0|0.1|1.0\n"
                + "bad|SPOT|LONG|STOP|NaN|-1.0|1.0");
        assertEquals(1, ledger.size());
        assertEquals("valid", ledger.getTrades().get(0).id);
    }

    @Test public void ledgerIsBounded() {
        IrisDemoLearningLedger ledger = new IrisDemoLearningLedger();
        for (int i = 0; i <= IrisDemoLearningLedger.MAX_RECORDS; i++) {
            ledger.record(trade("id-" + i, i));
        }
        assertEquals(IrisDemoLearningLedger.MAX_RECORDS, ledger.size());
    }
}
