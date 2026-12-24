# TanqueCerto

Aplicativo Android nativo que compara preços de combustíveis a partir do texto da tela aberta em apps escolhidos. O usuário cadastra o carro ou a moto (pela tabela PBEV incluída no app ou à mão); ao tocar no botão flutuante, o TanqueCerto lê a tela sob demanda, permite corrigir os preços e mostra qual combustível custa menos por km nesse veículo. Os preços também podem ser digitados ou vir de um print, compartilhado de outro app ou escolhido na galeria e sempre conferido antes de comparar.

Pelos atalhos do Início:

- **Quanto rodo:** litros e km que um valor em reais rende com os últimos preços.
- **Custo de viagem:** com pedágio, estacionamento, divisão entre as pessoas e comparação entre os veículos da garagem.
- **Gasto por mês:** estimado a partir dos km rodados.
- **Vale o desvio?:** se compensa ir até outro posto, descontado o combustível gasto no caminho.
- **Histórico de preços:** as comparações dos últimos 180 dias, com um gráfico dos últimos 90 e a média de cada combustível.

Na aba Gastos, registra abastecimentos e mostra o total de cada mês em um gráfico, com a média, o preço por litro, a economia estimada e a divisão por combustível, de todos os veículos ou de um só. Na Garagem, mostra o consumo real do veículo em uso, medido entre dois tanques cheios, ao lado do cadastrado. Em veículo flex, pode lembrar de encher o tanque com gasolina a cada tantos km, para quem tem um manual que pede isso; a contagem usa só o que foi registrado.

Na tela inicial do celular, um widget mostra até quanto pagar no etanol com o último preço da gasolina.

Em **Configurações > Seus dados**, dá para exportar um arquivo JSON com veículos, fotos, abastecimentos, histórico de preços, ajustes e apps escolhidos, e restaurá-lo, juntando ou substituindo. A última comparação fica de fora. Um veículo da garagem pode ser compartilhado sozinho, sem foto e sem abastecimentos. **O arquivo não tem senha:** quem o tiver lê o que está nele.

## Requisitos

- JDK 17
- Android SDK instalado
- Android 8.0 (API 26) ou superior

## Compilar e validar

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

O APK de debug fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Configuração no aparelho

1. No **Início**, toque em **Ligar**, no cartão do widget, leia a tela de ativação e toque em **Concordo, abrir Acessibilidade**.
2. Ligue o TanqueCerto (em aparelhos Samsung, dentro de **Aplicativos instalados**). O app volta sozinho.
3. Na aba **Garagem**, cadastre o carro e confira os consumos.
4. No menu do alto da tela, em **Onde o widget aparece**, escolha os apps (os da rede PostoAki são detectados automaticamente).
5. Abra um app monitorado e toque no botão flutuante.

A acessibilidade é a única permissão especial: o widget é desenhado pelo próprio serviço, sem "Exibir sobre outros apps".

### Limitações da ativação

- **APK instalado manualmente:** o Android pode exibir "Configuração restrita". Libere em Informações do app > ⋮ > Permitir configurações restritas. A tela de ativação explica esse passo.
- **Serviço ligado mas parado:** após reinstalar o app, o Android pode manter a chave ligada sem rodar o serviço. O app avisa e pede para desligar e ligar.
- **Apps de banco:** alguns bloqueiam o acesso quando há um serviço de acessibilidade ativo de app instalado fora da Play Store. Desligue a chave do widget no menu de atalhos, no alto da tela, antes de abrir o banco e religue depois.
- **Proteção Avançada (Android 17):** bloqueia serviços de acessibilidade de apps que não são ferramentas de acessibilidade, caso deste.

A leitura de tela acontece somente após o toque no botão flutuante ou em “Ler de novo”. Um print é lido no próprio aparelho, pelo ML Kit com o modelo incluído no app, e nem a imagem nem o texto dela são guardados. Os últimos preços lidos ou digitados ficam salvos no celular, com o horário e o app em que foram obtidos. Os preços lidos, digitados ou de um print também ficam em um histórico de comparações de até 180 dias, com a data e a origem. Os lidos da tela do posto, e só eles, servem ainda para dizer se um preço está abaixo ou acima da média daquele app. Esses dois históricos podem ser apagados em Histórico de preços, no Início; a última comparação fica. O restante do texto da tela não é guardado. Os dados só saem do aparelho quando a pessoa exporta um backup ou compartilha um veículo. O app não declara a permissão de internet: as que o ML Kit traz são retiradas no manifesto, o envio de estatísticas dele é desligado e a tarefa `checkNoNetworkPermission<Variante>`, que roda em todo `assemble`, falha se alguma voltar. Para diagnóstico local, ligue o registro detalhado (sete toques na versão, em Sobre) e use `adb logcat -s FUEL_PARSER`.

## Arquitetura

O projeto é um único módulo Android, organizado por responsabilidades dentro do namespace `com.tanquecerto.app`:

- `FuelCalculatorAccessibilityService`: eventos de acessibilidade, app na frente e ciclo de vida. `AccessibilityAccess`: estado do serviço.
- `overlay/`: botão flutuante, cartão de resultado e leitura da tela depois do toque.
- `ui/main/`, `ui/home/`, `ui/expenses/`, `ui/garage/`: as três abas e o menu do cabeçalho. `ui/settings/`: Configurações. `ui/result/`, `ui/history/`: resultado da comparação e histórico de preços. `ui/vehicle/`, `ui/trip/`, `ui/backup/`, `ui/apps/`, `ui/onboarding/`, `ui/about/`: cadastro, viagem, restauração, apps monitorados, ativação e Sobre.
- `ui/screenshot/`: leitura de preços de um print (`domain/ScreenshotParser` conserta os erros do reconhecimento). `launcherwidget/`: widget da tela inicial.
- `ui/common/`: componentes, desenho do carro, formatação e insets.
- `domain/`: modelos, comparação tipada e validação do que é digitado, sem dependências Android. `domain/reading/`: leitor de preços da tela. `domain/history/`: abastecimentos, consumo real, economia, média e histórico de preços, comparações, desvio e lembrete da gasolina. `domain/backup/`: formato do backup.
- `data/`: carros (`VehicleStore`, `VehicleCodec`), ajustes, última leitura e fotos. `data/history/`: banco dos abastecimentos, dos preços lidos e das comparações. `data/backup/`: exportação e restauração. `data/catalog/`: catálogo PBEV incluído em `assets`.
- `app/src/test`: testes JVM. `app/src/androidTest`: testes no aparelho. `app/src/debug`: catálogo de componentes e coleta de telas, só na versão de desenvolvimento.

Documentos:

- [Design system](docs/design-system.md): cores, letras, medidas, componentes, movimento, UX e acessibilidade.
- [Domínio e leitor](docs/dominio-e-leitor.md): cálculo, leitura de preços, armazenamento, histórico e backup.
- [Sobreposições](docs/overlay-maintenance.md): cartão, botão flutuante e widget da tela inicial.
- [Catálogo do Inmetro](docs/inmetro-pbev-data.md), [coleção de telas](docs/colecao-de-telas.md) e [assinatura do app](docs/assinatura.md).
- [Evolução](docs/evolucao.md): o que falta e o que não foi conferido.

A fonte Figtree é distribuída sob a licença OFL, incluída em `app/src/main/assets/licenses`.
