# SpermTraceJ · Métodos e limitações

**Versão 0.9.0 · Português**

[Manual do usuário](User_Manual_PT.md) · [English](Methods_EN.md)

Este documento complementa o manual de uso com informações para a interpretação científica e a reprodutibilidade.

## Capacidades e limites

A proposta assistida requer uma imagem única RGB de 24 bits, calibração válida e perfil compatível confirmado. Os limites, quando usados, orientam a segunda passagem da estratégia oval quando a primeira proposta tem área fora da faixa. As medidas aceitas podem ficar fora dessa faixa. As estratégias não ovais não usam essa segunda passagem. Em Assistida por médias, basta ao menos uma média positiva com unidade correta, fixada no perfil. O modo não exige mínimos ou máximos.

| Estratégia | Disponibilidade e evidência |
|---|---|
| Oval | Estratégia de produto com maior experiência de uso. Demonstrações em condições específicas. |
| Arredondada e alongada não filiforme | Estratégias experimentais. Cada contexto exige avaliação própria. |
| Curvada, com gancho, filiforme, complexa ou indeterminada | Desenho manual. A alternativa oval exige escolha explícita e continua experimental, sem método especializado para essas formas. |
| mean-v1 / mean-v2 | Revisões históricas mantêm mean-v1 se fixado. mean-v2 combina evidência de borda e orientação por médias, com refinamento adicional na estratégia oval quando aplicável. |
| contrast-v1 | Forma e contraste, experimental, com perfil compatível e escala. Pode dispensar referência bibliográfica. |
| Auto Lote | Ajuste cromático de imagens do lote. A detecção de campo inteiro e a medição automática de todas as células estão fora deste escopo. |

Eosina-Nigrosina e Rosa Bengala têm demonstrações de combinações específicas. Cadastro e configuração não demonstram desempenho por espécie, preparo, forma ou coloração. Em **Rosa Bengala, cabeças pouco coradas podem produzir contornos incompletos ou nenhuma proposta**. Revise individualmente. Delimite manualmente os alvos elegíveis quando a proposta falhar e registre recusas, correções e exclusões segundo o protocolo. Uma recusa não indica ausência de célula, medida zero nem amostragem aleatória.

## Método de mensuração e rastreabilidade

A área é a contagem raster do interior da ROI, multiplicada pelo quadrado da escala. O perímetro vem do comprimento da borda da ROI no ImageJ, convertido pela escala. O comprimento usa uma corda interna contínua pelo método HeadChords, com direção manual quando registrada. A largura usa a maior corda interna perpendicular, com guia quando registrado. A escala válida em µm/px produz área em µm² e comprimentos em µm. Resultados em pixels ficam identificados separadamente.

Contorno inválido impede a mensuração. Eixo inválido ou indisponível pode deixar comprimento ou largura ausentes mesmo quando área e perímetro estão disponíveis. Medida ausente fica vazia. Revise o contorno e confira os denominadores de cada variável, as exclusões e a unidade descritiva. Número de células não equivale ao número de amostras biologicamente independentes. Os parâmetros e os ajustes registrados por imagem não garantem reprodução algorítmica exata de uma proposta antiga. Preserve o contorno aceito, os originais e os backups. Evite regravar arquivos atuais com versões antigas.

## Uso em demonstrações e artigos

A versão demonstra funções de delineamento manual e assistido com revisão humana. A qualidade depende da imagem e do contexto. A validação científica para uma combinação e protocolo exige avaliação própria. Vincule alegações, tutoriais, figuras e medidas à versão nominal congelada e ao protocolo autorizado. As imagens do artigo e os conjuntos reservados à avaliação permanecem separados do ajuste e do treinamento.

