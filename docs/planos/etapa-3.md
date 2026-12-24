# Etapa 3: Enquetes

Status: aprovado · 24/12/2026

**Objetivo:** criar uma enquete, enviar ao grupo do WhatsApp, e alguém abrir o link, votar e ver o resultado.

**Arquitetura:** os dois tipos de enquete usam as mesmas tabelas e as mesmas rotas. O que muda é o que cada pessoa pode ver, e isso é decidido em um lugar só, no servidor. A página de uma enquete sai do servidor já com a pergunta, para o WhatsApp montar a prévia.

**Stack:** a mesma, sem dependência nova no site. O teste da tela de login usa Vitest e jsdom, que ficam só no desenvolvimento.

**Referências:** [plano.md](../plano.md), [concepcao.md](../concepcao.md), [experiencia.md](../experiencia.md), [identidade.md](../identidade.md)

## Para você decidir na revisão

O que os documentos aprovados não diziam, e o que escolhi:

| Decisão | Escolha | Por quê |
|---|---|---|
| Quem aparece em "Quem do grupo?" | Todos do grupo, inclusive quem criou | Quem cria não escolhe alvos nem deixa alguém de fora. É também um toque a menos |
| Votar em si mesmo | Pode | O voto é secreto, e proibir exigiria explicar a recusa |
| Quem ficou sem votos em "Quem do grupo?" | Não aparece no resultado | Ninguém é exposto com um zero ao lado do nome |
| Empate | Os empatados aparecem juntos, sem desempate | O site não escolhe um vencedor pelo grupo |
| Opções da enquete comum | De 2 a 10, e cada pessoa vota em uma | Cabe em uma tela de celular. Voto múltiplo só se vocês sentirem falta |
| Tirar o voto | Não dá, só trocar | É a regra aprovada. Um botão a menos |
| Reabrir uma enquete | Não dá | Em voto secreto, fechar, abrir e fechar de novo revelaria quem votou no meio |
| O que o WhatsApp mostra | Só a pergunta, mesmo depois de encerrada | O resultado fica para quem entra no site |
| Botão **+** | Abre direto a tela de enquete | Um menu com uma opção só não ajuda. Ele aparece na etapa 4, com as frases |

## Fica para depois

- "Quem disse isso?" e guardar na História: etapa 4.
- "Anteriores", com as enquetes encerradas há mais de 7 dias: etapa 6. Até lá, elas continuam abrindo pelo link.
- Títulos: etapa 7.

## Regras que valem para todas as tarefas

As das etapas 1 e 2 continuam. Além delas:

- **O segredo é garantido no servidor.** Em "Quem do grupo?", a resposta nunca traz quem votou em quem. Os totais só saem depois de encerrada e com três votos ou mais.
- **Nada mostra nem envia quem falta votar.**
- **Nenhuma tarefa agendada.** Uma enquete está aberta enquanto `closes_at` não chegou. Encerrar é trazer essa data para agora.
- **A tela não se atualiza sozinha.** Ela busca os votos ao abrir e depois de cada ação. Consultar de tempos em tempos impediria o Neon de dormir.

## Como funciona

**Criar.** Davi toca em **+**, escolhe "Comum" ou "Quem do grupo?" e escreve a pergunta. Na comum, escreve também as opções. Depois vê a enquete pronta, com "Enviar".

**Votar.** Bia toca no link do WhatsApp. Se não estiver conectada, entra e volta para a mesma enquete. Ela toca em uma opção, e o voto já vale. Tocar em outra troca o voto. Se houver outra enquete aberta em que ela não votou, um link aparece abaixo.

**Encerrar.** Davi encerra quando quiser, ou ela fecha sozinha em sete dias. Quem abrir depois vê o resultado.

**Corrigir ou apagar.** Davi pode editar até o primeiro voto. Depois, só apagar. O administrador também pode apagar.

## O que cada um vê

| | Enquanto aberta | Encerrada |
|---|---|---|
| **Comum** | Votos e nomes em cada opção | O mesmo, com o resultado final |
| **Quem do grupo?**, 3 votos ou mais | Só quantos votaram | Os totais, sem nomes de quem votou |
| **Quem do grupo?**, menos de 3 votos | Só quantos votaram | "Encerrada sem votos suficientes" |

Cada pessoa sempre vê o próprio voto.

**O que o segredo não cobre:** com poucos votos, dá para deduzir parte deles. Se todos votarem na mesma pessoa, o total mostra em quem cada um votou. E, como o aviso do convite já diz, quem administra o banco conseguiria ver.

## Situações fáceis de esquecer

| Situação | O que deve acontecer | Tarefa |
|---|---|---|
| Alguém toca duas vezes na opção, com a internet lenta | Conta um voto só | 1 |
| Alguém vota no instante em que a enquete é encerrada | Ou o voto entra antes, ou é recusado. O resultado nunca muda depois de visto | 1 |
| Davi salva uma edição no instante em que chega o primeiro voto | Um dos dois é recusado. Nenhum voto vai para uma opção que mudou | 1 |
| Um membro sai do grupo com a enquete aberta | O nome, o voto e as enquetes dele continuam | 1 |
| A pergunta tem aspas, `<` ou emoji | Aparece igual na página e na prévia, sem virar código | 2 |
| O prazo acaba com a página aberta | Ao votar, a pessoa vê "A enquete já encerrou" e o resultado | 3 |
| A enquete do link foi apagada | "Isto não está mais aqui." | 3 |

## Arquivos

```
backend/src/main/java/br/com/papagaio/
  poll/PollKind.java            COMMON ou WHO_DESERVES
  poll/PollController.java      rotas
  poll/PollService.java         regras e transações
  poll/PollRepository.java      SQL
  poll/PollView.java            o que uma pessoa pode ver de uma enquete
  (muda: web/PageController)
backend/src/main/resources/application.properties   endereço oficial do site
backend/src/main/resources/db/migration/V4__polls.sql
backend/src/test/java/br/com/papagaio/
  PollTest.java, PollSecrecyTest.java
  (muda: PagesTest)
frontend/src/
  Poll.tsx                      a enquete, igual no Início e na página dela
  PollPage.tsx, PollForm.tsx
  LoginPage.test.tsx            senha errada não sai da tela de login
  ShareLink.tsx                 "Enviar" e "Copiar link", extraído de NewLink.tsx
  (mudam: App, Layout, HomePage, LoginPage, NewLink, api e o package.json)
```

---

### Tarefa 1: Regras e rotas

**Entrega para as próximas:**

```sql
create table polls (
    -- Aleatório, porque a pergunta aparece na prévia sem login.
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references groups (id),
    author_id uuid not null references members (id),
    kind text not null check (kind in ('COMMON', 'WHO_DESERVES')),
    question text not null,
    created_at timestamptz not null default now(),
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
```

| Rota | Resposta |
|---|---|
| `GET /api/polls` | 200 com as abertas e as encerradas nos últimos 7 dias, da mais nova para a mais antiga |
| `GET /api/polls/{id}` | 200, ou 404 |
| `POST /api/polls`, formulário com `kind`, `question` e `option` repetido | 200 com `{"id": "..."}`; 400 se quebrar uma regra |
| `POST /api/polls/{id}/edit`, com `question` e `option` | 204; 403 se não for quem criou; 409 se já houver voto ou estiver encerrada |
| `POST /api/polls/{id}/vote`, com `option` | 204; 400 se a opção não for dessa enquete; 409 se estiver encerrada |
| `POST /api/polls/{id}/close` | 204, inclusive se já estava encerrada; 403 se não for quem criou |
| `DELETE /api/polls/{id}` | 204; 403 se não for quem criou nem o administrador |

Uma enquete, na lista ou sozinha, tem sempre este formato:

```json
{
  "id": "...", "kind": "COMMON", "question": "Qual filme na sexta?", "author": "Davi", "mine": false,
  "open": true, "closesAt": "2026-12-31T18:00:00Z", "votes": 2, "myOption": "...",
  "options": [{"id": "...", "label": "Duna", "votes": 1, "voters": ["Caio"]}]
}
```

Dentro de `options`, `votes` e `voters` são `null` quando a pessoa ainda não pode ver, ou nunca vai poder. `PollView` é o único lugar que decide isso.

**Limites:** pergunta com até 140 caracteres, opção com até 80. Espaços nas pontas são tirados e opções vazias são ignoradas. Opções iguais, sem contar maiúsculas, dão 400.

- [x] **1. Escrever `PollTest`:**

| Teste | Confere |
|---|---|
| `everyRouteRequiresLogin` | cada rota de `/api/polls` dá 401 sem login |
| `commonPollShowsVotesAndNames` | dois votos em opções diferentes aparecem com o nome de quem votou, com a enquete aberta e encerrada |
| `optionsKeepTheOrderTheyWereWritten` | as opções voltam na ordem do formulário |
| `whoDeservesListsEveryoneInTheGroup` | todos os membros ativos em ordem alfabética, inclusive quem criou, e ninguém que já saiu. `option` enviado é ignorado |
| `invalidPollsAreRefused` | 400 para pergunta vazia ou com 141 caracteres, uma opção só, onze opções, opção com 81 caracteres, `Duna` e `duna` juntas, e tipo desconhecido |
| `votingAgainChangesTheVote` | dois votos da mesma pessoa contam um, na última opção |
| `simultaneousVotesCountOnce` | vinte votos ao mesmo tempo da mesma pessoa dão 204 e contam um |
| `optionFromAnotherPollIsRefused` | 400, e nenhum voto é gravado |
| `pollClosesAfterSevenDays` | com `closes_at` no passado, `open` é falso e votar dá 409 |
| `onlyTheAuthorCloses` | 403 para outro membro e para o administrador; 204 para quem criou, duas vezes seguidas |
| `closingTwiceKeepsTheFirstDate` | encerrar de novo não muda `closesAt` |
| `noVoteEntersAfterClosing` | votos chegam enquanto a enquete é encerrada, e o resultado lido logo depois do 204 não muda mais |
| `editingWorksUntilTheFirstVote` | antes do voto, pergunta e opções mudam; depois, 409 e nada muda. 403 para outro membro |
| `editNeverLosesAVote` | edição e primeiro voto ao mesmo tempo, várias vezes: nunca os dois dão certo |
| `authorAndAdministratorDelete` | 403 para outro membro; depois de apagar, 404 e nenhuma linha em `poll_options` e `votes` |
| `listShowsOpenAndRecentPolls` | uma aberta, uma encerrada há 6 dias e nenhuma encerrada há 8 |
| `oldClosedPollOpensOnlyByTheLink` | encerrada há 8 dias, ela não aparece em `GET /api/polls`, mas `GET /api/polls/{id}` dá 200 com `open` falso e o resultado: votos e nomes na comum, só os totais em "Quem do grupo?" com três votos |
| `whoLeavesStaysInThePoll` | o nome, o voto e as enquetes de quem saiu continuam |

- [x] **2. Escrever `PollSecrecyTest`**, que lê o texto inteiro da resposta, e não só os campos esperados:

| Teste | Confere |
|---|---|
| `openPollRevealsOnlyHowManyVoted` | em `GET /api/polls` e em `GET /api/polls/{id}`, para outro membro, para quem criou e para o administrador: `votes` é o total, e cada opção tem `votes` e `voters` nulos |
| `closedPollRevealsOnlyTotals` | com três votos, os totais aparecem e `voters` continua nulo |
| `fewerThanThreeVotesRevealNothing` | com dois votos, as opções continuam com `votes` nulo depois de encerrada |
| `eachPersonSeesOnlyTheirOwnVote` | `myOption` é o voto de quem pediu, e quem não votou recebe `null` |

- [x] **3. Rodar** `./mvnw test`. Esperado: os testes novos falham.
- [x] **4. Implementar.** Votar, editar e encerrar começam com `select ... from polls where id = :id for update`, na mesma transação. Assim uma ação espera a outra terminar, e a segunda já vê o que mudou. O prazo é comparado com `clock_timestamp()`, e não com `now()`, que fica parado no início da transação. O voto usa `insert ... on conflict (poll_id, member_id) do update`.
- [x] **5. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `Regras e rotas das enquetes`.

### Tarefa 2: Prévia no WhatsApp

**Usa:** `PollRepository.findQuestion(UUID id): Optional<String>`, da tarefa 1.

**Entrega para as próximas:** as páginas `/enquetes/nova`, `/enquetes/{id}` e `/enquetes/{id}/editar`.

O WhatsApp lê o HTML sem login e sem executar JavaScript. Ele [exige](https://developers.facebook.com/documentation/business-messaging/whatsapp/link-previews/) `og:title`, `og:description` e `og:url` preenchidos. A imagem fica de fora, porque ainda não existe uma marca.

- [x] **1. Escrever em `PagesTest`:**

| Teste | Confere |
|---|---|
| `pollPageHasTheQuestionInThePreview` | sem login, `og:title` é a pergunta, `og:description` é "Enquete no Papagaio" e `og:url` é o endereço oficial seguido de `/enquetes/{id}` |
| `previewIgnoresTheAddressInTheRequest` | com `Host`, `X-Forwarded-Host`, `X-Forwarded-Proto` e `Forwarded` inventados, `og:url` continua no endereço oficial, e o endereço inventado não aparece no HTML |
| `previewShowsNothingElse` | o HTML não contém as opções, os nomes dos membros nem o de quem criou |
| `questionNeverBecomesCode` | uma pergunta com `"><script>alert(1)</script>` e `&` sai escapada |
| `unknownPollOpensTheCommonPage` | enquete apagada, código inventado e código cortado abrem a página sem prévia, com 200 |

As três páginas novas entram também em `sitePagesOpenWithoutLogin`.

- [x] **2. Rodar e ver falhar.** Depois, implementar em `PageController`: as marcas entram logo antes de `</head>`, com `HtmlUtils.htmlEscape`. `og:url` junta `papagaio.public-url` com o código da enquete, e nunca usa o endereço que veio no pedido, porque quem visita pode inventá-lo. A propriedade fica em `application.properties`, com o endereço oficial, então o Render não ganha uma variável nova. Nos testes ela tem outro valor, para provar que é dela que o endereço sai. A seção "Publicar" do `README.md` passa a dizer que trocar de endereço é editar os dois lugares.
- [x] **3. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `Prévia das enquetes no WhatsApp`.

### Tarefa 3: Telas

**Usa:** todas as rotas anteriores.

- [x] **1. Voltar para onde a pessoa estava.** Em `api.ts`, um 401 tem dois significados:
  - **Em `/api/login`, é usuário ou senha errados.** A resposta volta para `LoginPage`, que mostra o aviso. Nada é guardado e ninguém é redirecionado.
  - **Em qualquer outra rota, a pessoa não está conectada ou a sessão venceu.** O endereço atual vai para `sessionStorage`, e `/entrar` abre.

  `LoginPage` só lê e apaga esse endereço depois do 204, para um erro de senha não perder o caminho de volta. Ele fica no navegador, e não no endereço da página, para ninguém montar um link do Papagaio que leve a outro site.

  Antes de implementar, instalar Vitest e jsdom em `devDependencies`, criar `npm test` e escrever `LoginPage.test.tsx`:

| Teste | Confere |
|---|---|
| `wrongPasswordStaysOnTheLoginPage` | com um endereço de enquete guardado, `/api/login` responde 401: a tela continua em `/entrar`, mostra "Usuário ou senha incorretos.", fez um pedido de login só, e o endereço continua guardado. Na tentativa seguinte, o 204 abre a enquete |

- [x] **2. `ShareLink`**, extraído de `NewLink`: "Enviar" e "Copiar link". O texto do convite continua em `NewLink`.
- [x] **3. `Poll`**, usado no Início e na página:
  - Quem perguntou, a pergunta, as opções e uma linha com "3 votos, fecha em 4 dias".
  - Cada opção é um botão da largura da tela. A escolhida fica marcada em amarelo e com "Seu voto", para não depender só da cor.
  - Na comum, cada opção mostra os votos e os nomes. Em "Quem do grupo?" aberta, a linha final é "Voto secreto. 3 votos, fecha em 4 dias".
  - Encerrada: as opções viram linhas com o total, da mais votada para a menos votada. Em "Quem do grupo?", só quem recebeu votos.
  - Voto recusado porque encerrou: "A enquete já encerrou.", e o resultado aparece no lugar.
- [x] **4. `PollPage`**, em `/enquetes/{id}`:
  - Abaixo da enquete, "Enviar" e "Copiar link" para qualquer pessoa. Depois de encerrada, o botão de quem criou é "Enviar resultado".
  - Depois do voto, se houver outra aberta sem o voto da pessoa: "Também está aberta:" e a pergunta, como link.
  - Em "Opções", para quem criou: "Editar", enquanto não houver votos, "Encerrar agora" e "Apagar". Para o administrador, nas enquetes dos outros, só "Apagar".
  - Encerrar pede confirmação: "Encerrar agora? Ninguém mais vota, e não dá para reabrir." Em "Quem do grupo?" com menos de três votos, acrescenta: "Com menos de três votos, o resultado não aparece."
  - Apagar pede confirmação: "Apagar esta enquete? Ela some do site com todos os votos."
  - Enquete que não existe: "Isto não está mais aqui."
- [x] **5. `PollForm`**, em `/enquetes/nova` e `/enquetes/{id}/editar`:
  - A escolha entre "Comum", com "Todos veem quem votou em quê", e "Quem do grupo?", com "Voto secreto entre as pessoas do grupo". Ao editar, o tipo não muda.
  - O campo "Pergunta". Na comum, começa com duas opções, e "Mais uma opção" acrescenta até dez. As vazias são ignoradas.
  - Erros junto do campo e específicos, como na criação de senha: "Escreva pelo menos duas opções.", "Essa opção está repetida.", "Pergunta longa demais. O máximo é 140 caracteres, e essa tem 152."
  - Edição recusada: "Alguém já votou, então não dá mais para editar."
- [x] **6. `HomePage`:**
  - **Aberto agora:** a primeira enquete em que a pessoa ainda não votou aparece inteira, e dá para votar ali. As outras são uma linha, com a pergunta e o voto da pessoa, se houver. Se ela já votou em todas, todas são linhas.
  - A enquete em destaque continua no lugar depois do voto, para a tela não mudar debaixo do dedo.
  - **Novidades:** as encerradas nos últimos 7 dias, uma por linha, com o resultado curto: "Duna, 4 votos", "Caio e Bia, 3 votos cada" ou "Encerrada sem votos suficientes".
  - Bloco vazio não aparece, e não há aviso de que está vazio.
- [x] **7. `Layout`:** o **+** entra no meio da barra, com o nome "Criar" para leitores de tela.
- [x] **8. Conferir** no navegador, em 390 px, claro, escuro e só com teclado: criar os dois tipos, votar, trocar o voto, editar, encerrar, apagar, abrir um link sem estar conectado, prazo vencido com a página aberta, pergunta de 140 caracteres sem espaços e as mensagens de erro. No painel de rede, as respostas de uma "Quem do grupo?" aberta não trazem votos nem nomes.
- [x] **9. Rodar** `npm test` e `npm run build`. Esperado: passam. Commit: `Telas das enquetes`.

### Tarefa 4: Publicar e validar

- [x] **1. Revisar** o código para simplificar e conferir a segurança das mudanças.
- [x] **2. Medir** a imagem final com 512 MB e 0,1 CPU. Abaixo de 90 segundos para abrir, como nas outras etapas. Medido: abre em 32 segundos e usa até 123 MB.
- [x] **3. Ensaiar a volta:** a versão da `main` precisa abrir normalmente no banco com a V4.
- [x] **4. Com o seu ok,** enviar a branch `etapa-3-enquetes`.
- [x] **5. Você:** apontar o Render para ela e publicar com **Manual Deploy**.
- [ ] **6. Você:** criar uma enquete no celular e enviar ao WhatsApp. Conferir se a prévia mostra só a pergunta, e abrir o link em um aparelho sem login.
- [ ] **7. Você:** validar a etapa. Só então a branch entra na `main`, e o Render volta a apontar para ela.

Os passos 6 e 7 serão feitos junto com a [etapa 4](etapa-4.md), em uma publicação só.
