package com.astra.tradingdesk.core;

/** A single optional AI agent. Providers must never place trades or mutate portfolio state. */
public interface IrisAiProvider {
    String id();
    String role();
    boolean isConfigured();
    String generate(String prompt) throws Exception;
}
