-- Sobe a cada troca de senha. A sessão guarda a versão com que a pessoa entrou e deixa de valer quando ela muda.
alter table members add column password_version integer not null default 1;
