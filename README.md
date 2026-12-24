<div align="center">

# TanqueCerto

**Controle de combustível para carro e moto: quanto você gasta, quanto o veículo consome e o que vale mais na hora de abastecer.**

[![Verificação](https://github.com/JanilsonJ/TanqueCerto/actions/workflows/verificacao.yml/badge.svg)](https://github.com/JanilsonJ/TanqueCerto/actions/workflows/verificacao.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-nativo-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Claude Code](https://img.shields.io/badge/codifica%C3%A7%C3%A3o-100%25%20assistida%20por%20IA-0B5563)

<a href="docs/imagens/demonstracao.mp4"><img src="docs/imagens/demonstracao.gif" width="760" alt="Um toque lê os preços no app do posto, o abastecimento é registrado e o total do mês é atualizado"></a>

**[⬇ Baixar o APK](https://github.com/JanilsonJ/TanqueCerto/releases)** · **[▶ Ver o vídeo completo (41 s)](docs/imagens/demonstracao.mp4)**

</div>

> **Projeto de portfólio, concluído na versão 0.4.** Não está na Play Store e não há novas versões previstas. As imagens usam um posto e dados fictícios.
>
> **Leitura automática da tela bloqueada.** O botão flutuante do vídeo está no código, mas desativado: o Android pode impedir a instalação, por arquivo, de um app que declara um serviço de acessibilidade. [Como reativar](#compilar).

## Objetivo

Combustível é um gasto frequente e difícil de acompanhar: o preço muda, o consumo real raramente é o da tabela, e as contas ficam para depois. O TanqueCerto reúne isso em um só lugar e usa os dados do próprio veículo para responder a três perguntas:

- **Quanto estou gastando?** Abastecimentos, total do mês, preço médio e economia.
- **Quanto meu veículo consome de verdade?** Medição entre tanques cheios, comparada com a do cadastro.
- **Qual é a melhor escolha agora?** Combustível mais barato por km, preço frente à média, custo de uma viagem e se vale ir até outro posto.

Funciona sem internet, sem conta e sem anúncios.

## Recursos

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/imagens/gastos.webp" width="190" alt="Gastos do mês, com gráfico e divisão por combustível"><br><b>Gastos</b><br>Total do mês, economia e divisão por combustível.</td>
    <td align="center" width="25%"><img src="docs/imagens/garagem.webp" width="190" alt="Garagem com o consumo do cadastro ao lado do medido"><br><b>Garagem</b><br>Carros e motos, com o consumo cadastrado e o medido.</td>
    <td align="center" width="25%"><img src="docs/imagens/viagem.webp" width="190" alt="Custo de uma viagem de 860 km dividido entre duas pessoas"><br><b>Viagem</b><br>Custo com pedágio e estacionamento, dividido entre as pessoas.</td>
    <td align="center" width="25%"><img src="docs/imagens/historico.webp" width="190" alt="Gráfico do histórico de preços do etanol"><br><b>Histórico</b><br>O último preço comparado com a média recente.</td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="docs/imagens/widget.webp" width="190" alt="Cartão flutuante sobre o app do posto"><br><b>No app do posto</b> (bloqueado)<br>Um toque no botão flutuante lê os preços da tela.</td>
    <td align="center" width="25%"><img src="docs/imagens/resultado.webp" width="190" alt="Resultado com o custo por km de cada combustível"><br><b>Comparação</b><br>Custo por km no seu veículo, com a conta aberta.</td>
    <td align="center" width="25%"><img src="docs/imagens/desvio.webp" width="190" alt="Cálculo mostra que ir até o outro posto economiza R$ 6,29"><br><b>Desvio</b><br>Se o outro posto compensa, já contando o combustível até lá.</td>
    <td align="center" width="25%"><img src="docs/imagens/inicio.webp" width="190" alt="Início com a comparação e seis atalhos"><br><b>Início</b><br>Os cálculos do dia a dia a um toque.</td>
  </tr>
</table>

Os preços podem ser digitados ou lidos de um print. A leitura direta da tela do app do posto está bloqueada. Há ainda quanto um valor rende em km, estimativa de gasto por mês, lembrete do tanque de gasolina, widget para a tela inicial, temas claro e escuro e backup em arquivo.

## Destaques técnicos

- **Leitor de preços próprio.** Interpreta o texto da tela pela ordem e pela posição e concilia as duas leituras. Na dúvida, descarta: preço errado é pior que nenhum.
- **Privacidade conferida na compilação.** O texto lido, de um print ou da tela, não é guardado. O app não tem permissão de internet, e o build falha se uma biblioteca a trouxer de volta.
- **Conta ajustada ao posto.** A tabela do Inmetro mede com 22% de etanol na gasolina; a dos postos tem 32%. O consumo da tabela é corrigido por uma estimativa, e "Como calculei" mostra isso.
- **Catálogo no app.** São 5.185 registros de carros flex, das edições de 2009 a 2026 do PBEV, do Inmetro. Motos e carros de outros motores têm o consumo informado à mão.
- **Dados tratados com cuidado.** Migrações do banco testadas, e um backup que confere o arquivo antes de gravar e desfaz se algo falhar.
- **Regras separadas do Android.** O domínio é Kotlin puro, coberto por 1.107 testes que rodam sem aparelho.
- **Texto que não quebra.** As telas escolhem entre linhas e colunas medindo as palavras, pensadas para fonte a 200% e telas de 320 dp.

## Tecnologias

| Área | Uso |
| --- | --- |
| Linguagem e interface | Kotlin, Views em XML com view binding, Material Components |
| Leitura da tela | `AccessibilityService`, com botão e cartão sobrepostos (código mantido, bloqueado no manifesto) |
| Leitura de prints | ML Kit Text Recognition, com o modelo dentro do app |
| Dados | Room e `SharedPreferences`, só no aparelho |
| Qualidade | JUnit, testes instrumentados, Android Lint e GitHub Actions |

## Desenvolvimento com IA

A codificação foi 100% assistida por IA, com o [Claude Code](https://claude.com/claude-code). A definição do produto, as decisões e a validação no aparelho foram do autor.

O método está no repositório: [CLAUDE.md](CLAUDE.md) e [AGENTS.md](AGENTS.md) trazem as instruções e os limites dados à IA, e [docs/](docs/) registra as regras que o código precisa seguir.

**Como a ideia mudou.** O projeto começou como FuelFloat, um botão flutuante que só comparava etanol e gasolina em outros apps. Com a garagem, o registro de abastecimentos, o consumo medido e os cálculos de viagem e desvio, virou um controle de combustível completo, e a comparação passou a ser um dos recursos.

## Instalar

1. No celular, com Android 8.0 ou mais novo, abra a página de [Releases](https://github.com/JanilsonJ/TanqueCerto/releases) e baixe o arquivo `.apk`.
2. Abra o arquivo e, se o Android pedir, permita que o navegador instale apps.
3. Se o Play Protect oferecer a verificação do app, aceite e continue.

O app não tem permissão de internet: os dados ficam só no celular.

## Compilar

Requer JDK 17 e o Android SDK.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Reativar o botão flutuante:** tire do comentário o serviço `FuelCalculatorAccessibilityService`, no fim de `app/src/main/AndroidManifest.xml`, e instale por `adb`. Por arquivo, o Play Protect pode bloquear a instalação. Depois, toque em **Ligar** no Início, aceite a divulgação e ative o TanqueCerto na Acessibilidade. Depois, escolha os apps em **Onde o widget aparece**. Se o Android mostrar "Configuração restrita", a tela de ativação explica como liberar.

## Limitações

- **Botão flutuante bloqueado:** o app mostra a função como bloqueada e explica o motivo. Os três itens seguintes só valem com ela reativada.
- **Leitura da tela:** depende de como cada app de posto monta a página. O leitor atual foi conferido com posto simulado, não com um app real, e em um teste não achou os preços de uma página no Chrome. [Outros casos conhecidos](docs/dominio-e-leitor.md#limites-conhecidos).
- **Proteção Avançada do Android 17:** bloqueia o botão flutuante. Digitar e usar um print continuam funcionando.
- **Apps de banco:** alguns não abrem com um serviço de acessibilidade ativo. O menu do app tem a chave para desligá-lo.
- **Mistura da gasolina:** os 32% de etanol valem até o fim de janeiro de 2027. Se mudarem, a conta precisa de ajuste no código.
- **Backup sem senha:** quem tiver o arquivo lê o que está nele.
- **Não conferido no aparelho:** TalkBack, tela dividida, idiomas da direita para a esquerda e passagem para um celular novo.

## Documentação

- [Domínio e leitor](docs/dominio-e-leitor.md): cálculo, leitura de preços, armazenamento e backup.
- [Design system](docs/design-system.md): cores, tipografia, componentes e acessibilidade.
- [Sobreposições](docs/overlay-maintenance.md): botão, cartão flutuante e widget da tela inicial.
- [Catálogo do Inmetro](docs/inmetro-pbev-data.md) e [coleção de telas de teste](docs/colecao-de-telas.md).

A fonte Figtree é distribuída sob a licença OFL, incluída em `app/src/main/assets/licenses`.
