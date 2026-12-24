# Documento de concepção

Status: aprovado · 22/12/2026

Este documento explica o que estamos construindo, por que e como deve funcionar. Ele não escolhe tecnologias, não define telas e não é um plano de implementação.

"Papagaio" é o nome do grupo de amigos. O nome do produto ainda está em aberto. Os nomes de pessoas nos exemplos são fictícios.

## 1. O produto

> Um espaço privado onde o grupo vota, cobra, comenta e constrói a própria história com o que hoje se perde no WhatsApp.

**Para quem.** Um grupo de 9 amigos, com cerca de 7 ativos, que se conhecem bem e conversam pelo WhatsApp.

**O problema.** O WhatsApp é ótimo para conversar e ruim para guardar. Frases, momentos e decisões somem em poucos dias.

**A divisão entre os dois.** A conversa fica no WhatsApp. O que ainda vai importar na semana que vem vai para o site.

**O que seria sucesso.** Não é visita diária. É alguém pensar "isso tem que ir para o site" quando algo acontece, e encontrar algo que valha dois minutos quando entra sem motivo.

## 2. Princípios

1. **Oportunidades, não tarefas.** O site nunca pede participação. Só pessoas chamam pessoas.
2. **Presente e memória têm o mesmo peso.** O site não é só um arquivo, nem só um feed.
3. **Ninguém é exposto por não participar.** O site nunca mostra quem falta votar.
4. **Semana parada não parece abandono.** Seções vazias somem, sem avisos de que não há novidades.
5. **Cada conteúdo tem só as interações que fazem sentido para ele.** Nem tudo é uma publicação genérica.
6. **O perfil é da pessoa, o registro é do grupo.** Na Estante, cada um controla o próprio registro, e a página do item é compartilhada.
7. **A personalidade vem do grupo.** O produto oferece estruturas neutras, e o humor está no que os membros escrevem nelas.
8. **O uso real decide o que cresce.** Começamos com poucas mecânicas.

## 3. Estrutura

O produto se apoia em três pilares: **Registro**, **Votação** e **Pessoa**. As funcionalidades se conectam porque compartilham esses pilares.

São quatro lugares, com nomes e organização a explorar na etapa de experiência:

| Lugar | O que mostra |
|---|---|
| **Início** | O que é recente, as enquetes abertas, o que cada um está jogando ou vendo e algo da História |
| **Estante** | Jogos, filmes e séries, incluindo o cemitério de abandonados |
| **Pessoas** | Os perfis |
| **História** | O que o grupo considera memorável |

Um único botão de criar reúne publicação, frase, enquete e item da Estante.

**Regras do Início:**

- Publicações e enquetes ocupam espaço. Atualizações da Estante viram uma linha, para os jogos não dominarem.
- Comentários, cobranças, títulos, depoimentos e frases suas guardadas por alguém aparecem no topo, e só quando existem.
- Um item antigo da História pode reaparecer. É a única coisa automática do produto: ela mostra algo e não pede nada.

## 4. Funcionalidades da primeira versão

### Publicações

Texto, foto ou link. A fofoca assinada é uma publicação comum. Toda publicação fica no Início e no perfil do autor, e só entra na História se alguém a guardar.

### Frases

Algo marcante que um membro disse, com autor e contexto opcional. Na primeira versão, só valem frases de membros do grupo. Ao adicionar uma frase, a pessoa escolhe:

- **Guardar com o autor:** a frase vai para a História e para o perfil de quem disse.
- **Perguntar ao grupo:** a frase vira uma enquete "Quem disse isso?".

A escolha é feita no início porque uma frase já guardada revela o autor.

Quem disse é avisado no topo do Início quando a frase é guardada. Em "Quem disse isso?", o aviso só acontece depois da revelação.

### Enquetes

| | Comum | Quem do grupo? | Quem disse isso? |
|---|---|---|---|
| **Opções** | Livres | Membros | Exatamente três membros, um deles certo |
| **Enquanto aberta** | Parcial e nomes visíveis | Só o número de votos | Só o número de votos |
| **Ao encerrar** | Resultado final | Só os totais; o voto continua secreto | Resposta, votos e quem acertou |
| **Entra na História** | Se alguém guardar | Automaticamente | Automaticamente |

**Regras comuns:**

- Quem criou encerra quando quiser. Sem isso, a enquete fecha em sete dias.
- O voto pode ser trocado até o encerramento.
- A enquete só pode ser editada antes do primeiro voto. Depois, só apagada. "Quem disse isso?" não é editada em nenhum momento, porque traz as palavras de outra pessoa: para corrigir, apagar e criar de novo.

**Quem do grupo?**

- O resultado já funciona como um ranking.
- Precisa de pelo menos três votos, para preservar o segredo. Abaixo disso, encerra sem resultado, não gera título e não entra na História.

**Quem disse isso?**

- É sempre criada por um membro, de forma espontânea. O sistema não gera rodadas.
- O criador marca a resposta certa em segredo.
- Quem criou e quem disse a frase podem votar para disfarçar. O voto entra no total enquanto a enquete está aberta. Na revelação, aparece à parte e não conta como acerto nem como erro.
- Enquanto a enquete está aberta, nada indica a autoria: a frase não aparece em nenhum perfil e quem disse não recebe aviso.
- Depois, vira um item só na História: a frase com o autor e o resultado ("2 de 5 acertaram"). Não há mínimo de votos, porque a frase vale por si.

### Títulos

Um título nasce de uma "Quem do grupo?" encerrada, quando alguém achar que faz sentido. De "Quem mais atrasa?" pode sair "Sem relógio".

- Qualquer membro pode criar o título, no máximo um por enquete.
- Em caso de empate, vai para todos os empatados.
- Os títulos se acumulam no perfil, do mais recente para o mais antigo. Nenhuma votação remove os anteriores.
- O título tem link para a enquete de origem. Se ela for apagada, o título continua como texto simples, com nome e data, sem link quebrado.

### Estante

Cada jogo, filme ou série tem uma página compartilhada, que reúne o registro pessoal de cada membro, com sua situação e nota. Os comentários de jogos e séries ficam na página e são de todos.

- **Jogos com fim e séries:** em andamento, pausado, terminado ou abandonado, com nota.
- **Jogos online:** só "jogando" ou "parei", sem cobrança nem cemitério, porque não têm fim.
- **Filmes:** nota e uma frase.

As mudanças de situação guardam a data e formam o histórico de cada pessoa: quando começou, pausou, terminou ou abandonou.

Cada pessoa pode remover o próprio registro. Isso não apaga a página do item, os registros dos outros nem os comentários.

**Cobrança**

- Vale para jogos com fim e séries, em andamento ou pausados. Pausar não serve de esconderijo.
- Cada membro cobra uma vez até o dono atualizar.
- Mudar a situação ou responder "ainda estou jogando" conta como atualização e zera as cobranças.
- O contador mostra pessoas ("3 pessoas cobraram"), não cliques.

**Cemitério**

- É a lista dos registros abandonados, dentro da Estante. Não se repete na História.
- Os comentários funcionam como epitáfios.
- Retomar um jogo ou remover o próprio registro tira a pessoa do cemitério e corrige suas contagens. Os comentários ficam.

### Perfis

- **A pessoa define:** foto, imagem de capa e cor. A capa é opcional; sem ela, a cor ocupa o lugar.
- **O uso preenche:** o que está jogando ou vendo, o histórico da Estante, publicações, frases, títulos e a contagem de terminados e abandonados.
- **Os amigos escrevem:** depoimentos assinados, quando quiserem.

Títulos e depoimentos aparecem na hora, sem aprovação prévia, para que os perfis de quem entra pouco não fiquem vazios. O dono remove com um toque.

### História

É o Hall da Fama coletivo, sem curadoria centralizada.

| Conteúdo | Como entra |
|---|---|
| Frase guardada com autor | Automaticamente |
| "Quem disse isso?" encerrada | Automaticamente, como frase |
| "Quem do grupo?" encerrada, com três votos ou mais | Automaticamente |
| Enquete comum encerrada | Se alguém guardar |
| Publicação | Se alguém guardar |
| Jogo ou série abandonado | Não entra, fica no cemitério |

Basta um membro para guardar. Quem guardou ou o autor do conteúdo pode desfazer.

Publicações e frases aceitam a data em que aconteceram, mesmo aproximada, para receber coisas antigas.

## 5. Regras gerais

### Interações

| Conteúdo | O que os outros podem fazer |
|---|---|
| Publicação | Comentar e reagir |
| Frase | Reagir |
| Enquete | Votar |
| Página de jogo ou série, incluindo jogos online | Comentar |
| Registro de alguém em andamento ou pausado (menos jogos online) | Cobrar |
| Registro de alguém terminado ou abandonado | Reagir |
| Filme | Dar a própria nota |
| Título e depoimento | Nada |

### Tirar do perfil e apagar

Tirar do perfil é reversível, não avisa ninguém e só afeta o perfil. Apagar é definitivo e vale para o site inteiro.

| Item | Se o dono tirar do perfil | Quem pode apagar |
|---|---|---|
| Frase | Continua na História, com o nome | Quem disse ou quem guardou |
| Título | A enquete e o resultado continuam | Quem criou o título |
| Depoimento | Deixa de aparecer, porque só existia ali | Quem escreveu |
| Publicação | Não se aplica | O autor |
| Enquete | Não se aplica | Quem criou |
| Registro na Estante | Não se aplica | O dono do registro. A página do item e os comentários continuam |

- O administrador pode apagar qualquer item.
- Apagar uma frase apaga também a enquete "Quem disse isso?" ligada a ela.
- Antes da revelação, só quem criou essa enquete e o administrador podem apagá-la. A frase é apagada junto, definitivamente: não aparece no perfil nem na História, e quem disse não recebe aviso.
- Depois da revelação, quem disse pode apagar a frase, o que também remove a enquete e seu registro na História. O direito só começa aí para não indicar a autoria.
- Uma frase não pode ser editada, só apagada e guardada de novo.
- Quem disse uma frase pode apagá-la sem negociar com ninguém. O controle sobre as próprias palavras vale mais do que preservar uma frase engraçada.

### Acesso e WhatsApp

- O grupo é privado, e a entrada é por convite.
- Qualquer conteúdo pode ser enviado ao WhatsApp por link. Quem envia é sempre uma pessoa.
- Quando alguém sai, o conteúdo fica. A pessoa pode apagar antes o que tem direito de apagar.

## 6. Fluxos principais

**Chegar por um link**

1. Davi cria uma enquete e a envia ao grupo do WhatsApp.
2. A prévia mostra só a pergunta. O resto exige login.
3. Bia abre no celular, já conectada, e vota.
4. Se houver outra coisa aberta, ela aparece em seguida. Bia continua se quiser.

**Guardar uma frase**

1. Caio diz algo absurdo no WhatsApp.
2. Ana copia, abre o botão de criar e cola.
3. Ela guarda com o autor ou pergunta ao grupo.
4. A frase chega à História, na hora ou quando a enquete encerrar, e só então Caio é avisado no Início.

**Da votação ao título**

1. Bia cria "Quem mais atrasa?".
2. O grupo vota em segredo, e Bia encerra.
3. O resultado entra na História.
4. Se alguém quiser, cria o título "Sem relógio", que vai para o perfil do vencedor.

**Acompanhar um jogo**

1. Ana marca que começou um jogo.
2. Ele aparece no perfil dela e no Início.
3. Semanas depois, Davi e Caio cobram.
4. Ana responde, termina ou admite o abandono.
5. Se abandonou, o jogo vai para o cemitério e recebe comentários.

**Entrar sem motivo**

1. Caio abre o site numa semana parada.
2. Vê as últimas publicações, o que cada um está jogando ou vendo e algo antigo da História.
3. Explora um perfil, o cemitério ou a História, sem que nada seja pedido a ele.

## 7. O que aconteceu com cada ideia original

| Ideia | Onde está agora |
|---|---|
| Rede social | Publicações e Início |
| Rankings | Enquete "Quem do grupo?" |
| Enquetes | Enquete comum |
| Fofocas | Publicação assinada |
| Confissões anônimas | Fora da primeira versão, a reconsiderar |
| Filmes e jogos | Estante |
| Perfis | Pessoas |
| Hall da Fama e Memórias | História |
| Estatísticas | Contagens no perfil |
| Conquistas | Títulos dados pelo grupo |

## 8. Fora da primeira versão

**A reconsiderar**

| Ideia | O que faria voltar |
|---|---|
| Confissões anônimas | Clareza sobre moderação e privacidade. Entre nove pessoas, o autor é fácil de adivinhar |
| Palpites | Enquetes comuns tentando prever o futuro |
| Votação de abandono | Cobranças ignoradas com frequência |
| Retrospectiva anual | Um ano de dados com data |
| Outros grupos | Interesse real de fora do Papagaio |

Um formato quase sem uso em dois meses pode sair do botão de criar.

**Descartado por enquanto**

- **Chat:** o WhatsApp já resolve.
- **Bot no WhatsApp:** a via oficial para grupos exige conta comercial oficial, e as não oficiais podem levar ao bloqueio do número.
- **Rodadas e atividades automáticas:** criam tarefas.
- **Conquistas automáticas, editor avançado de perfil e aplicativo nativo:** custam mais do que entregam para nove pessoas.
- **Busca pública de grupos:** não há outros grupos.

## 9. Riscos

| Risco | Como lidamos |
|---|---|
| O grupo continuar só no WhatsApp | O site não compete com a conversa, e tudo pode ser enviado por link |
| Começo vazio | Alguns conteúdos significativos, sem meta. O site precisa funcionar bem com cinco itens |
| Jogos dominarem | Atualizações em uma linha, e filmes e séries desde o início |
| A piada cair sempre na mesma pessoa | Terminar um jogo tem o mesmo destaque que abandonar, e cada um controla o próprio perfil |
| Alguém se sentir exposto | Ser avisado quando uma frase sua é guardada, e poder tirar do perfil ou apagar sem negociar |
| Voto secreto não ser absoluto | Ninguém vê os votos no site, mas quem administra o banco de dados tecnicamente poderia. O grupo deve saber disso |
| Perda de dados | Backup e exportação são essenciais, porque a memória é parte do valor |
| Abertura para desconhecidos | Muda as obrigações de privacidade (LGPD) e de moderação, e exige nova análise |

## 10. Necessidades técnicas iniciais

São requisitos que o produto impõe, não soluções. As escolhas ficam para a etapa de arquitetura.

- Uso principal no celular, a partir de links abertos no WhatsApp.
- Login que dure, sem pedir senha a cada visita.
- Conteúdo fechado para quem não é membro e fora dos buscadores.
- Prévia de link que não revele o conteúdo.
- Armazenamento de fotos.
- Data em todo conteúdo e em toda mudança de situação da Estante.
- Todo conteúdo ligado a um grupo, para permitir expansão sem construí-la agora.
- Backup e exportação.
- Nenhuma dependência de notificações, que têm limitações no iPhone.

## 11. Em aberto

Por escolha, para etapas seguintes:

- Nome do produto.
- Identidade visual. Não haverá temática fictícia. Referências ao grupo podem aparecer nos detalhes, inclusive um mascote, sem atrapalhar o uso.
- Como jogos, filmes e séries são adicionados: digitados ou vindos de um catálogo.

## 12. Próximas etapas

1. **Concepção:** este documento.
2. **Revisão:** conferir se ele representa as decisões e se há contradições.
3. **Experiência e identidade visual:** navegação, organização das páginas, hierarquia e referências.
4. **Arquitetura e tecnologias:** escolher a stack a partir dos requisitos reais.
5. **Planejamento da implementação:** etapas pequenas, validadas uma a uma.
