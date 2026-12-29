-- Daily report settings, one row per company (created when the owner first saves the setting).
create table report_setting (
    company_id    bigint primary key,
    daily_enabled boolean not null default false,
    send_to       varchar(200),
    last_sent_on  date
);