CREATE TABLE payment (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    customer_id BIGINT REFERENCES customer(id),
    lead_id     BIGINT REFERENCES lead(id),
    amount      NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    status      VARCHAR(20) NOT NULL,
    method      VARCHAR(20),
    due_date    DATE,
    paid_date   DATE,
    reference   VARCHAR(100),
    note        VARCHAR(255),
    created_by  BIGINT REFERENCES app_user(id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (customer_id IS NOT NULL OR lead_id IS NOT NULL)
);

CREATE INDEX idx_payment_company ON payment(company_id);
CREATE INDEX idx_payment_customer ON payment(customer_id);