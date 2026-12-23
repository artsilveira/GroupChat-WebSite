-- Para o administrador que esqueceu a própria senha. Execute no SQL Editor do Neon.
-- O resultado é o final do link: coloque depois do endereço do site e abra em até uma hora.
with token as (select replace(gen_random_uuid()::text || gen_random_uuid()::text, '-', '') as value)
insert into access_links (group_id, member_id, token_hash, expires_at)
select group_id, id, encode(sha256(value::bytea), 'hex'), now() + interval '1 hour'
from members, token
where admin and left_at is null
on conflict (member_id) do update set token_hash = excluded.token_hash, expires_at = excluded.expires_at
returning '/acesso#' || (select value from token) as final_do_link;
