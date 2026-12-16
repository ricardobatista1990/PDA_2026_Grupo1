# Integração funcional da View do PDA

16 de dezembro de 2026 · `feature/integracao-view-pda` · base `develop` em `e14b3273`

## Resultado

A aplicação arranca no ecrã de entrada e usa MySQL por padrão para cadastro, login, movimentos e orçamento. `--memoria` mantém o modo temporário para demonstrações locais. Os catálogos de autenticação, as rubricas e as perguntas frequentes são lidos pelos DAOs existentes.

A View foi transportada de `codigo-view` para uma branch de integração baseada no merge do PR #61. Foram preservados os 28 FXML, o CSS, as fontes, os ícones, a estrutura de navegação e os padrões de layout. Os dados fictícios da apresentação continuam acessíveis no modo explícito `--preview` e nas capturas do modo `--check`. No arranque normal, os ecrãs apresentam dados reais da execução ou indicam a dependência em falta. A base partilhada e o GitHub foram apenas consultados. [Merge do PR #61](https://github.com/ricardobatista1990/PDA_2026_Grupo1/commit/e14b3273a083d2c871aa3cd0badb3bd6bf90edea)

## Funcionalidades e validação

| Ecrãs ou componentes | Ligações e comportamento | Validação |
| --- | --- | --- |
| Entrada, conta e perfil | Catálogos do DAO. Registo e login gravam/consultam MySQL por padrão; `--memoria` mantém o modo temporário. A edição do perfil ainda usa o fluxo do `AuthService` em memória. | Cadastro, duplicado, bloqueio, nova sessão e interface foram verificados em JDBC isolado. Não foi criada conta na base partilhada. |
| Dashboard, atividade e análise | Atividade do histórico, ganhos, despesas, saldo e taxa de poupança calculados pelos Services. Análise mensal, gráfico de seis meses, previsão e estado de execução das rubricas. | Verifiquei o painel vazio, indicadores com um movimento, gráfico e valores de orçamento na análise. Comparei o dashboard em tamanhos normal e compacto. |
| Movimentos, formulário e detalhe | Pesquisa por descrição ou nome comercial, filtros por período e rubrica, detalhes, registo simples de receitas e despesas, edição e desativação lógica. Usa os Services e recarrega a conta persistida. | Criação, abertura, edição, desativação após confirmação, filtros e reentrada foram confirmados no JavaFX isolado. |
| Exportação de movimentos | `ExportarMovimentosService` produz CSV do filtro atual. O utilizador escolhe o destino e vê o resultado da gravação. | O caminho de ficheiro continua sujeito à escolha no seletor nativo. A montagem e a gravação são delegadas ao serviço. |
| Registo e revisão de PDF | O leitor PDFBox extrai a camada de texto. `OcrService` interpreta o conteúdo e a revisão permite aplicar os valores ao formulário, preservando o rascunho. | Um PDF criado para o teste foi lido, tendo o serviço devolvido a data e o total esperados. O teste automatizado não operou o seletor nativo de ficheiros. |
| Orçamento, detalhe e exportação | Filtros de ano e mês. Criação e confirmação do orçamento pessoal, adição, alteração e remoção de linhas anuais por rubrica. Projeção mensal e exportação CSV pelo Service existente; leitura e gravação usam MySQL no modo padrão. | No JavaFX isolado, verifiquei criação, linha anual, recarga após novo login, previsões, pré-visualização do CSV e confirmação. |
| Fechos | `FechoService` fecha e reabre o mês em memória. O fecho anual exige orçamento confirmado e doze meses fechados. Movimentos, orçamento e fechos usam o mesmo agregado da sessão. | Verifiquei fecho e reabertura mensal, rejeição de edição de um movimento fechado e fecho anual com os doze meses fechados. A reabertura fica indisponível após o fecho anual. |
| Rubricas e ajuda | Lista de rubricas ativas e pesquisa de FAQs via Services e DAOs. A consulta pública omite perguntas ou categorias inativas. | O catálogo foi lido no formulário e no orçamento. Verifiquei pesquisa e visibilidade pública das FAQs com dados controlados. |
| Objetivos | Mostra saldo e taxa de poupança calculados para o mês. As metas requerem a participação associada a um orçamento persistido. | Verifiquei o saldo a partir do movimento registado e a indicação de indisponibilidade da gestão de metas. |
| Definições e integrações | Atalhos da conta e término da sessão. Verificação local de configuração SMTP/NIF por `IntegracoesConfig`, com indicação de estado. | Validei a navegação ao perfil e a saída. A verificação lê a configuração, sem invocar fornecedores ou mostrar segredos. |
| Navegação e componentes comuns | Login como ponto de entrada, rotas privadas protegidas, navegação por teclado, seletor Pessoal/Agregado e ajuda pública sem menu privado. | Os 25 ecrãs foram carregados em três tamanhos. Verifiquei as rotas do percurso funcional e a separação de contexto entre Pessoal e Agregado. |

## Funcionalidades pendentes e motivos

| Área | Dependência |
| --- | --- |
| Perfil e fechos persistidos | Edição do perfil e fechos continuam a usar estado em memória nesta fase. A identidade e participação MySQL já são carregadas no login; os fechos não foram implementados porque a gravação no Model/DAO continua pendente. |
| Recuperação de acesso | O armazenamento das tentativas de recuperação por código e a entrega por e-mail foram adiados. O ecrã informa o estado e conserva a rota de regresso. |
| Agregado partilhado, membros, convites e divisão | Exigem participantes e papéis associados a identidades persistidas. A coordenação entre gravação e envio de convites continua por decidir. O seletor informa a indisponibilidade do contexto e preserva o regresso a Pessoal. |
| Propostas e respostas ao orçamento | O orçamento pessoal funciona em memória. A aceitação ou rejeição de propostas requer a participação guardada. No fecho anual, o Service calcula os valores do ano seguinte quando aplicável. A proposta não é aplicada ao novo orçamento pela View. |
| Metas, administração e edição de rubricas | O Service de metas exige IDs de utilizador, participação e orçamento. A escrita no catálogo ou na administração requer uma sessão persistida de Administrador. |
| Partilha, recorrências, fornecedor associado, anexo e justificações | A versão funcional trata movimentos simples. Os controlos adicionais dependem da identidade e do contexto persistidos. A equipa ainda precisa de fechar o regime de armazenamento dos PDFs. O leitor de PDFs digitalizados e o transporte do ficheiro entre computadores também continuam pendentes. |
| Preferências, alertas e suporte | Não se gravam preferências do membro, limiares personalizados, históricos de alertas ou pedidos de suporte. A análise e o fecho usam os limiares predefinidos do Service. A configuração local de SMTP/NIF pode ser verificada. O envio requer canal, credenciais e templates aprovados. |
| Formatos e integração MySQL | Os Services usados exportam CSV, incluindo as colunas mensais opcionais de orçamento. O PDF de exportação e a confirmação de escrita, releitura e reversão em MySQL continuam pendentes. O endereço da instância configurada no ambiente não resolveu durante a validação. |

## Alterações e deduções

- `ViewPreview` continua a abrir e redimensionar os FXML existentes. O modo normal delega os eventos nos Controllers da View. `ContaController`, `MovimentosController`, `OrcamentosController` e `AjudaController` ligam os controlos aos Services e mantêm o estado necessário à execução.
- Reutilizei o caminho em memória já implementado para as operações pessoais. Os dados vêm dos campos preenchidos pelo utilizador, dos catálogos consultados e dos cálculos do domínio. A View não cria identificadores persistidos nem atribui permissões para contornar os Services.
- Usei uma tarefa JavaFX para acessos JDBC, processamento de PDF e exportação de ficheiros. Os resultados de operações que terminam depois de sair do ecrã deixam de atualizar essa View. As operações de conta bloqueiam temporariamente a navegação até a sessão ficar consistente.
- O formato apresentado é CSV porque é o suporte real de `ExportarMovimentosService` e `ExportService`. Os valores mensais vêm da repartição da linha anual já definida no Model. O ficheiro PDF escolhido para leitura permanece no local de origem.
- A única dependência de produção adicionada é Apache PDFBox. A extração do PDF fica em `LeitorPdfDigital` e a interpretação da fatura continua em `OcrService`. Os Models e DAOs foram preservados.
- A View experimental original permanece na sua pasta e branch. A cópia da integração foi feita sobre `develop` e conserva os ficheiros locais que não constavam do remoto. A entrega está na worktree ligada à conversa para revisão GitFlow.

## Problemas encontrados e corrigidos

- Os botões de demonstração estavam desligados ou apenas navegavam. Os botões ligados no fluxo normal usam eventos JavaFX de ação e carregam estado real. O histórico abre o movimento escolhido.
- A lista de rubricas do formulário era fixa e variava por tipo com dados de demonstração. Agora carrega rubricas ativas e filtra pelo tipo de rubrica modelado. O formulário exige nova confirmação dos valores antes de registar um movimento a partir de PDF.
- O resumo de orçamento falhou no arranque do ecrã porque o seletor CSS não encontrava o rótulo do valor. Identifiquei os valores pelo ID do FXML e confirmei o arranque e a atualização através da navegação normal.
- A revisão de contexto identificou ecrãs com estrutura diferente da habitual. A mensagem de dependência mantém o cabeçalho, o menu e as rotas aplicáveis, sem deixar os dados de exemplo visíveis na execução normal.
- Corrigi o atalho que podia mostrar o histórico pessoal quando a View estava no contexto do agregado. A área partilhada bloqueia essa consulta enquanto a participação persistida estiver indisponível.
- A validação visual mostrou que o texto de indisponibilidade do semáforo truncava. O estado sem orçamento usa um traço com descrição acessível. Quando há orçamento, a execução é calculada e tem texto que pode quebrar em mais de uma linha.

## Verificações e reprodução

Os caminhos em `target/` referem-se aos resultados locais da execução e não integram a branch.

- **Compilação e testes de domínio.** Maven com JDK 17. O comando `mvn -o -B -ntp test` correu os 122 testes existentes sem falhas nem erros. `target/verificacao-view/maven-test.log`
- **Arranque e pré-visualização.** `mvn -o -B -ntp javafx:run -Djavafx.args=--check` carregou 25 ecrãs em 1360×765, 1000×700 e 650×400, incluindo os componentes FXML partilhados. O verificador cobre ainda a troca de contexto e as proteções dos campos de entrada. `target/check-preview.log`
- **Integração de controlos.** O teste isolado abriu o ponto de entrada normal JavaFX no Mac e passou 26 verificações, incluindo passos do percurso de interface e a leitura de um PDF. Usou H2 em modo MySQL numa base em memória com um conjunto mínimo de catálogos para validar as consultas dos DAOs e os fluxos em memória. O H2 fez parte apenas da verificação local. `target/verificacao-view/resultado.log`
- **Revisão visual.** Comparei o dashboard funcional com as capturas da View de referência. Conferi a hierarquia, a grelha, os valores reais e a navegação em janela normal e compacta. `target/verificacao-view/dashboard-funcional-normal.png` · `target/verificacao-view/dashboard-funcional-compacto.png`

Para abrir a aplicação a partir da raiz da worktree no Mac:

```sh
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
mvn javafx:run
```

O registo consulta os catálogos do servidor configurado. Fornece as variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` ou o `db.properties` local, seguindo o exemplo do projeto. O modo `mvn javafx:run -Djavafx.args=--preview` abre o desenho original com os seus valores de apresentação.

## Dúvidas e próximos passos

1. Confirmar a instância MySQL de testes, o dump instalado e a conta de teste autorizada para os percursos com gravação. As credenciais podem continuar na configuração local.
2. Quando a equipa retomar as decisões de autenticação e recuperação, confirmar como o login existente passa a devolver a identidade persistida. Validar então conta, papéis, participação e agregado pessoal antes de ligar as operações partilhadas.
3. Testar as transações do MySQL num ambiente próprio e decidir, com dados funcionais, o armazenamento e abertura dos PDFs, o ciclo dos convites, os limiares personalizados e os canais de envio.
4. Submeter a branch à revisão cruzada da equipa pelo GitFlow acordado. Validar em particular a paridade visual nas máquinas dos restantes integrantes e o seletor nativo de ficheiros para exportação e leitura de PDF.

## Verificação posterior com a VPN da escola

A ligação à instância MySQL configurada em `codigo-view` foi confirmada com autenticação JDBC e `SELECT 1`. A instância contém os quatro campos recentes do dump e os catálogos de cadastro Adulto, Gestor e Ativa. A tabela de rubricas está vazia, e a consulta de perguntas frequentes públicas devolve zero resultados. A falta de rubricas impede registar movimentos ou preencher linhas de orçamento com este catálogo. A verificação manteve a base partilhada em leitura.

Com a instância real como fonte dos catálogos, arranquei a janela normal, verifiquei o cadastro em memória, a rejeição de uma palavra-passe inválida, a entrada na área pessoal, o aviso de rubricas em falta e a saída. A configuração existente foi ligada localmente à worktree e fica ignorada pelo Git. Para os testes manuais no Mac, abre [TESTAR_PDA.command](TESTAR_PDA.command). `target/verificacao-view/entrada-mysql.log`

## Uma janela da aplicação por utilizador

O arranque normal adquire um bloqueio local do sistema operativo antes de abrir o ecrã de entrada. Uma segunda abertura termina com um aviso, preservando a sessão da primeira janela. Fechar a janela liberta o bloqueio. O modo automatizado `--check` continua a renderizar os ecrãs sem abrir uma segunda janela. `target/verificacao-view/instancia.log`

## Persistência disponível para testes

O arranque `./TESTAR_PDA.command` usa cadastro e login persistidos, movimentos e orçamento. Usa-o com a configuração de uma **base MySQL de testes** com o esquema atualizado e rubricas ativas. `./TESTAR_PDA.command --memoria` ativa o fluxo temporário.

Foram verificados em JDBC isolado o cadastro atómico, rollback por e-mail repetido, armazenamento de tentativas, nova sessão com a mesma identidade, movimento e orçamento recuperados. O teste de interface abriu no modo persistido e confirmou que o movimento reaparece após sair e voltar a entrar. As gravações destes testes foram feitas apenas na base isolada. A validação num MySQL de testes real, a edição persistida do perfil e os fechos persistidos continuam pendentes.
