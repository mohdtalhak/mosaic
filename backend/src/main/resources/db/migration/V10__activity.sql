CREATE TABLE activity (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    lead_id     BIGINT REFERENCES lead(id) ON DELETE CASCADE,
    customer_id BIGINT REFERENCES customer(id) ON DELETE CASCADE,
    type        VARCHAR(30) NOT NULL,
    content     TEXT NOT NULL,
    created_by  BIGINT REFERENCES app_user(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (lead_id IS NOT NULL OR customer_id IS NOT NULL)
);

CREATE INDEX idx_activity_company  ON activity(company_id);
CREATE INDEX idx_activity_lead     ON activity(lead_id);
CREATE INDEX idx_activity_customer ON activity(customer_id);