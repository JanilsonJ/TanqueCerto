# Telas do app

As telas da versão 2.0 têm uma imagem de mesmo nome em [`referencia/`](referencia/); as da 3.0 (Gastos, abastecimento, viagem, print, backup e widget da tela inicial) não têm. Os textos entre aspas são os finais. Carros, preços e nomes de app das imagens são **exemplos**: na tela, tudo vem de dado real.

```text
Barra flutuante
├── Início ............ Main
│   ├── Trocar de carro (gaveta) .... Carro-Trocar
│   ├── Comparar à mão (gaveta) ..... Comparar-Precos, Comparar-Sem-Carro
│   ├── Ler de um print
│   ├── Quanto rodo, Vale ir até o outro posto? (gavetas)
│   └── Ligar o widget .............. Ativacao, Ativacao-Restrita
├── Gastos
│   ├── Registrar ou editar abastecimento
│   ├── Custo de viagem
│   └── Gasto por mês (gaveta)
├── Garagem ........... Garagem, Garagem-Vazia
│   ├── Opções do carro (gaveta) .... Carro-Opcoes, Carro-Excluir
│   ├── Compartilhar veículo (gaveta)
│   └── Cadastro em 3 passos ........ Carro-Buscar*, Carro-Consumo | Carro-Manual, Carro-Nome-e-Foto
└── Configurações ..... Configuracoes
    ├── Onde ele aparece ............ Apps
    ├── Aviso da aditivada (gaveta) . Ajuste-Aditivada
    ├── Apagar preços guardados (gaveta)
    ├── Exportar tudo, Restaurar .... Conferir arquivo
    ├── Banco não abre (gaveta) ..... Ajuda-Banco
    └── Sobre ....................... Sobre

Fora do app: widget da tela inicial do celular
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

### Ler de um print

Abre pelo Início ou ao compartilhar uma imagem de outro app com "Comparar preços do print". A pessoa **sempre** confere antes de comparar.

- "Confira os preços", com o print e um campo por combustível do motor. Com preço normal e promocional, vem o promocional, e o texto diz isso.
- O mesmo combustível com preços diferentes: antes, "Qual preço você vai pagar?".
- Sem preço: "Não encontrei preços", com os campos vazios para digitar. Imagem que não abre: "Escolher outro print" ou "Digitar os preços".
- Os preços conferidos viram a última leitura e aparecem no Início. Não entram na média do app. A imagem e o texto dela não são guardados.

## Gastos

De cima para baixo:

1. "Registrar abastecimento".
2. **Filtro** "Mostrando", só quando mais de um veículo tem registro.
3. **Mês:** "Gasto no mês", já sem o cashback, e a comparação com o mês anterior. As setas só levam a meses com registro. O mês em curso diz "Até agora", porque o anterior entra inteiro. Abaixo, pago na bomba, cashback, litros, distância registrada e economia estimada, ou gasto a mais.
4. **Economia:** diz quantos abastecimentos entraram na conta. Só entram os que têm o preço da outra opção.
5. **Abastecimentos do mês.** Tocar edita.
6. **Consumo real:** por combustível, com quantos trechos foram medidos. "Usar no cadastro" só com dois trechos ou mais, com confirmação. "Trechos fora da conta" diz o motivo de cada um.
7. **Calcular:** "Custo de viagem", com veículo cadastrado, e "Gasto por mês", que também precisa de um preço que sirva a ele.

**Vazia:** "Nenhum abastecimento registrado", com "Registrar abastecimento" ou, sem veículo, "Cadastrar carro ou moto". **Se o banco não abrir:** "Não foi possível abrir os abastecimentos", "Nada foi apagado do celular" e "Tentar de novo".

### Registrar abastecimento

Por Gastos, abre sem preços; por "Abasteci", no Início e no cartão, já com o veículo, o combustível e os preços da comparação. Tudo que veio preenchido pode ser corrigido.

- Veículo, combustível, preço na bomba e **valor ou litros**: o outro é calculado e mostrado.
- Opcionais: km no painel, preço da outra opção e cashback por litro.
- "Enchi o tanque" e "Faltou registrar um antes deste" decidem o que entra no consumo real.
- Data e hora não aceitam o futuro. Km fora da ordem dos outros registros avisa, mas deixa salvar.
- Sair com algo preenchido pergunta antes de descartar. Excluir pede confirmação e dá para desfazer.

### Custo de viagem

Distância, ida e volta, combustível, preço, consumo de cidade ou estrada, pedágio e estacionamento. Mostra o total estimado, quantos abastecimentos no caminho e a divisão entre as pessoas, com ou sem o motorista. Compara os veículos da garagem na mesma viagem. O resumo pode ser copiado ou compartilhado. Nada é guardado.

### Gasto por mês

Km por semana ou por mês. Mostra, por combustível, o gasto e de quanto em quanto tempo se enche o tanque, com os últimos preços e o consumo salvo.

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

Gaveta `Carro-Opcoes`: "Usar no widget" (some se já estiver em uso), "Editar consumo e tanque", "Mudar nome e aparência", "Compartilhar", "Excluir carro" ou "Excluir moto". Cada edição abre **só o passo correspondente**, com "Salvar" no lugar de "Continuar" e sem "2 de 3". Editar não troca o carro em uso.

Gaveta `Carro-Excluir`: "Excluir HB20X 1.6?", "O cadastro e a foto, se houver, serão apagados do celular. Isso não pode ser desfeito.", "Manter" e "Excluir". Se for o veículo em uso e houver outros, acrescenta "Onix 1.0 passa a ser o veículo em uso." Os abastecimentos dele são apagados junto, e o texto avisa quando há algum.

**Compartilhar** cria um arquivo com o cadastro e abre a lista de apps do Android. A gaveta diz antes o que vai e que a foto e os abastecimentos não vão. Quem recebe confere e toca em "Adicionar à garagem"; o veículo entra como novo e passa a ser o em uso só se a garagem estiver vazia.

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
| | Apagar preços guardados | Gaveta. Apaga os preços lidos da tela, e as médias começam do zero. Veículos, abastecimentos e a última comparação ficam |
| Aparência | Tema | Seletor: Do sistema, Claro, Escuro. Muda na hora, inclusive no widget |
| Backup | Exportar tudo | A pessoa escolhe onde gravar. O arquivo é lido de volta e conferido antes de dizer que deu certo |
| | Restaurar | Escolhe o arquivo e abre a conferência |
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

### Conferir arquivo

Abre por "Restaurar" ou por outro app. **Nada é gravado antes de a pessoa confirmar.** Mostra a data do arquivo, os veículos e quantos abastecimentos e preços ele traz.

- **App vazio:** não pergunta nada. "Restaurar" traz tudo, inclusive ajustes e apps escolhidos.
- **Juntar** (padrão): o que está no arquivo entra ao lado do que já existe, e os ajustes não mudam.
- **Substituir tudo:** o app fica só com o que está no arquivo. A tela diz o que será apagado, e o botão é "Apagar e substituir".
- **Veículo que já está no app com dados diferentes:** aparece só o que difere, no app e no arquivo. Quando também mudam a foto, a aparência, o tipo de uso ou o consumo de cidade e estrada, uma linha avisa. Opções: "Manter o do app" (padrão), "Usar o do arquivo" e "Guardar os dois", que não repete os abastecimentos já existentes.
- Preços lidos há mais de 180 dias não são restaurados.
- Arquivo de outro app, de versão mais nova, corrompido, grande demais ou com valor inválido é recusado com o motivo.
- Depois de restaurar em um app novo, o widget precisa ser ligado de novo na Acessibilidade.

### Sobre

Marca, versão real (`PackageManager`), Privacidade, O que o widget lê, Tabela do Inmetro (com os anos calculados do catálogo) e licença da fonte Figtree. Sete toques na versão abrem a chave "Registro detalhado de leitura" (`detailedLogging`), com aviso de que é para diagnóstico por cabo.

## Widget da tela inicial

Responde pelo veículo em uso, com o último preço conhecido. É outro widget, sem relação com o botão flutuante, e não lê nada.

- **Flex:** "Etanol vale até R$ 4,19", com o preço da gasolina usado.
- **Motor de um tipo só:** o custo por km.
- **Falta algo:** diz o que falta e o que o toque faz: "Toque para cadastrar", "Toque para informar" ou "Toque para digitar".
- A data do preço é sempre absoluta: ninguém redesenha o widget à meia-noite, e "hoje" viraria mentira.
- Usa só o preço da bomba, sem cashback.
