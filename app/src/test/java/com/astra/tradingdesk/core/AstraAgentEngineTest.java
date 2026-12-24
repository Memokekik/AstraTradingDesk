package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AstraAgentEngineTest {
    @Test public void naturalTurkishChatIsNotMistakenForTicker() {
        assertEquals(AstraAgentEngine.Intent.HELP, AstraAgentEngine.understand("Nasılsın?").intent);
        assertEquals(AstraAgentEngine.Intent.HELP, AstraAgentEngine.understand("Bana risk yönetimini anlat").intent);
    }

    @Test public void explicitTickerAnalysisIsRecognized() {
        assertEquals("BTCUSDT", AstraAgentEngine.understand("BTC analiz et").symbol);
        assertEquals("ETHUSDT", AstraAgentEngine.understand("ETHUSDT").symbol);
    }

    @Test public void scannerAndMarketCommandsAreRecognized() {
        assertEquals(AstraAgentEngine.Intent.SCAN_1H, AstraAgentEngine.understand("Fırsatları tara").intent);
        assertEquals(AstraAgentEngine.Intent.MARKET_STATUS, AstraAgentEngine.understand("Piyasa durumu").intent);
    }
}
