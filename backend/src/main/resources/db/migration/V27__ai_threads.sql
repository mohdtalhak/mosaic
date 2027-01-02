-- saved AI chat conversations (one person's private threads inside a company)
create table ai_thread (
    id bigserial primary key,
    company_id bigint not null references company(id) on delete cascade,
    user_id bigint not null references app_user(id) on delete cascade,
    title varchar(120) not null default 'New chat',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
create index ai_thread_user_idx on ai_thread (company_id, user_id, updated_at desc);

create table ai_message (
    id bigserial primary key,
    thread_id bigint not null references ai_thread(id) on delete cascade,
    company_id bigint not null references company(id) on delete cascade,
    role varchar(10) not null,
    content varchar(2000) not null,
    confidence varchar(10),
    doubts varchar(1500),
    ask_back varchar(300),
    created_at timestamptz not null default now()
);
create index ai_message_thread_idx on ai_message (thread_id, id);