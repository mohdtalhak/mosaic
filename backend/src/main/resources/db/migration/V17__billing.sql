ALTER TABLE blueprint ADD COLUMN price_monthly INTEGER NOT NULL DEFAULT 149;

ALTER TABLE company ADD COLUMN plan_status   VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE company ADD COLUMN trial_ends_at TIMESTAMPTZ;
ALTER TABLE company ADD COLUMN paid_until    TIMESTAMPTZ;

CREATE TABLE billing_payment (
    id                   BIGSERIAL PRIMARY KEY,
    company_id           BIGINT NOT NULL REFERENCES company(id) ON DELETE CASCADE,
    razorpay_order_id    VARCHAR(64) NOT NULL UNIQUE,
    razorpay_payment_id  VARCHAR(64),
    amount_paise         INTEGER NOT NULL,
    currency             VARCHAR(3) NOT NULL DEFAULT 'INR',
    status               VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    paid_at              TIMESTAMPTZ
);
CREATE INDEX idx_billing_payment_company ON billing_payment(company_id);