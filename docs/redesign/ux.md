# Métodos de UX

Regras de comportamento que valem para todas as telas. O contexto manda: a pessoa usa o app **no posto, com pressa, sob sol, com uma mão**. Cada decisão deve reduzir leitura, toque e dúvida.

## Princípios

1. **Resposta primeiro.** "Etanol compensa" vem antes de qualquer número. O número vem antes da explicação.
2. **Uma ação principal por tela.** O resto é secundário ou discreto.
3. **Nunca um beco sem saída.** Todo estado vazio, erro ou aviso traz a ação que resolve.
4. **Reconhecer em vez de lembrar.** Listas, desenhos e valores já preenchidos no lugar de campos em branco.
5. **Mostrar aos poucos.** O básico aparece; o detalhe abre em gaveta.
6. **Dizer a verdade.** Estimativa é chamada de estimativa. Preço antigo mostra a data. Leitura que falhou diz que falhou.
7. **Preservar o que a pessoa fez.** Girar a tela, trocar de app ou receber uma ligação não apaga o que foi digitado.

## Carregamento e skeletons

Skeleton existe para reduzir a sensação de espera e evitar que a tela pule. Usado onde não há espera, só faz o app parecer lento. Por isso aparece **apenas onde o trabalho é demorado de verdade**.

| Situação | Trabalho | O que mostrar |
| --- | --- | --- |
| Cadastro, passo 1 | Ler 1,4 MB de catálogo e montar o índice | Skeleton de lista (`Carro-Buscar-Carregando`). O campo de busca já aceita texto e a busca roda assim que o índice ficar pronto |
| Onde o widget aparece | Listar apps e carregar nomes e ícones | Skeleton de lista (`Apps-Carregando`) |
| Foto na Garagem e no Início | Decodificar o arquivo | Bloco `surfaceAlt` no tamanho final, depois a foto com transição de 150 ms |
| Salvar foto escolhida | Copiar, girar e reduzir | Skeleton no lugar da prévia. "Salvar carro" espera terminar |
| Início, Garagem e Configurações | Leitura local imediata | **Nada.** Já abre com o conteúdo |
| Resultado do widget | Leitura feita de uma vez | **Nada.** O cartão abre pronto |
| Filtrar a busca | Milissegundos | **Nada.** Mantém os resultados anteriores até chegarem os novos |

Regras do skeleton:

- **Espera curta não mostra nada.** Só aparece se passar de **200 ms**. Depois de aparecer, fica pelo menos **400 ms**, para não piscar.
- **Mesma geometria.** Cada osso ocupa a caixa do conteúdo real. Nenhum elemento muda de lugar quando os dados chegam.
- **O que já se sabe não vira osso.** Cabeçalho, busca, títulos de seção e botões aparecem de verdade e funcionam.
- **Quantidade de linhas** suficiente para preencher a parte visível, sem inventar um total.
- **Brilho** de 1.200 ms, da esquerda para a direita, igual e sincronizado em todos os ossos. Com animações desligadas no Android, fica parado.
- **Troca** por transição de 150 ms.
- **Leitor de tela:** o grupo diz "Carregando lista de carros" uma vez. Os ossos são ignorados. Ao terminar, anuncia "Lista carregada".
- **Falha:** o skeleton dá lugar a uma mensagem com "Tentar de novo". Nunca fica rodando para sempre.
- **Um componente só:** `SkeletonView`, mais um controlador que cuida dos tempos. Nenhuma tela implementa os 200 e 400 ms por conta própria.
- Indicador circular só dentro de botão. Tela inteira bloqueada por carregamento não existe.

### Botões que esperam

Ao tocar em "Salvar carro" com trabalho pendente, o botão mantém a largura, mostra o indicador e "Salvando…", e ignora novos toques. Se terminar em menos de 200 ms, nada disso aparece. Falhou: volta ao normal, com a mensagem de erro ao lado do que falhou.

## Os cinco estados de cada tela

Antes de dar uma tela como pronta, responder a cinco perguntas. "Não se aplica" é resposta válida, desde que pensada.

| Tela | Vazio | Carregando | Parcial | Erro | Completo |
| --- | --- | --- | --- | --- | --- |
| Início | `Inicio-Primeiro-Uso` | não há | `Inicio-Sem-Leitura`, `Inicio-Widget-Desligado` | `Inicio-Widget-Parado` | `Main` |
| Garagem | `Garagem-Vazia` | só a foto | carro sem consumo de um combustível | foto que não abre: usa o desenho | `Garagem` |
| Busca do carro | `Carro-Buscar-Inicio` | `Carro-Buscar-Carregando` | muitos modelos: pede para refinar | catálogo não abriu: oferece consumo à mão | `Carro-Buscar` |
| Busca sem resultado | `Carro-Buscar-Vazio` | não há | não há | não há | não há |
| Consumo | campos em branco | não há | um campo só: não deixa continuar e diz qual falta | valor fora da faixa | `Carro-Consumo` |
| Aparência | `Carro-Foto-Vazia` | foto sendo salva | sem apelido | foto inválida | `Carro-Nome-e-Foto` |
| Apps | nenhum app encontrado na busca | `Apps-Carregando` | só o PostoAki detectado | falha ao listar: tentar de novo | `Apps` |
| Widget | `Widget-Sem-Precos` | não há | `Widget-Preco-Faltando`, `Widget-Sem-Carro`, `Widget-Varios-Postos` | leitura falhou: mesmo cartão, texto próprio | `Widget-Etanol` |

## Estados vazios

Sempre a mesma estrutura: ilustração simples, título que diz a situação, uma frase que explica o ganho e **um** botão principal. Há três tipos, e o texto muda:

- **Primeira vez:** convida. "Sua garagem está vazia. O consumo do seu carro é o que diz se o etanol compensa."
- **Sem resultado:** repete o que foi buscado e dá saída. "Nenhum carro com 'opala 1988'."
- **Falha:** diz o que não deu certo e como tentar de novo. Sem culpar a pessoa e sem código de erro.

## Retorno a cada ação

| Tempo | O que a pessoa vê |
| --- | --- |
| Imediato | Ripple ou mudança de estado em todo toque |
| Até 200 ms | O resultado, sem etapa intermediária |
| Acima de 200 ms | Skeleton ou botão trabalhando |

| Ação | Retorno |
| --- | --- |
| Usar outro carro | Troca na hora. Aviso "HB20X 1.6 agora está em uso", com **Desfazer** |
| Salvar carro | Volta para a Garagem. "Cadastro salvo" ou, se for novo, "Cadastro salvo. Em uso: Onix 1.0" |
| Mudar chave ou seletor | O próprio controle muda. Sem aviso |
| Salvar ajuste em gaveta | A gaveta fecha e o valor novo aparece na linha |
| Excluir carro | **Confirma antes**, porque apaga a foto. Depois, "Cadastro excluído" |
| Desligar o widget | Vale na hora. O texto diz como religar |

- **Desfazer ou confirmar, nunca os dois.** O que dá para reverter usa Desfazer. O que apaga de vez pede confirmação. A exceção é excluir um abastecimento: confirma, porque o botão fica dentro da edição, e permite desfazer, porque o registro não pode ser refeito de memória.
- O aviso fica 4 s; com ação, 8 s. Respeitar o tempo ajustado em Acessibilidade do Android (`getRecommendedTimeoutMillis`). Um aviso por vez.
- Informação importante não pode existir só em aviso passageiro.
- **Vibração leve** (`performHapticFeedback`) ao soltar o botão flutuante no alvo de ocultar e ao errar um campo no envio. Em mais nenhum lugar.
- O controle mostra o **estado real**. Se gravar falhou, volta à posição anterior e explica.

## Formulários

- **Teclado certo:** decimal para preço e consumo, inteiro para tanque, texto com inicial maiúscula para apelido. Aceita vírgula e ponto.
- **Teclado que avança:** "Próximo" leva ao campo seguinte. No último, "Concluído" faz a ação principal.
- **Foco:** abre no primeiro campo a preencher. Exceção: a tela de busca do carro mostra a lista de marcas primeiro, com o teclado fechado. O consumo informado à mão também abre com o teclado fechado, porque começa por tipo e motor.
- **Vir preenchido** sempre que houver dado: consumo do Inmetro, últimos preços, apelido sugerido.
- **Quando validar:** ao sair do campo ou ao enviar, nunca a cada tecla. Depois do primeiro erro, revalida enquanto a pessoa corrige, e a mensagem some assim que fica certo.
- **Ao enviar com erro:** o botão continua ativo, a tela rola até o primeiro erro, o foco vai para ele e o leitor de tela lê a mensagem. Botão apagado sem explicação é proibido.
- **Mensagem útil:** diz a faixa ou o formato esperado. "Informe um consumo entre 3 e 30 km/L", não "Valor inválido".
- **Evitar o erro:** limitar tamanho e caracteres, e oferecer − e + onde o ajuste é pequeno (tolerância da aditivada).
- **Rascunho:** o cadastro sobrevive a girar a tela e ao app ser encerrado em segundo plano. Sair no meio com algo preenchido abre a gaveta "Descartar este carro?", com "Continuar cadastro" e "Descartar".

| Campo | Faixa aceita | Mensagem |
| --- | --- | --- |
| Consumo | 3 a 30 km/L | Informe um consumo entre 3 e 30 km/L. |
| Preço | R$ 1,00 a R$ 15,00 | Informe um preço entre R$ 1,00 e R$ 15,00. |
| Tanque | 5 a 250 litros, ou vazio | Informe de 5 a 250 litros, ou deixe vazio. |
| Apelido | 1 a 30 caracteres | Dê um nome para o carro. |

Etanol rendendo igual ou mais que gasolina, ou menos da metade, não bloqueia: mostra o aviso "Confira os valores: o etanol costuma render cerca de 70% da gasolina."

## Navegação

- **Voltar** nunca surpreende: fecha a gaveta, depois volta de passo, depois sai da tela. Na Garagem e em Configurações, volta para o Início; no Início, sai do app.
- **Cada aba lembra** a posição da rolagem e sobrevive à rotação.
- No cadastro, voltar um passo mantém tudo que foi preenchido.
- **Zona do polegar:** ação principal no rodapé, ao alcance de uma mão. No alto, só voltar e ações raras. O widget é a exceção: fica em cima para não cobrir os preços.
- A tela de permissão do Android é apresentada antes de abrir: o que vai aparecer e o que tocar.

## Movimento

Movimento explica de onde algo veio. Não enfeita.

| Transição | Duração |
| --- | --- |
| Troca de aba (esmaecer) | 150 ms |
| Bloco da aba atual deslizando | 200 ms |
| Skeleton para conteúdo | 150 ms |
| Gaveta abrindo / fechando | 250 / 200 ms |
| Cartão do widget (desce 12 dp e aparece) | 180 ms; sai em 120 ms |
| Botão flutuante encostando na lateral | 200 ms |
| Aviso passageiro | 150 ms |

- Entrada desacelera, saída acelera. Nada de quicar.
- Animação nunca atrasa um toque: a tela aceita ação durante a transição.
- Com animações desligadas no Android (`ValueAnimator.areAnimatorsEnabled()` falso), a mudança é direta.
- Números do resultado não contam de zero até o valor. Aparecem prontos.

## Texto

- Português do dia a dia: "Etanol compensa", "a menos por tanque". Fora da interface: corte, razão, autonomia, parser, serviço conectado, PBEV sem explicação.
- Botão é verbo com objeto: "Ligar o widget", "Buscar meu carro". Nunca "OK", "Sim" ou "Confirmar" sozinho.
- O mesmo nome para a mesma coisa em todo lugar: **widget**, **melhor opção**, **carro em uso**, **gaveta** (só na documentação).
- Dinheiro "R$ 4,09"; consumo "13,3 km/L"; hora "8h42"; data relativa até ontem, depois "em 20/12".
- Uma ideia por frase. Se precisar de duas frases de apoio, repensar a tela.
- Todo texto em `strings.xml`, com `plurals` onde houver contagem. Nenhum texto solto no Kotlin ou no layout.

## Acessibilidade

Faz parte de "pronto", não é etapa final.

- [ ] Toque mínimo de 48 × 48 dp e 8 dp entre alvos vizinhos sempre que couber.
- [ ] Contraste de texto de 4,5:1; de ícone e borda que carregam significado, 3:1.
- [ ] Nada depende só de cor: combustível tem letra, chave tem sinal de certo, erro tem texto.
- [ ] **Fonte em 200%:** nada cortado nem sobreposto. Linhas crescem, valores descem para a linha de baixo, a tela rola.
- [ ] TalkBack: ordem de leitura igual à visual, grupos lidos de uma vez ("Gasolina comum, R$ 0,47 por km, R$ 10,49 a mais por tanque"), títulos como cabeçalho, estado anunciado.
- [ ] Mudança de resultado anunciada como região viva educada, sem repetir o cartão inteiro.
- [ ] Gaveta e cartão do widget têm título de painel. O foco entra ao abrir e volta à origem ao fechar.
- [ ] Teclado físico e acesso por interruptor percorrem tudo, com foco visível.
- [ ] O tempo de fechar sozinho **não corre** com TalkBack ligado, enquanto se digita ou com o dedo na tela.
- [ ] Funciona em 320 dp de largura e em paisagem. Rola; não corta.

## Desempenho percebido

- Abertura com a tela de início do próprio Android e o fundo certo do tema. Sem clarão branco no tema escuro.
- Nada de arquivo, JSON, imagem ou lista de apps na thread principal.
- Fotos gravadas em no máximo 1.280 px no maior lado e decodificadas no tamanho em que aparecem.
- Listas longas em `RecyclerView` com `ListAdapter`. O catálogo é lido uma vez por processo.
- Busca com 150 ms de espera após a última tecla, descartando resultados que chegaram fora de ordem.

## Como validar

O app não coleta dados de uso, então a validação é observação direta. Pedir ao usuário, ou a alguém que não conhece o app, estas cinco tarefas, sem ajudar:

| Tarefa | Esperado |
| --- | --- |
| Abrir o app pela primeira vez e cadastrar o próprio carro | Menos de 1 minuto, sem perguntar nada |
| Dizer qual combustível compensa e quanto economiza | Resposta certa em até 5 s olhando o Início |
| No app do posto, comparar pelo widget | Dois toques ou menos |
| Corrigir um preço errado no widget | Sem fechar o cartão nem recomeçar |
| Trocar o carro em uso | Sem sair da tela em que está |

Se a pessoa travar, o problema é da tela, não dela. Registrar e ajustar.

### Revisão rápida de cada tela

- [ ] Dá para entender a tela em 3 segundos?
- [ ] A ação principal é óbvia e única?
- [ ] O que acontece sem dados, com dados demais e com nomes longos?
- [ ] Dá para voltar atrás do último toque?
- [ ] Algum texto pode sair sem fazer falta?
- [ ] Cada elemento que parece tocável funciona?
