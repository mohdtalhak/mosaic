CREATE TABLE lead (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL REFERENCES company(id),
    full_name        VARCHAR(150) NOT NULL,
    email            VARCHAR(150),
    phone            VARCHAR(30),
    source           VARCHAR(50),
    stage_id         BIGINT NOT NULL REFERENCES pipeline_stage(id),
    assigned_user_id BIGINT REFERENCES app_user(id),
    customer_id      BIGINT REFERENCES customer(id),
    custom_data      JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_lead_company ON lead(company_id);
CREATE INDEX idx_lead_stage ON lead(stage_id);