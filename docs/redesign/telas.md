# Telas do app

Cada tela tem uma imagem de mesmo nome em [`referencia/`](referencia/). Os textos entre aspas são os finais. Carros, preços e nomes de app das imagens são **exemplos**: na tela, tudo vem de dado real.

```text
Barra flutuante
├── Início ............ Main
│   ├── Trocar de carro (gaveta) .... Carro-Trocar
│   ├── Comparar à mão (gaveta) ..... Comparar-Precos, Comparar-Sem-Carro
│   └── Ligar o widget .............. Ativacao, Ativacao-Restrita
├── Garagem ........... Garagem, Garagem-Vazia
│   ├── Opções do carro (gaveta) .... Carro-Opcoes, Carro-Excluir
│   └── Cadastro em 3 passos ........ Carro-Buscar*, Carro-Consumo | Carro-Manual, Carro-Nome-e-Foto
└── Configurações ..... Configuracoes
    ├── Onde ele aparece ............ Apps
    ├── Aviso da aditivada (gaveta) . Ajuste-Aditivada
    ├── Banco não abre (gaveta) ..... Ajuda-Banco
    └── Sobre ....................... Sobre
```

## Início

Responde "etanol ou gasolina?" em poucos segundos. Imagens: `Main`, `Inicio-Escuro`.

De cima para baixo:

1. Marca e nome do app.
2. **Seletor de carro**: miniatura, nome e "Uso na cidade", "Uso misto" ou "Uso na estrada". Carro digitado à mão, sem tipo de uso: mostra "Consumo informado por você".
3. **Resultado**, no bloco `winner`: "Melhor opção, a R$ 3,79 o litro", nome do combustível, "R$ 0,44 por km rodado" e "Você economiza R$ 10,49 por tanque em relação à gasolina comum."
4. **Demais combustíveis**, do menor para o maior custo: letra, nome, "R$ 6,19 o litro", "R$ 0,47/km" e "+ R$ 10,49/tanque".
5. **"Esse preço está bom?"**: "Etanol abaixo da média de R$ 4,39 das últimas 12 leituras deste app." Só do combustível recomendado e só com preço lido na tela do posto; digitado ou de um print, não. Com poucas leituras, uma linha discreta diz quantas são necessárias. A média é do app, nunca do posto, que o TanqueCerto não identifica.
6. **Origem dos preços**: "Preços lidos hoje, às 8h42, no app Rede Avenida." Digitados: "Preços digitados hoje, às 8h42." De outro dia: "ontem, às 18h10" e, depois, "em 20/12". O preço antigo continua, sempre com a data.
7. **Ações**: "Como calculei"; o próximo passo no único botão cheio ("Abasteci", ou o que falta para haver resultado); "Comparar outros preços"; e "Ler de um print", sem destaque.
8. **Lembrete do tanque de gasolina**, só quando venceu e a pessoa o ligou no veículo. Sem cor de aviso. "Dispensar" vale até o próximo abastecimento registrado ou até o intervalo mudar. Quando não dá para contar os km, o Início se cala e a edição do veículo diz o motivo.
9. **Ferramentas**, em um cartão de linhas: "Quanto rodo" e "Vale ir até o outro posto?".
10. **Chave do widget**: "Widget ligado", "Aparece em Rede Avenida e mais 1".

A ordem é resposta, ação, ferramenta: o que é ocasional não disputa com a comparação. Só há um botão cheio no resultado.

A economia do bloco compara com o melhor combustível do **outro tipo**: "em relação à gasolina comum", "à gasolina aditivada" ou "ao etanol". Regras em [dominio-e-dados.md](dominio-e-dados.md#cálculo).

**Empate** (menos de 1%): "Dá quase na mesma", "Etanol ou gasolina", "A diferença é de só R$ 1,25 por tanque. Escolha o que preferir.", com todos os combustíveis na lista. Nenhum é marcado como vencedor.

**Só um tipo de combustível na última leitura:** não há comparação. Mostra o preço lido, "Falta o preço da gasolina" ou "Falta o preço do etanol" e o botão "Completar preços", que abre a gaveta já preenchida.

### Estados do Início

| Estado | Condição | O que muda |
| --- | --- | --- |
| `Inicio-Primeiro-Uso` | Sem carro e sem leitura | Ver abaixo |
| Sem carro, com leitura | Leu preços antes de cadastrar | Cartão com a estimativa dos 70% e "Cadastrar meu carro" |
| `Inicio-Sem-Leitura` | Com carro, sem leitura | "Nenhum preço lido ainda. Abra o app do posto e toque no botão flutuante. A comparação também aparece aqui.", botão "Comparar preços à mão" e o corte do carro |
| `Inicio-Widget-Desligado` | Serviço desligado | A linha vira "Widget desligado", "Ligue para comparar no app do posto" e botão "Ligar o widget" |
| `Inicio-Widget-Parado` | `AccessibilityAccess.isStalled` | Aviso no alto: "O widget parou. A chave está ligada, mas o Android encerrou o serviço. Desligue e ligue de novo.", com "Religar o widget" |

### Primeiro uso

"Etanol ou gasolina? Veja o custo por km." e "Faltam dois passos para ver a resposta direto no app do posto."

1. **Cadastre seu carro**: "Busque pelo modelo. O consumo já vem da tabela do Inmetro.", com o botão "Cadastrar meu carro".
2. **Ligue o widget**: "O botão aparece sozinho no app do posto."

Saída discreta: "Só quero comparar preços", que abre a gaveta. O passo feito aparece marcado; o seguinte ganha o botão principal. A `OnboardingActivity` **não abre mais sozinha** na primeira execução: a pessoa vê primeiro para que o app serve.

### Chave do widget

O Android não deixa um app ligar o próprio serviço de acessibilidade. Então:

- **Desligar:** funciona na hora (`disableSelf`). Antes, a gaveta explica: "Para religar, o Android exige passar de novo pela tela de Acessibilidade.", com "Desligar o widget" e "Manter ligado".
- **Ligar:** abre a tela `Ativacao`. A chave **só** passa a ligada quando o serviço estiver de fato ativo. Nunca finge.

O estado é observado enquanto a tela está visível (`AccessibilityStateChangeListener`, além da conferência no `onResume`), no lugar dos `postDelayed` atuais. Como o ouvinte só avisa a mudança do estado geral de acessibilidade, e pode não disparar se outro serviço estiver ligado, o próprio serviço também notifica o app ao conectar e desconectar.

### Comparar à mão

Gaveta com Etanol, Gasolina comum e Gasolina aditivada (opcional). "Digite os preços do posto. Dois já bastam." Vem preenchida com a última leitura. "Ver a melhor opção" fecha a gaveta e atualiza o Início; os preços passam a ser a última leitura, com origem "digitados".

Sem carro (`Comparar-Sem-Carro`), o resultado aparece na própria gaveta: "Estimativa pela regra dos 70%", "Etanol tende a compensar", "Ele está a 66% do preço da gasolina. Com o seu carro, a conta sai em reais por km." e "Cadastrar meu carro".

Exige etanol e ao menos uma gasolina. Faltando, o erro aparece no campo.

"Incluir cashback" mostra um campo por combustível, em reais por litro. A conta usa o preço já com o desconto, e as telas mostram o preço da bomba e o desconto. O widget da tela inicial usa só o preço da bomba: o cashback é daquele posto, e ele serve de referência para qualquer um.

### Vale ir até o outro posto?

Gaveta com o preço de lá, os km a mais (ida e volta) e quanto vai abastecer, que vem com o tanque do veículo. Mostra o saldo estimado, a economia, o combustível gasto no desvio e até quantos km compensa. É chamada de estimativa e nada é guardado.

### Trocar de carro

Gaveta "Qual carro vai abastecer?" com desenho ou foto, nome e "Cidade, tanque de 44 L". O atual tem sinal de certo. Tocar troca e fecha. No fim, "Cadastrar outro carro".

## Ativação do widget

Imagem: `Ativacao`. É a divulgação exigida pelo Google Play: **os textos são compromisso, não decoração**. Se o serviço mudar, mudam juntos.

- "O widget usa o serviço de acessibilidade do Android. É a única permissão especial que ele pede."
- **Sabe qual app está aberto.** "Para mostrar o botão só nos apps que você escolheu."
- **Lê a tela quando você toca.** "Só o texto visível, só nesse momento."
- **Nada sai do celular.** Os últimos preços e um histórico de até 180 dias dos lidos da tela ficam salvos só aqui, e o histórico pode ser apagado em Configurações. O app não tem permissão de internet. O texto exato é `onboarding_data_text`.
- **Na próxima tela:** "Toque em TanqueCerto. No Samsung, fica em 'Aplicativos instalados'." / "Ligue a chave e confirme." / "O app volta sozinho."
- "Concordo, abrir Acessibilidade" e "Agora não".
- "Apareceu 'Configuração restrita'?" abre `Ativacao-Restrita`, com o passo a passo e "Abrir informações do app".

Manter o que já funciona: `activationRequestedAt`, a volta automática ao app, mostrar a ajuda de configuração restrita quando a pessoa volta sem ligar, e o aviso de Proteção Avançada. O aviso de serviço parado também aparece aqui.

> A frase "só o texto visível" é verdadeira para o que o app usa, mas a árvore de acessibilidade pode trazer nós fora da área visível, como visto no app real. Ou o leitor filtra esses nós, ou o texto passa a dizer "o texto da tela aberta". Decidir na etapa 5, com o aparelho, e alinhar o texto.

## Garagem

Imagem: `Garagem`. Título e "+" no cabeçalho.

- **Carro em uso**, em destaque: cena com o desenho, ou a foto, etiqueta "Em uso no widget", nome, "Chevrolet Onix 2024, 10MT HB", consumos com a letra, "Etanol compensa até 69,9% do preço da gasolina." e ⋮.
- **Outros veículos:** miniatura, nome, "7,7 etanol, 10,9 gasolina", "Usar" e ⋮. A seção some quando só há um carro.
- "Usar" troca na hora e mostra o aviso com Desfazer (`Garagem-Aviso`).

### Garagem vazia

Imagem: `Garagem-Vazia`. "Sua garagem está vazia", "O consumo do seu veículo é o que diz se o etanol compensa. Cadastre em menos de um minuto.", "Cadastrar carro ou moto" e "Informar o consumo à mão".

### Opções e exclusão

Gaveta `Carro-Opcoes`: "Usar no widget" (some se já estiver em uso), "Editar consumo e tanque", "Mudar nome e aparência", "Excluir carro" ou "Excluir moto". Cada edição abre **só o passo correspondente**, com "Salvar" no lugar de "Continuar" e sem "2 de 3". Editar não troca o carro em uso.

Gaveta `Carro-Excluir`: "Excluir HB20X 1.6?", "O cadastro e a foto, se houver, serão apagados do celular. Isso não pode ser desfeito.", "Manter" e "Excluir". Se for o carro em uso e houver outros, acrescenta "O Onix 1.0 passa a ser o carro em uso."

## Cadastro do carro

Uma tela com três passos, progresso no alto e botão principal no rodapé. Rascunho e saída no meio: [ux.md](ux.md#formulários).

### Passo 1: achar o carro

Imagens: `Carro-Buscar-Carregando`, `Carro-Buscar-Inicio`, `Carro-Buscar`, `Carro-Buscar-Vazio`.

- "Qual é o seu veículo?", com o seletor Carro/Moto. Moto não tem busca: a tabela do Inmetro só traz leves, e a tela leva direto a informar o consumo.
- Em carro, um só campo: "Modelo e ano, como onix 2024".
- **Antes de digitar:** "Ou escolha a marca", com as marcas em ordem alfabética. Marca → modelos → anos → versões, na mesma tela. Voltar sobe um nível.
- **Digitando:** sem ano e com vários modelos, lista modelos e anos. Com modelo e ano, lista as versões, com título por modelo ("10 versões do Onix 2024, consumo na cidade em km/L"), porque "onix 2024" também encontra o Onix Plus.
- **Filtros** Todos, Manual e Automático, só na lista de versões e só se houver os dois. Versão sem câmbio identificado aparece em Todos.
- **Linha:** "10MT HB", "1.0, manual de 6 marchas", "9,3 etanol", "13,3 gasolina". O que não der para identificar é omitido, nunca inventado.
- Sempre no rodapé: "Não achei, informar à mão".
- **Sem resultado:** 'Nenhum carro com "opala 1988"', "A tabela do Inmetro neste app só tem carros flex, das edições de 2009 a 2026. Confira o nome e o ano, ou informe o consumo à mão." Os anos vêm do catálogo, não de texto fixo.

### Passo 2: consumo e tanque

Veículo informado à mão escolhe também o tipo e o motor (flex, gasolina ou, em carro, diesel), e a tela só pede o consumo dos combustíveis desse motor. Em flex há "Lembrar do tanque de gasolina", desligado por padrão, com o intervalo do manual em km.

Pela busca (`Carro-Consumo`):

- "Onde você mais roda?": Cidade, Misto ou Estrada. Troca os dois consumos. **Valor corrigido à mão não é sobrescrito em silêncio**: se a pessoa já editou, trocar o uso pergunta "Usar os valores do Inmetro para estrada?".
- Etanol e gasolina em km/L, com "Valores do Inmetro para o Onix 2024. Se você já mediu o seu, corrija aqui."
- "Tamanho do tanque", em litros: "O Inmetro não informa. Veja no manual do carro. Se deixar vazio, usamos 50."
- Prévia ao vivo: "Etanol compensa até 69,9% do preço da gasolina" e "Com a gasolina a R$ 6,19, vale até R$ 4,32." O preço vem da última leitura; sem leitura, a segunda frase não aparece.

À mão (`Carro-Manual`): sem o tipo de uso, com "Como medir o consumo" em três passos.

### Passo 3: aparência e nome

Imagens: `Carro-Nome-e-Foto`, `Carro-Foto`, `Carro-Foto-Vazia`.

- Prévia grande no alto, que muda na hora.
- Seletor **Desenho | Foto do celular**.
- **Desenho:** carroceria em grade 3 × 2 e oito cores em círculos de 48 dp, com sinal de certo na escolhida e o nome escrito: "Cor: vermelho".
- **Foto:** "Escolher foto" abre o seletor de fotos do Android, **só com esse toque**. Depois, "Trocar foto" e "Remover". Apoio: "Sem foto, usamos o desenho." e "O app recebe só a foto que você escolher, e ela fica neste celular."
- "Como você chama este carro?": apelido, sugerido como "Onix 1.0". Carro à mão começa vazio.
- "Salvar carro".

Alternar para Desenho não apaga a foto antes de salvar. Vale a opção selecionada ao salvar; a foto que ficou de fora é apagada.

## Configurações

Imagens: `Configuracoes`, `Configuracoes-Escuro`. Só o que muda o uso.

| Seção | Item | Comportamento |
| --- | --- | --- |
| Widget | Widget ligado | Mesma chave do Início |
| | Onde ele aparece | Abre `Apps`. Apoio: "Rede Avenida e mais 1" |
| | Fechar sozinho | Chave. "Após 15 segundos sem toque" |
| Comparação | Avisar quando a aditivada valer | Gaveta `Ajuste-Aditivada`. Apoio: "Até R$ 0,15 a mais por litro" ou "Não avisar" |
| Aparência | Tema | Seletor: Do sistema, Claro, Escuro. Muda na hora, inclusive no widget |
| Ajuda | Banco não abre com o widget? | Gaveta `Ajuda-Banco` |
| | Sobre, privacidade e dados | Abre `Sobre` |

**O que sai:** posição inicial do botão (ele lembra onde ficou), tanque global (foi para o carro) e diagnóstico de leitura (sete toques na versão, em Sobre).

### Onde o widget aparece

Imagens: `Apps-Carregando`, `Apps`. Busca, "Apps de combustível" (deduzidos pelo nome) e "Outros apps instalados". Cada linha: ícone real, nome e chave.

- App com prefixo `com.coffeeincode.postoaki.` aparece com o **nome real da rede**, "App PostoAki, detectado" e a etiqueta "Sempre ativo", sem chave.
- App escolhido e depois desinstalado sai da contagem.
- Nada de nome de pacote na tela.
- Rodapé: "O widget só lê a tela quando você toca nele."

### Aviso da aditivada

"Se ela custar pouco a mais que a comum, o widget avisa. A melhor opção continua sendo a de menor custo por km." Controle − / valor / + de R$ 0,05 em R$ 0,05, de 0,05 a 1,00. "Não avisar" e "Salvar". Valor antigo fora dessa faixa é ajustado ao limite mais próximo.

### Banco não abre

"Alguns bancos bloqueiam o acesso quando há um serviço de acessibilidade ligado. Desligue o widget antes de usar o banco." e "Para religar, o Android exige passar de novo pela tela de Acessibilidade." Ação: "Desligar o widget agora". Com o widget já desligado, o botão some e o texto diz isso.

### Sobre

Marca, versão real (`PackageManager`), Privacidade, O que o widget lê, Tabela do Inmetro (com os anos calculados do catálogo) e licença da fonte Figtree. Sete toques na versão abrem a chave "Registro detalhado de leitura" (`detailedLogging`), com aviso de que é para diagnóstico por cabo.
