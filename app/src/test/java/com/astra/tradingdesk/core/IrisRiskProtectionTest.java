package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class IrisRiskProtectionTest {
    @Test public void blocksNewEntriesAtDailyThreePercentLoss() {
        IrisRiskProtection risk = new IrisRiskProtection();
        assertTrue(risk.canOpen("2027-01-01", 1000, 0));
        assertTrue(risk.canOpen("2027-01-01", 1000, -29.99));
        assertFalse(risk.canOpen("2027-01-01", 970, -30));
        assertTrue(risk.isDailyLocked());
        assertFalse(risk.canOpen("2027-01-01", 980, 0));
    }

    @Test public void resetsDailyLossCounterOnNewDayButKeepsDrawdownCircuit() {
        IrisRiskProtection risk = new IrisRiskProtection();
        assertTrue(risk.canOpen("2027-01-01", 1000, 0));
        assertFalse(risk.canOpen("2027-01-01", 970, -30));
        assertTrue(risk.canOpen("2027-01-02", 970, 0));
        assertFalse(risk.canOpen("2027-01-02", 939, 0));
        assertTrue(risk.isDrawdownLocked());
    }

    @Test public void tracksPeakAndLocksAtSixPercentDrawdown() {
        IrisRiskProtection risk = new IrisRiskProtection();
        assertTrue(risk.canOpen("2027-01-01", 1100, 0));
        assertFalse(risk.canOpen("2027-01-01", 1034, 0));
        assertEquals(1100, risk.getPeakEquity(), 0.000001);
        assertEquals(6.0, risk.getDrawdownPercent(1034), 0.000001);
    }

    @Test public void emergencyStopPersistsUntilExplicitlyDisabled() {
        IrisRiskProtection risk = new IrisRiskProtection();
        risk.setEmergencyStop(true);
        assertFalse(risk.canOpen("2027-01-01", 1000, 0));
        IrisRiskProtection restored = new IrisRiskProtection();
        restored.restoreState(risk.exportState());
        assertFalse(restored.canOpen("2027-01-01", 1000, 0));
        restored.setEmergencyStop(false);
        assertTrue(restored.canOpen("2027-01-01", 1000, 0));
    }

    @Test public void malformedSnapshotsFailClosedOnlyWhenNoDataIsTrusted() {
        IrisRiskProtection risk = new IrisRiskProtection();
        risk.restoreState("bad|snapshot");
        assertTrue(risk.canOpen("2027-01-01", 1000, 0));
        risk.restoreState("2027-01-01|1000|1000|true|false|false|daily");
        assertFalse(risk.canOpen("2027-01-01", 1000, 0));
    }

    @Test public void publishesConservativeRiskCaps() {
        assertEquals(1.0, IrisRiskProtection.MAX_SINGLE_TRADE_RISK_PERCENT, 0);
        assertEquals(3.0, IrisRiskProtection.MAX_AGGREGATE_RISK_PERCENT, 0);
        assertEquals(10.0, IrisRiskProtection.MAX_LEVERAGE, 0);
    }
}
