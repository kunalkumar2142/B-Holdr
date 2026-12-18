CREATE TABLE bank_gateway_callback (
    id UUID PRIMARY KEY,
    callback_type VARCHAR(50) NOT NULL CHECK (callback_type IN ('TOPUP_WITHDRAWAL')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('SUCCESS', 'FAILURE', 'DELAYED', 'DUPLICATE')),
    transaction_id VARCHAR(255) NOT NULL,
    bank_reference VARCHAR(255),
    received_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_callback_transaction ON bank_gateway_callback(transaction_id);
CREATE INDEX idx_callback_processed ON bank_gateway_callback(processed) WHERE processed = FALSE;