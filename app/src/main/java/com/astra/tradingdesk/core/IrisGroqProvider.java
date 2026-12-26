package com.astra.tradingdesk.core;

/** Groq free-tier access is rate-limited and model availability may change. */
public final class IrisGroqProvider extends IrisOpenAiCompatibleProvider {
    public IrisGroqProvider(IrisProviderKeyStore keys) {
        super(keys, "https://api.groq.com/openai/v1/chat/completions", "llama-3.3-70b-versatile");
    }
    @Override public String id() { return "groq"; }
    @Override public String role() { return "Fiyat hareketi, hacim ve momentum uzmanı; diğer görevlerde hızlı çözümleyici"; }
}
