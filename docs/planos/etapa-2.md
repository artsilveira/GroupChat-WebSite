# Etapa 2: Membros, convites e backup

Status: concluída · 24/12/2026

**Objetivo:** convidar alguém pelo WhatsApp, ver a pessoa em Pessoas e ter um backup diário que já foi restaurado com sucesso.

**Arquitetura:** convite e nova senha são a mesma coisa por dentro: um link secreto, de uso único, gerado pelo administrador. O backup roda fora do site, em um repositório privado do GitHub que copia o banco, criptografa e guarda por 30 dias.

**Stack:** a da [etapa 1](etapa-1.md), sem dependência nova no site. O backup usa `pg_dump` e [age](https://github.com/FiloSottile/age), que criptografa arquivos.

**Referências:** [plano.md](../plano.md), [concepcao.md](../concepcao.md), [arquitetura.md](../arquitetura.md), [identidade.md](../identidade.md)

## Para você decidir na revisão

O que os documentos aprovados não diziam, e o que escolhi:

| Decisão | Escolha | Por quê |
|---|---|---|
| Validade dos links | 7 dias, uma vez só | Dá tempo para quem demora a abrir. Um link novo de senha cancela o anterior |
| Nome que aparece no site | Você escreve ao convidar | A pessoa só cria usuário e senha, com um campo a menos |
| Senha | De 12 caracteres a 72 bytes, para todos | Sem exigir maiúsculas, números ou símbolos. Uma frase curta serve. É a mesma regra de `ADMIN_PASSWORD` |
| Usuário | De 2 a 30 letras sem acento, números, ponto, hífen ou sublinhado | Evita que "João" e "joao" virem uma dúvida na hora de entrar |
| Limite de tentativas | 10 erros no mesmo endereço de rede fazem esperar até 15 minutos | Quem já está conectado não é afetado. Os limites da proteção estão na tarefa 3 |
| Sua recuperação de acesso | Um comando no painel do Neon gera o seu link | Só quem já controla o banco consegue usar, e não cria uma porta nova no site |

## Regras que valem para todas as tarefas

As da etapa 1 continuam: nenhum cartão, código em inglês, textos em português, `JdbcClient`, nenhuma senha no Git. Além delas:

- O código do link nunca é guardado. O banco tem só o SHA-256 dele, então um backup vazado não dá acesso a ninguém.
- Senhas e códigos de link não aparecem em registros, exceções ou respostas de erro.
- Tudo em `/api/admin/**` exige um administrador, em uma regra só no `SecurityConfig`, consultada no banco a cada pedido. Uma rota nova não tem como ficar aberta por esquecimento.
- O código do link fica depois do `#`, como em `/acesso#código`. Para a API, ele vai sempre no corpo do pedido, nunca no endereço.
- Abrir um link não o gasta, porque o WhatsApp visita o endereço antes da pessoa, para montar a prévia.

## Como funciona

**Convidar.** Em Pessoas, você escreve "Ana" e o site mostra o link uma única vez, com "Enviar" e "Copiar link". Ana abre, lê os dois avisos, cria usuário e senha e já entra conectada.

**Nova senha.** Você toca em "Novo link de senha" na linha da Ana. Ela abre, vê o próprio usuário e cria outra senha. Todas as sessões antigas dela caem.

**Alguém sai.** Você toca em "Remover do grupo" e confirma. A pessoa perde o acesso na hora e some de Pessoas. A linha dela continua em `members`, com a data de saída, para o conteúdo das próximas etapas manter o nome.

**Você esquece a senha.** Você executa `docs/recuperar-administrador.sql` no SQL Editor do Neon. O resultado é o final do link, `/acesso#...`, válido por uma hora. Você o coloca depois do endereço do site e abre a mesma página de nova senha.

**O endereço do site** fica escrito em um lugar só, na seção "Publicar" do `README.md`, para as pessoas consultarem. Nenhum código, SQL ou configuração depende dele. O comando do administrador devolve só o final do link, e os links criados em Pessoas usam o endereço em que o site está aberto. Trocar de endereço é editar essa linha do README.

## Por onde o código do link passa

Quem tem o código entra como a pessoa, então ele não pode ficar registrado no caminho. Verificado em 23/12/2026:

| Onde poderia ficar | Situação |
|---|---|
| Registros do Render e da Cloudflare | O Render registra o caminho de cada pedido nos planos pagos, e a Cloudflare fica na frente do site. O que eles guardam por dentro no plano grátis não é documentado. Por isso o código fica depois do `#`: o navegador não envia essa parte a ninguém |
| Cabeçalho `Referer` | Com o código no caminho, o navegador o repetia em cada arquivo e chamada da página. O `#` já evita isso, e `Referrer-Policy: no-referrer` vale para o site inteiro, com uma linha no `SecurityConfig` |
| Cache | O Spring Security já envia `no-store` nas páginas e na API, inclusive nos erros. Os testes garantem que o cache dos arquivos, na tarefa 4, não mude isso |
| Recursos externos | Não há nenhum: letras e código vêm do próprio site, e a política `default-src 'self'` bloqueia o resto. A página de acesso não tem links para fora |
| Página de espera do Render | Aparece quando o site está dormindo, e não controlamos nada nela. Ela não carrega nada de fora, mas repete o endereço ao servidor a cada 5 segundos. Com o `#`, o código não vai junto e continua no endereço quando o site abre |
| Registros da aplicação | O registro de acesso do Tomcat fica desligado, que é o padrão, e `secretsNeverLeak` confere os outros |

**O que não dá para impedir:**

- O link fica na conversa do WhatsApp e no histórico do aparelho. Quem o usar antes da pessoa entra no lugar dela. Por isso ele vale uma vez só e por 7 dias. Se acontecer, a pessoa vê que o link não vale mais e avisa você, que remove a conta ou gera um link novo de senha.
- O Render e a Cloudflare recebem os pedidos já descriptografados, inclusive senhas. É assim em qualquer hospedagem desse tipo. O que evitamos é o código ficar gravado em registros.
- Com o site dormindo, quem abre um convite espera 45 segundos, e não cerca de 33. A página de espera do Render só recarrega um endereço com `#` nesse prazo. É o preço do `#`, e só vale para os links de acesso.

## Situações fáceis de esquecer

| Situação | O que deve acontecer | Tarefa |
|---|---|---|
| O WhatsApp abre o link para montar a prévia | O link continua valendo | 1 |
| O mesmo convite é usado em dois aparelhos ao mesmo tempo | Nasce uma conta só | 1 |
| O usuário escolhido já existe | Aviso para escolher outro, e o convite continua valendo | 1 |
| Quem esqueceu a senha errou até ser bloqueado | O link novo também libera a entrada | 3 |
| Muitas tentativas chegam juntas para driblar a contagem | O limite vale mesmo assim | 3 |
| Alguém tenta entrar com milhares de nomes inventados | Quem estava bloqueado continua bloqueado | 3 |
| A cópia do banco falha no meio | Nada é guardado, e o GitHub avisa por e-mail | 5 |

## Arquivos

```
backend/src/main/java/br/com/papagaio/
  member/AccessLink.java              convite ou link de nova senha
  member/AccessLinkRepository.java    SQL dos links
  member/AccessLinkService.java       gera, confere e usa um link
  member/AccessLinkController.java    rotas de quem recebe o link, sem login
  member/AdminController.java         rotas do administrador
  member/MembersController.java       lista de Pessoas
  member/LoginAttempts.java           contagem de erros por endereço de rede, em memória
  member/PasswordRule.java            tamanho aceito, extraído de FirstAdmin
  security/LoginLimitFilter.java      recusa o login de quem passou do limite
  security/SessionMember.java         quem entrou e com qual versão da senha
  web/ClientAddress.java              endereço de rede informado pela Cloudflare
  (mudam: MemberRepository, FirstAdmin, SecurityConfig, PageController)
backend/src/main/resources/db/migration/V2__access_links.sql
backend/src/main/resources/db/migration/V3__password_version.sql
backend/src/test/java/br/com/papagaio/
  PeopleTest.java, LoginLimitTest.java, web/ClientAddressTest.java,
  member/AccessLinkTest.java, member/LoginAttemptsTest.java, member/LoginInProgressTest.java
frontend/src/
  Layout.tsx, PeoplePage.tsx, Invites.tsx, NewLink.tsx, AccessPage.tsx, Field.tsx
  useAction.ts                        ação em andamento e aviso de erro, igual em todas as telas
docs/recuperar-administrador.sql

Repositório privado papagaio-backup:
  .github/workflows/backup.yml, chave-publica.txt, restaurar.ps1, README.md
```

---

### Tarefa 1: Links de acesso

**Entrega para as próximas:**

```sql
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
```

| Rota, sem login | Resposta |
|---|---|
| `POST /api/access-links/check`, formulário com `token` | 200 com `{"name": "Ana", "username": null}`, ou 404. `username` só vem preenchido em nova senha |
| `POST /api/access-links/use`, formulário com `token`, `username` e `password` | 204; 400 se quebrar uma regra; 404 se o link não vale; 409 se o usuário já existe |

- `AccessLinkService.invite(UUID groupId, String name): String`, que devolve o código
- `AccessLinkService.newPassword(Member member): String`, que troca o link anterior do membro
- `AccessLinkService.use(String token, String username, String password): void`
- `PasswordRule.accepts(String password): boolean`, com o mínimo de 12 caracteres e o máximo de 72 bytes do BCrypt, sem outra exigência. `FirstAdmin` passa a usar a mesma regra

- [x] **1. Escrever `AccessLinkTest`:**

| Teste | Confere |
|---|---|
| `inviteCreatesAMember` | 204, o login funciona, `displayName` é o nome do convite e `admin` é falso |
| `linkWorksOnlyOnce` | o segundo `use` dá 404 e existe um membro novo só |
| `openingTheLinkDoesNotSpendIt` | depois de abrir a página e de dois `check`, o `use` dá 204 |
| `simultaneousUsesCreateOneMember` | dois `use` ao mesmo tempo, com usuários diferentes: um 204, um 404 e um membro novo |
| `takenUsernameKeepsTheLink` | `" ARTHUR"` dá 409, e em seguida `ana` dá 204 |
| `expiredAndUnknownLinksLookTheSame` | 404 com o mesmo corpo, em `check` e em `use` |
| `simplePhraseIsAccepted` | `arara azul no telhado`, só com minúsculas e espaços, dá 204 e entra |
| `invalidCredentialsAreRefused` | 400 para senha de 11 caracteres, senha de 73 bytes e os usuários `a`, `joão` e `ana maria`. O link continua valendo |
| `newPasswordEndsEverySession` | o cookie antigo e a senha antiga dão 401, e a senha nova entra |
| `newPasswordChangesOnlyThePassword` | `username` enviado no formulário é ignorado; usuário, nome e `admin` não mudam |
| `newLinkReplacesThePrevious` | o primeiro link de senha passa a dar 404 |
| `linkResponsesAreNeverStored` | `no-store` e `no-referrer` em `check` e `use`, tanto no acerto quanto nos erros 400, 404 e 409 |
| `databaseStoresOnlyTheHash` | nenhuma coluna de `access_links` contém o código |
| `secretsNeverLeak` | com o pedido recusado e com o banco falhando, senha e código não aparecem na resposta nem nos registros |
| `administratorRecoversAccess` | o fluxo completo: o administrador está conectado em dois aparelhos; o teste executa `docs/recuperar-administrador.sql` como está no arquivo e abre o final de link devolvido; a senha nova dá 204; as duas sessões antigas e a senha antiga passam a dar 401; o login com a senha nova dá 204, e `/api/me` responde com o mesmo nome e `admin` verdadeiro; usar o link de novo dá 404 |
| `recoveryLinkExpiresAndIsReplaced` | executado duas vezes, só o último link vale, e ele dá 404 depois de uma hora |

- [x] **2. Rodar** `./mvnw test`. Esperado: os testes novos falham.
- [x] **3. Implementar.** O código tem 32 bytes de `SecureRandom`, escritos em hexadecimal. Só com letras e números, nenhum aplicativo corta o link no meio. Em `use`, a ordem importa:
  1. Conferir se o link vale, antes do hash da senha, que é lento e não pode ser gasto com links inventados.
  2. Calcular o hash fora da transação, como em `FirstAdmin`.
  3. Em uma transação, `delete from access_links where token_hash = ... and expires_at > now() returning ...`. Quem não apagar nenhuma linha recebe 404. É isso que impede o uso duplo.
  4. Na mesma transação, criar o membro, ou trocar a senha e apagar as linhas dele em `spring_session`. Um usuário repetido desfaz tudo, e o link volta a valer.
- [x] **4. Escrever `docs/recuperar-administrador.sql`**, já testado em um PostgreSQL 18:

```sql
with token as (select replace(gen_random_uuid()::text || gen_random_uuid()::text, '-', '') as value)
insert into access_links (group_id, member_id, token_hash, expires_at)
select group_id, id, encode(sha256(value::bytea), 'hex'), now() + interval '1 hour'
from members, token
where admin and left_at is null
on conflict (member_id) do update set token_hash = excluded.token_hash, expires_at = excluded.expires_at
returning '/acesso#' || (select value from token) as final_do_link;
```

- [x] **5. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `Convites e links de nova senha`.

### Tarefa 2: Pessoas e administração

**Usa:** `AccessLinkService`, da tarefa 1.

**Entrega para as próximas:**

| Rota | Resposta |
|---|---|
| `GET /api/members` | 200 com `[{"id", "displayName", "admin"}]`, em ordem alfabética |
| `GET /api/admin/invites` | 200 com `[{"id", "name", "expiresAt"}]`, incluindo os vencidos |
| `POST /api/admin/invites`, formulário com `name` | 200 com `{"token": "..."}`; 400 sem nome ou com mais de 40 caracteres |
| `DELETE /api/admin/invites/{id}` | 204 |
| `POST /api/admin/members/{id}/new-password` | 200 com `{"token": "..."}` |
| `DELETE /api/admin/members/{id}` | 204; 409 se for a própria conta |

- [x] **1. Escrever `PeopleTest`:**

| Teste | Confere |
|---|---|
| `listShowsActiveMembersInOrder` | "Álvaro", "bia" e "Caio" nessa ordem, apesar do acento e da minúscula. Sem quem saiu e sem convites abertos |
| `listShowsNoPrivateData` | cada item tem só `id`, `displayName` e `admin` |
| `adminRoutesRefuseEveryoneElse` | cada rota de `/api/admin` dá 403 para um membro comum e 401 sem login |
| `removedMemberLosesAccess` | a sessão e o login dão 401, o link de senha pendente dá 404, e a linha continua em `members` com `left_at` |
| `adminCannotRemoveTheOwnAccount` | 409, e o administrador continua conectado |
| `cancelledInviteStopsWorking` | o link dá 404 |
| `newLinksAreNeverStored` | as duas rotas que devolvem um código respondem com `no-store` |

- [x] **2. Rodar e ver falhar.** Depois, implementar. `findByUsername` e `findById` passam a ignorar quem tem `left_at`. Remover grava `left_at` e apaga as sessões e o link da pessoa, em uma transação.
- [x] **3. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `Pessoas e rotas do administrador`.

### Tarefa 3: Limite de tentativas

**Entrega para as próximas:** `POST /api/login` responde 429 para quem passou do limite.

- `LoginAttempts(Clock clock)`, com `boolean register(String address)`, que conta a tentativa e devolve se ela é permitida, `void undo(String address)`, que desconta uma, e `void clear(String address)`
- `ClientAddress.of(request)`, que devolve o endereço de rede de quem fez o pedido

A primeira versão contava por usuário. A revisão de segurança mostrou que qualquer pessoa conseguiria bloquear a conta das outras, então a contagem passou a ser por endereço de rede.

- [x] **1. Escrever `LoginAttemptsTest`**, sem banco e com relógio controlado:

| Teste | Confere |
|---|---|
| `eleventhAttemptIsRefused` | dez tentativas passam, e a próxima não |
| `countRestartsAfter15Minutes` | 15 minutos depois da primeira tentativa, a contagem recomeça, mesmo que a pessoa tenha insistido |
| `insistingForHoursBlocksOnlyWhoInsists` | um endereço erra por oito janelas seguidas, e outro nunca é recusado |
| `undoneAttemptDoesNotCount` | uma tentativa desfeita não gasta uma das dez |
| `fullTableForgetsTheOldestAndRefusesNobody` | com a tabela cheia, todos os endereços novos são aceitos, e o mais antigo é esquecido, mesmo bloqueado |

- [x] **2. Escrever `ClientAddressTest`:** o endereço vem só do `CF-Connecting-IP`. Sem ele, ou com um valor inválido, o resultado é sempre "desconhecido", mesmo que o pedido traga outros cabeçalhos.
- [x] **3. Escrever `LoginLimitTest`:**

| Teste | Confere |
|---|---|
| `strangerCannotBlockAnAccount` | alguém erra a senha de `arthur` 50 vezes, e `arthur` entra de outro endereço |
| `fullTableDoesNotStopAnyone` | com 10.000 registros na tabela, o administrador entra |
| `tenMistakesBlockTheAddress` | dez 401 e, na próxima, 429 até com a senha certa |
| `changingTheUserGivesNoExtraGuesses` | erros em usuários diferentes se somam, existam eles ou não |
| `forgedHeadersGiveNoExtraGuesses` | variar `X-Forwarded-For`, `Forwarded` e `True-Client-IP` não muda a contagem |
| `requestsWithoutAValidAddressCountTogether` | sem o cabeçalho da Cloudflare, ou com ele inválido, todos contam juntos, e quem chega com ele não é afetado |
| `openSessionsAreNotAffected` | a sessão já aberta de quem foi bloqueado continua com 200 |
| `successDoesNotCount` | onze logins certos seguidos funcionam |
| `successDoesNotForgiveMistakes` | nove erros, um acerto e mais um erro bloqueiam |
| `emptyPasswordCountsToo` | dez senhas vazias e, na próxima tentativa, 429 |
| `databaseFailureDoesNotCount` | depois de nove erros, cinco 503 seguidos não bloqueiam, mas também não perdoam os erros |
| `sessionFailureDoesNotCount` | o mesmo quando o navegador tem um cookie antigo e a falha acontece ao buscar a sessão |
| `simultaneousAttemptsRespectTheLimit` | de trinta tentativas ao mesmo tempo, só dez recebem 401 |
| `newPasswordUnblocks` | depois de usar um link de nova senha, o login dá 204 |
| `lookalikeNamesAreNotTheSameUser` | `caİo` não entra como `caio`, porque a conversão para minúsculas é feita só no Java |

- [x] **4. Rodar e ver falhar.** Depois, implementar `LoginLimitFilter`, colocado logo antes do filtro de login do Spring. Ele conta **antes** de conferir a senha, para tentativas simultâneas não escaparem, e desconta a tentativa que não foi um erro de senha. Se um acerto ou uma falha zerasse a contagem, bastaria entrar na própria conta, ou provocar a falha, para ganhar mais palpites. Usar um link zera a contagem do endereço, porque quem esqueceu a senha pode ter errado até ser bloqueado. O filtro é criado dentro do `SecurityConfig`, sem `@Component`, senão o Spring Boot também o executaria fora da ordem.
- [x] **5. Em `IntegrationTest`**, limpar a contagem do endereço usado antes de cada teste, porque a aplicação é compartilhada entre eles.
- [x] **6. Rodar** `./mvnw test`. Esperado: todos passam.

**Como a contagem funciona.** São dez erros por endereço a cada 15 minutos, somando todos os usuários. São dez, e não cinco, porque amigos no mesmo Wi-Fi dividem a contagem. Um endereço só sai da tabela por um link usado, quando completa 15 minutos ou quando a tabela enche.

**De onde vem o endereço.** Só do cabeçalho `CF-Connecting-IP`, preenchido pela Cloudflare. `X-Forwarded-For` chega com o que o cliente escreveu na frente do endereço real. `True-Client-IP` chegou certo no teste, mas a Cloudflare só o garante em planos pagos. Verificado em 23/12/2026, no site e em um serviço temporário do Render que mostra os cabeçalhos recebidos:

| Pergunta | Resultado |
|---|---|
| O cliente consegue enviar o próprio `CF-Connecting-IP`? | Não. A Cloudflare recusa com 403 (erro 1000), e o pedido não chega ao Render |
| O site atende por outros endereços da Cloudflare? | Não no que foi testado: 403 (erro 1034). O nome só aponta para dois endereços IPv4 do próprio Render, atendidos pela Cloudflare |
| Outro serviço do Render consegue chamar o site por dentro? | Não. [Serviços grátis não recebem tráfego da rede privada](https://render.com/docs/free) |
| O cabeçalho chega ao aplicativo? | Sim, com um valor só, igual ao endereço real do computador usado. Enviá-lo vazio, com sublinhado ou pedir a remoção dele no caminho não mudou o valor. No 4G, chegou outro endereço |
| Quem se conecta ao aplicativo? | Só um intermediário do próprio Render, dentro do contêiner (`::1`) |
| Existe algum caminho público até o Render sem a Cloudflare? | O Render [afirma que não](https://render.com/articles/how-render-handles-ddos-attacks), e não encontramos nenhum documentado. É uma boa evidência, mas não uma garantia técnica independente. **Pendente:** perguntar ao suporte |

**Quando o cabeçalho falta ou é inválido,** o site não usa nenhum outro. Todos os pedidos assim contam juntos, como um endereço só, e um aviso aparece nos registros a cada login. Quem chega pela Cloudflare não é afetado. Se o cabeçalho faltasse para todo mundo, dez erros de qualquer pessoa bloqueariam os logins novos de todos por até 15 minutos. Por isso o aviso nunca pode aparecer no Render. No seu computador ele é normal, porque não há Cloudflare.

**O que o limite não resolve.** Ele é uma proteção básica contra abuso, e não uma defesa contra ataques distribuídos:

- **Muitos endereços.** Cada um ganha os seus dez palpites, e com mais de 10.000 a tabela esquece registros ainda ativos, até de quem estava bloqueado. É uma escolha: recusar endereços novos impediria todo mundo de entrar. O que segura os palpites nesse caso é a senha de 12 caracteres e o servidor, que confere cerca de uma por segundo. Uma senha óbvia, como `123456789012`, não aguenta.
- **Mesma rede.** Quem está no mesmo Wi-Fi, ou atrás do mesmo endereço da operadora, ainda pode bloquear logins novos dali. Trocar de rede ou usar um link de nova senha resolve, e quem já está conectado não percebe.
- **IPv6.** Hoje o site só atende por IPv4. Se o Render passar a atender por IPv6, a contagem precisa ser por bloco `/64`, porque uma única pessoa recebe um bloco inteiro.
- **Um caminho sem a Cloudflare.** Se existisse, quem o usasse poderia inventar um `CF-Connecting-IP` a cada pedido: teria palpites sem limite, mesmo com um computador só, e poderia bloquear um endereço que já conhecesse. A senha continuaria sendo necessária, mas isso não elimina o risco das tentativas. **O limite por endereço só é considerado definitivo depois que o suporte do Render responder** se existe esse caminho e se o cabeçalho é sobrescrito em todas as entradas. Se existir, a contagem precisa ser repensada.
- **Reinício.** A contagem fica só na memória e zera quando o servidor reinicia: ao publicar uma versão, quando o Render decide reiniciar e quando o site acorda. Quem ataca não ganha nada esperando o site dormir, porque isso leva os mesmos 15 minutos sem nenhum acesso.

**Por que não no banco:** um ataque manteria o Neon acordado até esgotar o mês. Como só existe um servidor, a memória basta.

### Tarefa 4: Telas

**Usa:** todas as rotas anteriores.

- [x] **1. Navegação.** `Layout.tsx` põe uma barra no rodapé com Início e Pessoas, como nas maquetes, e a página atual em destaque. Estante, História e o **+** entram junto com as suas etapas. "Sair" continua no Início até existirem perfis.
- [x] **2. `AccessPage`**, em `/acesso`, fora do `Layout`. O código vem de `useLocation().hash`:
  - Endereço sem código: "Abra de novo o link que você recebeu."
  - Nenhum link ou recurso de fora do site.
  - Convite: "Oi, Ana", os campos "Crie um usuário" e "Crie uma senha", com as regras escritas abaixo de cada um, e o botão "Entrar no Papagaio".
  - Antes do botão, os dois avisos: "**Votos secretos** não aparecem para ninguém no site, mas quem administra o banco de dados conseguiria ver." e "**O que você apagar** some do site na hora, mas continua nos backups por até 30 dias, ou mais nas cópias mensais."
  - Nova senha: "Oi, Ana. Seu usuário é **ana**.", o campo "Crie uma senha nova" e o botão "Salvar e entrar".
  - Link inválido: "Este link não vale mais. Peça outro a quem te enviou."
  - A regra da senha, abaixo do campo: "Pelo menos 12 caracteres. Uma frase curta funciona bem."
  - Dados recusados: o campo fica marcado, e o aviso abaixo dele diz o que está errado, como "Senha curta demais. Faltam 3 caracteres para o mínimo de 12." Ele aparece ao sair do campo ou ao enviar, e acompanha a correção.
  - Usuário repetido, no próprio campo: "Esse usuário já existe. Escolha outro."
  - Depois do 204, a própria página faz o login com o que a pessoa digitou e abre o Início com `replace`, para o código sair da barra de endereço e do botão de voltar.
- [x] **3. `PeoplePage`**, em `/pessoas`: os nomes, um por linha. Eles viram links quando existirem perfis. Só para o administrador:
  - O campo "Nome" com o botão "Convidar". O link é montado com `window.location.origin`. O resultado mostra "Enviar", "Copiar link" e "Vale por 7 dias e uma vez só. Este link não aparece de novo."
  - "Convites abertos", com a validade e "Cancelar". Sem convites, o bloco não aparece.
  - Em cada pessoa, "Opções", com "Novo link de senha" e "Remover do grupo". Remover pede confirmação: "Remover Ana do grupo? Ana perde o acesso na hora. O que já publicou continua no site."
  - "Enviar" abre o compartilhamento do celular, onde está o WhatsApp. Se o navegador não tiver esse recurso, só "Copiar link" aparece.
- [x] **4. `LoginPage`:** no 429, "Muitas tentativas. Espere 15 minutos ou peça um link novo."
- [x] **5. `PageController`:** acrescentar `/pessoas` e `/acesso`. Em `PagesTest`, as duas abrem sem login com `noindex`, `no-store`, `no-referrer` e a política `default-src 'self'`.
- [x] **6. Cache dos arquivos.** Escrever em `PagesTest` que `/assets/**` responde com `max-age=31536000` e que `/` continua com `no-store`. Ver falhar e configurar `spring.web.resources.cache.cachecontrol.max-age=365d`. O nome de cada arquivo muda quando o conteúdo muda, então ninguém fica com uma versão velha. São cerca de 130 KB a menos em cada abertura.
- [x] **7. Conferir** no navegador, em 390 px, claro, escuro e só com teclado: convidar, usar o convite em outra janela, usuário repetido, link já usado, nova senha, bloqueio por tentativas, remover alguém com a página dessa pessoa aberta. Um membro comum não vê nada de administração. Do convite aberto até a entrada, nenhum pedido tem o código no endereço ou no `Referer`, e nenhum vai para fora do site.
- [x] **8. Commit:** `Telas de Pessoas e de acesso`.

### Tarefa 5: Backup e restauração

Fica pronta e testada antes de a etapa 2 ser publicada. Os passos marcados com **você** dependem das suas contas ou da sua chave.

O caminho já foi ensaiado em 23/12/2026 com dados inventados, no PostgreSQL 18.7: copiar, criptografar, restaurar em um banco vazio, abrir o site nele e entrar com a senha de antes.

- [x] **1. Escrever `backup.yml`**, com estas escolhas:

| Escolha | Motivo |
|---|---|
| Todo dia às 5h17, no horário de Brasília, e também por botão | O GitHub atrasa ou descarta tarefas marcadas para a hora cheia |
| `pg_dump` da imagem `postgres:18-alpine` | O banco local e os testes já usam o PostgreSQL 18, e a versão do Neon é confirmada no passo 4. Um cliente 17 é recusado por um servidor 18, então uma diferença faz o backup falhar com aviso, e não gerar um arquivo ruim |
| `age` instalado na mesma imagem | A versão que vem no Ubuntu do GitHub é antiga e não aceita as chaves atuais |
| Sem os dados de `spring_session` | Sessões não são conteúdo. Depois de restaurar, todos só entram de novo |
| Sem os dados de `access_links` | Um link usado ou cancelado é apagado do banco. Se estivesse na cópia, voltaria a valer ao restaurar |
| `sslmode=verify-full` | Confere o certificado do Neon. Com `require`, um servidor falso receberia a senha do banco |
| Criptografia com a chave **pública** | O GitHub consegue criptografar, mas não abrir |
| `pipefail` | Faz uma cópia que falhou no meio parar tudo, em vez de ser guardada pela metade |
| Arquivo guardado por 30 dias, apagado pelo GitHub | É o prazo aprovado, sem limpeza para manter |

- [x] **2. Escrever `restaurar.ps1`.** Recebe o arquivo e a chave, abre a criptografia, restaura em um banco vazio do Docker e mostra quantos membros existem. Usa a mesma imagem do backup, e só precisa do Docker.
- [x] **3. Ensaiar os dois arquivos com dados de teste:** copiar um banco com três membros, criptografar, restaurar em outro vazio, abrir o site nele e entrar com a senha de antes. Conferir também que uma senha errada do banco faz o backup falhar sem deixar arquivo.
- [x] **4. Você:** confirmar a versão real do banco. Em Logs, no Render, procure `PostgreSQL`: a linha que começa com `Database:` termina com a versão. Se não for 18, a imagem do backup muda para a mesma versão, e o ensaio se repete. Conferido em 23/12/2026: PostgreSQL 18.7.
- [x] **5. Você:** criar no GitHub o repositório `papagaio-backup`, **privado**.
- [x] **6. Você:** gerar a chave com o comando do README, em um terminal seu. Guarde a parte secreta em dois lugares fora do GitHub e **não a cole na conversa**. Sem ela, nenhum backup abre. Só a parte pública, que começa com `age1`, vai para o repositório, no arquivo `chave-publica.txt`.
- [x] **7. Você:** cadastrar os dados da conexão direta do Neon como segredos do repositório: `PGHOST`, `PGDATABASE`, `PGUSER` e `PGPASSWORD`. Conferir também, nas notificações da sua conta, que o e-mail de falha do Actions está ligado.
- [x] **8. Você:** rodar o backup pelo botão, baixar o arquivo e executar `restaurar.ps1`. Depois, abrir o site no banco restaurado e entrar com a sua senha. **A etapa 3 não começa sem isso.** Feito em 23/12/2026, com o backup real. A cópia também abriu com a versão da etapa 2, que aplicou a V2 e a V3 nos dados reais sem erro.
- [x] **9. Conferir** no dia seguinte que o backup rodou sozinho. Rodou em 24/12/2026, às 12h45: o GitHub atrasou mais de sete horas, mas a cópia do dia foi feita.

O README do repositório também explica a recuperação de verdade: restaurar em um banco novo do Neon e trocar as variáveis `SPRING_DATASOURCE_*` no Render.

**Custo:** cerca de um minuto por noite e alguns KB por arquivo, muito abaixo do que o GitHub inclui de graça. Sem cartão na conta, passar do limite só interrompe o backup. Se a sua conta tiver um, o limite de gasto precisa ficar em zero.

### Tarefa 6: Publicar e validar

- [x] **1. Revisar** o código da branch para simplificar e fazer uma revisão de segurança das mudanças, porque a etapa mexe em login, senhas e permissões. Corrigir o que for importante antes de publicar. Feito em 23/12/2026, com dois achados de gravidade média:
  - **Login em andamento durante a troca de senha ou a remoção.** Ele podia gravar uma sessão válida depois que as antigas foram apagadas. Corrigido: a sessão guarda a versão da senha usada, e cada pedido confere no banco se ela ainda é a atual e se a pessoa continua no grupo. `LoginInProgressTest` reproduz os dois casos.
  - **Bloqueio de propósito.** Com o limite por usuário, qualquer pessoa podia impedir os logins de um membro ou, enchendo a tabela, de todos. Corrigido: a contagem passou a ser por endereço de rede, explicada na tarefa 3. `LoginLimitTest` reproduz os dois casos.

  As duas correções foram revisadas juntas em seguida. O único achado, de gravidade baixa, é a limitação já descrita na tarefa 3: quem controla muitos endereços ganha palpites em cada um.
- [x] **2. Atualizar** o `README.md`, com o endereço do site, a recuperação do administrador e o repositório de backup, e tirar de "Em aberto", na arquitetura, o nome e o tempo de inicialização, já resolvidos.
- [x] **3. Medir a imagem** com 0,1 CPU e 512 MB, como na etapa 1. O pico de memória fica abaixo de 300 MB, e o início, abaixo de 90 segundos. Medido em 23/12/2026: 28,5 s e 139 MB.
- [x] **4. Conferir o endereço real no Render, antes de enviar a branch.** Você cria no Render um serviço grátis e temporário com a imagem pública `traefik/whoami`, que só devolve os cabeçalhos recebidos. Não precisa de repositório nem do nosso código:
  1. **New > Web Service > Existing Image**, com `docker.io/traefik/whoami:v1.11`, plano **Free** e a variável `WHOAMI_PORT_NUMBER` com o valor `10000`. Se pedir cartão, pare.
  2. Abrir o endereço dele no computador e no 4G. O `Cf-Connecting-Ip` precisa ser o endereço de cada rede.
  3. Repetir os pedidos forjados. Nenhum pode mudar o `Cf-Connecting-Ip` que chega.
  4. Apagar o serviço.

  Se o cabeçalho não chegar, vier igual para as duas redes ou puder ser escolhido pelo cliente, a etapa para aqui até existir outra solução.

  Conferido em 23/12/2026: o cabeçalho chega, cada rede recebe o seu endereço, e nenhum pedido forjado mudou o valor. O serviço foi apagado.
- [x] **5. Enviar a branch** ao GitHub, depois de juntar os documentos da etapa 1 na `main`. Isso não publica nada, porque o Render acompanha a `main`.
- [ ] **6. Pendência que não bloqueia:** saber do suporte do Render se um Web Service público pode ser acessado sem passar pela Cloudflare, e se o `CF-Connecting-IP` é sobrescrito em todas as entradas. Decidido em 24/12/2026: a etapa e as próximas seguem sem esperar a resposta. Até ela chegar, o limite por endereço é uma proteção básica, e não definitiva.
- [x] **7. Você:** com um backup recente guardado e restaurado, mudar só a conexão com o banco, sem trocar a branch. Em `SPRING_DATASOURCE_URL`, trocar `sslmode=require` por `sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory`. O site passa a exigir um certificado de uma autoridade conhecida e emitido para o endereço do banco. Testado: com `require`, ele aceita um servidor falso.
- [x] **8. Você:** com o site funcionando, apontar o serviço do Render para a branch `etapa-2-membros`, em Settings. Depois de cada envio para a branch, publicar com **Manual Deploy**: o Render não publica sozinho.

  **Para voltar:** apontar para a `main` de novo e, se o problema for a conexão, devolver `sslmode=require`. Não é preciso mexer no banco. Ensaiado: a `main` abre depois da V2 e da V3, e todos só entram de novo. Mas ela não conhece remoções, e quem foi removido voltaria a entrar. Por isso, ninguém é removido de verdade durante os testes.
- [x] **9. Conferir o limite no site de verdade.** Dez erros pelo computador, com cabeçalhos forjados e diferentes, e o próximo dá 429. Ao mesmo tempo, você entra pelo 4G. Nos Logs do Render, o aviso sobre o `CF-Connecting-IP` não aparece. Conferido em 24/12/2026: bloqueio no 11º erro, login pelo 4G com o computador bloqueado e nenhum aviso em 24 horas. Uma primeira tentativa pelo 4G falhou, por causa não identificada, e não se repetiu.
- [x] **10. Você:** pelo celular, convidar uma pessoa pelo WhatsApp e ver o nome dela em Pessoas. De preferência, com o site dormindo quando ela abrir o link. Gerar um link de nova senha para ela. Executar a recuperação do administrador uma vez, para não descobrir um problema no dia em que precisar. Feito em 24/12/2026, com uma segunda conta sua, que depois foi removida do grupo.
- [x] **11. Você:** validar a etapa. Validada em 24/12/2026. Com a branch na `main`, o Render deve voltar a apontar para ela.

## Fora desta etapa

- **Trocar a própria senha** estando conectado. Um link de nova senha resolve até existirem perfis, na etapa 7.
- **Trazer de volta quem saiu.** Nada se perde, porque a conta só fica desativada. Se acontecer, criamos o caminho.
- **Voltar para a página que a pessoa queria** depois do login. Entra com os links de enquete, na etapa 3.
- **Perfis, foto, prévia por página, ping e cópia mensal das fotos**, cada um na sua etapa.
