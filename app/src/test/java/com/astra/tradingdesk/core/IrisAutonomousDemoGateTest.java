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

    @Test public void permitsControlledSpotWarmupOnlyWhileEvidenceSampleIsIncomplete() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        IrisAutonomousDemoGate.Decision d=IrisAutonomousDemoGate.evaluate(v.report(),false,false,1);
        assertTrue(d.allowed);
        assertTrue(d.warmup);
        assertFalse(IrisAutonomousDemoGate.evaluate(v.report(),true,false,1).allowed);
        assertFalse(IrisAutonomousDemoGate.evaluate(v.report(),false,true,1).allowed);
        assertFalse(IrisAutonomousDemoGate.evaluate(v.report(),false,false,0).allowed);
    }

    @Test public void deniesWhenSampleThresholdReachedButPerformanceFails() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        for(int i=0;i<30;i++)v.record("loss"+i,String.format("2027-01-%02d",1+i%10),
                "SPOT","LONG",-0.5,0.02,1000-i*0.5);
        IrisAutonomousDemoGate.Decision d=IrisAutonomousDemoGate.evaluate(v.report(),false,false,1);
        assertFalse(d.allowed);
        assertFalse(d.warmup);
    }

    @Test public void failsClosedWhenEvidenceCannotBeRead() {
        assertFalse(IrisAutonomousDemoGate.evaluate(null,false,false,3).allowed);
    }
}
