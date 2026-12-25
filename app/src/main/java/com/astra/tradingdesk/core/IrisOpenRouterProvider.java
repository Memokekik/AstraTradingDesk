package com.astra.tradingdesk.core;

/** OpenRouter :free models have variable availability and request limits. */
public final class IrisOpenRouterProvider extends IrisOpenAiCompatibleProvider {
    public IrisOpenRouterProvider(IrisProviderKeyStore keys) {
        super(keys, "https://openrouter.ai/api/v1/chat/completions", "meta-llama/llama-3.3-70b-instruct:free");
    }
    @Override public String id() { return "openrouter"; }
    @Override public String role() { return "Yedek model ve çapraz kontrol"; }
}
