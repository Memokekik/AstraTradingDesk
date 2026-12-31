package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class IrisEvidenceStrategySelectorTest {
    @Test public void selectsLowestRiskOnlyWhenAllEvidenceGatesPass(){
        IrisEvidenceStrategySelector.Decision d=IrisEvidenceStrategySelector.choose(
                IrisRegimeRobustness.Regime.YUKSELEN,3,48,35,12,2.1,
                Arrays.asList(
                    new IrisEvidenceStrategySelector.Candidate("REFERANS",0.50,88,40,30,2,2.0,true),
                    new IrisEvidenceStrategySelector.Candidate("DÜŞÜK RİSK",0.25,82,35,18,1,1.5,true)));
        assertTrue(d.selected);assertEquals("DÜŞÜK RİSK",d.profile);assertEquals(0.25,d.riskPct,0.0001);
    }
    @Test public void refusesWhenRegimeStressIsNegative(){
        IrisEvidenceStrategySelector.Decision d=IrisEvidenceStrategySelector.choose(
                IrisRegimeRobustness.Regime.YATAY,4,60,25,-2,1.0,
                Arrays.asList(new IrisEvidenceStrategySelector.Candidate("REFERANS",0.50,95,60,40,5,1,true)));
        assertFalse(d.selected);assertEquals("SEÇİM YOK",d.profile);
    }
    @Test public void refusesInsufficientWalkForwardSamples(){
        IrisEvidenceStrategySelector.Decision d=IrisEvidenceStrategySelector.choose(
                IrisRegimeRobustness.Regime.DUSEN,4,60,25,10,1.0,
                Arrays.asList(new IrisEvidenceStrategySelector.Candidate("REFERANS",0.50,95,60,40,5,1,false)));
        assertFalse(d.selected);
    }
}
