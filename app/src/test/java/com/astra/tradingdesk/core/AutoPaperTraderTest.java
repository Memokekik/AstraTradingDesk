package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class AutoPaperTraderTest {
    @Test public void opensOnlyQualifiedLongSignalWithCappedRisk() {
        PaperTradingEngine engine=new PaperTradingEngine();
        AutoPaperTrader.Result r=AutoPaperTrader.execute(engine,
                Arrays.asList(new AutoPaperTrader.Opportunity("BTCUSDT","AL",25,100,2),
                        new AutoPaperTrader.Opportunity("ETHUSDT","BEKLE",40,100,2)),
                1000,1000,0,1000,1,3,3,0.30,0.1);
        assertEquals(1,r.opened);
        assertEquals(1,engine.getPositions().size());
        PaperTradingEngine.Position p=engine.getPositions().get(0);
        assertEquals(97,p.stopPrice,0.000001);
        assertEquals(106,p.targetPrice,0.000001);
        assertTrue(p.quantity*p.entryPrice<=300.0);
    }

    @Test public void canOpenThreePositionsWithoutOneTradeConsumingAllExposure() {
        PaperTradingEngine engine=new PaperTradingEngine();
        AutoPaperTrader.Result r=AutoPaperTrader.execute(engine,
                Arrays.asList(new AutoPaperTrader.Opportunity("BTCUSDT","AL",30,100,2),
                        new AutoPaperTrader.Opportunity("ETHUSDT","AL",29,100,2),
                        new AutoPaperTrader.Opportunity("SOLUSDT","AL",28,100,2),
                        new AutoPaperTrader.Opportunity("XRPUSDT","AL",27,100,2)),
                1000,1000,0,1000,1,3,3,0.30,0.1);
        assertEquals(3,r.opened);
        assertEquals(3,engine.getPositions().size());
        double exposure=0;
        for(PaperTradingEngine.Position p:engine.getPositions()) exposure+=p.quantity*p.entryPrice;
        assertTrue(exposure<=300.000001);
        assertTrue(exposure>0);
    }

    @Test public void dailyLossLimitBlocksNewPositions() {
        PaperTradingEngine engine=new PaperTradingEngine();
        AutoPaperTrader.Result r=AutoPaperTrader.execute(engine,
                Arrays.asList(new AutoPaperTrader.Opportunity("BTCUSDT","AL",30,100,2)),
                970,970,-30,1000,1,3,3,0.30,0.1);
        assertEquals(0,r.opened);
        assertTrue(r.messages.get(0).contains("Günlük zarar limiti"));
    }

    @Test public void doesNotDuplicateSymbolOrExceedOpenLimit() {
        PaperTradingEngine engine=new PaperTradingEngine();
        engine.openLong("BTCUSDT",0.1,100,97,106,0.1);
        AutoPaperTrader.Result r=AutoPaperTrader.execute(engine,
                Arrays.asList(new AutoPaperTrader.Opportunity("BTCUSDT","AL",30,100,2),
                        new AutoPaperTrader.Opportunity("ETHUSDT","AL",30,100,2),
                        new AutoPaperTrader.Opportunity("SOLUSDT","AL",30,100,2)),
                1000,1000,0,1000,1,3,2,0.30,0.1);
        assertEquals(1,r.opened);
        assertEquals(2,engine.getPositions().size());
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsRiskAboveConfiguredMaximum() {
        AutoPaperTrader.execute(new PaperTradingEngine(),
                Arrays.asList(new AutoPaperTrader.Opportunity("BTCUSDT","AL",30,100,2)),
                1000,1000,0,1000,3,3,3,0.30,0.1);
    }
}
