ALTER TABLE template_request ADD COLUMN company_id BIGINT REFERENCES company(id) ON DELETE SET NULL;
ALTER TABLE template_request ADD COLUMN admin_reply TEXT;
ALTER TABLE template_request ADD COLUMN updated_at TIMESTAMPTZ;

CREATE TABLE notification (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id) ON DELETE CASCADE,
    message     VARCHAR(500) NOT NULL,
    is_read     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notification_company ON notification(company_id, is_read);