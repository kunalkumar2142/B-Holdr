CREATE TABLE notification (
    id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    transfer_id UUID,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    payload JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMPTZ
);

CREATE INDEX idx_notification_event_type ON notification(event_type);
CREATE INDEX idx_notification_status ON notification(status);