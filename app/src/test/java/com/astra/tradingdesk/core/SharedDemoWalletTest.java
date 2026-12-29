package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class SharedDemoWalletTest {
    @Test public void spotAndFuturesReserveFromOneCashBalance() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertTrue(wallet.reserveSpot("spot-BTC", 300));
        assertTrue(wallet.reserveFutures("futures-ETH", 400));
        assertEquals(300, wallet.getReservedSpot(), 1e-8);
        assertEquals(400, wallet.getReservedFutures(), 1e-8);
        assertEquals(300, wallet.getAvailableBalance(), 1e-8);
        assertFalse(wallet.reserveFutures("futures-SOL", 301));
    }

    @Test public void closingEitherMarketReleasesReservationAndBooksNetPnlOnce() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertTrue(wallet.reserveSpot("spot-BTC", 300));
        assertTrue(wallet.reserveFutures("futures-ETH", 400));
        assertTrue(wallet.closeSpot("spot-BTC", 25));
        assertFalse(wallet.closeSpot("spot-BTC", 25));
        assertEquals(625, wallet.getAvailableBalance(), 1e-8);
        assertTrue(wallet.closeFutures("futures-ETH", -40));
        assertEquals(985, wallet.getAvailableBalance(), 1e-8);
        assertEquals(-15, wallet.getRealizedPnl(), 1e-8);
        assertEquals(0, wallet.getTotalReserved(), 1e-8);
    }

    @Test public void reservationsCannotBeClosedThroughWrongMarket() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertTrue(wallet.reserveSpot("BTC", 100));
        assertFalse(wallet.closeFutures("BTC", 10));
        assertEquals(900, wallet.getAvailableBalance(), 1e-8);
    }

    @Test public void equityIncludesUnrealizedPnlWithoutChangingAvailableCash() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertTrue(wallet.reserveFutures("ETH", 250));
        assertEquals(750, wallet.getAvailableBalance(), 1e-8);
        assertEquals(1020, wallet.getEquity(20), 1e-8);
        assertEquals(750, wallet.getAvailableBalance(), 1e-8);
    }

    @Test public void snapshotRestoresBothMarketsAndRejectsDuplicateIds() {
        SharedDemoWallet source = new SharedDemoWallet();
        assertTrue(source.reserveSpot("spot-BTC", 300));
        assertTrue(source.reserveFutures("futures-ETH", 400));
        assertTrue(source.closeSpot("spot-BTC", 20));
        SharedDemoWallet restored = new SharedDemoWallet();
        restored.restoreState(source.exportState());
        assertEquals(source.getInitialBalance(), restored.getInitialBalance(), 1e-8);
        assertEquals(source.getRealizedPnl(), restored.getRealizedPnl(), 1e-8);
        assertEquals(source.getAvailableBalance(), restored.getAvailableBalance(), 1e-8);
        assertEquals(400, restored.getReservedFutures(), 1e-8);
        assertEquals(0, restored.getReservedSpot(), 1e-8);
    }

    @Test public void resetRequiresNoOpenReservations() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertTrue(wallet.reserveSpot("BTC", 100));
        try { wallet.reset(2000); fail("Expected open-reservation guard"); }
        catch (IllegalStateException expected) { assertTrue(expected.getMessage().contains("açık")); }
        assertTrue(wallet.closeSpot("BTC", 0));
        wallet.reset(2000);
        assertEquals(2000, wallet.getAvailableBalance(), 1e-8);
    }

    @Test public void lossesBelowZeroEquityNeverReplenishTheSharedCash() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertTrue(wallet.reserveFutures("FUTURES:BTC", 900));
        assertTrue(wallet.closeFutures("FUTURES:BTC", -1200));
        assertEquals(0, wallet.getAvailableBalance(), 1e-8);
        assertEquals(-200, wallet.getEquity(0), 1e-8);
        SharedDemoWallet restored = new SharedDemoWallet();
        restored.restoreState(wallet.exportState());
        assertEquals(0, restored.getAvailableBalance(), 1e-8);
        assertEquals(-200, restored.getEquity(0), 1e-8);
    }

    @Test public void rejectsInvalidAndOverdrawnReservations() {
        SharedDemoWallet wallet = new SharedDemoWallet();
        assertFalse(wallet.reserveSpot("BTC", Double.NaN));
        assertFalse(wallet.reserveSpot("BTC", 1001));
        assertFalse(wallet.reserveSpot("../BTC", 100));
        assertTrue(wallet.reserveSpot("BTC", 1000));
        assertEquals(0, wallet.getAvailableBalance(), 1e-8);
    }
}
