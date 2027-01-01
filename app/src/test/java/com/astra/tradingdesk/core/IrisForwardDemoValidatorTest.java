package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class IrisForwardDemoValidatorTest {
    private IrisForwardDemoValidator ready() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        for(int i=0;i<30;i++) {
            String day=String.format(java.util.Locale.US,"2027-01-%02d",1+(i%10));
            double pnl=i%3==0?-0.2:0.5;
            v.record("trade-"+i,day,i%2==0?"SPOT":"FUTURES",i%2==0?"LONG":"SHORT",
                    pnl,0.02,1000+i*0.1);
        }
        return v;
    }

    @Test public void requiresThirtyTradesAndTenDistinctDays() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        for(int i=0;i<29;i++)v.record("t"+i,"2027-01-01","SPOT","LONG",1,0.1,1000+i);
        assertFalse(v.report().eligible);
        assertEquals(29,v.report().trades);
        assertEquals(1,v.report().distinctDays);
    }

    @Test public void acceptsOnlyPositiveStableForwardEvidence() {
        assertTrue(ready().report().eligible);
    }

    @Test public void rejectsNegativeNetAndExcessDrawdown() {
        IrisForwardDemoValidator loss=new IrisForwardDemoValidator(1000);
        for(int i=0;i<30;i++)loss.record("l"+i,String.format("2027-01-%02d",1+i%10),
                "SPOT","LONG",-1,0.1,1000-i*2);
        assertFalse(loss.report().eligible);
        IrisForwardDemoValidator dd=new IrisForwardDemoValidator(1000);
        for(int i=0;i<30;i++)dd.record("d"+i,String.format("2027-01-%02d",1+i%10),
                "SPOT","LONG",1,0.1,i<15?1000+i:900);
        assertFalse(dd.report().eligible);
    }

    @Test public void deduplicatesAndPersistsObservations() {
        IrisForwardDemoValidator v=ready();
        assertFalse(v.record("trade-0","2027-01-01","SPOT","LONG",100,0,1100));
        IrisForwardDemoValidator restored=new IrisForwardDemoValidator(1000);
        restored.restoreState(v.exportState());
        assertEquals(30,restored.report().trades);
        assertEquals(v.report().netPnl,restored.report().netPnl,0.000001);
    }

    @Test public void malformedOrInvalidRecordsNeverBecomeEvidence() {
        IrisForwardDemoValidator v=new IrisForwardDemoValidator(1000);
        assertFalse(v.record("bad","2027-01-01","SPOT","LONG",Double.NaN,0,1000));
        v.restoreState("N1\nbad|row");
        assertEquals(0,v.report().trades);
    }
}
