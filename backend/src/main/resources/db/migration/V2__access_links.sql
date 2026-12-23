-- Quem sai do grupo perde o acesso, mas a linha fica, porque o conteúdo da pessoa continua no site.
alter table members add column left_at timestamptz;

create table access_links (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references groups (id),
    -- Um convite tem o nome de quem foi convidado. Um link de nova senha tem o membro.
    member_id uuid unique references members (id) on delete cascade,
    invited_name text,
    token_hash text not null unique,
    expires_at timestamptz not null,
    check ((member_id is null) <> (invited_name is null))
);
