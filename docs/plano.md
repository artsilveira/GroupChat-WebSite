# Plano de implementação

Status: aprovado · 23/12/2026

Como a primeira versão descrita em [concepcao.md](concepcao.md) será construída, na stack de [arquitetura.md](arquitetura.md). Cada etapa entrega algo que funciona e que você valida antes da próxima.

## Como cada etapa acontece

1. Eu detalho a etapa, e você aprova o detalhamento.
2. Implemento com testes, em uma branch própria.
3. Reviso o código para simplificar o que ficou complicado.
4. Você usa no celular e valida. Só então a branch entra na principal.
5. Eu explico o que foi feito e sugiro até três fundamentos para virar nota de estudo no seu vault.

Cada conteúdo já nasce completo na sua etapa: quem pode apagar, o envio ao WhatsApp e o aviso em "Com você", quando existir.

Aprovar este plano não autoriza implementar as etapas futuras. Só a etapa atual é detalhada. As seguintes podem mudar com o que aprendermos.

## Etapas

| # | Etapa | Você valida quando |
|---|---|---|
| 1 | **Base no ar** | Entra pelo celular em um endereço do Render, e continua conectado depois de um reinício |
| 2 | **Membros, convites e backup** | Convida alguém pelo WhatsApp, a pessoa cria a senha e aparece em Pessoas, e um backup é restaurado com sucesso |
| 3 | **Enquetes** | Envia uma enquete ao WhatsApp, e alguém abre o link e vota |
| 4 | **Frases e História** | Guarda uma frase, pergunta "Quem disse isso?" e vê o resultado na História |
| 5 | **Piloto com 2 ou 3 amigos** | Eles usam por alguns dias, e sabemos o que atrapalhou |
| 6 | **Publicações** | Publica uma foto, e os outros comentam e reagem |
| 7 | **Perfis** | Vê o próprio perfil com capa, títulos, depoimentos e frases |
| 8 | **Estante** | Marca um jogo, é cobrado, abandona e vê o cemitério |
| 9 | **Entrada do grupo** | Os nove membros entram |

### 1. Base no ar

Projeto criado, login, uma página com a identidade visual e a publicação no Render e no Neon. É aqui que medimos o tempo real de inicialização. Acima de 90 segundos, investigamos e otimizamos a inicialização. Trocar de tecnologia exige diagnóstico e a sua aprovação explícita. Detalhamento em [planos/etapa-1.md](planos/etapa-1.md).

### 2. Membros, convites e backup

- Convite individual e novo link para quem esqueceu a senha.
- Limite de tentativas de login.
- Página Pessoas e a navegação do site.
- Saída de um membro: o conteúdo dele fica.
- Avisar quem entra de duas coisas, antes de existir voto ou conteúdo: quem administra o banco tecnicamente poderia ver votos secretos, e o que é apagado continua nos backups por até 30 dias, ou mais nas cópias mensais.
- Uma forma de o próprio administrador recuperar o acesso, já que ninguém gera o link dele.
- Backup diário criptografado, com uma restauração testada em um banco vazio.

O backup vem aqui porque a etapa 3 já guarda enquetes e votos de verdade. **A etapa 3 não começa sem uma restauração que tenha funcionado.**

### 3. Enquetes

- Enquete comum e "Quem do grupo?", com voto secreto e mínimo de três votos.
- Encerramento manual ou em sete dias.
- Envio ao WhatsApp, com a prévia mostrando só a pergunta. Quem não está conectado entra e volta para a mesma enquete.
- Início com "Aberto agora" e "Novidades".

Detalhamento em [planos/etapa-3.md](planos/etapa-3.md).

### 4. Frases e História

- Guardar uma frase com autor, contexto e data aproximada.
- "Quem disse isso?", sem nada que revele a autoria antes da hora, nem a frase na prévia do WhatsApp.
- Reações nas frases.
- História em linha do tempo, com as votações, as frases e as enquetes comuns guardadas. Filtros só quando houver itens suficientes.
- Aviso a quem disse, em "Com você".
- As regras de apagar frases e enquetes.

Você valida as etapas 3 e 4 juntas, em uma publicação só. Os testes e as revisões continuam separados em cada uma. Detalhamento em [planos/etapa-4.md](planos/etapa-4.md).

### 5. Piloto com 2 ou 3 amigos

- Ping nos horários de uso.
- Ajustes do que atrapalhar.

O piloto vem no meio de propósito. As enquetes e as frases já mostram se o grupo quer usar o site, antes de construirmos a parte mais longa. São pelo menos três pessoas contando você, porque "Quem disse isso?" precisa de três opções.

### 6. Publicações

- Texto, foto e link, com comentários e reações.
- Fotos reduzidas no celular, privadas e guardadas no Neon.
- Cópia mensal das fotos no seu computador, testada antes de qualquer foto real, porque o Neon não as recupera.
- Guardar na História, com a data em que aconteceu.
- "Anteriores" no Início.

### 7. Perfis

- Foto, imagem de capa e cor.
- Títulos criados a partir de "Quem do grupo?".
- Depoimentos.
- "Tirar do perfil", "Apagar de vez" e "Fora do perfil".

### 8. Estante

- Jogos com fim, jogos online, séries e filmes, cada um com as suas regras.
- Página do item com os registros e a conversa.
- Cobrança, cemitério e contagens no perfil.
- "Agora" no Início e no perfil.

É a maior etapa e deve ser dividida em duas quando chegar a hora.

### 9. Entrada do grupo

- "Da História" e o Início em semana parada.
- Exportação dos dados.
- Revisão de segurança e revisão visual.
- Conteúdo inicial, sem meta de quantidade.

## Decisões suas ao longo do caminho

| Decisão | Até quando |
|---|---|
| Nome do produto e endereço | Antes de criar o serviço no Render, na tarefa 5 da etapa 1. O nome do serviço define o endereço |
| Palavras das reações | Etapa 4 |
| Estante digitada ou vinda de um catálogo | Etapa 8. Recomendo digitada, como já está na experiência |
| Mascote | Quando você quiser |

## Decisões técnicas gerais

- **SQL escrito por nós, sem Hibernate.** Você já trabalha assim no Ecommerce, a inicialização fica mais leve e nada acontece escondido no banco.
- **Pacotes por assunto** (`member`, `poll`, `quote`), e não por camada. Tudo de enquete fica junto.
- **Código em inglês. Textos, comentários e commits em português**, como no Ecommerce.
- **Regras testadas com um PostgreSQL de verdade**, dentro do Docker. As regras de voto secreto e de autoria são as que mais precisam disso.
