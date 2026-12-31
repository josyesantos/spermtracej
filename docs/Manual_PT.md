# SpermTraceJ · Manual de uso

**Versão 0.9.0 · Português**  
Idealização de Josye Bianca Santos. Desenvolvimento com assistência do ChatGPT.

## 1. Instalar e abrir

Com o Fiji fechado, copie **SpermTraceJ_0.9.0.jar** para **plugins** em uma instalação de teste. Mantenha apenas um JAR do SpermTraceJ nessa pasta. Preserve o nome do arquivo, incluindo o sublinhado. Ele é necessário para o ImageJ reconhecer o comando de menu. Abra pelo menu **Plugins > SpermTraceJ**. A gaveta **Projeto** abre expandida. Use **Informações** para conferir a versão. O controle no rodapé alterna PT/EN.

Para voltar à versão anterior, feche o Fiji e substitua o JAR pelo anterior preservado. Guarde os arquivos de cada versão separadamente. Prefira cópias dos projetos para testes e para reabrir em versões mais antigas.

Execução técnica verificada com OpenJDK 21 e ImageJ 1.54q99. A compilação verifica a API Java 8. A execução em Java 8 não foi testada.

## 2. Abrir imagem ou projeto e confirmar a escala

Use **Abrir pasta** para incluir imagens, **Abrir imagem** para abrir arquivos individuais ou **Abrir projeto** para um arquivo **.morfproj**. Aponte para os ícones para ler o nome da ação. Use os controles de navegação para conferir a imagem e a cabeça em revisão.

Antes de interpretar os resultados em unidades físicas, confira a escala em **µm/px**. Com **Calibrar barra**, clique nas duas extremidades da mesma barra e informe seu comprimento e unidade. Se a calibração for compartilhada no lote, confirme o alcance. Para uma imagem com escala própria, confirme a exceção individual e mantenha a herança das demais. Resolva escala ausente ou conflitante antes da detecção assistida. Medidas em pixels e medidas físicas têm unidades distintas. Preserve essa distinção na interpretação e na exportação.

## 3. Configurar a condição experimental

Abra **Espécie e coloração do projeto** na gaveta Projeto e escolha os dados correspondentes às imagens. Defina fase e tratamento separadamente. Para uma imagem, use herança, ausência explícita ou valor próprio conforme o caso. **Aplicar ao projeto** confirma a seleção no projeto. Salve o **.morfproj** para preservar a configuração. Cadastros feitos no catálogo local permanecem mesmo ao cancelar a janela.

A primeira abertura oferece opções de catálogo e inicia sem espécie, coloração ou perfil selecionados. A biblioteca de referências científicas inicia vazia. Você pode trabalhar manualmente sem criar ou importar uma referência.

## 4. Escolher a forma de delinear

| Opção | Entrada e configuração | Escopo |
|---|---|---|
| **Desenhar cabeça** | Contorno traçado pelo operador. Confirme a escala para obter área em µm² e outras medidas em µm. | Útil também quando a proposta assistida está bloqueada ou não delimita adequadamente a cabeça. |
| **Com limites dimensionais** | Calibração confirmada, perfil compatível e oito limites válidos. Incluem área mínima/máxima, comprimento e largura mínimos/máximos e os dois mínimos pós-resfriamento. | Os limites orientam a proposta. Podem ser preenchidos com critérios documentados; uma referência bibliográfica é opcional. |
| **Assistida por médias** | Calibração confirmada, perfil compatível e referência fixada com médias positivas em unidades corretas. Confira espécie e coloração. A transferência entre colorações pede justificativa e confirmação quando aplicável. | As médias ajudam a escolher entre candidatos locais. Desvios não entram no modo e médias não viram mínimos/máximos. O vínculo para consulta sozinho não ativa a proposta. Revisões antigas podem fixar mean-v1. Revisões novas selecionadas pelo fluxo atual usam mean-v2. |
| **Forma e contraste (experimental)** | Calibração confirmada e perfil experimental compatível. O modo pode funcionar sem referência bibliográfica. | Disponível para exploração e sujeito à revisão. O desempenho pode variar com a coloração, a forma e a evidência de borda. |

Em **Criar configuração** ou **Conferir perfil**, selecione a combinação do projeto, revise a forma e as opções pertinentes, use **Salvar configuração** e depois **Usar este perfil no projeto**. Salve o projeto para conservar a revisão escolhida. Uma revisão incompleta pode ser guardada para uso manual. Os bloqueios explicam o que falta em **Próximo passo**. O cadastro de espécie, morfotipo ou coloração amplia as opções do catálogo e requer avaliação própria para uso científico.

## 5. Revisar, corrigir e aceitar

Em **Nova cabeça**, clique no centro da cabeça quando a proposta assistida estiver disponível. Amplie e confira se o contorno corresponde à cabeça desejada. Verifique bordas fracas, proximidade de flagelo e células vizinhas. Edite, aceite ou descarte. O plugin retoma a revisão pendente ao voltar à imagem.

Em **Desenhar cabeça**, trace a borda e solte para fechar. Se o rascunho não formar um contorno válido, mantenha-o em edição. Arraste vértices para ajustar. Use **Shift + arraste** para continuar, **Backspace** para recuar, **Enter** para verificar e **Esc** para cancelar deliberadamente. Durante o desenho, use **Cancelar desenho** (ou **Esc**) para voltar à seleção na imagem. **Reiniciar desenho** limpa apenas o rascunho e prepara outro. **Verificar desenho** reavalia o rascunho. Ao concluir um contorno válido, confirme **Aceitar edição**. Quando a geometria ou um eixo não é válido, a medida afetada fica ausente. Revise o contorno e os eixos antes de aceitar.

## Capacidades e limites (DOC-01 e DOC-02)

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

## Método de mensuração e rastreabilidade (DOC-03)

A área é a contagem raster do interior da ROI, multiplicada pelo quadrado da escala. O perímetro vem do comprimento da borda da ROI no ImageJ, convertido pela escala. O comprimento usa uma corda interna contínua pelo método HeadChords, com direção manual quando registrada. A largura usa a maior corda interna perpendicular, com guia quando registrado. A escala válida em µm/px produz área em µm² e comprimentos em µm. Resultados em pixels ficam identificados separadamente.

Contorno inválido impede a mensuração. Eixo inválido ou indisponível pode deixar comprimento ou largura ausentes mesmo quando área e perímetro estão disponíveis. Medida ausente fica vazia. Revise o contorno e confira os denominadores de cada variável, as exclusões e a unidade descritiva. Número de células não equivale ao número de amostras biologicamente independentes. Os parâmetros e os ajustes registrados por imagem não garantem reprodução algorítmica exata de uma proposta antiga. Preserve o contorno aceito, os originais e os backups. Evite regravar arquivos atuais com versões antigas.

## Uso em demonstrações e artigos (DOC-04)

A versão demonstra funções de delineamento manual e assistido com revisão humana. A qualidade depende da imagem e do contexto. A validação científica para uma combinação e protocolo exige avaliação própria. Vincule alegações, tutoriais, figuras e medidas à versão nominal congelada e ao protocolo autorizado. As imagens do artigo e os conjuntos reservados à avaliação permanecem separados do ajuste e do treinamento.

## 6. Relatórios e exportação

1. Em **Relatórios Morfométricos > Coleção**, use **Adicionar projetos** e selecione os **.morfproj** desejados. Confira as imagens, a inclusão de células aceitas, a calibração e os metadados efetivos. Na coleção, **Aplicar** mantém alterações em memória e **Salvar** grava o **.morfcol**.
2. Em **Análise**, escolha filtros, agrupamentos e unidade descritiva (célula, imagem, ejaculado ou animal). Confira as contagens em cada nível e as pendências antes de gerar o relatório.
3. Na aba **Relatório**, consulte estatísticas descritivas, células representativas e Tendências 2D conforme o conteúdo disponível. Use **Exportar** e confira o arquivo, as unidades, os registros incluídos e a origem dos dados. Os relatórios descrevem os registros analisados. A definição da unidade experimental e a inferência estatística pertencem ao protocolo do estudo.

As exportações podem incluir caminhos de projetos e imagens e metadados experimentais. Antes de compartilhar uma cópia, reveja essas informações e as permissões de uso.

## 7. Compatibilidade e suporte

Use **Salvar como** com novo nome para atualizar projetos ou coleções legados. Versões antigas podem perder tratamento, exceções individuais de escala e extensões ao regravar arquivos atuais. Preserve originais e backups. Se houver aviso de estrutura incompatível, mantenha o arquivo e identifique a versão que o gravou.

Em **Informações**, consulte o contato do projeto. Para relatar um problema, informe a versão do SpermTraceJ, Fiji/ImageJ, Java, sistema e passos. Use um exemplo sintético quando possível. Compartilhe imagens, perfis e projetos de pesquisa somente com autorização.
Consulte o [mapa da licença](../LICENSES_SCOPE.md) e o [texto oficial](../LICENSE).
