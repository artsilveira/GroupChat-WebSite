# Etapa 1: Base no ar

Status: aprovado · 23/12/2026

**Objetivo:** entrar pelo celular, com usuário e senha, em uma versão mínima do Papagaio publicada no Render e no Neon grátis.

**Arquitetura:** um serviço Spring Boot entrega a API em `/api` e o site em React, no mesmo endereço. Membros e sessões ficam no PostgreSQL. Tudo vai em uma imagem Docker.

**Stack:** Java 25, Spring Boot 4.2.1, Spring Security, Spring Session JDBC, Flyway, PostgreSQL 18, React 19, React Router 8, TypeScript 7, Vite 8, Tailwind CSS 4.

**Referências:** [concepcao.md](../concepcao.md), [arquitetura.md](../arquitetura.md), [identidade.md](../identidade.md)

## Regras que valem para todas as tarefas

- Nenhum cartão, teste pago, crédito ou upgrade. Se uma tela pedir cartão, parar.
- Código em inglês. Textos da interface, comentários e commits em português.
- SQL com `JdbcClient`. Sem JPA e sem Hibernate.
- Pacotes por assunto, a partir de `br.com.papagaio`.
- Nenhuma senha ou chave no Git.
- Sessão de 90 dias, renovada com o uso. Cookie `HttpOnly`, `Secure` e `SameSite=Lax`.
- `/saude` não consulta o banco, e conexões ociosas fecham sozinhas, para o Neon dormir.
- Todas as respostas levam `X-Robots-Tag: noindex, nofollow`. Não usar `robots.txt`, para não arriscar a prévia do WhatsApp.
- Letras servidas pelo próprio site, sem Google Fonts.

## Como a primeira conta é criada

Os convites só chegam na etapa 2, então a sua conta nasce de duas variáveis de ambiente:

1. Você define `ADMIN_USERNAME` e `ADMIN_PASSWORD` no painel do Render, sem passar pelo código nem pelo Git.
2. Ao iniciar, se ainda não houver nenhum membro, o site cria essa conta como administradora e guarda só o hash da senha. O nome exibido é o usuário como você o escreveu.
3. Se já houver qualquer membro, as variáveis são ignoradas. Elas nunca criam uma segunda conta nem trocam uma senha.
4. Depois do primeiro login, você apaga `ADMIN_PASSWORD` do painel.

**Duas inicializações ao mesmo tempo** podem acontecer, por exemplo quando o Render liga a versão nova antes de desligar a antiga. A verificação e a criação ficam na mesma transação, com a tabela `members` bloqueada para escrita (`lock table members in share row exclusive mode`). A segunda espera, vê que já existe um membro e não faz nada.

**A senha nunca aparece em registros, exceções ou respostas de erro**, nem na criação da conta nem no login. A mensagem de recusa cita o nome da variável e a regra, nunca o valor.

Se você esquecer a senha antes da etapa 2, basta apagar a sua linha da tabela `members` no Neon e definir as variáveis de novo. Nessa fase não há mais nada a perder.

## Situações fáceis de esquecer

| Situação | O que deve acontecer | Tarefa |
|---|---|---|
| O teclado do celular escreve "Arthur " com maiúscula e espaço | O login funciona | 2 |
| O Neon derruba as conexões ao dormir | O próximo acesso funciona, sem erro | 2 |
| Uma atualização do Spring torna ilegível uma sessão antiga | A pessoa entra de novo, sem erro em todas as páginas | 2 |
| Uma senha com mais de 72 bytes, limite do BCrypt | Login recusado, sem erro interno | 2 |
| A sessão acaba com a página aberta | Volta para a tela de entrada, sem tela quebrada | 3 |
| O servidor está acordando | O botão mostra "Entrando…", não envia duas vezes e avisa se falhar | 3 |

## Arquivos

```
backend/
  pom.xml, mvnw
  src/main/java/br/com/papagaio/
    PapagaioApplication.java
    member/Member.java              dados de um membro
    member/MemberRepository.java    SQL de membros
    member/FirstAdmin.java          cria o primeiro administrador
    member/MeController.java        quem está conectado
    security/SecurityConfig.java    login, sessão, cookie e cabeçalhos
    web/PageController.java         entrega o site e /saude
  src/main/resources/
    application.properties
    db/migration/V1__members_and_sessions.sql
  src/test/java/br/com/papagaio/
    IntegrationTest.java            base: sobe o PostgreSQL de teste
    DatabaseTest.java, LoginTest.java, FirstAdminTest.java, PagesTest.java
frontend/
  src/main.tsx, App.tsx, api.ts, LoginPage.tsx, HomePage.tsx, styles.css
Dockerfile, docker-compose.yml, .gitignore, .dockerignore, .env.example, README.md
```

---

### Tarefa 1: Projeto e banco

**Entrega para as próximas:**

- Tabela `groups (id uuid, name text)`, com um grupo chamado `Papagaio`.
- Tabela `members (id uuid, group_id uuid, username text, display_name text, password_hash text, admin boolean, created_at timestamptz)`.
- Tabelas do Spring Session, iguais ao `schema-postgresql.sql` da biblioteca.
- Classe `IntegrationTest`: `@SpringBootTest`, `@AutoConfigureMockMvc` e `PostgreSQLContainer("postgres:18-alpine")` com `@ServiceConnection`.

- [x] **1. Iniciar o repositório** com `.gitignore` cobrindo `.env`, `target/`, `node_modules/` e `dist/`. Fazer o commit dos documentos atuais e criar a branch `etapa-1-base`.
- [x] **2. Criar o backend** com o Maven Wrapper e os starters `webmvc`, `security`, `jdbc`, `session-jdbc` e `flyway`, mais `flyway-database-postgresql` e `postgresql`. Para testes: `webmvc-test`, `security-test`, `spring-boot-testcontainers` e `testcontainers-postgresql`.
- [x] **3. Escrever os testes** em `DatabaseTest` e `PagesTest`:

```java
@Test void migrationCreatesTheGroup() {
    assertThat(jdbc.sql("select name from groups").query(String.class).single()).isEqualTo("Papagaio");
}

@Test void usernameIsUniqueIgnoringCase() {
    insertMember("ana");
    assertThatThrownBy(() -> insertMember("ANA")).isInstanceOf(DuplicateKeyException.class);
}

@Test void healthAnswersWithoutLogin() throws Exception {
    mvc.perform(get("/saude")).andExpect(status().isOk()).andExpect(content().string("ok"));
}
```

- [x] **4. Rodar** `./mvnw test` em `backend/`. Esperado: falha, porque ainda não há migração nem rota.
- [x] **5. Escrever a migração**, com índice único em `lower(username)`, e `PageController.health()`. Liberar `/saude` em `SecurityConfig`.
- [x] **6. Configurar** `application.properties`:

```properties
server.port=${PORT:8080}
server.forward-headers-strategy=framework
spring.datasource.hikari.maximum-pool-size=5
spring.datasource.hikari.minimum-idle=0
spring.datasource.hikari.idle-timeout=60000
spring.datasource.hikari.keepalive-time=0
spring.session.timeout=90d
spring.session.jdbc.initialize-schema=never
spring.session.jdbc.cleanup-cron=0 0 8 * * *
```

- [x] **7. Criar** o `docker-compose.yml` com o PostgreSQL local, e o `.env.example` com `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `ADMIN_USERNAME` e `ADMIN_PASSWORD`.
- [x] **8. Rodar** `./mvnw test`. Esperado: 3 testes passam. Commit: `Projeto inicial com banco e migração`.

### Tarefa 2: Login e sessão

**Entrega para as próximas:**

| Rota | Resposta |
|---|---|
| `GET /api/csrf` | 204 e cookie `XSRF-TOKEN` |
| `POST /api/login`, formulário com `username` e `password` | 204, ou 401 |
| `GET /api/me` | 200 com `{"displayName": "...", "admin": true}`, ou 401 |
| `POST /api/logout` | 204 |

Todo `POST` exige o cabeçalho `X-XSRF-TOKEN`.

**Assinaturas:**

- `record Member(UUID id, UUID groupId, String username, String displayName, String passwordHash, boolean admin)`
- `MemberRepository.findByUsername(String username): Optional<Member>`, sem diferenciar maiúsculas e ignorando espaços nas pontas
- `MemberRepository.findById(UUID id): Optional<Member>`
- `MemberRepository.isEmpty(): boolean`
- `MemberRepository.create(UUID groupId, String username, String displayName, String passwordHash, boolean admin): void`
- `FirstAdmin implements ApplicationRunner`, com o hash calculado antes da transação, para o bloqueio durar pouco

- [x] **1. Escrever `LoginTest`**, com o membro `arthur`, estes nomes e estas conferências:

| Teste | Confere |
|---|---|
| `loginOpensASession` | 204, e `/api/me` devolve 200 só com o cookie |
| `wrongPasswordIsRefused` | 401, e nenhum cookie de sessão |
| `unknownUserIsRefused` | 401, com o mesmo corpo da senha errada |
| `usernameIgnoresCaseAndSpaces` | `"Arthur "` entra |
| `passwordAbove72BytesIsRefused` | 401, não 500 |
| `loginWithoutCsrfIsRefused` | 403 |
| `cookieIsProtected` | `HttpOnly`, `Secure`, `SameSite=Lax`, `Max-Age=7776000` |
| `usingTheSiteRenewsTheCookie` | `GET /api/me` devolve o cookie de novo com `Max-Age=7776000` |
| `logoutEndsTheSession` | 204, e o cookie antigo passa a dar 401 |
| `survivesDroppedConnections` | depois de `pg_terminate_backend` nas conexões do site, `/api/me` devolve 200 |
| `unreadableSessionMeansLoggedOut` | com `attribute_bytes` corrompido no banco, `/api/me` devolve 401, não 500 |
| `removedMemberIsLoggedOut` | com o membro apagado do banco, `/api/me` devolve 401 |
| `passwordNeverLeaksOnFailure` | no login recusado e no login com o banco falhando, a senha não aparece na resposta nem nos registros |
| `anonymousVisitCreatesNoSession` | `GET /api/csrf` e `GET /api/me` sem login deixam `spring_session` vazia |

- [x] **2. Escrever `FirstAdminTest`:**

| Teste | Confere |
|---|---|
| `createsTheAdminWhenThereAreNoMembers` | um membro, administrador, com o nome exibido igual ao usuário informado |
| `ignoresTheVariablesWhenSomeoneExists` | nenhum membro novo, e a senha existente não muda |
| `doesNothingWithoutTheVariables` | nenhum membro e nenhum erro |
| `storesOnlyTheHash` | `password_hash` começa com `$2` e não contém a senha |
| `refusesWeakOrTooLongPasswords` | menos de 12 caracteres ou mais de 72 bytes impede a inicialização, com mensagem que cita `ADMIN_PASSWORD` |
| `simultaneousStartsCreateOneAdmin` | duas inicializações completas, em processos Java separados, no mesmo PostgreSQL e com usuários diferentes, terminam com um membro só. O teste segura a tabela até as duas estarem esperando por ela, para a disputa acontecer sempre |
| `passwordWithSymbolsIsKeptAsTyped` | senhas com `${...}` e `#{...}` são guardadas como digitadas e não aparecem na saída |
| `passwordNeverReachesTheLog` | a saída capturada com `OutputCaptureExtension` e a cadeia de exceções não contêm a senha, nem na criação nem na recusa |

- [x] **3. Rodar** `./mvnw test`. Esperado: os testes novos falham.
- [x] **4. Implementar `MemberRepository` e `FirstAdmin`.** As regras estão em "Como a primeira conta é criada".
- [x] **5. Implementar `SecurityConfig`:**
  - `formLogin` em `/api/login`, com respostas 204 e 401 no lugar de redirecionamentos, e 503 se o banco falhar.
  - `csrf.spa()`, `BCryptPasswordEncoder(10)` e `requestCache` desligado, para visitantes não criarem sessões.
  - `/api/**` exige login, menos `/api/csrf` e `/api/login`.
  - `CookieSerializer` com o nome `session` e os atributos das regras gerais.
  - A sessão guarda só o `id` do membro. Os dados vêm do banco a cada pedido, então mudanças valem na hora.
  - Um bean `springSessionConversionService` que devolve vazio quando não consegue ler um atributo da sessão, em vez de falhar.
  - Cabeçalhos `X-Robots-Tag` e `Content-Security-Policy: default-src 'self'`.
- [x] **6. Implementar `MeController`.** O Spring Session só envia o cookie no login, então `me()` o reescreve com `CookieSerializer.writeCookieValue`. É o que faz os 90 dias se renovarem com o uso.
- [x] **7. Rodar** `./mvnw test`. Esperado: todos passam. Commit: `Login com sessão de 90 dias`.

### Tarefa 3: Telas de entrada e início

**Usa:** as quatro rotas da tarefa 2.

**Entrega para as próximas:** `api.ts` com `get<T>(path): Promise<T>` e `post(path, body?): Promise<Response>`. As duas cuidam do CSRF e, em um 401 fora do login, levam à tela de entrada.

- [x] **1. Criar o frontend** com Vite, React, TypeScript, Tailwind, `react-router`, `@fontsource-variable/schibsted-grotesk` e `@fontsource-variable/newsreader`. Em desenvolvimento, `/api` é encaminhado para `localhost:8080`. Usar `build.assetsInlineLimit: 0`, porque a política de segurança bloqueia letras embutidas no CSS.
- [x] **2. Definir as cores** em `styles.css`, com os valores de [identidade.md](../identidade.md) para claro e escuro. A troca segue `prefers-color-scheme`.
- [x] **3. Criar `LoginPage`:** campos "Usuário" e "Senha" com `autocomplete` correto, `autocapitalize="none"` e botão "Entrar" em amarelo.
  - Enviando: botão desativado com "Entrando…".
  - 401: "Usuário ou senha incorretos."
  - Falha de rede ou servidor: "Não deu para entrar agora. Tente de novo."
- [x] **4. Criar `HomePage`:** "Oi, {nome}" e o botão "Sair". Sem navegação ainda, para não haver link que não leva a lugar nenhum.
- [x] **5. Conferir** `npm run build` sem erros e, no navegador, em 390 px, claro e escuro: entrar, recarregar, sair, senha errada, servidor desligado e sessão apagada do banco com a página aberta. Só com teclado, o foco precisa estar visível.
- [x] **6. Commit:** `Telas de entrada e início`.

Não há testes automáticos de tela nesta etapa, porque quase não existe lógica nelas. Eles entram na etapa 3, com o Playwright, no fluxo de abrir um link e votar.

### Tarefa 4: Uma imagem só

**Entrega para a próxima:** um `Dockerfile` na raiz que o Render consegue construir.

- [x] **1. Escrever em `PagesTest`:** `/` e `/entrar` devolvem o `index.html` sem login; `/nao-existe` devolve 404; `/api/nao-existe` sem login devolve 401; todas levam `X-Robots-Tag: noindex, nofollow`. Rodar e ver falhar.
- [x] **2. Implementar `PageController.index()`** para `/` e `/entrar`. A lista é explícita porque, na etapa 3, cada página terá a sua própria prévia. Rodar `./mvnw test`. Esperado: todos passam.
- [x] **3. Escrever o `Dockerfile`:** construir o frontend, copiar o resultado para `static/`, construir o backend, preparar o cache de inicialização e gerar a imagem final com `eclipse-temurin:25-jre` e usuário sem privilégios. As opções são as que funcionaram no teste de hospedagem:

```dockerfile
ENV JAVA_OPTS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xmx160m -Xss512k -Dspring.main.lazy-initialization=true"
# Preparo do cache: a aplicação inicia sem banco e encerra em seguida.
RUN SPRING_DATASOURCE_URL=jdbc:postgresql://localhost/sem-banco \
    java $JAVA_OPTS -XX:AOTCacheOutput=app.aot \
    -Dspring.flyway.enabled=false -Dspring.context.exit=onRefresh -jar papagaio.jar
CMD ["sh", "-c", "exec java $JAVA_OPTS -XX:AOTCache=app.aot -jar papagaio.jar"]
```

- [x] **4. Garantir a migração.** `PapagaioApplication` declara `LazyInitializationExcludeFilter.forBeanTypes(FlywayMigrationInitializer.class)`, para a migração acontecer antes de a porta abrir. Sem isso, o Render publica uma versão que não alcança o banco. Os testes são `lazyStartStillMigrates` e `portStaysClosedWithoutTheDatabase`.
- [x] **5. Rodar a imagem** com `--cpus 0.1 --memory 512m` e um banco vazio. Esperado: a migração é aplicada, o administrador é criado, o login funciona, `/saude` responde em até 40 segundos e o pico de memória fica abaixo de 300 MB. Sem as variáveis `ADMIN_*`, a migração também é aplicada. Depois de 2 minutos sem uso, `pg_stat_activity` não mostra conexões do site.
- [x] **6. Escrever o `README.md`:** como rodar, testar e publicar. Commit: `Imagem única com site e API`.

### Tarefa 5: Publicar e medir

Os passos marcados com **você** dependem das suas contas.

- [x] **1. Você:** decidir o nome. É Papagaio, e o endereço será `papagaio.onrender.com`, se estiver livre. Senão, escolher outro antes de criar o serviço.
- [x] **2. Você:** criar o repositório no GitHub, público por escolha sua. O código é enviado em seguida.
- [x] **3. Você:** criar o projeto no Neon, plano Free, região Virgínia, e copiar os dados da conexão direta, sem pooler. O formato de cada variável está no [README](../../README.md#publicar).
- [x] **4. Você:** criar o serviço no Render com o nome decidido, na branch `etapa-1-base`, plano Free, região Virgínia, com Docker, Health Check Path `/saude` e as cinco variáveis do `.env.example`.
- [x] **5. Conferir** no endereço publicado: entrar, reiniciar o serviço pelo painel e continuar conectado. **Você** procura a sua senha no registro do Render e confirma que ela não aparece.
- [ ] **6. Medir** a inicialização em três reinícios, pelo registro do Render, e a espera total depois de 15 minutos sem uso.
- [ ] **7. Conferir** no painel do Neon que o banco dorme com o site parado.
- [ ] **8. Registrar** os números em [arquitetura.md](../arquitetura.md). Se a mediana da inicialização passar de 90 segundos, investigar e otimizar o Spring Boot. Trocar de tecnologia exige diagnóstico e aprovação explícita do Arthur.
- [ ] **9. Você:** apagar `ADMIN_PASSWORD` do Render, usar no seu celular e validar a etapa. Só então ela entra na `main`, e o Render passa a apontar para lá.

## Fora desta etapa

Convites, troca de senha, limite de tentativas, navegação, fotos, prévia por página, ping e backup. O backup chega na etapa 2, antes de qualquer conteúdo do grupo. Até a etapa 2, só você tem acesso, com uma senha forte.
