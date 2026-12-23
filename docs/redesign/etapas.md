# Etapas de execução

> Registro da versão 2.0. O que a 3.0 acrescentou, o que foi conferido e o que falta estão em [plano-evolucao.md](../plano-evolucao.md#resultado-em-23122026); os limites atuais do leitor, em [dominio-e-dados.md](dominio-e-dados.md).

Seis etapas, nesta ordem. Cada uma termina com o app compilando, os testes passando e nada quebrado para quem usa. Só começar a seguinte com a anterior pronta.

Marcar os itens aqui conforme forem concluídos, no mesmo commit. É assim que uma sessão nova sabe onde parou.

## Antes de começar

- [x] Ler todos os documentos deste diretório e ver as imagens das telas da etapa.
- [x] Ler o código atual envolvido. Os documentos descrevem o commit `b060f28`; se mudou, vale o código.
- [x] Rodar a base e anotar o resultado, para não confundir falha antiga com nova:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

## Etapa 1: respostas corretas

Regras e dados, sem mudar o visual. Detalhes em [dominio-e-dados.md](dominio-e-dados.md).

- [x] Modelos de combustível, preço, leitura e comparação tipada.
- [x] `ScreenParser` novo, com uma cotação por aparição e preço normal e promocional.
- [x] `FuelComparator`: custo por km, economia por tanque, empate, estimativa.
- [x] `VehicleCodec` e `VehicleStore`: campos novos, migração, linha ilegível preservada, salvar separado de selecionar.
- [x] `SettingsStore` e `LastReadingStore`. Gravar a última leitura só quando o texto da divulgação já disser isso: **ajustar `OnboardingActivity`, a descrição do serviço e o README no mesmo commit**.
- [x] Catálogo corrigido, leitor que aponta rejeitados, busca e detalhes da versão.
- [x] A galeria deixa de abrir sozinha.
- [x] Serviço e telas atuais adaptados aos tipos novos, sem comparar texto.

**Pronto quando:** cada linha das tabelas de defeitos tem um teste que falha no código antigo e passa no novo; os textos reais dos dois postos dão o resultado esperado; o exemplo do Onix bate nos centavos; linhas de 6, 11 e 12 campos abrem com os valores certos; editar não troca o carro em uso.

## Etapa 2: base visual

[design-system.md](design-system.md) e [ux.md](ux.md).

- [x] Cores, temas claro e escuro, tipografia Figtree, medidas e estilos.
- [x] Ícones convertidos de `tokens.json`; ícone do app com camada monocromática; tela de abertura.
- [x] Componentes: botões, campo, seletor, chave, linha, gaveta, cabeçalho, etiqueta, aviso, aviso passageiro, estado vazio, skeleton, letra do combustível.
- [x] `CarDrawable` com as 48 combinações, miniatura e cena.
- [x] `Formatters` e tratamento único de insets.
- [x] Tela de catálogo de componentes **só na versão de desenvolvimento** (`src/debug`), para conferir todos os estados nos dois temas. Não vai no APK final.

**Pronto quando:** todo componente aparece nessa tela, em todos os estados, nos dois temas e com fonte em 200%; o contraste foi calculado; o skeleton respeita 200 e 400 ms e para com animações desligadas; as telas antigas continuam funcionando.

## Etapa 3: navegação e Início

[telas.md](telas.md#início).

- [x] `MainActivity` com três fragments e `FloatingTabBar`.
- [x] Início com todos os estados: primeiro uso, sem leitura, sem carro com leitura, desligado, parado, empate, um só combustível, normal.
- [x] Gavetas de comparar à mão e de trocar de carro.
- [x] Chave do widget com o estado real, sem `postDelayed`.
- [x] Garagem e Configurações entram como fragments com o conteúdo atual, até as etapas 4 e 6. É o único provisório permitido, e deve funcionar por completo.

**Pronto quando:** girar, voltar, trocar de aba e matar o processo não perdem nada; a barra não cobre o último item com gestos nem com três botões; some com o teclado; cabe em 360 dp com fonte em 200%.

## Etapa 4: Garagem e cadastro

[telas.md](telas.md#garagem).

- [x] Garagem, vazia, opções, exclusão com confirmação, "Usar" com desfazer.
- [x] Passo 1: marcas, busca, filtros, sem resultado, skeleton, catálogo que não abriu.
- [x] Passo 2: uso, consumos, tanque, prévia, versão à mão, validação.
- [x] Passo 3: carroceria, cor, foto, apelido.
- [x] `VehicleImages`: copiar, girar, reduzir e apagar o que sobrou.
- [x] Edição por passo e rascunho que sobrevive.

**Pronto quando:** carros e fotos salvos pela versão atual aparecem certos **depois de atualizar por cima**; foto tirada em pé fica em pé; nenhuma foto órfã sobra após trocar, remover ou excluir; cadastrar leva menos de um minuto.

## Etapa 5: widget

[widget.md](widget.md).

- [x] `WidgetState` com testes para cada linha da tabela de estados e para a ordem entre elas.
- [x] `FuelWidgetView`, `ResultCardController`, `FloatingButtonController`, `AccessibilityTextReader`.
- [x] Cartão no alto, foco só ao digitar, fechar por inatividade real.
- [x] Preço promocional, repetidos, corrigir, trocar de carro.
- [x] Botão que lembra a posição e pode ser ocultado.
- [x] Saída do app detectada sem ser enganada pela cortina de notificações.
- [x] Tema, rotação, tela dividida.

**Pronto quando, no aparelho:** o cartão não cobre os preços do PostoAki; os valores lidos batem com a tela em pelo menos três postos; os seis estados foram vistos; não sobra janela presa ao sair do app; voltar funciona no app do posto com o cartão aberto; nada é lido sem toque (conferir com o registro ligado).

## Etapa 6: Configurações, ativação e documentação

[telas.md](telas.md#configurações).

- [x] Configurações, Apps com skeleton, aditivada, banco, Sobre e diagnóstico escondido.
- [x] Ativação, configuração restrita, serviço parado e Proteção Avançada.
- [x] Revisão de TalkBack, fonte, contraste e paisagem em **todas** as telas.
- [x] Remoção de tudo que ficou sem uso.
- [x] `README.md`, `CLAUDE.md`, `AGENTS.md`, `docs/overlay-maintenance.md` e `docs/inmetro-pbev-data.md` descrevendo o app novo.
- [x] `versionCode` 2 e `versionName` "2.0", após o usuário confirmar.

**Pronto quando:** o texto da permissão, a tela de ativação, o README e o comportamento do serviço dizem a mesma coisa; a lista de [itens que devem ter desaparecido](arquitetura.md#o-que-deve-ter-desaparecido-ao-final) está vazia no código; o lint não tem aviso novo.

## Definição de pronto, para qualquer item

- [ ] Faz tudo que o documento descreve, com todos os estados.
- [ ] Causa corrigida, sem atalho, sem `TODO`, sem código morto.
- [ ] Regra com teste. O teste falharia se a regra quebrasse.
- [ ] `testDebugUnitTest`, `lintDebug` e `assembleDebug` passam.
- [ ] Tema claro e escuro, fonte em 200%, TalkBack.
- [ ] Girar a tela e voltar do segundo plano não perdem nada.
- [ ] Comparado com a imagem de referência.
- [ ] Revisado como se fosse código de outra pessoa.
- [ ] Relatado ao usuário: o que foi feito, o que foi testado **e o que não foi**.

## Conferência no aparelho

Com o celular do usuário, por cabo, e com a autorização dele na sessão. Instalar **por cima**, sem desinstalar, para testar a migração:

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell dumpsys accessibility | Select-String tanquecerto
adb logcat -s FUEL_PARSER
```

Se a assinatura for diferente da instalada, o Android recusa. **Não desinstalar para contornar:** apagaria os carros. Avisar o usuário.

| Variar | Valores |
| --- | --- |
| Tema | Claro, escuro, do sistema |
| Fonte | 100%, 200% |
| Navegação | Gestos, três botões |
| Orientação | Em pé, deitado |
| Acessibilidade | TalkBack, animações desligadas |
| Dados | Sem carro, um carro, muitos carros, nome de 30 letras |
| Serviço | Desligado, ligado, parado |

### Resultado em 22/12/2026

Galaxy S24+ (SM-S926B), Android 17, navegação por gestos, versão 2.0 instalada por cima.

**Conferido:** carros, foto e última leitura mantidos na atualização; preços corretos em três postos do app Etanóis; correção de preço, "Ler de novo", fechamento automático, arrastar e ocultar o botão, tela sem preços; exclusão, estados vazios, cadastro pelo catálogo, nome de 30 letras e apps monitorados; tema claro e escuro; fonte em 200% no Início, Garagem, Configurações e cartão sem preços; Configurações com a tela deitada.

**Defeito corrigido (`5419380`):** o cartão às vezes abria invisível e bloqueava os toques, porque o aparelho parava as animações do serviço; sombras cortadas. Ver [overlay-maintenance.md](../overlay-maintenance.md#animações). A correção não passou por revisor separado.

**Depende do usuário:**

- Conforto dos dois toques no posto.

**Limites conhecidos do leitor:** layout em colunas, preço antes do nome do combustível, formato "8.45" e texto de cupom dividido.

### Conferência em 22/12/2026, à tarde

Mesmo aparelho, com o "Como calculei" e o consumo de cidade e estrada instalados por cima.

**Conferido:** os dois carros receberam cidade e estrada pelo catálogo; corte do Argo com a mistura de 32%; nada lido sem toque, inclusive com rolagem e com o cartão parado; leitura no botão e em "Ler de novo"; ativação desligando e religando; "Banco não abre"; abertura de "Comparar outros preços"; aviso da aditivada; cadastro à mão e exclusão; abertura da edição; tela sem preços; animações desligadas; navegação por três botões; botão ausente na tela inicial, nos recentes e na tela bloqueada.

**Conferido em seguida:** edição de carro da tabela salva e desfeita; preços digitados pelo Início, com empate; estimativa sem carro e o "Como calculei" dela; widget deitado, usando as Configurações do Android como app monitorado (o do posto não gira).

**Visto, sem correção:** com o widget deitado e o teclado aberto, a base dos campos de preço fica cortada. Os valores continuam legíveis.

**Visto:** logo após uma reinstalação pelo cabo, o serviço pode ficar preso e o app mostrar "Parou". Desligar e ligar a permissão resolve.

### Encerramento das pendências, em 22/12/2026

| Item | Resultado |
| --- | --- |
| Foto escolhida do celular | Conferida com imagem de teste |
| Preços de postos diferentes | Não se reproduziu no app testado: a lista de postos não tem preço e um posto não deixa preço no seguinte. Continua possível em um app que mostre dois postos com preço na mesma tela |
| Preço promocional sem carro | Corrigido: o cartão avisa e permite usar o normal |
| TalkBack no widget e no cadastro | Dispensado pelo usuário. Os nomes dos controles das telas e do cartão foram conferidos; a ordem e a fala, não |
| Cópia para celular novo | Bloqueada por `data_extraction_rules.xml`. Não testada com dois aparelhos |
| Fonte em 200% | Cartão e Início legíveis, sem sobreposição. Mantido |
| Botão cobre o preço promocional do etanol | Confirmado. Mantido: o botão é arrastável, a posição fica guardada e outra posição padrão cobriria outro conteúdo |
| Desenho "Hatch" | Visto no aparelho, sem defeito claro. Mantido |
| Carro antigo fora de 3 a 30 km/L | Mantido: o valor precisa ser corrigido ao editar |

## Riscos

| Risco | Consequência | Como evitar |
| --- | --- | --- |
| Limite de campos não subir junto com os campos novos | **Todos os carros somem** | Teste de migração antes de gravar qualquer campo novo |
| Renomear ou mover o serviço | Widget desligado para todos | Não mover |
| Texto da permissão diferente do comportamento | Quebra de confiança e recusa na Play Store | Mudar os dois no mesmo commit |
| App do posto mudar a tela | Leitura falha | Digitar está sempre a um toque |
| Dois postos misturados | Comparação errada | Perguntar, nunca deduzir |
| Barra cobrir o fim da lista | Item inacessível | Espaço extra em toda lista, conferido nas duas navegações |
| Consumo de laboratório | Economia diferente da real | Consumo editável; "por tanque" é estimativa |
| Catálogo corrigido sem fonte | Recomendação errada | Remover o que não tiver comprovação |
| Skeleton onde não há espera | App parece mais lento | Só nos casos listados em `ux.md` |

## Se algo não couber no plano

Problema novo na área que está sendo mexida: corrigir junto e relatar. Problema fora dela: anotar e avisar, sem desviar. Decisão de produto que estes documentos não cobrem: perguntar. Dúvida técnica: resolver com a documentação oficial e registrar o motivo.
