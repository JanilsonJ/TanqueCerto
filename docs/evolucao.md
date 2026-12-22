# Evolução do TanqueCerto: lista de tarefas

Plano do que vem depois da versão 2.0, feito em 22/12/2026 a partir das ideias do usuário, da leitura do código e de pesquisa externa. Nada daqui está implementado.

O app é um projeto de estudo, sem plano de publicação na Play Store. Publicar continua possível no futuro, e por isso há tarefas baratas agora que evitam problema depois.

**Como usar:** marcar o item no mesmo commit que o implementa. Cada fase termina com `testDebugUnitTest`, `lintDebug` e `assembleDebug` passando e com conferência no aparelho. Tamanhos: P (pequeno), M (médio), G (grande).

## Regras que continuam valendo

- A tela só é lida depois de um toque. Nada de leitura automática para descobrir pagamento.
- Sem permissão de internet. Nenhuma tarefa das fases 0 a 4 precisa dela.
- Mudou o que é guardado ou lido: ajustar no mesmo commit a `OnboardingActivity`, a descrição do serviço, o Sobre e o README.
- Campo novo do carro entra no fim da linha do `VehicleCodec`, com teste de leitura das linhas antigas.
- Regra pura em `domain/`, com teste JVM. Estimativa é chamada de estimativa na tela.

## Decisões em aberto

- [ ] **D1.** Manter o app sem internet. *Recomendação: sim.*
- [ ] **D2.** Criar uma quarta aba, "Gastos". *Recomendação: só na fase 3; até lá, a viagem abre pelo Início.*
- [ ] **D3.** Usar Room no histórico. *Recomendação: sim, pelo volume de dados e pelo aprendizado. Hoje o projeto não usa banco, e os testes rodam sem Robolectric: a regra precisa ficar fora do banco para continuar testável.*
- [ ] **D4.** Corrigir também a estimativa sem carro, hoje fixa em 70%. *Recomendação: decidir junto com a tarefa 0.1.*

## Fase 0: respostas corretas

O consumo do catálogo é medido com gasolina de 22% de etanol. Desde 01/08/2026 a comum e a aditivada têm 32% e rendem menos, então o app hoje favorece a gasolina. A perda estimada é de 3,7%, calculada pela diferença de energia entre as misturas; não é medição.

- [ ] **0.1 Corrigir o consumo da gasolina pela mistura atual** (P)
  - [ ] Confirmar o poder calorífico usado no cálculo e registrar a fonte.
  - [ ] Confirmar se as edições antigas da tabela também usam 22%. Só a de 2026 foi conferida.
  - [ ] Deixar o percentual da mistura em um lugar só, fácil de trocar. A regra dura 180 dias, até o fim de janeiro de 2027, e pode ser prorrogada uma vez.
  - [ ] Aplicar no cálculo, sem reescrever o consumo salvo.
  - [ ] Aplicar só ao consumo vindo da tabela, nunca ao digitado. Atenção aos carros antigos sem tipo de uso salvo, cuja origem é incerta.
  - [ ] Decidir o caso da gasolina premium, que continua com 25%: o leitor a trata igual à aditivada.
  - [ ] Teste com o Onix de `dominio-e-dados.md`: o corte passa de 69,9% para cerca de 72,6%, e o limite do etanol, com gasolina a R$ 6,19, de R$ 4,32 para cerca de R$ 4,49.
- [ ] **0.2 "Como calculei"** (P): gaveta aberta pelo resultado, com consumo usado e sua origem, mistura da gasolina e data dos preços.
- [ ] **0.3 Testes automáticos a cada envio ao Git** (P): rodar testes, lint e build.
- [ ] **0.4 Terminar as conferências no aparelho** (M): lista em [redesign/etapas.md](redesign/etapas.md#resultado-em-22122026), incluindo as decisões de produto abertas ali.

**Pronto quando:** o exemplo do Onix passa nos testes, consumo digitado não muda e a tela explica de onde veio a conta.

## Fase 1: viagem e gasto estimado

- [ ] **1.1 Guardar consumo de cidade e de estrada** (M): hoje o carro guarda só um par, conforme o tipo de uso. Preencher os carros já salvos pelo catálogo quando a versão for encontrada; senão, pedir o de estrada.
- [ ] **1.2 "Com R$ 100, rodo quanto?"** (P): valor editável, resultado em km e litros para cada combustível.
- [ ] **1.3 Calculadora de viagem** (M)
  - [ ] Distância digitada, ida e volta, carro, combustível e preço (vem da última leitura).
  - [ ] Pedágio e estacionamento opcionais.
  - [ ] Total, litros e número estimado de abastecimentos.
- [ ] **1.4 Dividir entre as pessoas** (P): escolher se o motorista paga; a soma das partes precisa bater com o total, sem perder centavos.
- [ ] **1.5 Copiar e compartilhar o resumo** (P): texto pronto, pela tela de compartilhamento do Android.
- [ ] **1.6 Comparar carros da garagem** (P): na mesma viagem, do mais barato ao mais caro.
- [ ] **1.7 Gasto mensal estimado** (P): km por semana ou mês, gasto, intervalo entre abastecimentos e diferença entre etanol e gasolina.

**Pronto quando:** dá para calcular uma viagem e enviar a divisão sem digitar de novo o que o app já sabe.

## Fase 2: mais veículos e dados protegidos

Vem antes do histórico para que ele já nasça com todos os tipos de veículo e com backup.

- [ ] **2.1 Tipo de veículo** (M)
  - [ ] Motos, com cadastro à mão: a tabela do Inmetro só traz veículos leves.
  - [ ] Rever os limites: 30 km/L recusa uma moto econômica (uma CG 160 faz cerca de 41), e o tanque mínimo de 5 litros pode barrar motos pequenas.
  - [ ] Desenho próprio para moto.
- [ ] **2.2 Carros só a gasolina e a diesel** (M): cadastro com um consumo só. Sem comparação etanol × gasolina; valem viagem, gasto e histórico.
- [ ] **2.3 Exportar e importar** (M)
  - [ ] Um formato JSON com número de versão, para backup completo e para compartilhar um carro.
  - [ ] Avisar que a foto não vai no carro compartilhado.
  - [ ] Validar tudo ao importar, criar identificador novo e nunca sobrescrever um carro sem perguntar.
  - [ ] Testar o envio e a abertura pelo WhatsApp.
- [ ] **2.4 Chave de assinatura própria** (P): o projeto só usa a de desenvolvimento. Trocar de chave exige desinstalar, o que apaga os dados: fazer **depois** de 2.3, exportando antes. Guardar a chave fora do repositório e com cópia.

**Pronto quando:** exportar, desinstalar, instalar e importar devolve os mesmos carros e ajustes.

## Fase 3: histórico

- [ ] **3.1 Armazenamento dos abastecimentos** (M): data, carro, combustível, preço, litros, valor, km e tanque cheio. Incluir no backup de 2.3.
- [ ] **3.2 Botão "Abasteci"** (M): no cartão do widget e no Início, com preço, combustível e carro preenchidos. A pessoa informa litros ou valor; km é opcional.
- [ ] **3.3 Registro manual, edição e exclusão** (M)
- [ ] **3.4 Lista e totais por mês** (M): depende de D2.
- [ ] **3.5 Consumo real** (M): calculado entre dois tanques cheios do mesmo combustível. Tanque misturado fica fora da conta. Oferecer o valor para o carro, sem trocar sozinho.
- [ ] **3.6 "Esse preço está bom?"** (M): guardar as leituras anteriores e comparar com a média. O app não identifica o posto: a média é por app. Exige ajustar o texto de privacidade, que hoje fala só nos últimos preços.
- [ ] **3.7 Cashback por litro** (P): campo digitado, para comparar o preço líquido. O leitor continua ignorando textos de desconto.

**Pronto quando:** registrar um abastecimento a partir do widget leva poucos toques, e o consumo real só aparece quando há dados que o sustentem.

## Fase 4: valor no dia a dia

- [ ] **4.1 Resumo do mês** (P): quanto gastou, quanto economizou e a comparação com o mês anterior.
- [ ] **4.2 Lembrete do manual** (P): alguns manuais pedem um tanque de gasolina a cada 10.000 km (VW TSI, turbo da Stellantis, alguns Chevrolet). A pessoa liga conforme o manual do carro. Não chamar de saúde do motor: o app não tem dado para avaliar isso.
- [ ] **4.3 "Vale ir até o outro posto?"** (P): economia no abastecimento contra o custo do desvio.
- [ ] **4.4 "Etanol vale até R$ X" na tela inicial do celular** (M): para decidir olhando a placa do posto.

## Fase 5: leitor mais forte

- [ ] **5.1 Coleção de telas reais** (M): salvar exemplos só na versão de desenvolvimento e retirar dados pessoais antes de virar teste. A leitura só foi conferida em um app, em três postos.
- [ ] **5.2 Leitura pela posição na tela** (G): atacar preços em colunas e preço antes do nome do combustível, que hoje falham.
- [ ] **5.3 Teste de leitura por print** (M): medir o acerto com prints reais antes de decidir. O ML Kit funciona offline, mas soma cerca de 4 MB por arquitetura e traz a permissão de internet, que teria de ser removida do manifesto final.
- [ ] **5.4 Enviar print para comparar** (M): só se 5.3 der resultado confiável, sempre com conferência dos preços.

## O que não fazer

| Ideia | Motivo |
| --- | --- |
| Baixar a tabela do Inmetro pelo app | O catálogo ocupa cerca de 47 KB compactado. A fonte é PDF, com endereços irregulares e erros corrigidos à mão. Exigiria internet e servidor. Atualizar junto com o app |
| Registrar pagamento automaticamente | Exigiria ler a tela sem toque |
| Diagnóstico de saúde do motor | Preço e litros não revelam o estado do motor. Virou a tarefa 4.2 |
| Mapa de preços, conta na nuvem e rota automática | Exigem internet |
| Rastreamento por GPS | Permissão invasiva para pouco ganho |
| Controle completo de manutenção | Drivvo e Fuelio já atendem |
| Migrar as telas para Compose | Refaz trabalho pronto sem ganho para quem usa |
| GNV e elétricos | Unidades e contas diferentes. Rever se houver necessidade real |

## Se um dia for publicar

- [ ] Rever as regras na data: as abaixo são de 22/12/2026.
- [ ] Conta pessoal nova: teste fechado com 12 pessoas por 14 dias.
- [ ] Declaração e vídeo do uso do serviço de acessibilidade.
- [ ] Verificação de desenvolvedor, que o Google prevê ampliar em 2027 também para quem instala o APK direto. Instalar por cabo continua livre.

## Fontes

- [Tabela PBEV 2026](https://www.gov.br/inmetro/pt-br/assuntos/regulamentacao/avaliacao-da-conformidade/programa-brasileiro-de-etiquetagem/tabelas-de-eficiencia-energetica/veiculos-automotivos-pbe-veicular/mascara-pbev-2026_19_jan-rev01.pdf): gasolina de referência com 22% de etanol.
- [ANP, gasolina com 32% de etanol](https://www.gov.br/anp/pt-br/canais_atendimento/imprensa/noticias-comunicados/e32-gasolina-com-32-de-etanol-passa-a-valer-temporariamente-a-partir-de-amanha-1-8): vigência, prazo e gasolina premium.
- [AutoPapo, manuais que pedem gasolina](https://autopapo.com.br/noticia/alternar-combustivel-motor-flex/): matéria de março de 2025 que cita os manuais. Conferir no manual do carro.
- [Webmotors, consumo da CG 160](https://www.webmotors.com.br/wm1/motos/compensa-rodar-moto-etanol-flex/): teste da revista, não dado oficial.
- [ML Kit, leitura de texto](https://developers.google.com/ml-kit/vision/text-recognition/android) e [remoção da permissão de internet](https://github.com/Harkfosho/hindsight/pull/8): a segunda é relato de outro projeto, não orientação do Google.
- [Teste fechado](https://support.google.com/googleplay/android-developer/answer/14151465), [uso da acessibilidade](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en) e [verificação de desenvolvedor](https://android-developers.googleblog.com/2026/03/android-developer-verification-rolling-out-to-all-developers.html).
