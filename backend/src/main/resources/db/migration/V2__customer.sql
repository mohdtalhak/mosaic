CREATE TABLE customer (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    full_name   VARCHAR(150) NOT NULL,
    email       VARCHAR(150),
    phone       VARCHAR(30),
    source      VARCHAR(50),
    custom_data JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_customer_company ON customer(company_id);