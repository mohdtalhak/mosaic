CREATE TABLE job_status (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    name        VARCHAR(60) NOT NULL,
    sort_order  INT NOT NULL,
    kind        VARCHAR(12) NOT NULL DEFAULT 'OPEN',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (company_id, name)
);
CREATE INDEX idx_job_status_company ON job_status(company_id);

CREATE TABLE job (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL REFERENCES company(id),
    job_no           INT NOT NULL,
    title            VARCHAR(200) NOT NULL,
    description      VARCHAR(1000),
    status_id        BIGINT NOT NULL REFERENCES job_status(id),
    customer_id      BIGINT REFERENCES customer(id) ON DELETE SET NULL,
    lead_id          BIGINT REFERENCES lead(id) ON DELETE SET NULL,
    assigned_user_id BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
    estimate_amount  NUMERIC(12,2),
    final_amount     NUMERIC(12,2),
    due_date         DATE,
    completed_at     TIMESTAMPTZ,
    custom_data      JSONB NOT NULL DEFAULT '{}'::jsonb,
    is_sample        BOOLEAN NOT NULL DEFAULT false,
    created_by       BIGINT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (company_id, job_no)
);
CREATE INDEX idx_job_company ON job(company_id);
CREATE INDEX idx_job_assigned ON job(company_id, assigned_user_id);

CREATE TABLE job_note (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    job_id      BIGINT NOT NULL REFERENCES job(id) ON DELETE CASCADE,
    kind        VARCHAR(10) NOT NULL DEFAULT 'NOTE',
    content     VARCHAR(1000) NOT NULL,
    created_by  BIGINT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_job_note_job ON job_note(job_id);

CREATE TABLE job_part (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    job_id      BIGINT NOT NULL REFERENCES job(id) ON DELETE CASCADE,
    item_id     BIGINT REFERENCES inventory_item(id) ON DELETE SET NULL,
    item_name   VARCHAR(150) NOT NULL,
    quantity    INT NOT NULL CHECK (quantity > 0),
    unit_price  NUMERIC(12,2) NOT NULL DEFAULT 0,
    created_by  BIGINT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_job_part_job ON job_part(job_id);