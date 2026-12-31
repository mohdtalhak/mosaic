CREATE TABLE appointment (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL REFERENCES company(id),
    title            VARCHAR(200) NOT NULL,
    type             VARCHAR(60),
    starts_at        TIMESTAMP NOT NULL,
    duration_min     INT NOT NULL DEFAULT 30 CHECK (duration_min BETWEEN 5 AND 480),
    status           VARCHAR(12) NOT NULL DEFAULT 'SCHEDULED',
    customer_id      BIGINT REFERENCES customer(id) ON DELETE SET NULL,
    lead_id          BIGINT REFERENCES lead(id) ON DELETE SET NULL,
    assigned_user_id BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
    location         VARCHAR(200),
    notes            VARCHAR(1000),
    custom_data      JSONB NOT NULL DEFAULT '{}'::jsonb,
    is_sample        BOOLEAN NOT NULL DEFAULT false,
    created_by       BIGINT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_appointment_company_start ON appointment(company_id, starts_at);
CREATE INDEX idx_appointment_assigned ON appointment(company_id, assigned_user_id, starts_at);

CREATE TABLE renewal (
    id                  BIGSERIAL PRIMARY KEY,
    company_id          BIGINT NOT NULL REFERENCES company(id),
    title               VARCHAR(200) NOT NULL,
    kind                VARCHAR(60),
    due_date            DATE NOT NULL,
    status              VARCHAR(12) NOT NULL DEFAULT 'OPEN',
    customer_id         BIGINT REFERENCES customer(id) ON DELETE SET NULL,
    lead_id             BIGINT REFERENCES lead(id) ON DELETE SET NULL,
    item_id             BIGINT REFERENCES inventory_item(id) ON DELETE SET NULL,
    job_id              BIGINT REFERENCES job(id) ON DELETE SET NULL,
    assigned_user_id    BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
    remind_days_before  INT NOT NULL DEFAULT 7 CHECK (remind_days_before BETWEEN 0 AND 365),
    repeat_months       INT CHECK (repeat_months IS NULL OR repeat_months BETWEEN 1 AND 120),
    notes               VARCHAR(1000),
    reminded_on         DATE,
    task_id             BIGINT REFERENCES task(id) ON DELETE SET NULL,
    completed_at        TIMESTAMPTZ,
    is_sample           BOOLEAN NOT NULL DEFAULT false,
    created_by          BIGINT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_renewal_company_due ON renewal(company_id, due_date);
CREATE INDEX idx_renewal_open ON renewal(company_id, status, reminded_on);