package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class PaperTradingEngineTest {
    @Test public void targetClosesPositionAndIncludesFees() {
        PaperTradingEngine e=new PaperTradingEngine();
        e.resetWallet(10000);
        PaperTradingEngine.Position p=e.openLong("BTCUSDT",0.01,100000,98000,103000,0.1);
        assertTrue(e.updatePrice("BTCUSDT",103000).contains(p));
        assertTrue(p.isClosed());
        assertEquals("HEDEF",p.getExitReason());
        assertEquals((3000*0.01)-((100000+103000)*0.01*0.001),p.getRealizedPnl(),0.000001);
    }
    @Test public void stopClosesPosition() {
        PaperTradingEngine e=new PaperTradingEngine();
        e.resetWallet(10000);
        PaperTradingEngine.Position p=e.openLong("ETHUSDT",1,3000,2900,3200,0);
        e.updatePrice("ETHUSDT",2899);
        assertTrue(p.isClosed());
        assertEquals("STOP",p.getExitReason());
        assertEquals(-101,p.getRealizedPnl(),0.000001);
    }
    @Test(expected=IllegalArgumentException.class)
    public void rejectsInvalidLongRiskLevels() {
        new PaperTradingEngine().openLong("BTCUSDT",1,100,110,120,0.1);
    }
    @Test public void restoreIgnoresCorruptRecordsAndKeepsValidOnes() {
        PaperTradingEngine source=new PaperTradingEngine();
        source.resetWallet(10000);
        source.openLong("BTCUSDT",0.01,100000,98000,103000,0.1);
        PaperTradingEngine.Position closed=source.openLong("ETHUSDT",1,3000,2900,3200,0.1);
        source.close(closed,3100);
        String valid=source.exportState();
        String corrupt="BAD|1|100|110|120|0.001|100|false|0|\n"
                +"BADFEE|1|100|90|120|0.5|100|false|0|\n"
                +"BADBOOL|1|100|90|120|0.001|100|maybe|0|\n";
        PaperTradingEngine restored=new PaperTradingEngine();
        restored.restoreState(valid+"\n"+corrupt);
        assertEquals(2,restored.getPositions().size());
        assertEquals(source.getRealizedTotal(),restored.getRealizedTotal(),0.000001);
    }
    @Test public void walletReservesEntryCashAndCreditsNetExitProceeds() {
        PaperTradingEngine e=new PaperTradingEngine();
        e.resetWallet(5000);
        PaperTradingEngine.Position p=e.openLong("ETHUSDT",1,300,270,360,0.1);
        assertEquals(4699.7,e.getAvailableBalance(),0.000001);
        assertEquals(4999.4,e.getEquity(),0.000001);
        e.close(p,330);
        assertEquals(5029.37,e.getAvailableBalance(),0.000001);
        assertEquals(e.getAvailableBalance(),e.getEquity(),0.000001);
        assertEquals(29.37,e.getRealizedTotal(),0.000001);
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsManualPositionAboveTwoPercentRiskCap() {
        new PaperTradingEngine().openLong("ETHUSDT",1,300,270,360,0.1);
    }

    @Test(expected=IllegalArgumentException.class)
    public void walletRejectsPositionThatExceedsAvailableCash() {
        new PaperTradingEngine().openLong("BTCUSDT",0.5,3000,2990,3200,0.1);
    }

    @Test public void walletAndPositionsSurviveRestore() {
        PaperTradingEngine source=new PaperTradingEngine();
        source.resetWallet(5000);
        source.openLong("ETHUSDT",1,300,270,360,0.1);
        PaperTradingEngine restored=new PaperTradingEngine();
        restored.restoreState(source.exportState());
        assertEquals(source.getAvailableBalance(),restored.getAvailableBalance(),0.000001);
        assertEquals(source.getEquity(),restored.getEquity(),0.000001);
        assertEquals(1,restored.getPositions().size());
    }

    @Test public void restoreReconcilesProfitableWalletAndRejectsInflatedCashSnapshot() {
        PaperTradingEngine source=new PaperTradingEngine();
        source.resetWallet(5000);
        PaperTradingEngine.Position p=source.openLong("ETHUSDT",1,300,270,360,0.1);
        source.close(p,330);
        String snapshot=source.exportState().replace("@WALLET|5000.0|5029.37|29.37","@WALLET|5000.0|9000.0|29.37");
        PaperTradingEngine restored=new PaperTradingEngine();
        restored.restoreState(snapshot);
        assertEquals(5029.37,restored.getAvailableBalance(),0.000001);
    }

    @Test public void walletCannotResetWithOpenPositions() {
        PaperTradingEngine e=new PaperTradingEngine();
        e.openLong("ETHUSDT",0.1,300,270,360,0.1);
        try { e.resetWallet(5000); fail("Expected open-position guard"); }
        catch(IllegalStateException expected) { assertTrue(expected.getMessage().contains("açık")); }
    }

    @Test public void spotCanUseCashReleasedByOrEarnedInSharedFuturesWallet() {
        PaperTradingEngine e = new PaperTradingEngine();
        e.resetWallet(1000);
        e.syncAvailableBalanceFromSharedWallet(1500);
        PaperTradingEngine.Position p = e.openLong("ETHUSDT", 1, 1200, 1190, 1230, 0.1);
        assertNotNull(p);
        assertEquals(298.8, e.getAvailableBalance(), 1e-8);
    }

    @Test public void restoreRejectsNonFiniteAndInvalidOpenPositionState() {
        PaperTradingEngine restored=new PaperTradingEngine();
        restored.restoreState("BTCUSDT|NaN|100|90|120|0.001|100|false|0|");
        restored.restoreState("BTCUSDT|1|100|90|120|0.001|Infinity|false|0|");
        assertTrue(restored.getPositions().isEmpty());
    }
    @Test public void clearingSpotHistoryPreservesSharedWalletAccountingAndOpenPositions() {
        PaperTradingEngine source=new PaperTradingEngine();
        source.resetWallet(1000);
        PaperTradingEngine.Position closed=source.openLong("ETHUSDT",0.1,300,270,360,0.1);
        source.close(closed,330);
        PaperTradingEngine.Position open=source.openLong("BTCUSDT",0.001,30000,29000,32000,0.1);
        double realized=source.getRealizedTotal();
        double available=source.getAvailableBalance();
        source.clearClosedHistory();
        assertEquals(1,source.getPositions().size());
        assertSame(open,source.getPositions().get(0));
        assertEquals(realized,source.getRealizedTotal(),1e-8);
        assertEquals(available,source.getAvailableBalance(),1e-8);
        PaperTradingEngine restored=new PaperTradingEngine();
        restored.restoreState(source.exportState());
        assertEquals(realized,restored.getRealizedTotal(),1e-8);
        assertEquals(available,restored.getAvailableBalance(),1e-8);
        assertEquals(1,restored.getPositions().size());
    }

}
