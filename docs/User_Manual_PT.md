# SpermTraceJ · Manual do usuário

**Versão 0.9.0 · Português**  
Idealização de Josye Bianca Santos. Desenvolvimento com assistência do ChatGPT.

[English](User_Manual_EN.md) · [Página principal](../README.md) · [Métodos e limitações](Metodos_PT.md)

## Sumário

1. [Instalação e requisitos](#1-instalação-e-requisitos)
2. [Interface, imagens e calibração](#2-interface-imagens-e-calibração)
3. [Primeira mensuração manual](#3-primeira-mensuração-manual)
4. [Espécies, colorações e projetos](#4-espécies-colorações-e-projetos)
5. [Detecção assistida](#5-detecção-assistida)
6. [Revisão e edição](#6-revisão-e-edição)
7. [Relatórios Morfométricos](#7-relatórios-morfométricos)
8. [Exportação e conservação dos dados](#8-exportação-e-conservação-dos-dados)
9. [Limitações e métodos científicos](#9-limitações-e-métodos-científicos)
10. [Perguntas frequentes](#10-perguntas-frequentes)
11. [Suporte](#11-suporte)

## 1. Instalação e requisitos

É necessário ter o ImageJ/Fiji instalado ([Fiji](https://fiji.sc/)). A execução técnica foi verificada com OpenJDK 21 e ImageJ 1.54q99. A compilação verifica a API Java 8, mas a execução em Java 8 não foi testada.

1. Baixe o arquivo **SpermTraceJ_0.9.0.jar** na [página de versões](https://github.com/josyesantos/spermtracej/releases).
2. Feche o Fiji.
3. Copie o JAR para a pasta `plugins` do Fiji. Mantenha **apenas um JAR do SpermTraceJ** nessa pasta.
4. Abra o Fiji novamente e selecione **Plugins > SpermTraceJ**.
5. Confira a versão em **Informações**. Para mudar o idioma, use o controle no rodapé.

Não renomeie o JAR: o sublinhado no nome é necessário para o ImageJ reconhecer o comando de menu. Guarde as versões anteriores separadamente.

## 2. Interface, imagens e calibração

A janela inicia com a seção **Projeto** expandida. Os ícones mostram o nome da ação ao passar o cursor. As seções Projeto, Imagem e Medidas concentram as ferramentas iniciais.

![Controles de Projeto e Imagem](figures/project-tools.png)

*Projeto e Imagem (interface em inglês).*

### Abrir as imagens

- **Abrir imagem**: selecione arquivos individuais.
- **Abrir pasta**: inclua imagens de uma pasta.
- **Abrir projeto**: reabra um arquivo `.morfproj`.

Use os controles de zoom e navegação para localizar a cabeça. **Lote** mostra as miniaturas das imagens. **Centralizar na cabeça** focaliza a célula selecionada.

### Calibrar a imagem

Confirme o tamanho do pixel (µm/px) antes de interpretar medidas físicas ou usar a detecção assistida.

**Com uma barra de escala**

1. Em Medidas, clique em **Calibrar barra**.
2. Clique nas duas extremidades da mesma barra.
3. Informe seu comprimento e unidade.
4. Confirme a escala e seu alcance (imagem ou lote).

**Com tamanho de pixel conhecido**

1. Clique em **Definir pixel size manualmente**.
2. Informe a escala da imagem em µm/px. Use ponto como separador decimal, mesmo em português: por exemplo, `0.10` em vez de `0,10`. Use o valor da sua própria imagem.
3. Confirme o alcance da calibração.

![Janela de confirmação de calibração](figures/calibration-confirmation.png)

*Exemplo sintético: aplicar à imagem ou revisar o alcance no lote. O valor exibido não é uma recomendação.*

Use **Mesma escala no lote** somente quando as imagens tiverem o mesmo aumento e resolução e compartilharem a escala. Para uma imagem com escala própria, confirme a exceção individual sem alterar a escala das demais. Resolva escalas ausentes ou conflitantes antes da detecção assistida. Não misture resultados em pixels com resultados em unidades físicas.

## 3. Primeira mensuração manual

Você não precisa cadastrar referências científicas nem configurar a detecção para começar a medir manualmente.

![Controles de mensuração](figures/measurement-tools.png)

*Nova cabeça (New head), Desenhar cabeça (Draw head), Contorno, Comprimento, Largura e Aceitar edição.*

1. Abra e calibre uma imagem conforme a seção anterior.
2. Amplie uma cabeça que possa ser delimitada de acordo com o seu protocolo.
3. Em **Medidas**, selecione **Desenhar cabeça**.
4. Trace a borda da cabeça e solte para fechar o contorno.
5. Confira o contorno e os eixos; ajuste-os quando necessário (veja [Revisão e edição](#6-revisão-e-edição)).
6. Quando o contorno estiver válido e revisado, clique em **Aceitar edição**.
7. Em Projeto, use **Salvar projeto (Ctrl+S)** para guardar o trabalho em um arquivo `.morfproj`.
8. Para obter a planilha, use **Exportar Excel** e escolha onde salvá-la (veja [Exportação](#8-exportação-e-conservação-dos-dados)).

Com escala válida, a área é expressa em µm² e o perímetro, comprimento e largura em µm. As medidas são obtidas do contorno aceito. Valores ausentes não equivalem a zero.

## 4. Espécies, colorações e projetos

Em **Projeto > Espécie e coloração do projeto**, selecione a espécie e a coloração correspondentes às imagens. Defina fase e tratamento separadamente.

- Use os valores herdados do projeto quando corresponderem à imagem.
- Quando uma imagem tiver uma condição própria, defina a exceção.
- Indique ausência explícita quando a informação não se aplicar ou não estiver disponível, conforme o caso.

Clique em **Aplicar ao projeto** e salve o `.morfproj`. Cadastros efetuados no catálogo local permanecem mesmo se você cancelar a janela.

Uma instalação nova começa sem espécie, coloração ou perfil selecionado; a biblioteca de referências científicas está vazia. O cadastro de novas espécies, morfotipos e colorações amplia as possibilidades de configuração, mas não comprova desempenho científico nessas condições.

## 5. Detecção assistida

A ferramenta **Nova cabeça** propõe um contorno para uma cabeça selecionada por clique. Ela exige uma imagem única RGB de 24 bits, calibração válida e perfil de detecção compatível confirmado. Não mede automaticamente todo o campo.

### Escolher a estratégia

| Estratégia | O que é necessário | Quando considerar |
|---|---|---|
| Com limites dimensionais | Oito limites válidos: área, comprimento e largura (mínimos e máximos), mais os dois mínimos pós-resfriamento. | Quando houver critérios dimensionais documentados. Referência bibliográfica opcional. |
| Assistida por médias | Pelo menos uma média positiva, em unidade correta, fixada em uma referência do perfil. | Quando houver médias pertinentes à espécie e à coloração. Não exige mínimos/máximos nem usa desvios. |
| Forma e contraste (experimental) | Perfil experimental compatível. | Exploração quando não houver referência adequada; depende da forma e qualidade da imagem. |

Todas as estratégias exigem revisão do contorno. Confira espécie e coloração; usar médias de outra coloração exige justificativa e confirmação quando aplicável. Uma referência apenas vinculada para consulta não ativa a proposta.

### Configurar e usar o perfil

1. Em **Criar configuração** ou **Conferir perfil**, confira a combinação do projeto.
2. Selecione o morfotipo e a estratégia; preencha os parâmetros pertinentes.
3. Clique em **Salvar configuração** e em **Usar este perfil no projeto**.
4. Salve o projeto para preservar a revisão escolhida.
5. Se houver bloqueio, consulte **Próximo passo**. Um perfil incompleto pode ser guardado para trabalho manual.

![Configuração de perfil de detecção](figures/detection-settings.png)

*Perfil sintético em modo experimental, sem referência científica. Os valores e escolhas não constituem recomendação para uma espécie.*

### Medir com a proposta assistida

1. Clique em **Nova cabeça**.
2. Clique no centro da cabeça de interesse.
3. Amplie e confira se a proposta acompanha a borda real.
4. Corrija, aceite ou descarte o contorno. Se não houver proposta adequada, use **Desenhar cabeça**.

A estratégia oval tem mais experiência de uso. Arredondada e alongada não filiforme são experimentais. Outros morfotipos requerem delineamento manual ou escolha explícita da alternativa oval experimental, que não é especializada nessas formas. Consulte [Métodos e limitações](Metodos_PT.md) para os detalhes das estratégias e revisões de algoritmo.

## 6. Revisão e edição

- **Contorno**: ajuste os vértices de acordo com a borda da cabeça.
- **Comprimento** e **Largura**: ajuste os guias dos eixos quando necessário.
- **Ver linhas**, visibilidade das células e **Revisão de células**: auxiliam a inspeção.
- **Aceitar edição**: confirme o resultado revisado.
- **Descartar cabeça**: descarte a seleção quando pertinente ao protocolo.

Amplie a célula e observe bordas pouco definidas, proximidade de flagelos e células vizinhas. O plugin retoma uma revisão pendente ao voltar à imagem.

### Se o desenho manual não fechar corretamente

Mantenha o rascunho em edição e arraste os vértices para corrigir.

| Ação | Comando |
|---|---|
| Continuar o traçado | Shift + arraste |
| Recuar | Backspace |
| Verificar o rascunho | Enter ou Verificar desenho |
| Recomeçar | Reiniciar desenho (limpa apenas o rascunho) |
| Cancelar e voltar à seleção | Esc ou Cancelar desenho |

Contorno inválido impede medidas; um eixo inválido pode deixar apenas a medida afetada ausente. Confira antes de aceitar.

### Ajustes de visualização

Em **Cor**, use os ajustes disponíveis para melhorar a visualização quando necessário. **Auto** ajusta a cor da imagem atual e **Auto Lote** ajusta cada imagem do lote. Não são ferramentas de detecção de cabeças. Compare com **Original** e preserve as micrografias originais. A proposta assistida pode utilizar a cópia com cor ajustada.

## 7. Relatórios Morfométricos

Na seção Projeto, abra **Relatórios morfométricos**. O módulo reúne projetos e organiza resultados em três etapas.

![Abas dos Relatórios Morfométricos](figures/reports-navigation.png)

### Coleção: selecionar os dados

1. Use **Adicionar projetos** e selecione os arquivos `.morfproj`.
2. Confira imagens, células aceitas/incluídas, calibração e metadados efetivos.
3. Ajuste a inclusão ou exclusão conforme seu protocolo.
4. Use **Aplicar** para atualizar alterações em memória e **Salvar** para gravar a coleção em `.morfcol`.

![Ferramentas de projetos da coleção](figures/collection-tools.png)

*Passe o cursor sobre os ícones para identificar as ações.*

### Análise: definir a organização dos resultados

1. Escolha os agrupamentos (por exemplo, tratamento e fase), filtros e unidade descritiva: célula, imagem, ejaculado ou animal.
2. Confira contagens em cada nível e resolva pendências.
3. Clique em **Gerar relatório**. Gere novamente se modificar os critérios.

![Configuração da análise](figures/analysis-settings.png)

*Exemplo de agrupamento por tratamento e fase, com célula como unidade descritiva. Escolha os critérios do seu estudo.*

### Relatório: consultar os resultados

Consulte **Estatísticas** e **Representativas** (células reais rastreáveis às imagens de origem). Em **Tendências 2D**, consulte a sobreposição de contornos e a ocupação espacial de registros elegíveis. Essas visualizações são descritivas e não representam uma forma média validada.

![Visões do relatório](figures/report-views.png)

Os relatórios são descritivos. A unidade experimental e a inferência estatística devem ser definidas no protocolo; número de células não equivale a número de amostras independentes.

## 8. Exportação e conservação dos dados

- Em Projeto, **Exportar Excel** exporta as medidas do lote em `.xlsx` e gera uma pasta de saída com ROIs. Escolha o destino e preserve os arquivos associados.
- No Relatório, **Exportar** oferece as opções disponíveis para os resultados da coleção.
- Confira o arquivo gerado: unidades, contagens válidas por variável, inclusões, exclusões, metadados e origem.
- Guarde os arquivos `.morfproj` e `.morfcol`, imagens originais e backups separadamente.

As exportações podem incluir caminhos de projetos e imagens e metadados experimentais. Revise dados e permissões antes de compartilhar.

Para atualizar projetos ou coleções legados, use **Salvar como** com outro nome. Versões antigas podem perder tratamento, exceções de calibração e extensões ao regravar arquivos atuais. Se encontrar uma estrutura incompatível, preserve o arquivo e identifique a versão que o gravou. Para retornar a uma versão anterior do plugin, feche o Fiji e restaure o JAR guardado; prefira cópias dos projetos.

## 9. Limitações e métodos científicos

O SpermTraceJ 0.9.0 é uma demonstração funcional, não uma validação biológica. A detecção depende de coloração, forma, contraste, borda e calibração. Em **Rosa Bengala**, cabeças pouco coradas podem gerar contornos incompletos ou nenhuma proposta. Revise individualmente e use o desenho manual quando necessário. Registre recusas, correções e exclusões de acordo com o protocolo. Uma recusa não equivale à ausência de célula, a zero ou a amostragem aleatória.

As medidas derivam do contorno aceito, não dos valores das referências. Consulte [Métodos e limitações](Metodos_PT.md) para as definições geométricas, detalhes das estratégias, rastreabilidade e critérios para uso em pesquisa.

## 10. Perguntas frequentes

| Pergunta | O que fazer |
|---|---|
| O plugin não aparece em Plugins. | Confira a pasta `plugins`, o nome original do JAR e reinicie o Fiji. |
| Não consigo informar o tamanho do pixel. | Confira o separador decimal e a unidade conforme a seção de [calibração](#2-interface-imagens-e-calibração). |
| Preciso cadastrar referência bibliográfica? | Não para o delineamento manual. Depende da estratégia assistida escolhida. |
| Nova cabeça não está disponível. | Confira RGB de 24 bits, escala e perfil. Leia Próximo passo. |
| O contorno proposto está incorreto. | Edite ou descarte; use Desenhar cabeça se necessário. |
| Auto Lote mede todas as células? | Não. Ajusta a cor de cada imagem do lote. |
| Posso trabalhar com outras espécies? | Sim, com configuração pertinente e avaliação científica própria; o cadastro não garante desempenho. |
| Posso reunir projetos? | Sim. Use Coleção nos Relatórios Morfométricos. |
| Por que uma medida ficou vazia? | Confira a validade do contorno e do eixo correspondente. Ausência não é zero. |

## 11. Suporte

Contato: [spermtracej@gmail.com](mailto:spermtracej@gmail.com), também disponível em **Informações**.

Para relatar um problema, inclua a versão do SpermTraceJ, Fiji/ImageJ, Java, sistema operacional, passos seguidos e mensagem exibida. Sempre que possível, use um exemplo sintético; compartilhe arquivos de pesquisa apenas com autorização.

[Escopo da licença](../LICENSES_SCOPE.md) · [Licença](../LICENSE) · [Privacidade e contribuição](Privacidade_Contribuicao_PT_EN.md)

*Edição ilustrada de consulta no GitHub. Os recortes mostram controles da interface nominal 0.9.0 em inglês; os exemplos de calibração e perfil são sintéticos. Os manuais originais integram o pacote de documentação da versão.*
