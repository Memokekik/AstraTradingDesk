package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class RiskCalculatorTest {
    @Test public void calculatesPositionWithFriction() {
        RiskCalculator.Result r=RiskCalculator.calculate(1000,1,100,95,0.1,0.05);
        assertEquals(10.0,r.riskBudget,0.0001);
        assertTrue(r.quantity>0);
        assertTrue(r.notional>0);
    }
    @Test(expected=IllegalArgumentException.class)
    public void rejectsRiskAboveFivePercent() {
        RiskCalculator.calculate(1000,10,100,95,0.1,0.05);
    }
}