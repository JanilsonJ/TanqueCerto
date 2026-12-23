# Coleção de telas

Telas de apps de posto guardadas como teste do leitor de preços. Cada arquivo de `app/src/test/resources/screens/` é um teste: basta pôr o arquivo na pasta.

## O que é guardado

Só a versão de desenvolvimento colhe telas, e só quando:

1. o registro detalhado está ligado (Sobre, sete toques na versão); e
2. a pessoa toca no botão flutuante ou em "Ler de novo".

O código que grava está em `app/src/debug`. A versão final tem uma implementação vazia (`app/src/release`).

Antes de gravar, `SampleAnonymizer` troca tudo que o leitor não entende. É uma lista do que **fica**:

| Fica | Vira |
| --- | --- |
| Combustíveis, palavras de preço, desconto, unidades | — |
| Número com cara de preço do litro, sozinho ou ao lado do combustível | — |
| Qualquer outra palavra: posto, rua, pessoa, placa, e-mail | `aaa` |
| Qualquer outro número: CPF, telefone, saldo, total, distância | Noves (`999.999`), ou zeros se for menor que R$ 1,00 |

Ficam também a posição de cada texto, o pacote do app e a data. São guardadas as 50 últimas telas, em `files/screen_samples` do app. Nada vai para o log nem sai do aparelho.

## Colher

Com a versão de desenvolvimento instalada e o registro detalhado ligado, abra a tela do posto, toque no botão e copie os arquivos:

```powershell
adb shell run-as com.tanquecerto.app ls files/screen_samples
cmd /c "adb exec-out run-as com.tanquecerto.app cat files/screen_samples/tela-2026-12-22-10-00-00-000.json > tela.json"
```

O `cmd /c` é de propósito: o redirecionamento do PowerShell 5.1 regrava o texto e estraga os acentos. Tire também uma captura de tela, só para conferir os preços: **ela não vai para o repositório**.

Para apagar as telas do aparelho:

```powershell
adb shell run-as com.tanquecerto.app rm -r files/screen_samples
```

## Conferir

1. **Dados pessoais.** Leia todos os textos. O anonimizador não percebe um valor pessoal entre R$ 1,00 e R$ 15,00 sem nada ao lado que diga o que ele é, como um saldo solto. Troque por `9,99`.
2. **App.** O pacote identifica a rede. Apague o campo `app` se ela não puder aparecer no repositório.
3. **Preços.** Compare `lido` com a captura de tela. `lido` é o que o leitor achou, e pode estar errado.

## Transformar em teste

1. Dê ao arquivo um nome que diga o que a tela tem de especial, como `lista-com-preco-antes-do-nome.json`.
2. Preencha `esperado` com o que **uma pessoa** vê na tela, e apague `lido`. Tela que não deve ser lida tem `"esperado": {}`.
3. Escreva em `descricao` o que ela testa.
4. Rode os testes:

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.tanquecerto.app.sampling.*"
```

O teste falha se faltar `esperado`, se a leitura for diferente dele ou se o anonimizador ainda tiver algo a tirar.

## Formato

```json
{
  "origem": "aparelho",
  "descricao": "Preço normal e promocional na mesma linha.",
  "data": "2026-12-22",
  "textos": [
    { "texto": "ETANOL COMUM", "caixa": [40, 900, 420, 950] },
    { "texto": "4.44", "caixa": [700, 900, 800, 950] },
    { "texto": "3.67", "caixa": [860, 900, 960, 950] }
  ],
  "esperado": {
    "ETHANOL": [{ "normal": "4,44", "promocional": "3,67" }]
  }
}
```

| Campo | Conteúdo |
| --- | --- |
| `origem` | `aparelho` (colhida) ou `sintetica` (montada à mão) |
| `descricao` | O que a tela testa. Obrigatória nas sintéticas |
| `app`, `data` | Opcionais |
| `textos` | Na ordem da árvore. `caixa` é esquerda, topo, direita e base, em pixels, como o Android informa: cortada na borda da lista e invertida fora dela. Sem ela, a posição é desconhecida |
| `esperado` | Por combustível (nomes de `Fuel`), as cotações na ordem da tela |

As sintéticas "inspiradas em layout real" reproduzem só a disposição vista em capturas públicas de lojas de apps, medida na imagem. A ordem dos textos nelas é suposta: a árvore de verdade pode ser outra, e só uma tela colhida confirma.
