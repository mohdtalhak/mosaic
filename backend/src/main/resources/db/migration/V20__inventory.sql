CREATE TABLE inventory_item (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT NOT NULL REFERENCES company(id),
    name             VARCHAR(150) NOT NULL,
    sku              VARCHAR(60),
    category         VARCHAR(60),
    quantity         INT NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    unit_price       NUMERIC(12,2) NOT NULL DEFAULT 0,
    low_stock_at     INT NOT NULL DEFAULT 0,
    status           VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    reserved_lead_id BIGINT REFERENCES lead(id) ON DELETE SET NULL,
    notes            VARCHAR(500),
    custom_data      JSONB NOT NULL DEFAULT '{}'::jsonb,
    is_sample        BOOLEAN NOT NULL DEFAULT false,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_inventory_item_company ON inventory_item(company_id);
CREATE UNIQUE INDEX uq_inventory_item_sku ON inventory_item(company_id, sku) WHERE sku IS NOT NULL;

CREATE TABLE stock_movement (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    item_id     BIGINT NOT NULL REFERENCES inventory_item(id) ON DELETE CASCADE,
    delta       INT NOT NULL,
    reason      VARCHAR(200),
    created_by  BIGINT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_stock_movement_item ON stock_movement(item_id);