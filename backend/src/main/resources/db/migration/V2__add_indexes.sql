-- Composite index for domain + time queries (GraphQL domain filter)
CREATE INDEX IF NOT EXISTS idx_requests_domain_created
    ON requests(domain, created_at DESC);

-- Index for user activity lookups
CREATE INDEX IF NOT EXISTS idx_requests_user_created
    ON requests(user_id, created_at DESC);

-- Index for status filtering
CREATE INDEX IF NOT EXISTS idx_requests_status
    ON requests(status);
