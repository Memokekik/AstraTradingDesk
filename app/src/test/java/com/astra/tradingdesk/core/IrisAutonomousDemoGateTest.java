package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class IrisAutonomousDemoGateTest {
    private IrisForwardDemoValidator.Report eligible() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        for(int i=0;i<30;i++)v.record("t"+i,String.format("2027-01-%02d",1+i%10),
                "SPOT","LONG",i%3==0?-0.2:0.5,0.02,1000+i*0.1);
        return v.report();
    }

    @Test public void requiresForwardEvidenceRiskClearAndQualifiedSignal() {
        assertTrue(IrisAutonomousDemoGate.evaluate(eligible(),false,false,1).allowed);
        assertFalse(IrisAutonomousDemoGate.evaluate(eligible(),true,false,1).allowed);
        assertFalse(IrisAutonomousDemoGate.evaluate(eligible(),false,true,1).allowed);
        assertFalse(IrisAutonomousDemoGate.evaluate(eligible(),false,false,0).allowed);
    }

    @Test public void failsClosedWithoutEvidence() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        assertFalse(IrisAutonomousDemoGate.evaluate(v.report(),false,false,3).allowed);
        assertFalse(IrisAutonomousDemoGate.evaluate(null,false,false,3).allowed);
    }
}
