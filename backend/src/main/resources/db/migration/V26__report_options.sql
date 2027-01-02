-- weekly/daily, several recipients (comma-separated in send_to), and which sections go in the email
alter table report_setting alter column send_to type varchar(1000);
alter table report_setting add column frequency varchar(10) not null default 'DAILY';
alter table report_setting add column include_numbers boolean not null default true;
alter table report_setting add column include_insights boolean not null default true;
alter table report_setting add column include_attachments boolean not null default true;