CREATE TABLE requests (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    correlation_id  VARCHAR(36) NOT NULL,
    domain          VARCHAR(50) NOT NULL,
    user_id         VARCHAR(100) NOT NULL,
    payload         JSONB NOT NULL,
    result          JSONB,
    ai_explanation  TEXT,
    ai_provider     VARCHAR(20),
    ai_tokens       INTEGER,
    ai_cost_usd     DECIMAL(10,6),
    processing_ms   INTEGER,
    cache_hit       BOOLEAN DEFAULT FALSE,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE ai_usage (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id  UUID REFERENCES requests(id),
    provider    VARCHAR(20),
    model       VARCHAR(50),
    tokens_in   INTEGER,
    tokens_out  INTEGER,
    cost_usd    DECIMAL(10,6),
    latency_ms  INTEGER,
    success     BOOLEAN,
    created_at  TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE dlq_events (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    topic       VARCHAR(100),
    payload     JSONB,
    error       TEXT,
    retry_count INTEGER DEFAULT 0,
    created_at  TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_requests_correlation ON requests(correlation_id);
CREATE INDEX idx_requests_domain ON requests(domain);
CREATE INDEX idx_requests_created ON requests(created_at DESC);
