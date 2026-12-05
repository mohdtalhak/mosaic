CREATE TABLE task (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL REFERENCES company(id),
    title            VARCHAR(200) NOT NULL,
    description      TEXT,
    due_date         DATE,
    status           VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    assigned_user_id BIGINT REFERENCES app_user(id),
    lead_id          BIGINT REFERENCES lead(id) ON DELETE CASCADE,
    customer_id      BIGINT REFERENCES customer(id) ON DELETE CASCADE,
    created_by       BIGINT REFERENCES app_user(id),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_task_company ON task(company_id);
CREATE INDEX idx_task_assigned ON task(assigned_user_id);