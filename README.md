# TanqueCerto

Aplicativo Android nativo que compara preços de combustíveis a partir do texto da tela aberta em apps escolhidos. O usuário seleciona um veículo e o consumo (com dados PBEV offline ou cadastro manual); ao tocar no widget, o TanqueCerto lê a tela sob demanda, permite revisar os valores e estima qual combustível oferece menor custo considerando o consumo informado.

## Requisitos

- JDK 17
- Android SDK instalado
- Android 8.0 (API 26) ou superior

## Compilar e validar

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

O APK de debug fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Configuração no aparelho

1. Na primeira abertura, leia a tela de ativação e toque em **Concordo, abrir Acessibilidade**.
2. Ligue o TanqueCerto (em aparelhos Samsung, dentro de **Aplicativos instalados**). O app volta sozinho.
3. Escolha os apps em que o widget pode aparecer (o PostoAki é detectado automaticamente).
4. Selecione ou cadastre um veículo e calibre os consumos, se necessário.
5. Abra um app monitorado e toque no widget para comparar os preços da tela.

A acessibilidade é a única permissão especial: o widget é desenhado pelo próprio serviço, sem "Exibir sobre outros apps".

### Limitações da ativação

- **APK instalado manualmente:** o Android pode exibir "Configuração restrita". Libere em Informações do app > ⋮ > Permitir configurações restritas. A tela de ativação explica esse passo.
- **Serviço ligado mas parado:** após reinstalar o app, o Android pode manter a chave ligada sem rodar o serviço. O app avisa e pede para desligar e ligar.
- **Apps de banco:** alguns bloqueiam o acesso quando há um serviço de acessibilidade ativo de app instalado fora da Play Store. Use **Desativar widget** na tela inicial antes de abrir o banco e reative depois.
- **Proteção Avançada (Android 17):** bloqueia serviços de acessibilidade de apps que não são ferramentas de acessibilidade, caso deste.

A leitura de tela acontece somente após o toque no botão flutuante ou em “Ler de novo”. Os últimos preços lidos ou digitados ficam salvos só no celular, com o horário e o app em que foram obtidos; o restante do texto da tela não é guardado. O app mantém os dados no aparelho e não declara a permissão de internet. Para diagnóstico local use `adb logcat -s FUEL_PARSER`.

## Arquitetura

O projeto é um único módulo Android, organizado por responsabilidades dentro do namespace `com.tanquecerto.app`:

- `MainActivity`: coordena a tela e a seleção de apps/veículos.
- `OnboardingActivity` e `AccessibilityAccess`: divulgação, consentimento, ativação e estado do serviço.
- `FuelCalculatorAccessibilityService`: integra eventos de acessibilidade e gerencia as sobreposições.
- `domain/`: modelos, leitor de preços, comparação tipada e validação do que é digitado, sem dependências Android.
- `data/`: carros (`VehicleStore`, `VehicleCodec`), ajustes, última leitura e fotos.
- `data/catalog/`: leitura e busca no catálogo PBEV incluído em `assets`.
- `ui/common/Formatters`: números no formato pt-BR.
- `res/layout`, `res/drawable` e `res/values`: apresentação e recursos Android.
- `app/src/test`: testes JVM das regras de cálculo e parsing.

Detalhes de manutenção do widget estão em [docs/overlay-maintenance.md](docs/overlay-maintenance.md), e a origem/formato do catálogo em [docs/inmetro-pbev-data.md](docs/inmetro-pbev-data.md).
