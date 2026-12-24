# Papagaio

Site privado de um grupo de amigos. O que ele é e por quê está em [docs/concepcao.md](docs/concepcao.md), e o roteiro, em [docs/plano.md](docs/plano.md).

- `backend/`: API em Java 25 e Spring Boot, com PostgreSQL.
- `frontend/`: site em React, TypeScript e Tailwind.
- `Dockerfile`: junta os dois em uma imagem só, usada no Render.

## Rodar na sua máquina

Precisa de Java 25 ou mais novo, Node 26 e Docker aberto.

1. Copie `.env.example` para `.env` e preencha as duas senhas e o `ADMIN_USERNAME`. O `.env` não vai para o Git.
2. Suba o banco:

   ```
   docker compose up -d
   ```

3. Em um terminal, na pasta `backend`:

   ```
   ./mvnw spring-boot:run
   ```

4. Em outro, na pasta `frontend`:

   ```
   npm install
   npm run dev
   ```

5. Abra <http://localhost:5173> e entre com `ADMIN_USERNAME` e `ADMIN_PASSWORD`.

A conta do administrador só é criada quando ainda não existe nenhum membro. Depois disso, as duas variáveis são ignoradas.

## Testar

Na pasta `backend`, com o Docker aberto. Os testes sobem um PostgreSQL próprio e não tocam no banco local.

```
./mvnw test
```

Na pasta `frontend`, `npm test` testa o login e a volta para a enquete, `npm run build` confere os tipos e `npm run format` arruma a formatação.

## Publicar

O site fica em <https://papagaio.onrender.com>. Se ele mudar, edite aqui e em `papagaio.public-url`, no `backend/src/main/resources/application.properties`, que é o endereço usado na prévia dos links.

Para publicar, use **Manual Deploy** no painel do Render, que constrói o `Dockerfile` do último commit da branch escolhida. Um envio ao GitHub não publica nada sozinho, porque o serviço não está conectado à conta do GitHub. O endereço de conferência é `/saude`. As variáveis do `.env.example` são definidas no painel do Render, com os dados da conexão direta do Neon, sem o pooler:

- `SPRING_DATASOURCE_URL`: `jdbc:postgresql://HOST/BANCO?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory`, que confere o certificado do banco. **Não cole o endereço pronto do Neon**, porque ele traz a senha, que apareceria nos registros.
- `SPRING_DATASOURCE_USERNAME` e `SPRING_DATASOURCE_PASSWORD`: usuário e senha, separados.

## Se você perder a senha de administrador

1. No Neon, abra o SQL Editor no banco do site e execute [docs/recuperar-administrador.sql](docs/recuperar-administrador.sql).
2. O resultado começa com `/acesso#`. Coloque depois do endereço do site e abra em até uma hora.
3. Crie a senha nova. Todos os aparelhos que estavam na sua conta são desconectados.

Quem tem esse resultado entra como administrador, então não o envie a ninguém.

## Backup

O banco é copiado toda noite pelo repositório privado `papagaio-backup`. O README dele explica como conferir uma restauração e como recuperar o site.

## Hospedagem

As escolhas de hospedagem e os limites dos planos grátis estão em [docs/arquitetura.md](docs/arquitetura.md).
