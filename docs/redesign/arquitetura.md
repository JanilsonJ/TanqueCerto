# Arquitetura

Continua um módulo só, Kotlin com XML e view binding. **Sem** Compose, injeção de dependência ou corrotinas: o tamanho do app não justifica o custo de migrar. Desde a 3.0 há um banco (Room), só para abastecimentos e preços lidos. O que muda é a separação de responsabilidades.

## Pacotes

```text
com.tanquecerto.app
├── FuelCalculatorAccessibilityService.kt   ← nome e pacote NÃO mudam
├── AccessibilityAccess.kt
├── domain/       Kotlin puro, sem android.*
│   ├── Fuel.kt, FuelPrices.kt, Vehicle.kt
│   ├── ScreenParser.kt
│   ├── FuelComparator.kt
│   └── NumberInput.kt            leitura e faixas de preço, consumo e tanque
├── domain/reading/              puro: leitor de preços pela ordem e pela posição
├── domain/history/              puro: abastecimento, consumo real, economia, preço bom
├── domain/backup/               puro: formato do arquivo, conferência e o que gravar
├── data/history/                Room; `HistoryRepository` é a única porta
├── data/backup/                 exportar, restaurar e retomar uma restauração interrompida
├── data/
│   ├── VehicleCodec.kt           puro: linha ↔ carro, com migração
│   ├── VehicleStore.kt, SettingsStore.kt, LastReadingStore.kt
│   ├── VehicleImages.kt          copiar, girar, reduzir, apagar
│   └── catalog/                  CatalogParser, CatalogSearch, VersionDetails (puros) e CatalogRepository
├── ui/
│   ├── common/                   componentes, Formatters, VehicleDrawable, SkeletonView, insets
│   ├── main/                     MainActivity e FloatingTabBar
│   ├── home/, expenses/, garage/, settings/ um fragment por aba e suas gavetas
│   ├── vehicle/                  cadastro em três passos
│   ├── trip/                     custo de viagem
│   ├── screenshot/               preços de um print
│   ├── backup/                   conferência do arquivo e compartilhar veículo
│   ├── apps/                     seleção de apps
│   ├── about/
│   └── onboarding/
├── launcherwidget/              widget da tela inicial do celular
└── overlay/
    ├── FloatingButtonController.kt
    ├── ResultCardController.kt
    ├── FuelWidgetView.kt
    ├── WidgetState.kt            puro: decide o estado
    └── AccessibilityTextReader.kt
```

Mover uma `Activity` de pacote exige atualizar o manifesto. `MainActivity` também aparece em `res/xml/accessibility_service_config.xml` (`settingsActivity`) e é aberta pelo serviço. Mover só quando a etapa mexer no arquivo, em commit que não misture mudança de comportamento.

Os testes seguem a mesma árvore. Um arquivo que cresça além de umas 300 linhas é sinal para rever a divisão, não um limite rígido.

## Telas e estado

- `MainActivity` hospeda quatro fragments, criados uma vez e alternados com `show`/`hide`, para manter rolagem e estado. A aba atual vai no `savedInstanceState`.
- As telas passam de `Activity` para `AppCompatActivity`: necessário para fragments, tema claro/escuro e o seletor de fotos.
- O cadastro é uma `VehicleFormActivity` com um fragment por passo e um `VehicleDraft` serializável, salvo no `savedInstanceState`.
- Cada tela transforma dados em um **estado imutável** (`HomeState`, `GarageState`) por função pura e testável, e uma só função desenha esse estado. Nada de decidir regra dentro de `setText`.
- **Dados compartilhados:** app e serviço rodam no mesmo processo e já dividem `SharedPreferences`. As lojas expõem `observe`, sobre `OnSharedPreferenceChangeListener`. O Android guarda esse ouvinte com referência fraca: manter uma referência forte e remover no `onStop`.
- `runOnUiThread` continua valendo, sempre conferindo se a tela ainda existe. Executor criado pela tela é encerrado por ela. O do catálogo é do processo.

## Widget

| Classe | Responsabilidade |
| --- | --- |
| `FuelCalculatorAccessibilityService` | Eventos, app na frente, ciclo de vida |
| `AccessibilityTextReader` | Percorre a árvore e devolve textos, em ordem. Só chamado após toque |
| `WidgetState` | Função pura: leitura + carros + ajustes + escolha da pessoa → estado. Testa toda a ordem de decisão |
| `FuelWidgetView` | Desenha o estado e avisa os toques. Não conhece serviço nem preferências |
| `ResultCardController` | Janela, foco, tempo de fechar, tema |
| `FloatingButtonController` | Arrastar, encostar, lembrar posição, ocultar |

`FuelWidgetView` recebe qualquer `Context` com tema, então pode ser conferida numa tela comum, sem o serviço.

## Dependências

| Item | Situação |
| --- | --- |
| `com.google.android.material:material:1.12.0` | Já existe |
| `androidx.appcompat`, `fragment`, `activity`, `recyclerview` | Já chegam pelo Material. Declarar explicitamente o que for usado, com versão compatível entre si |
| `androidx.exifinterface` | **Dispensável:** `android.media.ExifInterface` lê `InputStream` desde a API 24 |
| `org.json:json` | Só em teste |
| Fonte Figtree | Arquivo no APK, do repositório oficial do Google Fonts, com a licença OFL |
| `androidx.room` | Abastecimentos e preços lidos |
| `com.google.mlkit:text-recognition` | Ler um print, com o modelo dentro do app. Declara internet; o manifesto retira a permissão |

Nenhuma outra biblioteca sem justificar por escrito o que o Android não resolve. Nenhuma pode levar `INTERNET` ao manifesto final: `checkNoNetworkPermission<Variante>` confere em todo `assemble`.

## Armadilhas do Android neste projeto

O app mira a API 37. Confirmar na documentação oficial antes de implementar.

- **Voltar.** Com `targetSdk` 36 ou mais, `onBackPressed()` deixa de ser chamado por padrão. Usar `OnBackPressedDispatcher`.
- **Tela inteira.** Conteúdo desenhado atrás das barras é obrigatório a partir do alvo 35. Tratar `systemBars`, `displayCutout` e `ime` em um lugar só, substituindo `applySystemBarInsets` e a cópia que existe em `SettingsActivity`.
- **Orientação e tamanho.** A partir do alvo 36, telas grandes ignoram a trava de orientação. O layout precisa se adaptar.
- **Tema no serviço.** `AppCompatDelegate.setDefaultNightMode` não alcança o serviço. Usar `createConfigurationContext` com `uiMode` ajustado e, por cima, `ContextThemeWrapper`.
- **Ícones das barras.** Escuros no tema claro e claros no escuro (`WindowInsetsControllerCompat`).
- **Foto.** `PickVisualMedia` não pede permissão e tem alternativa em aparelhos antigos. A permissão da URI é temporária: copiar o arquivo na hora, fora da thread principal.
- **Imagem grande.** Ler o tamanho, calcular `inSampleSize`, decodificar, aplicar a orientação EXIF, limitar a 1.280 px e gravar JPEG 85. Gravar em arquivo temporário e renomear, para nunca deixar foto pela metade.
- **Abrir o app pelo serviço.** Exige `FLAG_ACTIVITY_NEW_TASK`. Serviços de acessibilidade têm exceção para abrir telas em segundo plano; testar.
- **Processo encerrado.** Tudo que a pessoa digitou precisa voltar. Testar com "Não manter atividades" e `adb shell am kill com.tanquecerto.app`.
- **`force-stop` desliga o serviço** de acessibilidade. Não usar para testar.
- **`allowBackup="false"`** continua. Desinstalar apaga tudo o que não foi exportado em Configurações.
- **R8** está fora do escopo. A versão final é assinada com chave própria: [assinatura.md](../assinatura.md).

## Qualidade do código

- Kotlin idiomático, quatro espaços, `UpperCamelCase` e `lowerCamelCase`; IDs e estilos seguem `AGENTS.md`.
- Código e nomes em inglês, como hoje. Comentário em português, só quando explicar o **porquê**.
- Falha esperada vira estado na tela. Falha inesperada é registrada com contexto. `runCatching` sem tratar o erro não é aceito.
- `when` exaustivo sobre tipos selados, sem `else` que esconda caso novo.
- Texto em `strings.xml`, medida em `dimens.xml`, aparência em estilo. Lint sem aviso novo de texto fixo, contraste ou descrição ausente.
- Substituiu, apagou. Ao fim de cada etapa, procurar recurso sem uso (`UnusedResources` do lint).

### O que deve ter desaparecido ao final

`FuelOption`, `FuelKind`, `FuelRecommendation`, `searchImage`, `InitialWidgetPosition` como ajuste visível, `VehicleData` com nomes em `snake_case`, `AlertDialog`, `Toast` dentro do app, os layouts `layout_fuel_result`, `layout_floating_widget`, `activity_main` antigo e os estilos `Settings*` antigos, e os `bg_*` e `ic_*` sem uso.
