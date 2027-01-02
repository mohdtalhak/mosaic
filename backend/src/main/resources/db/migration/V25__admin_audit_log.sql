create table admin_audit_log (
    id            bigserial primary key,
    admin_user_id bigint       not null,
    admin_email   varchar(255) not null,
    action        varchar(60)  not null,
    company_id    bigint,
    detail        varchar(500),
    created_at    timestamptz  not null default now()
);

create index idx_admin_audit_created on admin_audit_log (created_at desc);
create index idx_admin_audit_company on admin_audit_log (company_id);