-- Extends the existing notification table (V15) so each notification belongs to one person
ALTER TABLE notification ADD COLUMN user_id    BIGINT REFERENCES app_user(id) ON DELETE CASCADE;
ALTER TABLE notification ADD COLUMN type       VARCHAR(40) NOT NULL DEFAULT 'INFO';
ALTER TABLE notification ADD COLUMN body       VARCHAR(500);
ALTER TABLE notification ADD COLUMN link_type  VARCHAR(30);
ALTER TABLE notification ADD COLUMN link_id    BIGINT;
ALTER TABLE notification ADD COLUMN dedupe_key VARCHAR(120);

-- Old company-wide messages: one copy for every owner and manager of that company
INSERT INTO notification (company_id, user_id, message, type, is_read, created_at)
SELECT n.company_id, u.id, n.message, 'INFO', n.is_read, n.created_at
FROM notification n
JOIN app_user u ON u.company_id = n.company_id AND u.role IN ('OWNER', 'MANAGER') AND u.active
WHERE n.user_id IS NULL;

DELETE FROM notification WHERE user_id IS NULL;

ALTER TABLE notification ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE notification ADD CONSTRAINT uq_notification_dedupe UNIQUE (user_id, dedupe_key);

CREATE INDEX idx_notification_user ON notification(user_id, created_at DESC);
CREATE INDEX idx_notification_unread ON notification(user_id) WHERE is_read = FALSE;