# Etapas de execução

Seis etapas, nesta ordem. Cada uma termina com o app compilando, os testes passando e nada quebrado para quem usa. Só começar a seguinte com a anterior pronta.

Marcar os itens aqui conforme forem concluídos, no mesmo commit. É assim que uma sessão nova sabe onde parou.

## Antes de começar

- [ ] Ler todos os documentos deste diretório e ver as imagens das telas da etapa.
- [ ] Ler o código atual envolvido. Os documentos descrevem o commit `b060f28`; se mudou, vale o código.
- [ ] Rodar a base e anotar o resultado, para não confundir falha antiga com nova:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

## Etapa 1: respostas corretas

Regras e dados, sem mudar o visual. Detalhes em [dominio-e-dados.md](dominio-e-dados.md).

- [ ] Modelos de combustível, preço, leitura e comparação tipada.
- [ ] `ScreenParser` novo, com uma cotação por aparição e preço normal e promocional.
- [ ] `FuelComparator`: custo por km, economia por tanque, empate, estimativa.
- [ ] `VehicleCodec` e `VehicleStore`: campos novos, migração, linha ilegível preservada, salvar separado de selecionar.
- [ ] `SettingsStore` e `LastReadingStore`. Gravar a última leitura só quando o texto da divulgação já disser isso: **ajustar `OnboardingActivity`, a descrição do serviço e o README no mesmo commit**.
- [ ] Catálogo corrigido, leitor que aponta rejeitados, busca e detalhes da versão.
- [ ] A galeria deixa de abrir sozinha.
- [ ] Serviço e telas atuais adaptados aos tipos novos, sem comparar texto.

**Pronto quando:** cada linha das tabelas de defeitos tem um teste que falha no código antigo e passa no novo; os textos reais dos dois postos dão o resultado esperado; o exemplo do Onix bate nos centavos; linhas de 6, 11 e 12 campos abrem com os valores certos; editar não troca o carro em uso.

## Etapa 2: base visual

[design-system.md](design-system.md) e [ux.md](ux.md).

- [ ] Cores, temas claro e escuro, tipografia Figtree, medidas e estilos.
- [ ] Ícones convertidos de `tokens.json`; ícone do app com camada monocromática; tela de abertura.
- [ ] Componentes: botões, campo, seletor, chave, linha, gaveta, cabeçalho, etiqueta, aviso, aviso passageiro, estado vazio, skeleton, letra do combustível.
- [ ] `CarDrawable` com as 48 combinações, miniatura e cena.
- [ ] `Formatters` e tratamento único de insets.
- [ ] Tela de catálogo de componentes **só na versão de desenvolvimento** (`src/debug`), para conferir todos os estados nos dois temas. Não vai no APK final.

**Pronto quando:** todo componente aparece nessa tela, em todos os estados, nos dois temas e com fonte em 200%; o contraste foi calculado; o skeleton respeita 200 e 400 ms e para com animações desligadas; as telas antigas continuam funcionando.

## Etapa 3: navegação e Início

[telas.md](telas.md#início).

- [ ] `MainActivity` com três fragments e `FloatingTabBar`.
- [ ] Início com todos os estados: primeiro uso, sem leitura, sem carro com leitura, desligado, parado, empate, um só combustível, normal.
- [ ] Gavetas de comparar à mão e de trocar de carro.
- [ ] Chave do widget com o estado real, sem `postDelayed`.
- [ ] Garagem e Configurações entram como fragments com o conteúdo atual, até as etapas 4 e 6. É o único provisório permitido, e deve funcionar por completo.

**Pronto quando:** girar, voltar, trocar de aba e matar o processo não perdem nada; a barra não cobre o último item com gestos nem com três botões; some com o teclado; cabe em 360 dp com fonte em 200%.

## Etapa 4: Garagem e cadastro

[telas.md](telas.md#garagem).

- [ ] Garagem, vazia, opções, exclusão com confirmação, "Usar" com desfazer.
- [ ] Passo 1: marcas, busca, filtros, sem resultado, skeleton, catálogo que não abriu.
- [ ] Passo 2: uso, consumos, tanque, prévia, versão à mão, validação.
- [ ] Passo 3: carroceria, cor, foto, apelido.
- [ ] `VehicleImages`: copiar, girar, reduzir e apagar o que sobrou.
- [ ] Edição por passo e rascunho que sobrevive.

**Pronto quando:** carros e fotos salvos pela versão atual aparecem certos **depois de atualizar por cima**; foto tirada em pé fica em pé; nenhuma foto órfã sobra após trocar, remover ou excluir; cadastrar leva menos de um minuto.

## Etapa 5: widget

[widget.md](widget.md).

- [ ] `WidgetState` com testes para cada linha da tabela de estados e para a ordem entre elas.
- [ ] `FuelWidgetView`, `ResultCardController`, `FloatingButtonController`, `AccessibilityTextReader`.
- [ ] Cartão no alto, foco só ao digitar, fechar por inatividade real.
- [ ] Preço promocional, repetidos, corrigir, trocar de carro.
- [ ] Botão que lembra a posição e pode ser ocultado.
- [ ] Saída do app detectada sem ser enganada pela cortina de notificações.
- [ ] Tema, rotação, tela dividida.

**Pronto quando, no aparelho:** o cartão não cobre os preços do PostoAki; os valores lidos batem com a tela em pelo menos três postos; os seis estados foram vistos; não sobra janela presa ao sair do app; voltar funciona no app do posto com o cartão aberto; nada é lido sem toque (conferir com o registro ligado).

## Etapa 6: Configurações, ativação e documentação

[telas.md](telas.md#configurações).

- [ ] Configurações, Apps com skeleton, aditivada, banco, Sobre e diagnóstico escondido.
- [ ] Ativação, configuração restrita, serviço parado e Proteção Avançada.
- [ ] Revisão de TalkBack, fonte, contraste e paisagem em **todas** as telas.
- [ ] Remoção de tudo que ficou sem uso.
- [ ] `README.md`, `CLAUDE.md`, `AGENTS.md`, `docs/overlay-maintenance.md` e `docs/inmetro-pbev-data.md` descrevendo o app novo.
- [ ] `versionCode` 2 e `versionName` "2.0", após o usuário confirmar.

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
