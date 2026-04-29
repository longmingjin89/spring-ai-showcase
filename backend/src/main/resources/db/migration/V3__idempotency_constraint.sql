-- Idempotency: prevent duplicate processing of same correlationId
CREATE UNIQUE INDEX IF NOT EXISTS idx_requests_correlation_unique
    ON requests(correlation_id);
