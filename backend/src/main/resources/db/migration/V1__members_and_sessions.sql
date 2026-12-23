create table groups (
    id uuid primary key default gen_random_uuid(),
    name text not null
);

insert into groups (name) values ('Papagaio');

create table members (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references groups (id),
    username text not null,
    display_name text not null,
    password_hash text not null,
    admin boolean not null default false,
    created_at timestamptz not null default now()
);

create unique index members_username_key on members (lower(username));

-- Tabelas do Spring Session 4.2.0, iguais ao schema-postgresql.sql da biblioteca.
create table spring_session (
    primary_id char(36) not null,
    session_id char(36) not null,
    creation_time bigint not null,
    last_access_time bigint not null,
    max_inactive_interval int not null,
    expiry_time bigint not null,
    principal_name varchar(100),
    constraint spring_session_pk primary key (primary_id)
);

create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);

create table spring_session_attributes (
    session_primary_id char(36) not null,
    attribute_name varchar(200) not null,
    attribute_bytes bytea not null,
    constraint spring_session_attributes_pk primary key (session_primary_id, attribute_name),
    constraint spring_session_attributes_fk foreign key (session_primary_id)
        references spring_session (primary_id) on delete cascade
);
