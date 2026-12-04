CREATE TABLE pipeline_stage (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT NOT NULL REFERENCES company(id),
    name        VARCHAR(80) NOT NULL,
    sort_order  INT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (company_id, name)
);

CREATE INDEX idx_pipeline_stage_company ON pipeline_stage(company_id);

-- Give the companies that already exist (Rajesh, Sharma) default stages too
INSERT INTO pipeline_stage (company_id, name, sort_order)
SELECT c.id, s.name, s.ord
FROM company c
CROSS JOIN (VALUES ('New', 1), ('Contacted', 2), ('In progress', 3), ('Won', 4), ('Lost', 5)) AS s(name, ord);