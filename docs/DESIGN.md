# Design System da Margem

Guia de trabalho da View do PDA para Ryan e Sebastian. O Dashboard pessoal aprovado é o exemplo de referência em JavaFX. Os ecrãs autenticados usam sidebar.fxml; iniciar sessão, criar conta e recuperar acesso usam o cabeçalho público, sem menu de conta ativa.

> Este guia documenta o desenho e o modo de demonstração. O [relatório de integração](../RELATORIO_INTEGRACAO_VIEW_PDA.md) descreve o arranque funcional e o estado atual dos fluxos.

## Hierarquia das referências

1. [Fidelidade Codex](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-28) é a referência de implementação. Quando duas versões divergem, seguir o Codex.
2. [Alta fidelidade V2](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=198-3684) explica a intenção original. Usá-la para esclarecer padrões e decisões visuais.
3. [Design System](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=0-1) e [Biblioteca Margem](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=31-6) fornecem os fundamentos e os componentes. Um padrão repetido nos ecrãs também pode tornar-se partilhado, mesmo que ainda não esteja na biblioteca.

As duas páginas de alta fidelidade têm 148 ecrãs numerados. O inventário abaixo regista famílias recorrentes e amostras comparadas. Usar o frame correspondente para validar os detalhes de cada ecrã antes de o construir. Uma diferença que mude o comportamento, como desativar ou eliminar uma conta, deve ser confirmada com o responsável pelo fluxo.

## Fundamentos

### Cor

| Papel | Pessoal | Agregado |
| --- | --- | --- |
| Fundo do ecrã | `#F5F8F7` | `#F2F5F8` |
| Navegação | `#005B55` | `#172E43` |
| Ação principal | `#008566` | `#087E87` |
| Ação ao passar o rato | `#006F57` | `#066A73` |
| Superfície suave | `#E5F3EE` | `#E6F1F2` |

Usar texto principal `#17191D`, texto secundário `#59666F`, superfície de cartão `#FCFDFD`, fundo neutro `#F8F9FA` e borda `#D9E2E8`. A Biblioteca também define ação `#895500` e superfície suave `#FFF0D3` para o contexto Criança. Aplicar esses valores onde o frame os usa.

| Estado | Texto | Fundo |
| --- | --- | --- |
| Sucesso | `#18794E` | `#E6F4EA` |
| Atenção | `#95590D` | `#FFF2DC` |
| Erro | `#B42318` | `#FDEDEB` |
| Informação | `#156F9A` | `#E8F4FA` |

Acompanhar a cor com texto, valor ou ícone identificado. Exemplo: em espaço reduzido, o Semáforo conserva a percentagem e o leitor de ecrã continua a ter o estado completo.

### Tipografia, espaçamento e formas

| Uso | Fonte e tamanho |
| --- | --- |
| Título de ecrã e números principais | Poppins semibold, 26 e 24 |
| Logótipo `margem.` | Plus Jakarta Sans SemiBold, 24 |
| Títulos de secção | Poppins SemiBold, 17 |
| Texto corrente nas páginas internas | Inter regular, 14 |
| Legendas e metadados | Inter regular, 12 |
| Botões de ação | Inter semibold, 13 |

- Usar 8, 12 e 16 como espaçamentos de componentes. Alinhar conteúdos à grelha e usar o espaçamento do frame para separar secções.
- Os campos e botões de ação usam 38 px de altura mínima. O raio habitual é 8 em botões e campos e 12 em cartões.
- As ações principais dos formulários devem permanecer visíveis no tamanho normal do Mac. Opções secundárias podem ficar recolhidas sob um rótulo explícito e acessível.
- Usar as fontes locais do projeto. Exportar os ícones do Figma e guardar os recursos no projeto, com nomes descritivos. A amostra tem os ícones da própria referência.

### Marca e exportações

- Escrever **margem.** em minúsculas, com ponto final. A barra lateral recolhida usa **m.**. Em frases, títulos de janela e assuntos de e-mail, o nome é **Margem**.
- Manter o fundo do cabeçalho verde `#005B55` no ambiente pessoal e azul `#172E43` no agregado. Ao alterar a paleta em `margem.css`, atualizar também `AmbienteExportacao` e conferir as duas exportações.
- O PDF inclui em cada página o logótipo em Plus Jakarta Sans SemiBold, o título em Poppins SemiBold e o texto em Inter. As fontes ficam incorporadas no ficheiro. Usar dois algarismos decimais e separar os milhares com espaços.
- No Excel, usar Poppins no cabeçalho e Inter no corpo. O leitor pode substituir fontes em falta. Manter os valores monetários numéricos e os períodos mensais em `AAAA-MM`. O CSV mantém os campos próprios para importação, sem formatação visual.

### Distribuição do rendimento e metas

- Em «Dividir em partes iguais», a percentagem incide sobre os rendimentos anuais do rascunho. Converter primeiro o total em euros e repartir os cêntimos pelas novas categorias selecionadas. Se sobrar um cêntimo, a primeira categoria recebe-o. As percentagens de referência são arredondadas separadamente.
- Com «Escolher percentagens manualmente», o primeiro campo indica o limite total. Cada categoria recebe a percentagem indicada dos rendimentos anuais. Num orçamento com 12 000 € de rendimento e limite de 50%, atribuir 10% a Educação reserva 1 200 € dos 6 000 € disponíveis para distribuir.
- «Adicionar ao rascunho» guarda as novas linhas. Voltar descarta a simulação. O rascunho continua editável e os movimentos reais mantêm-se.
- Nas metas, distinguir o ano do orçamento do prazo da meta. Mostrar os erros junto a cada campo e manter as ações do formulário na mesma linha.

## Componentes e padrões de ecrã

| Família | Padrão a repetir | Estado no código |
| --- | --- | --- |
| Navegação e contexto | Menu lateral, espaço ativo, item selecionado, ações de conta e ajuda | Menu partilhado nos ecrãs autenticados; a troca entre Pessoal e Agregado e a navegação entre vistas funcionam. Autenticação usa cabeçalho público. |
| Cabeçalhos | Título e resumo útil, ações no lado direito quando o frame pede | O piloto elimina a linha redundante «Margem / Pessoal». O contexto fica no menu. |
| Botões | Uma ação principal preenchida. Ações secundárias com contorno. Prever foco, hover e desativado | Estilos partilhados e variantes em uso no piloto. |
| Indicadores e cartões | Rótulo, valor e contexto. Manter a hierarquia de leitura e os alinhamentos | Cartões e indicadores em uso. |
| Orçamento e movimentos | Progresso com legenda, resumo financeiro, linhas com ícone, categoria, data e montante | Barras, atividade recente e resumo em uso. |
| Formulários e seleção | Rótulo visível, campos de texto, euros, pesquisa e data. Vazio, preenchido, foco, erro e desativado. Incluir seletores e confirmações da Biblioteca conforme o fluxo. | Estruturas visuais para os fluxos V01–V07; ligação aos dados fica para Controllers/serviços. |
| Feedback e confirmação | Mensagem com significado claro, estado de sucesso, atenção, erro ou informação, e ação explícita quando aplicável. Estados vazios de movimentos e objetivos vêm da Biblioteca. | Paleta registada. Componentes por implementar quando o ecrã os usar. |
| Entrada e onboarding | Usar os passos e componentes de entrada da Biblioteca. Preservar a distinção visual entre Pessoal, Agregado e Criança. | Sessão, registo e recuperação preparados em modo de demonstração. |

## Interpretação humana e JavaFX

- Escolher o controlo pelo que a pessoa precisa de fazer: `TextField` para escrever texto ou números, `TextArea` para uma explicação, `ComboBox` para escolher uma opção de uma lista definida, `DatePicker` para uma data e `CheckBox` para ativar uma opção independente. Uma seta de seleção comunica escolha; não a usar num campo de escrita livre.
- Proteger os campos numéricos na própria View: aceitar só algarismos e vírgula decimal, até duas casas para euros, sem sinais negativos. Limitar percentagens entre 0 e 100 e o NIF a nove algarismos; usar mensagem visível junto ao campo quando o formato estiver incompleto. Datas têm de ser interpretadas em modo estrito para não ajustar dias inválidos. O Controller deve repetir as validações antes de guardar.
- No registo de movimento, fornecedor é texto opcional e a despesa pode ser marcada como necessária. «Dividir esta despesa» e «Visível para os outros membros do agregado» são controlos separados: um define a divisão, o outro quem pode consultar o movimento. As rubricas disponíveis devem corresponder ao tipo de movimento. Tipo, rubrica, recorrência e método de divisão são escolhas; data usa calendário; descrição, valor, nome comercial e justificação são escritos.
- No PDF, o valor lido tem confiança baixa e pede confirmação visível. A pré-visualização não transfere valores para o formulário: não sugerir que foram aplicados.
- Os controlos da barra lateral são botões acessíveis por teclado. «Visão geral» abre o painel do contexto ativo. «Agregado» abre membros e convites; o cartão «Ambiente ativo» alterna entre Pessoal e Agregado.
- Um botão com `id` iniciado por `go-` navega para outro FXML. Uma ação como guardar, filtrar, enviar, fechar, exportar ou aplicar OCR fica sem rota e desativada enquanto não houver Controller. Não simular sucesso nem usar uma rota de navegação como se a ação tivesse sido executada.
- Antes de ligar um Controller, manter os `fx:id` descritivos e os rótulos visíveis. O Controller deve procurar esses ids e validar os dados; a hierarquia, a aparência e a ordem de leitura continuam no FXML/CSS.

## Percursos da View

- [Acesso](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-1799), [registo](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-2482) e [recuperação](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-2627) partilham a marca, a Ajuda e um formulário vertical. Abaixo de 910 px, o cabeçalho fica acima dos campos. Enter avança para o campo seguinte e submete no último campo. O código de recuperação chega por e-mail.
- No menu, o contexto ativo alterna entre Pessoal e Agregado. Abaixo de 910 px ficam os ícones com dicas e nomes acessíveis. O avatar abre o perfil e o sino abre a análise de alertas. A ajuda pública oculta ambos os atalhos.
- A visão geral usa os valores do serviço de análise. Mostra até três rubricas de despesa com orçamento positivo, pela ordem recebida. «Ver orçamento» abre o plano completo. A barra termina nos 100% e o texto mostra também os excessos.
- Nos [movimentos](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-460), Enter pesquisa e «Limpar filtros» repõe todos os critérios numa consulta. «Limpar datas» preserva os outros critérios. O histórico exporta CSV. No [registo do movimento](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-564), a descrição é obrigatória segundo o serviço existente.

## Layout e redimensionamento

- Usar a mesma grelha para indicadores, cartões e rodapé. Um painel pode ocupar duas colunas, desde que comece e termine nas linhas da grelha. Evitar filas que inventam novas larguras e deixam vãos desalinhados.
- Dar espaço ao conteúdo com as margens de `.content` e `.card` em `margem.css`. Deixar as listas definir a altura dos cartões. Usar o scroll da página para alcançar a última linha, mesmo com os alertas abertos. Apenas os formulários de acesso ficam centrados na vertical.
- Usar `ControlosView.linhaValores` para alinhar o nome à esquerda e o valor à direita. Usar `ControlosView.detalhe` para informação adicional ao passar o rato. As ações essenciais devem continuar visíveis sem essa ajuda.
- No Mac, abrir em 16:9, com largura adaptada ao ecrã, espaço para as janelas recentes à esquerda e botões nativos visíveis. O ponto de partida é até 1360 × 765. Em outros sistemas, manter o tamanho inicial da plataforma.
- No Dashboard, a grelha tem três colunas a partir de 1120, duas de 910 a 1119 e uma abaixo de 910. Abaixo de 800 de altura, apertar o espaçamento vertical. Testar a abertura do Mac sem barra e permitir rolagem vertical só quando o conteúdo precisar. Evitar rolagem horizontal.
- Preservar números, percentagens e ações essenciais. No painel pessoal, colocar «Abrir agregado» e «Registar movimento» um por baixo do outro. O Semáforo pode ocupar duas linhas. Verificar os textos mais compridos do fluxo.

## Como trabalhar no exemplo aprovado

1. Abrir [o FXML do Dashboard](../src/main/resources/com/gestaofinanceira/view/preview.fxml) para mudar a estrutura e a ordem de leitura. `VBox` empilha, `HBox` coloca lado a lado e `GridPane` alinha por linha e coluna.
2. Abrir [o CSS partilhado](../src/main/resources/com/gestaofinanceira/view/margem.css) para mudar as cores, fontes, margens e estados. Procurar uma classe existente antes de criar outra.
3. Consultar [o Java da pré-visualização](../src/main/java/com/gestaofinanceira/view/AplicacaoPda.java) para a abertura da janela, navegação e dados de demonstração. [LayoutResponsivo.java](../src/main/java/com/gestaofinanceira/view/LayoutResponsivo.java) mantém o cálculo das grelhas e o comportamento responsivo. [ValidacaoCampos.java](../src/main/java/com/gestaofinanceira/view/ValidacaoCampos.java) concentra as regras simples de número, NIF e data. O mapa da grelha indica linha, coluna e número de colunas ocupadas por bloco.
4. Na pasta do projeto, correr `mvn javafx:run`. O Scene Builder pode ajudar a editar o FXML. Usar a execução em JavaFX para validar os estilos, as fontes e o redimensionamento.
5. Comparar com o [Dashboard em Fidelidade Codex](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-104) e verificar também uma janela curta e uma estreita. Mostrar ao colega a hierarquia visual, a leitura dos valores, o acesso por teclado e a acessibilidade do rodapé.

## Ecrãs principais preparados

A View local cobre os fluxos visuais dos cartões V01–V07. Os ecrãs autenticados usam o mesmo menu e cabeçalho; os ecrãs de autenticação usam um cabeçalho público. A tipografia e as regras de redimensionamento são partilhadas. A tabela seguinte identifica os ecrãs no modo de demonstração.

| Ecrã | Referência Codex | Ficheiro |
| --- | --- | --- |
| Visão geral pessoal | [03 · Visão geral](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-104) | `preview.fxml` |
| Movimentos | [05 · Movimentos](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-460) | `movimentos.fxml` |
| Orçamento anual | [07 · Orçamento anual](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-670) | `orcamento.fxml` |
| Objetivos de poupança | [09 · Objetivos](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=202-8137) | `objetivos.fxml` |
| Análise, alertas e gráficos | [14 · Análise e alertas](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-1450) | `analise.fxml` |
| Visão geral do Agregado | [04 · Visão geral · Agregado](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-334) | `agregado.fxml` |
| Conta: sessão, registo e recuperação | Cartões V02 · fluxo visual simplificado | entrar.fxml, criar-conta.fxml, recuperar-senha.fxml |
| Perfil e membros/convites | Cartões V02 · fluxo visual simplificado | perfil.fxml, membros.fxml |
| Propostas, detalhe e revisão anual | Cartão V03 · previsão anual por rubrica, meses calculados e ações de proposta | propostas.fxml, proposta-detalhe.fxml, proposta-criar.fxml, orcamento-detalhe.fxml |
| Registar movimento | Cartão V04 · PDF opcional, recorrência, divisão e justificação | registar-movimento.fxml |
| Detalhe de movimento | Cartão V05 · informação e alertas de demonstração | movimento-detalhe.fxml |
| Fechos mensal e anual | Cartão V06 · ações visualmente separadas | fecho.fxml |
| Exportação anual e revisão de PDF | Cartões V03/V04 · dados de demonstração | orcamento-exportar.fxml, ocr-preview.fxml |
| Definições, rubricas, integrações, utilizadores e ajuda | Cartão V07 · administração visual e suporte | definicoes.fxml, rubricas.fxml, integracoes.fxml, utilizadores-admin.fxml, ajuda.fxml |

Nos modos `--preview` e `--check`, os botões de guardar, exportar, enviar, fechar, OCR e confirmar ficam sem efeito. Os valores são de demonstração. A navegação do menu e entre os fluxos preparados funciona. Não há ligação ao Model, gravação, cálculos financeiros, filtragem ou exportação nesta fatia. Os seletores de período que não alteram a demonstração ficam desativados; formulários com resumo fixo explicam que os números não são recalculados. O contexto Agregado usa a paleta azul e turquesa; a paleta Pessoal continua verde. A paleta Criança expõe apenas os tokens definidos na Biblioteca (`#895500` e `#FFF0D3`), sem inventar cores de fundo ou navegação.

Definições segue a referência [31 · Definições](https://www.figma.com/design/tJde2JO3ebyy3t4pmymFZt/PDA_prototipagem?node-id=539-2866): preferências e avisos numa área ampla; segurança e desativação separadas. Os atalhos de gestão ficam agrupados para manter acessíveis os restantes ecrãs já preparados. As ações principais aparecem no fim do grupo; a ação de risco fica visualmente separada.

Para verificar o carregamento de todos os FXML, a folha de estilos e a disposição em 1366×768, 1360×765, 1000×700 e 650×400, correr `mvn javafx:run -Djavafx.args=--check`. As capturas de comparação ficam em `target/view-previews/` e não pertencem ao código da aplicação.

Os modos `--preview` e `--check` usam exemplos visuais. Para testar os Controllers, usar o arranque normal numa base autorizada. O modo `--memoria` mantém as contas e movimentos na sessão, mas a consulta do catálogo de rubricas ainda depende de JDBC.
