# Catálogo PBEV offline

`app/src/main/assets/inmetro_veiculos.json` contém versões flex com consumos válidos de etanol e gasolina na cidade e estrada, derivados das tabelas oficiais PBEV de 2009 a 2026. O campo `ano` representa a edição da tabela; o HB20X da edição 2021 aparece como `2021/2022`, conforme a publicação.

A tabela de 2009 publica valores medidos e valores ajustados entre parênteses; o catálogo usa os ajustados. As edições de 2012 e 2013 em diante mudam a ordem das colunas, respeitada na conversão.

Veículos sem os quatro consumos exigidos pelo catálogo atual não são incluídos. A base é local e pode ser atualizada a partir da [página oficial de tabelas PBEV do Inmetro](https://www.gov.br/inmetro/pt-br/assuntos/regulamentacao/avaliacao-da-conformidade/programa-brasileiro-de-etiquetagem/tabelas-de-eficiencia-energetica/veiculos-automotivos-pbe-veicular/).

`CatalogParser` valida campos obrigatórios e valores positivos finitos, devolve a lista de rejeitados e só une registros iguais em tudo. Falha ao abrir o asset é reportada como erro, e registros rejeitados são registrados no log.

## Correções de dezembro de 2026

Fonte: os PDFs das edições de 2009 a 2026 da página oficial de tabelas PBEV do Inmetro, baixados em 22/12/2026.

| Medida | Antes | Depois |
| --- | --- | --- |
| Registros | 5.197 | 5.185 |
| Grafias de marca | 30 | 24 |
| Pares marca e modelo | 514 | 263 |

Os registros de 2010 a 2026 foram localizados por script no texto dos PDFs, pelos quatro consumos e pelo texto da versão. Os 26 de 2009 foram conferidos à mão contra os valores ajustados (entre parênteses).

### Removidos (12)

- 4 sem linha correspondente na tabela: Hyundai HB20X 2021 "1.6 16V Flex Aut.", Chevrolet Onix 2022 "1.0 Flex Manual", Fiat Argo 2022 "1.0 Flex Manual" e Volkswagen Polo 2022 "1.0 MPI Flex Manual".
- 1 elétrico: CAOA Chery Arrizo 5 E 2022 (os valores são km por litro equivalente).
- 7 que ficaram iguais em tudo depois da limpeza dos nomes.

### Consumos corrigidos (4), em etanol cidade/estrada e gasolina cidade/estrada

| Registro | Correto | Causa | Fonte |
| --- | --- | --- | --- |
| GWM Haval H6 2026, HEV1 e HEV2 Flex | 10,2 / 9,0 e 15,8 / 13,0 | colunas trocadas | PDF 2026 |
| Mitsubishi L200 Triton 2016, 3.5 HPE 4x4 | 3,2 / 3,9 e 4,8 / 5,6 | colunas deslocadas | PDF 2016 |
| Volkswagen Gol 2009, 1.6 | 7,1 / 9,4 e 10,4 / 13,7 | cilindrada lida como consumo | PDF 2009 |

### Modelo recuperado (148)

A versão estava no campo do modelo. O modelo veio da mesma linha do PDF da edição do registro.

| Marca | Registros | Edições | Modelos recuperados |
| --- | --- | --- | --- |
| Chevrolet | 80 | 2017 a 2019 | Onix, Onix Joy, Prisma, Prisma Joy, Cobalt, Cruze, Montana, S10, Tracker (e variantes "Novo"/"Nova") |
| Ford | 29 | 2017 a 2019 | Ranger, Ka Hatch, Ka Sedan, New Fiesta Hatch e Sedan |
| Toyota | 23 | 2017 a 2019 | Etios Hatchback, Yaris Hatchback, Hilux Flex |
| Renault | 10 | 2010 a 2012, 2017 a 2019 | Megane, Sandero Stepway |
| Mercedes-Benz | 3 | 2017 a 2019 | Vito Tourer |
| JAC, Peugeot, VW | 1 cada | 2019, 2012, 2018 | T40, 207 HB, Golf Variant |

### Regras de nomes

- O aplicativo não converte maiúsculas: o arquivo já vem certo.
- Marcas com o nome próprio. VW e Volkswagen, e Citroen e Citroën, foram unificadas.
- Modelos: palavras com inicial maiúscula. Siglas e códigos ficam em maiúsculas (HB20X, SW4, ASX, HR-V). Exceções: up!, i20, i30, ix35.
- Marcas de ano-modelo, como "(MY19)" e "(modelo 2017)", saíram do modelo. O que distingue carroceria ou rodas foi para a versão.
- Versões ficam como publicadas, sem hífens invisíveis, com "A -6" virando "A-6" e sem a coluna de direção (E-H, H), que tinha vazado para o texto.
- Ano-modelo e direção só voltam à versão quando são o que separa dois registros de mesmo nome (106 acréscimos).
- Restam 114 nomes repetidos, em 237 registros: a tela mostra o consumo para diferenciá-los.
