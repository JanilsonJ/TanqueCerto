# Catálogo PBEV offline

`app/src/main/assets/inmetro_veiculos.json` contém versões flex com consumos válidos de etanol e gasolina na cidade e estrada, derivados das tabelas oficiais PBEV de 2009 a 2026. O campo `ano` representa a edição da tabela; o HB20X da edição 2021 aparece como `2021/2022`, conforme a publicação.

A tabela de 2009 publica valores medidos e valores ajustados entre parênteses; o catálogo usa os ajustados. As edições de 2012 e 2013 em diante mudam a ordem das colunas, respeitada na conversão.

Veículos sem os quatro consumos exigidos pelo catálogo atual não são incluídos. A base é local e pode ser atualizada a partir da [página oficial de tabelas PBEV do Inmetro](https://www.gov.br/inmetro/pt-br/assuntos/regulamentacao/avaliacao-da-conformidade/programa-brasileiro-de-etiquetagem/tabelas-de-eficiencia-energetica/veiculos-automotivos-pbe-veicular/).

`CatalogParser` valida campos obrigatórios e valores positivos finitos, devolve a lista de rejeitados e só une registros iguais em tudo. Falha ao abrir o asset é reportada como erro, e registros rejeitados são registrados no log.

## Conferência

São 5.185 registros, conferidos com os PDFs das edições de 2009 a 2026 baixados da página oficial em 22/12/2026. Os de 2010 a 2026 foram localizados por script no texto dos PDFs, pelos quatro consumos e pelo texto da versão. Os 26 de 2009 foram conferidos à mão contra os valores ajustados.

Registro sem linha correspondente na tabela foi retirado, e consumo com coluna trocada na conversão foi corrigido pelo PDF.

## Regras de nomes

- O aplicativo não converte maiúsculas: o arquivo já vem certo.
- Marcas com o nome próprio. VW e Volkswagen, e Citroen e Citroën, foram unificadas.
- Modelos: palavras com inicial maiúscula. Siglas e códigos ficam em maiúsculas (HB20X, SW4, ASX, HR-V). Exceções: up!, i20, i30, ix35.
- Marcas de ano-modelo, como "(MY19)" e "(modelo 2017)", saíram do modelo. O que distingue carroceria ou rodas foi para a versão.
- Versões ficam como publicadas, sem hífens invisíveis, com "A -6" virando "A-6" e sem a coluna de direção (E-H, H), que tinha vazado para o texto.
- Ano-modelo e direção só voltam à versão quando são o que separa dois registros de mesmo nome (106 acréscimos).
- Restam 114 nomes repetidos, em 237 registros: a tela mostra o consumo para diferenciá-los.
