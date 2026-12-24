create table polls (
    -- Aleatório, porque a pergunta aparece na prévia do WhatsApp sem login.
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references groups (id),
    author_id uuid not null references members (id),
    kind text not null check (kind in ('COMMON', 'WHO_DESERVES')),
    question text not null,
    created_at timestamptz not null default now(),
    -- A enquete está aberta até esta data. Encerrar antes é trazê-la para agora.
    closes_at timestamptz not null default now() + interval '7 days'
);

create table poll_options (
    id uuid primary key default gen_random_uuid(),
    poll_id uuid not null references polls (id) on delete cascade,
    position integer not null,
    -- Um texto na enquete comum, um membro em "Quem merece?".
    label text,
    member_id uuid references members (id),
    check ((label is null) <> (member_id is null)),
    unique (poll_id, id)
);

-- Sem a hora do voto: ela não serve para nada no site e ajudaria a descobrir quem votou.
create table votes (
    poll_id uuid not null references polls (id) on delete cascade,
    member_id uuid not null references members (id),
    option_id uuid not null,
    primary key (poll_id, member_id),
    -- O banco recusa um voto em opção de outra enquete.
    foreign key (poll_id, option_id) references poll_options (poll_id, id) on delete cascade
);
