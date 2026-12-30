-- Marks the demo rows a template can load, so the owner can clear them later.
alter table lead     add column is_sample boolean not null default false;
alter table customer add column is_sample boolean not null default false;
alter table task     add column is_sample boolean not null default false;
alter table payment  add column is_sample boolean not null default false;