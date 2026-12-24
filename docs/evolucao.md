# Evolução do TanqueCerto

O que falta depois da versão 0.4. Item feito sai da lista.

O app nunca foi publicado. O que os documentos chamam de 2.0 e 3.0 são versões internas anteriores; a numeração passou a 0.4 (`versionCode` 1) em 23/12/2026. Onde uma delas ainda estiver instalada, a 0.4 final só entra depois de desinstalar: exportar o backup antes.

- [ ] **Conferir a mistura da gasolina até 28/01/2027.** Os 32% de etanol são temporários; sem prorrogação, voltam a 30%. Se mudar, ajustar `FuelRules.PUMP_ETHANOL_SHARE`, os testes e o [documento](dominio-e-leitor.md#mistura-da-gasolina).
- [ ] **Guardar a chave de assinatura e a senha fora do computador.** Sem elas, só dá para atualizar o app desinstalando, o que apaga os dados. Ver [assinatura.md](assinatura.md).

## Depende do usuário

- [ ] **Confirmar três escolhas** feitas por recomendação, todas fáceis de reverter:
  - o ícone, uma gota com sinal de certo;
  - a aditivada só gera um aviso, e a melhor opção é sempre a de menor custo por km;
  - o veículo recém-cadastrado passa a ser o que está em uso.
- [ ] **Usar no posto** e dizer se os dois toques são confortáveis.

## Não conferido

Não foi visto funcionando no aparelho. Só o caso do Chrome, abaixo, é uma falha observada, ainda sem causa apurada. A 3.0 foi conferida em um Galaxy Note 10+ com Android 12; em Android mais novo (17, em um Galaxy S24+), só a 2.0.

**Aparelho e sistema**

- Android 13 ou mais novo, com as telas da 3.0.
- TalkBack: a ordem de leitura e a fala. No widget e no cadastro, o usuário dispensou.
- Tela dividida, e idioma da direita para a esquerda (árabe, hebraico).
- Aviso passageiro com fonte por volta de 150%.
- Passagem para um celular novo: a cópia do Android está bloqueada no app, mas não foi testada com dois aparelhos.

**Leitura e widget**

- O leitor atual em um app de posto real. O que ele não lê está em [limites conhecidos](dominio-e-leitor.md#limites-conhecidos). Em um teste, o cartão não achou os preços de uma página aberta no Chrome.
- Widget parado: a chave ligada com o serviço encerrado pelo Android.
- Toque no widget da tela inicial com ele colocado de verdade, inclusive com o menu aberto. O caminho foi testado por um disparo equivalente, antes das últimas correções.
- Print compartilhado com uma gaveta aberta no app.

**Telas e dados**

- Restauração interrompida no meio e aba salva por versão antiga: só têm teste automático.
- Exportação que termina com o menu aberto.
- Garagem: "só um trecho" (tem teste) e a etiqueta "Em uso" sobre uma foto.
- Gastos: skeleton e tela de erro.

## Limites conhecidos do widget

- Com o cartão aberto em tela dividida, pôr o cashback no app e depois digitar lá outros preços faz o cartão regravar a leitura dele sem o cashback. Corrigir um preço no cartão depois do cashback deixa duas linhas no histórico.
- Com o celular deitado e o teclado aberto, a base dos campos de correção pode ficar cortada.

## Se for publicar na Play Store

- [ ] Rever as regras vigentes.
- [ ] Fazer o teste fechado: 12 pessoas por 14 dias, se a conta for pessoal e nova.
- [ ] Enviar a declaração e o vídeo do uso da acessibilidade.
- [ ] Fazer a verificação de desenvolvedor.
