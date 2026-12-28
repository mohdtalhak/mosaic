ALTER TABLE app_user ADD COLUMN google_sub VARCHAR(64);
ALTER TABLE app_user ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;
CREATE UNIQUE INDEX uq_app_user_google_sub ON app_user(google_sub) WHERE google_sub IS NOT NULL;