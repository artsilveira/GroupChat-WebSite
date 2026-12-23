# Arquitetura

Status: aprovado · 23/12/2026

Os requisitos vêm da seção 10 de [concepcao.md](concepcao.md). Preços e limites foram consultados em 22/12/2026 nas páginas listadas no fim.

## 1. Restrição principal: nenhuma cobrança

O Papagaio roda nos planos grátis do Render e do Neon, e nenhuma cobrança pode acontecer, nem por engano.

**Regra:** nenhum cartão cadastrado nas contas usadas. Sem cartão, passar de um limite suspende o serviço, mas não gera conta.

| Serviço | Para quê | O que acontece ao passar do limite, sem cartão |
|---|---|---|
| Render | Servidor e site | Fica fora do ar até o mês seguinte |
| Neon | Banco e imagens | Fica suspenso até o mês seguinte |
| GitHub | Código e backup diário | O backup para de rodar |
| Serviço de ping | Manter o servidor acordado | Não se aplica |

- A documentação do Render não diz se pede cartão para criar um serviço grátis. Se pedir, paramos e reavaliamos.
- Se a sua conta do GitHub já tiver um cartão, o limite de gasto precisa ficar em zero.

**O preço de não pagar é a disponibilidade.** O site pode demorar para abrir às vezes e, se um limite estourar, sai do ar até o mês virar. O desenho abaixo existe para ficar longe dos limites.

## 2. Desenho

```
Celular ou computador
   |
   |  páginas, API e login (mesmo endereço)
   v
Render grátis: um serviço só, em Docker
   Spring Boot, que também entrega o site em React
   |                         |
   v                         v
Neon: PostgreSQL          Neon: imagens (privadas)
                             |
Celular <--- link temporário-+
```

**Por que um serviço só, e não site e API separados?**

- **Prévia do WhatsApp.** Ela precisa mostrar a pergunta da enquete e esconder a frase de "Quem disse isso?". O WhatsApp lê o HTML que o servidor entrega, então a página precisa sair de lá com o texto certo.
- **Login.** Dois endereços `onrender.com` contam como sites diferentes para o navegador, o que atrapalha o cookie de login.
- **Horas grátis.** As 750 horas do mês são divididas entre todos os serviços grátis da conta.

## 3. Render grátis

| Limite | Decisão |
|---|---|
| Dorme após 15 min sem acesso e leva cerca de 1 min para voltar, fora a inicialização do Java | Manter acordado nos horários de uso (abaixo) |
| 750 horas por mês | Um serviço só |
| 512 MB e 0,1 CPU | As duas opções de servidor cabem (seção 8). O tempo real é conferido na primeira publicação |
| Disco apagado a cada reinício | Imagens e sessões ficam no Neon |
| Pode reiniciar a qualquer momento | Nenhuma regra depende de tarefa agendada |
| 5 GB de tráfego por mês | Fotos vão direto do Neon para o celular |
| Portas de e-mail bloqueadas | Não usar e-mail |

**Manter acordado.** Um serviço de ping gratuito visita o site a cada 10 minutos, das 8h à 1h. São cerca de 527 das 750 horas, com folga. De madrugada o site dorme, e o primeiro acesso do dia pode esperar.

Antes eu não recomendava isso, porque pagar US$ 7 resolvia melhor. Sem essa opção, é a melhor saída. Não encontrei regra contra nos termos do Render, mas ele avisa que o plano grátis não é feito para produção, e a política pode mudar.

**Sem tarefas agendadas.** O prazo de sete dias de uma enquete é uma data no banco: ao abrir a página, o servidor compara com a hora atual. Novidades, "Da História" e o tempo de cada jogo funcionam do mesmo jeito.

## 4. Neon grátis

| Limite | Decisão |
|---|---|
| Dorme após 5 min e volta em algumas centenas de milissegundos | Aceito, quase imperceptível |
| 100 horas de computação (CU) por mês, cerca de 400 horas acordado no menor tamanho | Deixar o banco dormir entre as visitas |
| 1 GB de banco | Sobra para texto |
| 5 GB de imagens | Fotos reduzidas antes do envio |
| 5 GB de tráfego por mês, somando banco e imagens | Miniaturas nas listas e cache no celular |
| Restaurar só as últimas 6 horas | Backup próprio, todo dia |

**O cuidado mais importante.** O ping mantém o servidor acordado, mas não pode acordar o banco. Se os dois ficassem ligados juntos, o limite acabaria por volta do dia 24, e o site sairia do ar. Por isso:

1. A página visitada pelo ping não consulta o banco.
2. Sessões vencidas são limpas uma vez por dia. O Spring faz isso a cada minuto por padrão.
3. Conexões ociosas fecham sozinhas.

Com 35 visitas espalhadas por dia, a estimativa é usar cerca de 26 dos 100 CU.

**Região.** Os dois ficam na Virgínia. O Render não tem servidor no Brasil, e a distância entre servidor e banco pesa mais que a distância até o celular.

## 5. Imagens

O Neon também guarda arquivos, com 5 GB grátis e sem cartão. Isso substitui o Cloudflare R2, que exige uma assinatura.

1. O celular reduz a foto para cerca de 200 KB e cria uma miniatura. Isso também remove a localização gravada nela.
2. O servidor confere login, tipo e tamanho, e envia ao Neon.
3. Para exibir, o servidor confere o login e devolve um link temporário. Ninguém de fora abre uma foto.

**Quanto cabe:** cerca de 25 mil fotos guardadas e 25 mil fotos abertas por mês, perto de 830 por dia. O segundo limite merece atenção, porque ultrapassá-lo também suspende o banco.

## 6. Login e privacidade

- **Entrada:** o administrador gera um convite individual e o envia pelo WhatsApp. A pessoa cria usuário e senha.
- **Esqueceu a senha:** o administrador gera um novo link.
- **Sessão:** dura 90 dias e se renova com o uso. Fica no banco, então reiniciar o servidor não desconecta ninguém.
- **Cookie:** inacessível a scripts e enviado só por conexão segura. As senhas são guardadas com hash.
- **Autorização:** toda regra é conferida no servidor. A resposta de "Quem disse isso?" nem é enviada ao navegador antes da revelação.
- **Links:** usam códigos aleatórios. Como a prévia mostra a pergunta sem login, um link com número em sequência deixaria um estranho ler todas.
- **Buscadores:** bloqueados em todas as páginas.

## 7. Backup

- **Banco:** cópia completa toda noite pelo GitHub Actions, em repositório privado, guardada por 30 dias. O repositório do código é público, então o backup nunca fica nele. A cópia é criptografada antes de sair, e a chave fica só com você.
- **Fotos:** uma vez por mês, uma cópia das fotos e do último backup vai para o seu computador. A restauração do Neon não recupera imagens, então essa cópia é a única.
- **Restauração:** testada antes de o site guardar qualquer conteúdo do grupo.

**Consequência para "Apagar de vez":** o item some do site na hora, mas continua nos backups por até 30 dias, e nas cópias mensais enquanto você as guardar. O grupo deve saber disso.

## 8. Stack

**Escolha:** Spring Boot 4.2 com Java 25, React, TypeScript, Tailwind e PostgreSQL.

**Por que Spring Boot e não Java puro:** o Papagaio terá muitas rotas e regras, e o Spring já traz login, sessão e proteção de formulários. O preço é a inicialização mais lenta, que o ping nos horários de uso esconde quase sempre.

Em 22/12/2026, duas versões do mesmo aplicativo pequeno foram medidas em Docker, com 0,1 CPU e 512 MB. Ele tinha login, sessão no banco e foto privada. Valores medianos de três rodadas, com os ajustes de memória e inicialização:

| | Spring Boot | Java puro, como no Ecommerce |
|---|---|---|
| Tempo até responder | 21 s (65 s sem ajustes) | 2,5 s (4,3 s sem ajustes) |
| Pico de memória | 160 MB | 88 MB |
| Abrir a página | 202 ms | 98 ms |
| Código próprio | 172 linhas | 296 linhas |
| Login, sessão, rotas e proteção de formulários | Prontos no framework | Escritos e mantidos por você |

As duas passaram em todas as verificações, cabem na memória com folga e fecham as conexões com o banco quando ninguém usa.

**Confirmado na primeira publicação**, em 23/12/2026, com o próprio Papagaio no Render e no Neon grátis:

| | Resultado |
|---|---|
| Primeiro acesso com tudo dormindo | 33 s |
| Início do servidor, pelo registro do Render | 19 s, em uma medida |
| Resposta com o site acordado | cerca de 0,2 s |
| Neon sem uso | Dorme sozinho |
| Login depois de um reinício | Continua valendo |
| Cartão | Nem o Render nem o Neon pediram |

Antes de preparar o banco e só depois abrir o site, o primeiro acesso levava 29 s e o início, 14 s. Os segundos a mais evitam que uma versão sem banco substitua a que está no ar.

Se o início passar de 90 segundos, investigamos e otimizamos. Trocar de tecnologia exige diagnóstico e aprovação explícita.

A prévia no WhatsApp é conferida na etapa das enquetes, quando houver o que mostrar.

## 9. Trocar de hospedagem no futuro

| Parte | O que mantém a troca simples |
|---|---|
| Servidor | Imagem Docker e configuração por variáveis de ambiente |
| Banco | PostgreSQL comum. Estrutura versionada no repositório |
| Imagens | Padrão S3. O banco guarda só o nome do arquivo, nunca o endereço completo |
| Endereço | `onrender.com` grátis agora, domínio próprio se um dia houver orçamento |

**Links antigos.** Sem domínio próprio, os links já enviados no WhatsApp apontam para o Render. Em uma mudança, o serviço antigo pode continuar no ar só para redirecionar. O endereço nasce com o nome do serviço, então o nome do produto precisa ser decidido antes de os primeiros links circularem.

**Se um dia houver orçamento,** o primeiro gasto que vale a pena é o Render de US$ 7 por mês, que não dorme e tem cinco vezes mais CPU. Nada precisa ser reescrito.

## 10. O que não vamos usar

Microsserviços, filas, Redis, Kubernetes, atualização em tempo real e mais de um servidor. Nada disso resolve um problema que nove pessoas tenham.

A única preparação para crescer é a que a concepção já pede: todo conteúdo pertence a um grupo.

## 11. Em aberto

- Tempo de inicialização no Render, a medir na primeira publicação.
- Nome do produto, que define o endereço.
- Estante digitada ou vinda de um catálogo.

## Fontes

- **Render:** [plano grátis](https://render.com/docs/free), [tráfego](https://render.com/docs/outbound-bandwidth), [preços](https://render.com/pricing), [regiões](https://render.com/docs/disks), [termos](https://render.com/terms), [cookies em onrender.com](https://community.render.com/t/setting-cookies-onrender-com/7886)
- **Neon:** [planos](https://neon.com/docs/introduction/plans), [quando o banco dorme](https://neon.com/docs/introduction/scale-to-zero), [imagens](https://neon.com/docs/storage/overview), [regiões](https://neon.com/docs/introduction/regions), [backups](https://neon.com/docs/manage/backups)
- **Spring no Render grátis:** [relato de 173 segundos](https://github.com/MihailKanev01/life-admin/pull/24) e [relato de 170 segundos](https://github.com/Mraustin0/CafePosSystem/pull/18). São casos individuais, não medições padronizadas. No segundo, o Render encerrava o serviço perto dos 180 segundos. Também: [limpeza de sessões](https://docs.spring.io/spring-session/reference/api/java/constant-values.html)
- **Ping:** [UptimeRobot](https://uptimerobot.com/pricing/) não pede cartão. [cron-job.org](https://cron-job.org/en/) é gratuito e [aceita limitar horário e fuso](https://docs.cron-job.org/rest-api.html). Entra só quando o grupo começar a usar.
- **GitHub Actions:** [uso incluído e bloqueio sem cartão](https://docs.github.com/en/billing/concepts/product-billing/github-actions)
- **WhatsApp:** [prévia de links](https://developers.facebook.com/documentation/business-messaging/whatsapp/link-previews/). Que ele não executa JavaScript vem de guias de terceiros, e a etapa das enquetes confirma.
- **R2:** [ativação com assinatura](https://developers.cloudflare.com/r2/get-started/)
