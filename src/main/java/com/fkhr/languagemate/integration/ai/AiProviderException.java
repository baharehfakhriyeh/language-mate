package com.fkhr.languagemate.integration.ai;

public final class AiProviderException extends RuntimeException {

    public enum FailureType {
        REQUEST_FAILED,
        CONFIGURATION_INVALID,
        INVALID_RESPONSE
    }

    private final String provider;
    private final String operation;
    private final FailureType failureType;

    private AiProviderException(String provider, String operation, FailureType failureType, String safeMessage) {
        super(safeMessage);
        this.provider = provider;
        this.operation = operation;
        this.failureType = failureType;
    }

    static AiProviderException requestFailed(String provider, String operation) {
        return new AiProviderException(provider, operation, FailureType.REQUEST_FAILED,
                "%s %s request failed. Check provider credentials, model configuration, rate limits, "
                        .formatted(provider, operation)
                        + "network connectivity, and service availability.");
    }

    static AiProviderException configurationInvalid(String provider, String operation) {
        return new AiProviderException(provider, operation, FailureType.CONFIGURATION_INVALID,
                "%s %s configuration is invalid. Check the configured credentials, model name, and provider settings."
                        .formatted(provider, operation));
    }

    static AiProviderException invalidResponse(String provider, String operation, String safeDetails) {
        return new AiProviderException(provider, operation, FailureType.INVALID_RESPONSE,
                "%s returned an invalid %s response: %s".formatted(provider, operation, safeDetails));
    }

    public String provider() {
        return provider;
    }

    public String operation() {
        return operation;
    }

    public FailureType failureType() {
        return failureType;
    }
}
