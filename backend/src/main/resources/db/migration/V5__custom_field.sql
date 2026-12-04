CREATE TABLE custom_field_definition (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    entity_type VARCHAR(20) NOT NULL,
    field_key   VARCHAR(50) NOT NULL,
    label       VARCHAR(100) NOT NULL,
    field_type  VARCHAR(20) NOT NULL,
    required    BOOLEAN NOT NULL DEFAULT false,
    options     JSONB,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (company_id, entity_type, field_key)
);

CREATE INDEX idx_custom_field_company ON custom_field_definition(company_id);