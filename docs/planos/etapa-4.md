# Etapa 4: Frases e História

Status: aprovado · 24/12/2026

**Objetivo:** guardar uma frase, perguntar "Quem disse isso?" e ver o resultado na História.

**Arquitetura:** a frase tem tabela própria. "Quem disse isso?" é uma enquete ligada a uma frase, com as mesmas regras de voto e de prazo da etapa 3. Enquanto a enquete está aberta, a frase não existe para o resto do site. A História não é uma tabela: é uma consulta que junta frases e enquetes pela data.

**Stack:** a mesma, sem dependência nova.

**Referências:** [plano.md](../plano.md), [concepcao.md](../concepcao.md), [experiencia.md](../experiencia.md), [identidade.md](../identidade.md), [etapa-3.md](etapa-3.md)

## Decisões

O que os documentos aprovados não diziam, e o que ficou decidido. A 5 mudou uma regra que já existia.

| # | Decisão | Escolha | Por quê |
|---|---|---|---|
| 1 | Quais são as reações | Emojis, os mesmos do Facebook. 👍 Curtir, ❤️ Amei, 🥰 Força, 😂 Haha, 😮 Uau, 😢 Triste e 😡 Grr | Todo mundo já conhece. O desenho é o do próprio celular, porque as imagens do Facebook são deles |
| 2 | Quantas reações por pessoa | Uma por frase. Tocar em outra troca, tocar na mesma tira | Entre nove pessoas, uma só já diz tudo. Diferente do voto, dá para tirar, porque não decide nada |
| 3 | Quem vê as reações | Todos, com os nomes. Quem disse a frase também pode reagir | Saber quem riu é a graça, e um 😡 vindo do próprio autor também |
| 4 | Contexto e data em "Quem disse isso?" | Escondidos até a revelação | "No aniversário do Caio" entregaria a resposta sem ninguém perceber |
| 5 | Editar uma frase | Não dá, nem em "Quem disse isso?" antes do primeiro voto. Para corrigir, apagar e criar de novo | São palavras de outra pessoa, e não devem mudar depois que alguém leu ou reagiu. Editar a pergunta aberta também obrigaria o site a devolver a resposta para uma tela. **O custo:** um link já enviado passa a dizer "Isto não está mais aqui." |
| 6 | Frase de si mesmo | Pode guardar e pode perguntar | Se fosse proibido, todos saberiam que a resposta nunca é quem perguntou |
| 7 | Quando uma frase some de "Com você" | Quando a pessoa abre a frase | Se sumisse só por aparecer no Início, alguém poderia nunca saber que foi citado |
| 8 | Como informar a data | "Hoje", "Outro dia" ou "Só sei o ano" | Um campo só de mês e ano ajudaria pouco e seria mais uma escolha na tela |
| 9 | O que o WhatsApp mostra de uma frase guardada | "Uma frase no Papagaio", sem a frase nem o nome | Quem tem o link vê a prévia sem entrar. É igual para qualquer endereço de frase, então também não confirma se ela existe |
| 10 | Guardar na História uma enquete comum sem nenhum voto | Não dá | Não houve resultado para lembrar |

As dez foram aprovadas em 24/12/2026. A 5 também foi ajustada em `concepcao.md`.

## O que já estava aprovado

Para conferir, sem precisar decidir de novo:

- Só valem frases de quem está no grupo. **No piloto, isso quer dizer só de quem já tem conta.**
- "Quem disse isso?" tem três pessoas, uma delas certa. Quem cria escolhe as outras duas.
- A votação encerra quando quem criou quiser, ou em sete dias. Não há mínimo de votos.
- Quem criou e quem disse podem votar para disfarçar. Na revelação, esses votos aparecem à parte e não contam como acerto nem erro.
- Quem disse pode apagar a frase sem negociar com ninguém.

## Fica para depois

- Publicações na História e "Anteriores": etapa 6.
- Frases no perfil, "Tirar do perfil" e títulos: etapa 7.
- "Da História" no Início e a ordem de semana parada: etapa 9.
- Filtros e atalhos por ano: quando a História tiver itens que justifiquem.

## Reações

- Só em frases. Enquete se responde com voto, e publicação chega na etapa 6.
- Só depois de revelada: uma reação de quem disse, com a pergunta aberta, seria uma pista.
- Os sete emojis ficam em uma linha, sempre à vista, e a reação da pessoa fica marcada em amarelo. Abaixo, uma linha por emoji usado, com os nomes: "😂 Ana, Bia e Edu".
- Leitores de tela ouvem o nome de cada um: "Haha", "Uau".
- Ninguém é avisado de uma reação, e nada mostra quem não reagiu.
- O banco guarda o nome da reação, e não o emoji. O desenho é escolha da tela.

## Revelação

Uma frase está revelada quando foi guardada com o autor, ou quando a pergunta dela encerrou. Nada roda na hora do encerramento: cada consulta compara o prazo com a hora atual, como na etapa 3.

| | Pergunta aberta | Depois de revelada |
|---|---|---|
| **A frase** | Aparece na enquete | Aparece na página dela, no Início e na História |
| **Quem disse, contexto e data** | Não saem do servidor para ninguém, nem para quem criou | Aparecem |
| **Votos** | Só quantos. A tela avisa: "Os votos aparecem no fim." | Em quem cada um votou e "2 de 3 acertaram" |
| **"Com você" de quem disse** | Nada | "Davi guardou uma frase sua" |
| **Reagir** | Não | Sim |
| **Quem apaga** | Quem criou e o administrador | Quem disse, quem guardou e o administrador |
| **Se quem disse tentar algo antes da hora** | Recebe a mesma resposta que qualquer outra pessoa | Pode apagar |

Como fica uma pergunta revelada, com cinco votos:

```
"Eu não tô atrasado, vocês é que chegaram cedo"
Caio, em algum momento de 2024
Esperando no portão, com o jogo já começado.

2 de 3 acertaram
  Caio    Ana e Flávia     a resposta
  Edu     Bia
  Bia     ninguém
Davi perguntou e votou em Edu. Caio, que disse, votou em Bia.

👍  ❤️  🥰  😂  😮  😢  😡
😂 Ana, Bia e Edu
😡 Caio
```

**Sem nenhum voto que conte,** a linha de acertos não aparece. A frase entra na História do mesmo jeito.

**O que o segredo não cobre:** a própria frase pode entregar quem disse, e alguém pode contar no WhatsApp. Quem administra o banco conseguiria ver a resposta, como o aviso do convite já diz sobre os votos.

## História

| O que | Como entra | Data que organiza | Como sai |
|---|---|---|---|
| Frase guardada com o autor | Na hora | Quando foi dita | Apagando a frase |
| "Quem disse isso?" | Ao encerrar, como frase | Quando foi dita. Sem data informada, o dia em que a pergunta foi criada | Apagando a frase |
| "Quem do grupo?" com 3 votos ou mais | Ao encerrar | O dia em que encerrou | Apagando a enquete |
| "Quem do grupo?" com menos de 3 votos | Não entra | | |
| Enquete comum encerrada, com algum voto | Se alguém tocar em "Guardar na História" | O dia em que encerrou | Quem guardou ou quem criou desfaz. A enquete continua no site |

- Da mais recente para a mais antiga, agrupada por ano. As que só têm o ano ficam depois das outras do mesmo ano.
- **Guardar e acontecer são datas diferentes.** Uma frase de 2024 guardada hoje aparece em Novidades, "Ana guardou uma frase de 2024", e fica em 2024 na História.
- As "Quem do grupo?" que já existem entram sozinhas quando a etapa for publicada.
- O dia é sempre o de São Paulo. O servidor roda em outro fuso, e uma frase das 22h cairia no dia seguinte.

## Início

| Bloco | O que entra |
|---|---|
| **Com você** | Frases suas, já reveladas, que outra pessoa guardou e você ainda não abriu |
| **Aberto agora** | Como na etapa 3, agora com "Quem disse isso?" |
| **Novidades** | Dos últimos 7 dias: frases guardadas, perguntas reveladas, enquetes encerradas e enquetes antigas guardadas na História |

Um item nunca aparece em dois blocos. Uma frase em "Com você" só vai para Novidades depois de aberta.

## Regras que valem para todas as tarefas

As das etapas anteriores continuam. Além delas:

- **Um lugar só lê frases, e só lê as reveladas.** `QuoteRepository` tem um `select` base com essa condição. Página da frase, Início e História passam por ele. A única exceção é a enquete aberta, que lê o texto da frase e mais nada.
- **A enquete nunca traz a resposta.** Em "Quem disse isso?", `PollView` nunca mostra votos nem nomes, nem depois de encerrada. Encerrada, traz só o código da frase, e o resultado vem dela.
- **Um tipo novo de enquete não pode herdar as regras da comum.** Hoje, `PollView` trataria qualquer tipo novo como comum e mostraria os votos. A escolha passa a ser um `switch` sem `default`, que não compila se faltar um tipo.
- **A frase não vai em `question`.** Ali fica o texto fixo "Quem disse isso?", que é o que a prévia do WhatsApp lê.
- **`V4__polls.sql` não muda,** porque já foi aplicada no site.

## Situações fáceis de esquecer

| Situação | O que deve acontecer | Tarefa |
|---|---|---|
| Alguém toca duas vezes na mesma reação, com a internet lenta | Conta uma vez. A tela envia o estado que quer, e não "inverta" | 1 |
| A frase é apagada enquanto alguém reage | "Isto não está mais aqui." | 1 |
| Quem disse abre o endereço da frase com a pergunta aberta | 404, como para todo mundo | 2 |
| Alguém vota no instante em que a pergunta encerra | Ou o voto entra antes, ou é recusado. A revelação nunca muda depois de vista | 2 |
| Quem perguntou também é quem disse | Um voto à parte, contado uma vez só | 2 |
| Uma das três pessoas sai do grupo com a pergunta aberta | Nada muda, e a revelação acontece | 2 |
| O grupo tem menos de três pessoas | "Perguntar ao grupo" explica que precisa de três | 4 |
| Duas pessoas guardam a mesma enquete ao mesmo tempo | Fica o nome da primeira, e as duas veem que está guardada | 3 |
| O link da pergunta é aberto depois da revelação | Vai para a página da frase, com o resultado | 4 |

## Arquivos

```
backend/src/main/java/br/com/papagaio/
  quote/QuoteController.java      rotas
  quote/ReactionKind.java         as sete reações
  quote/QuoteService.java         regras e transações
  quote/QuoteRepository.java      SQL
  quote/QuoteView.java            a frase revelada, com reações e resultado
  history/HistoryController.java  História e Início
  history/HistoryService.java     o que entra em cada bloco, e em que ordem
  (mudam: poll/*, web/PageController)
backend/src/main/resources/db/migration/V5__quotes.sql
backend/src/test/java/br/com/papagaio/
  QuoteTest.java, WhoSaidTest.java, HistoryTest.java
  (mudam: PollTest, PollSecrecyTest, PagesTest)
frontend/src/
  CreatePage.tsx                  o que abre no +
  QuoteForm.tsx, Quote.tsx, QuotePage.tsx, HistoryPage.tsx
  (mudam: App, Layout, HomePage, Poll, PollPage, PollForm)
```

---

### Tarefa 1: Frases e reações

**Entrega para as próximas:**

```sql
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
```

| Rota | Resposta |
|---|---|
| `POST /api/quotes`, com `text`, `saidBy` e, se houver, `context` e `day` ou `year` | 200 com `{"id": "..."}`; 400 se quebrar uma regra |
| `GET /api/quotes/{id}` | 200, ou 404 se não existe ou ainda não foi revelada |
| `POST /api/quotes/{id}/seen` | 204. Só muda algo quando é quem disse |
| `POST /api/quotes/{id}/reaction`, com `kind` | 204, trocando a anterior; 400 se não for uma das sete |
| `DELETE /api/quotes/{id}/reaction` | 204, inclusive se não havia reação |
| `DELETE /api/quotes/{id}` | 204; 403 se não for quem disse, quem guardou nem o administrador; 404 se não revelada |

**Limites:** frase com até 300 caracteres, com quebras de linha. Contexto com até 200. `saidBy` precisa estar no grupo. Datas futuras ou antes de 1900 dão 400. Sem data, vale hoje.

- [x] **1. Escrever `QuoteTest`:**

| Teste | Confere |
|---|---|
| `everyRouteRequiresLogin` | 401 em cada rota de `/api/quotes` |
| `keptQuoteShowsWhoSaidIt` | frase, quem disse, quem guardou, contexto e data, para qualquer membro |
| `invalidQuotesAreRefused` | 400 para frase vazia ou com 301 caracteres, contexto com 201, quem já saiu do grupo, data futura, ano 24, e dia e ano juntos |
| `withoutADateItIsToday` | o dia é o de São Paulo, inclusive depois das 21h |
| `eachPersonHasOneReaction` | outro emoji troca, o mesmo duas vezes conta um, e tirar duas vezes dá 204 |
| `simultaneousReactionsCountOnce` | vinte ao mesmo tempo, da mesma pessoa, contam uma |
| `unknownReactionIsRefused` | 400, e nada é gravado |
| `whoSaidWhoKeptAndAdministratorDelete` | 403 para outro membro. Depois de apagar, 404 e nenhuma reação no banco |
| `reactingToADeletedQuoteIsNotFound` | 404 |
| `whoLeavesStaysInTheQuote` | nome, reação e frases de quem saiu continuam |

- [x] **2. Rodar e ver falhar.** Depois, implementar. A reação usa `insert ... on conflict (quote_id, member_id) do update`.
- [x] **3. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `Frases e reações`.

### Tarefa 2: "Quem disse isso?"

**Muda:** `POST /api/quotes` aceita `other` duas vezes. Com ele, a frase vira pergunta, e a resposta traz o código **da enquete**. Uma enquete ganha dois campos: `quote`, com a frase, e `quoteId`, nulo até encerrar.

- [x] **1. Escrever `WhoSaidTest`**, que lê o texto inteiro das respostas, e não só os campos esperados:

| Teste | Confere |
|---|---|
| `threePeopleInAlphabeticalOrder` | as opções são quem disse e as outras duas, em ordem alfabética |
| `invalidQuestionsAreRefused` | 400 para uma pessoa só, três outras, pessoa repetida, a própria resposta como outra, e quem já saiu |
| `openQuestionLooksTheSameWhateverTheAnswer` | trocando a resposta certa direto no banco, o texto da enquete e do Início não muda, para quem criou, quem disse, outro membro e o administrador |
| `openQuestionHidesContextAndDate` | nenhum dos dois aparece em nenhuma resposta |
| `openQuestionIsNowhereElse` | não está em "Com você", em Novidades nem na História |
| `whoSaidItGetsTheSameAnswersAsAnyone` | com a pergunta aberta, tentar apagar, encerrar ou reagir dá o mesmo código e o mesmo texto que para outro membro |
| `closingReveals` | encerrando ou pelo prazo: quem disse, contexto, data, votos com nomes e acertos |
| `authorAndWhoSaidItVoteApart` | os dois contam no total com a pergunta aberta e ficam fora dos acertos |
| `whoAskedCanBeWhoSaidIt` | um voto à parte só |
| `withoutVotesThereIsNoResult` | a frase é revelada, sem acertos |
| `noVoteEntersAfterRevealing` | votos chegam durante o encerramento, e a revelação lida logo depois do 204 não muda |
| `questionCannotBeEdited` | 400, e nada muda |
| `deletingAnOpenQuestionDeletesTheQuote` | quem criou e o administrador apagam. Nada sobra em `quotes`, e quem disse não recebe aviso |
| `deletingTheQuoteDeletesTheQuestion` | depois de revelada, quem disse apaga, e nada sobra em `polls` e `votes` |

- [x] **2. Rodar e ver falhar.** Depois, implementar. Quem apaga uma frase com pergunta bloqueia primeiro a enquete e depois a frase, na mesma ordem em todo lugar, para dois pedidos não ficarem esperando um pelo outro.
- [x] **3. Rodar** `./mvnw test`. Esperado: todos passam, inclusive os da etapa 3. Commit: `Quem disse isso?`.

### Tarefa 3: História e Início

| Rota | Resposta |
|---|---|
| `GET /api/history` | 200 com os itens em ordem, cada um com a data e uma `quote` ou uma `poll` |
| `GET /api/home` | 200 com `withYou`, `open` e `news` |
| `POST /api/polls/{id}/keep` | 204, inclusive se já guardada; 400 se não for comum; 409 se aberta ou sem votos |
| `DELETE /api/polls/{id}/keep` | 204; 403 se não for quem guardou nem quem criou |

`GET /api/home` toma o lugar de `GET /api/polls`, que deixa de existir. Assim, um lugar só decide em que bloco cada item aparece.

- [x] **1. Escrever `HistoryTest`:**

| Teste | Confere |
|---|---|
| `eachKindEntersByItsRule` | cada linha da tabela "História" acima, inclusive as que não entram |
| `orderedByWhenItHappened` | frase antiga guardada hoje fica no ano dela, e as que só têm o ano ficam depois das outras do mesmo ano |
| `keepingACommonPoll` | outro membro guarda, e aparece quem guardou |
| `simultaneousKeepsHaveOneOwner` | duas pessoas ao mesmo tempo recebem 204, e fica um nome só |
| `whoKeptAndTheAuthorUndo` | 403 para outro membro e para o administrador. A enquete continua no site |
| `quoteWaitsInWithYouUntilOpened` | aparece para quem disse, some depois de `seen` e então vai para Novidades. Outra pessoa chamar `seen` não muda nada |
| `ownQuoteIsNotAnnounced` | guardar a própria frase não aparece em "Com você" |
| `nothingAppearsTwice` | com um item de cada tipo, nenhum está em dois blocos |
| `newsLastsSevenDays` | pela data em que foi guardada, revelada ou encerrada, e não pela data da frase |

- [x] **2. Rodar e ver falhar.** Depois, implementar, e passar para `/api/home` os testes da etapa 3 que liam `GET /api/polls`, sem afrouxar nenhum.
- [x] **3. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `História e Início`.

### Tarefa 4: Prévia e telas

- [x] **1. Prévia.** Em `PagesTest`: "Quem disse isso?" mostra só essa pergunta, aberta ou encerrada, sem a frase, os nomes nem o contexto. `/frases/{id}` mostra "Uma frase no Papagaio" e é igual para frase guardada, frase ainda escondida e código inventado. As páginas novas abrem sem login, como as outras.
- [x] **2. `CreatePage`**, em `/criar`, que o **+** passa a abrir: "Frase" e "Enquete".
- [x] **3. `QuoteForm`**, em `/frases/nova`:
  - A frase, quem disse e a escolha entre "Guardar" e "Perguntar ao grupo".
  - "Perguntar ao grupo" mostra "Escolha outras duas pessoas". Antes de criar, uma linha confirma: "A resposta certa é Caio. Depois de criar, ninguém mais vê, nem você."
  - Contexto e data ficam recolhidos. Ao perguntar, avisam: "Só aparece depois da resposta."
  - Em `PollForm`, "Quem disse isso?" é a terceira opção de tipo e leva a esta tela.
- [x] **4. `Quote` e `QuotePage`**, em `/frases/{id}`: a frase com a letra das pessoas, quem disse, data, contexto, resultado, reações, quem guardou e "Enviar". Para quem pode, "Apagar de vez", com a confirmação "A frase some do site inteiro, com as reações." Se veio de uma pergunta, acrescenta "e a votação".
- [x] **5. `Poll` e `PollPage`:** a frase aparece abaixo de "Quem disse isso?", com o aviso sobre os votos. Encerrada, a página leva para a da frase. A enquete comum encerrada ganha "Guardar na História", que depois mostra quem guardou.
- [x] **6. `HistoryPage`**, em `/historia`: uma linha por item, agrupada por ano. "Quem do grupo?" mostra os mais votados com os totais.
- [x] **7. `HomePage` e `Layout`:** os três blocos, e a barra com Início, História, **+** e Pessoas.
- [x] **8. Conferir** no navegador, em 390 px, claro, escuro e só com teclado: os dois caminhos de criar, reagir, trocar e tirar, revelar, apagar, guardar e desfazer, frase de 300 caracteres sem espaços e as mensagens de erro. No painel de rede, uma pergunta aberta não traz a resposta.
- [x] **9. Rodar** `npm test`, `npm run build` e `./mvnw test`. Esperado: passam. Commit: `Telas das frases e da História`.

Os testes de tela continuam só no login, como combinado na etapa 3.

### Tarefa 5: Juntar com a etapa 3, publicar e validar

- [x] **1. Revisar** o código para simplificar, e a segurança das mudanças das etapas 3 e 4 juntas. **Feito:** nenhum achado crítico ou importante. Dois menores aceitos: apagar algo no mesmo instante em que outra pessoa carrega a página mostra um erro que recarregar resolve, e um caractere inválido enviado fora do formulário dá erro só a quem enviou.
- [x] **2. Testar as duas etapas juntas:** um banco com enquetes abertas, encerradas e com votos, criado pela versão da etapa 3 que está no ar, recebe a V5. As enquetes continuam iguais, e as "Quem do grupo?" entram na História. **Feito** com seis enquetes em estados diferentes, vistas por quatro pessoas.
- [x] **3. Medir** a imagem final com 512 MB e 0,1 CPU. Abaixo de 90 segundos para abrir. Na etapa 3 foram 32. **Medido:** 39 segundos e pico de 234 MB, com 40 frases e uso seguido.
- [x] **4. Ensaiar a volta para a etapa 2:** etapa 4, com frases, reações e votos, depois a versão da `main`, depois a etapa 4 de novo. A `main` abre e funciona no banco com a V5, e nada se perde. A volta é para a etapa 2: a versão da etapa 3 não conhece "Quem disse isso?" e daria erro. **Feito:** nada se perdeu, inclusive depois de a etapa 2 remover uma pessoa que tinha enquete, voto, frase e reação.
- [ ] **5. Apresentar os resultados e, com o seu ok,** enviar a branch `etapa-4-frases-historia`, que já contém a etapa 3.
- [ ] **6. Você:** apontar o Render para ela e publicar.
- [ ] **7. Você:** validar as etapas 3 e 4 no celular e no WhatsApp, com uma lista só. Só então a branch entra na `main`, e o Render volta a apontar para ela.

Se o teste das duas juntas mostrar um problema, ele é corrigido antes de qualquer uma ser considerada pronta. Se for da etapa 3 e grave, ela pode ser corrigida e publicada sozinha.
