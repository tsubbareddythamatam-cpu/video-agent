package com.subba.videoagent.provider;

import java.time.LocalDateTime;

public class FreeQuotaExhaustedException extends RuntimeException {
    private final LocalDateTime retryAt;

    public FreeQuotaExhaustedException(String message, LocalDateTime retryAt) {
        super("FREE_QUOTA_EXHAUSTED: " + message);
        this.retryAt = retryAt;
    }

    public LocalDateTime getRetryAt() { return retryAt; }
}
