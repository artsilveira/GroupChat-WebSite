create table quotes (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references groups (id),
    said_by uuid not null references members (id),
    kept_by uuid not null references members (id),
    text text not null,
    context text,
    -- Quando foi dita. Com year_only, só o ano vale.
    said_on date not null,
    year_only boolean not null default false,
    created_at timestamptz not null default now(),
    -- Quem disse já abriu a frase, e ela saiu de "Com você".
    seen boolean not null default false
);

create table reactions (
    quote_id uuid not null references quotes (id) on delete cascade,
    member_id uuid not null references members (id),
    kind text not null check (kind in ('LIKE', 'LOVE', 'CARE', 'HAHA', 'WOW', 'SAD', 'ANGRY')),
    primary key (quote_id, member_id)
);

alter table polls
    drop constraint polls_kind_check,
    add constraint polls_kind_check check (kind in ('COMMON', 'WHO_DESERVES', 'WHO_SAID')),
    -- Apagar a frase apaga a pergunta junto.
    add column quote_id uuid unique references quotes (id) on delete cascade,
    add constraint polls_quote_check check ((kind = 'WHO_SAID') = (quote_id is not null)),
    -- Quem guardou uma enquete comum na História, e quando.
    add column kept_by uuid references members (id),
    add column kept_at timestamptz;
