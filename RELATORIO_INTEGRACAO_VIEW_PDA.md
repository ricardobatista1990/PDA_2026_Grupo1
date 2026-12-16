# Integração funcional da View do PDA

> **Atualização do [PR #65](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/65)** · Consulta o [README](README.md) para os comandos atuais, demonstração MySQL local e Excel. As referências a PRs anteriores abaixo documentam as fases em que foram recolhidas as evidências.


16 de dezembro de 2026 · `feature/integracao-view-pda` · base `develop` em `e14b3273`

## Atualização depois da auditoria de 16/12

O [relatório final de DAOs, BD e View](RELATORIO_FINAL_DAO_BD_VIEW.md) atualiza a validação para 131 testes da aplicação e 41 testes JDBC. Inclui o primeiro administrador, o suporte configurável, os avisos financeiros, o carregamento em segundo plano e as dependências externas. As secções seguintes documentam também as fases anteriores e os resultados à data de cada ensaio.

## Resultado

A aplicação arranca no ecrã de entrada e usa MySQL por padrão para cadastro, login, perfil, movimentos, orçamento, metas, fechos e preferências disponíveis no esquema. `--memoria` mantém o modo temporário para demonstrações locais. Os catálogos são lidos pelos DAOs existentes.

A View foi transportada de `codigo-view` para uma branch de integração baseada no merge do PR #61. Foram preservados os 28 FXML, o CSS, as fontes, os ícones, a estrutura de navegação e os padrões de layout. Os dados fictícios da apresentação continuam acessíveis no modo explícito `--preview` e nas capturas do modo `--check`. No arranque normal, os ecrãs apresentam dados reais da execução ou indicam a dependência em falta. A base partilhada manteve-se apenas em leitura; as alterações estão na branch do PR #62. [Merge do PR #61](https://github.com/ricardobatista1990/PDA_2026_Grupo1/commit/e14b3273a083d2c871aa3cd0badb3bd6bf90edea)

## Exportação do orçamento em PDF

- Em Orçamento → Gerir orçamento → Exportar, o seletor permite escolher CSV ou PDF. Mantive CSV como opção inicial para preservar o fluxo existente. O PDF usa o PDFBox e as fontes Inter já incluídas no projeto. A seleção das linhas e o estado do orçamento são comuns aos dois formatos. O Model continua a repartir os cêntimos pelos meses.
- A pré-visualização apresenta as páginas em memória, com Anterior e Seguinte. Alterar o formato ou a opção mensal limpa a prévia anterior. A gravação verifica a extensão escolhida.
- Verifiquei em JavaFX com MySQL local o percurso desde a entrada até à prévia, a troca de formato, ambas as direções da paginação, a versão anual e o regresso ao detalhe. Testei pelo serviço a gravação, a reabertura, a exclusão de outro ano, os valores mensais e a paginação. Inspecionei os PDFs renderizados com acentos, nomes longos e o valor máximo do Model. No macOS, o seletor nativo abriu e reconheceu a pasta isolada. A automatização do teste não conseguiu confirmar a gravação. A tentativa inicial de confirmação terminou o processo de ensaio devido a uma chamada não suportada no auxiliar externo. Repeti com o pacote de testes e o diálogo continuou aberto. Falta a confirmação manual pelo seletor.

## Recuperação de acesso e convites por e-mail

- O diagnóstico aceitava configurações SMTP que o canal de envio recusava. Alinhei a verificação de TLS, remetente e autenticação com o transporte usado pela aplicação. Aceita LOGIN, PLAIN e XOAUTH2. O modo CRAM-MD5 do catálogo exigiria outro mecanismo de autenticação. Mantive os valores do Model e o esquema.
- `./TESTAR_PDA.command --verificar-bd` e a página Integrações do administrador verificam também a chave HMAC e os modelos ativos de convite e recuperação. A validação não imprime segredos, não gera pedidos e não confirma a entrega. Na leitura da escola de 16/12, a ligação, as 21 rubricas e o modelo de convite foram confirmados. O modelo de recuperação continuava sem `{codigo}` e faltava configurar SMTP e HMAC no ambiente local.
- Testei o diagnóstico com e sem configuração no ambiente isolado. Em JavaFX confirmei o detalhe reservado ao administrador, a verificação normal, a ajuda e a repetição em janela compacta. Voltei a testar o envio pelo servidor SMTP local com TLS, a redefinição e o login, o convite de adulto, o reenvio e o convite de criança.

- A recuperação pública em MySQL usa o serviço e o DAO existentes. O código segue apenas por e-mail. A View recebe o valor introduzido num campo oculto e pede a nova palavra-passe duas vezes. O serviço guarda o verificador HMAC. O modo SMTP não mantém mensagens na caixa em memória dos testes.
- O gestor pode convidar adultos e crianças. A opção B confirma a transação antes de contactar o SMTP. Para uma criança, a conta, a participação e o convite são gravados juntos. A palavra-passe inicial fica fora do e-mail. Se o envio falhar, o convite continua pendente. «Reenviar» verifica de novo o gestor, o estado e a validade, preservando o ID e a data. A aceitação pelo servidor não garante entrega. Se a confirmação se perder, um reenvio pode originar dois e-mails para o mesmo convite.
- O envio usa Jakarta Mail com STARTTLS obrigatório ou SSL/TLS. Assumi o endereço de autenticação como remetente porque a configuração existente não distingue os dois. Usar os campos SMTP de `integracoes.properties.example` no ficheiro local ignorado pelo Git. Para a recuperação, definir também `RECUPERACAO_OTP_HMAC_SECRET` no ambiente com uma chave estável de pelo menos 32 bytes aleatórios codificada em Base64. Não incluir segredos no repositório.
- Verifiquei em JavaFX, MySQL `pda_local` e SMTP isolado com TLS o pedido e reenvio de código, a redefinição, a entrada com a nova palavra-passe, os dois tipos de convite e o reenvio de adulto. Usei temporariamente um modelo com `{codigo}` e repus o original. O servidor de teste não encaminha mensagens. Em H2 validei falha de envio após confirmação, reenvio sem duplicação, rejeição de terceiros e convites cancelados ou expirados, reversão de criação inválida e cancelamento de criança.
- Falta o António incluir `{codigo}` no conteúdo do único modelo ativo de `RecuperacaoPassword` na escola. O dump e a base manual também precisam dessa atualização para testar a recuperação. Configurar SMTP e HMAC no ambiente de execução e validar a entrega numa caixa autorizada. A aplicação continua a recusar o pedido se o modelo não permitir enviar o código. Os avisos automáticos de orçamento e movimentos ficam fora desta alteração.

## Como testar sem escrever na base da escola

**No Mac preparado para a demonstração**, abre `ABRIR_PDA_LOCAL.command` na pasta do projeto. O atalho e o servidor local estão fora do Git. O atalho inicia o MySQL se necessário e seleciona `pda_manual`. A base `pda_local` está reservada aos ensaios automáticos.

1. Confirma que a entrada indica `MySQL · pda_manual`. Se aparecer outro nome, fecha a janela antes de introduzir dados. Se outra instância estiver aberta, fecha-a e volta a abrir pelo atalho local.
2. Escolhe «Criar conta», regista uma conta de teste e entra. Regista uma despesa com uma rubrica ativa e confirma o valor no histórico.
3. Fecha a janela, volta a abrir pelo mesmo atalho e entra com a mesma conta. Confirma que a despesa reaparece. Um novo arranque pede login e conserva os registos.
4. Para parar o servidor local, fecha primeiro a aplicação e usa `PARAR_MYSQL_LOCAL.command` na mesma pasta. Os dados permanecem em disco.

**Noutros computadores**, a equipa precisa de uma instância MySQL de testes configurada separadamente. O comando `./TESTAR_PDA.command` do repositório usa a configuração JDBC do ambiente ou do ficheiro local, que pode apontar para a escola. Executa primeiro `./TESTAR_PDA.command --verificar-bd` e confirma o destino. O login pode atualizar a conta, mesmo numa tentativa falhada.

## Validação atual em MySQL 8.4.13

Com autorização para ligar os controlos em Java e usar MySQL local, instalei o servidor com Homebrew, sem o configurar para arrancar com o macOS. Importei o dump de 16/12 em duas bases isoladas acessíveis apenas pelo computador local. A base de ensaios recebeu os dados das verificações. A segunda ficou preparada para teste manual com 21 rubricas ativas, sem contas nem movimentos. O ficheiro de configuração da escola não foi alterado. Após uma falha de DNS, o último diagnóstico da escola confirmou a ligação JDBC, SELECT 1 e 21 rubricas ativas. Não houve escrita na instância partilhada.

- JDK 17.0.21.1 e Maven 3.10.2. Passaram 131 testes em `mvn -o -B -ntp package` e 41 em `mvn -o -B -ntp -Pjdbc-isolado test`. A verificação `./TESTAR_PDA.command --check` carregou 25 ecrãs em três tamanhos. O modo de pré-visualização não valida gravações.
- Um ensaio temporário separado em JavaFX com MySQL passou 30 verificações na primeira execução e cinco numa segunda JVM. Incluiu registo, duplicado, login, perfil e palavra-passe, movimento, alteração, desativação, pesquisa, análise, orçamento e projeção, metas, fecho e reabertura e preferências. A segunda execução exigiu novo login e recuperou os dados. Estes ensaios manuais e temporários não fazem parte das duas suites Maven.
- No percurso partilhado, o serviço criou o agregado. Preparei um convite de teste pelo DAO e um orçamento confirmado pelo serviço. Na interface, o convidado aceitou o convite, reviu as linhas e aceitou a proposta. Confirmei a lista dos membros e a separação de movimentos pessoais e partilhados. Dividi duas despesas de 20 € em partes iguais entre duas contas. O outro membro aceitou uma parcela de 10 € e recusou a outra. A consulta SQL confirmou os estados Aprovada e Rejeitada e a imputação de 20 € ao autor no segundo caso.
- O administrador sem agregado pessoal entrou, consultou contas, criou uma rubrica e publicou uma FAQ no MySQL local. A pesquisa, o bloqueio e a gestão do estado das contas, a edição e a alteração de visibilidade de FAQs estão ligados. Nem todas as combinações foram exercitadas pela interface.
- O registo simples usa o alerta calculado na transação. O detalhe lê a existência de divisão, o nome do PDF e as justificações após validar o acesso. Corrigi a indicação errada de despesa não partilhada e confirmei o valor no JavaFX. O alerta apresentado no registo não constitui histórico.

### Conferência da entrega

- O diagnóstico pelo atalho confirmou `pda_manual`, MySQL 8.4.13 e 21 rubricas ativas. Em leitura, confirmei zero contas e zero movimentos antes dos testes manuais. A segunda execução do atalho terminou com o aviso de aplicação aberta. O primeiro processo manteve o bloqueio de instância.
- Comparei os nomes das colunas dos `INSERT` nos DAOs com as 32 tabelas do dump de 16/12. Todas ficaram representadas e não encontrei colunas de inserção ausentes. Esta verificação estática não executa as 32 inserções. No JAR contei 28 FXML e confirmei a ausência de `db.properties` e `integracoes.properties`.
- O diagnóstico de 16/12 na escola confirmou a ligação e as 21 rubricas ativas. Faltava o marcador `{codigo}` no modelo de recuperação. Em `pda_manual`, nenhum dos quatro modelos ativos continha o marcador. Ambas as verificações foram apenas de leitura.

### Consulta de empresas em nif.pt

- Em Registar movimento, «Consultar NIF» procura primeiro no MySQL. Para números de empresa elegíveis sem fornecedor ativo, «Consultar em nif.pt» faz o pedido externo em segundo plano. O pedido é opcional. O NIF e a chave seguem apenas para o endereço HTTPS do fornecedor do serviço. As mensagens de erro não reproduzem o endereço do pedido.
- Em `integracoes.properties`, usa `nif.url=https://www.nif.pt/`, o limite da conta e `nif.chave` local. Também podes usar `NIF_API_KEY` ou `NIF_PT_API_KEY`. O exemplo não contém chave. Esta integração funciona independentemente do SMTP. A quota efetiva é aplicada pelo fornecedor do serviço.
- O exemplo do Ricardo devolve quatro CAE. O Model guarda um. A escolha é do utilizador. A aplicação usa apenas NIF, denominação e CAE. A validação pela API só acompanha os dados correspondentes à resposta. Alterações manuais passam pela validação de registo manual. O fornecedor é gravado na transação do movimento.
- Os quatro testes de `NifPtTest` exercitam a resposta fornecida, a escolha de CAE, a exclusão de particulares e os casos de erro. No JavaFX, confirmei a disponibilidade da opção após consulta local sem correspondência e a ocultação ao mudar o NIF. Em MySQL de ensaio, confirmei a origem da validação após reler o movimento e a reversão da gravação nos dois percursos.
- Um pedido HTTPS real pelo serviço Java `NifPt.consultar` com o NIF 509442013 devolveu Nexperience, Unipessoal, Lda e os quatro CAE esperados (62010, 63120, 62020 e 46510). Confirmei a criação do objeto fornecedor com o CAE 62010 sem o gravar na base. O diálogo JavaFX foi testado separadamente.
- O ensaio JavaFX com a resposta fornecida reproduziu dois problemas. O diálogo selecionava o primeiro CAE sem intervenção e, ao mudar o NIF, o nome e o CAE anteriores permaneciam preenchidos. Agora a primeira escolha entre vários códigos é explícita. «Rever CAE» reutiliza a resposta no formulário. Ao trocar de NIF, os campos automáticos são limpos e os valores editados manualmente são mantidos. Verifiquei o cancelamento, a seleção do terceiro código, a revisão para o quarto, a normalização com prefixo PT, a troca de NIF e a conservação do nome manual após repor o rascunho.

### Revisão do NIF lido na fatura

- O serviço de leitura já distinguia o NIF do fornecedor do NIF do cliente. A revisão perdia o NIF e falhava ao aplicar uma leitura sem nome comercial. Corrigi o campo vazio e liguei o NIF ao formulário MySQL de novo movimento.
- O fornecedor é opcional. A opção começa desmarcada e só aparece quando há um NIF de fornecedor identificado e os dados de fornecedor estão vazios. Depois de o aplicar, «Consultar NIF» pesquisa o catálogo MySQL. Os dados já preenchidos continuam intactos. A leitura permanece independente da associação do PDF.
- Testei com PDFBox, os dois formulários JavaFX e o MySQL de ensaio. Um PDF com dois NIF permitiu aceitar ou ignorar o NIF do fornecedor. Confirmei a pesquisa sem correspondência. Repeti a leitura com fornecedor preenchido, PDF vazio e PDF apenas com NIF de cliente. O ensaio passou o resultado do leitor diretamente à revisão, sem usar o seletor de ficheiro. Não houve consulta externa.

### Gravação conjunta de rendimento e alertas

- Em `ConfiguracaoAlertasDaoImpl.inserir`, uma inserção que não afete exatamente uma linha ou que não devolva a chave gerada passa a interromper a transação de preferências. O driver local devolveu a chave. Não reproduzi a ausência de chave no driver.
- No teste `falhaNaGravacaoDosAlertasReverteORendimentoDoMembro`, uma segunda ligação H2 bloqueou a configuração durante a atualização. Após o erro de espera, confirmei a manutenção do rendimento, de ambos os limiares e do estado anterior. A repetição sem bloqueio guardou os novos dados com o mesmo ID.
- No MySQL de ensaio, interrompi a primeira gravação antes do commit. A releitura confirmou a ausência da configuração e do rendimento. Repeti a operação, atualizei os limiares e removi o rendimento. A configuração conservou o ID.

### Período do orçamento por participação

Reproduzi a passagem do ano escolhido para outra conta. O orçamento, o detalhe, o fecho e a exportação passam a usar o mês atual quando muda a participação. A saída limpa a seleção. A abertura de uma proposta continua a indicar explicitamente o ano do plano.

No JavaFX com MySQL local, janeiro de 2027 manteve-se ao voltar das definições. A mudança para o agregado partilhado, a entrada com outra conta e uma nova sessão da mesma conta abriram em dezembro de 2026, o mês do teste. Passaram os 131 testes unitários, 40 testes JDBC isolados e a verificação de 25 ecrãs em três tamanhos.

### Serviços por sessão e isolamento de contas

- O formulário, o histórico e o detalhe recriavam os serviços de consulta, faturas e movimentos. A classe `ServicosMySql` reúne os serviços JDBC usados nestes ecrãs, os de orçamento, propostas, exportação, fechos e recorrências e os DAOs usados diretamente pela View de movimentos. Todos os serviços que requerem autenticação recebem a mesma instância de `AuthService`.
- A gestão de contas, os agregados e o catálogo de rubricas consultam tabelas de referência ao iniciar. São preparados apenas na primeira utilização na sessão. Os valores financeiros e as permissões continuam a ser lidos pelos serviços nas operações correspondentes. A View não guarda uma ligação JDBC aberta.
- O login cria o conjunto de serviços e a saída, a desativação ou uma falha ao preparar o acesso libertam a referência e a participação pessoal. Mantive os percursos em memória separados.
- No MySQL de ensaio, registei duas contas pela interface, iniciando e terminando cada sessão no mesmo processo. Registei uma despesa de 12,34 € apenas na primeira conta. Fechei a janela, reiniciei o JavaFX e confirmei os dois saldos. Uma consulta direta confirmou duas contas, dois agregados pessoais, duas participações e um único movimento. Repeti o ensaio com fecho normal da janela após uma exceção do JavaFX ao forçar a saída pelo programa de teste. A repetição terminou sem exceções.
- Também repeti o registo, edição, desativação, divisão por percentagem e a consulta de integrações pelo administrador no MySQL local.

### Consulta da execução por estado

- Em Análise, `MovimentosController` usa o semáforo de `AlertaService` e os valores mensais de `AnaliseService`. `FiltroExecucaoView` liga as linhas ao `ConsultaAlertasService` com a sessão, a participação selecionada e os limiares da conta. O filtro atua na execução por categoria. O gráfico mantém os seis meses e a previsão abrange todas as despesas do mês.
- Uma rubrica sem orçamento não tem taxa calculável. Por isso aparece apenas em «Todos». Quando nenhuma rubrica tem orçamento, a lista permanece visível sem seletor. Não há gravação de um histórico de alertas.
- No JavaFX com MySQL de ensaio, verifiquei quatro rubricas. Com 10 € previstos por mês, os gastos de 3 €, 8 € e 12 € apareceram respetivamente em «Normal», «Aviso» e «Excesso». «Todos» mostrou as quatro, incluindo a despesa de 1 € sem orçamento. Noutra conta, confirmei a mensagem de filtro vazio. Também abri o detalhe de um movimento a partir do painel de alertas.

### Gravação de movimentos e atualização do catálogo

- Recarregar as rubricas apagava a escolha ou repunha os valores iniciais da edição. Agora é reutilizada a seleção atual quando ainda consta do catálogo. O rascunho da leitura de PDF é aplicado na primeira carga.
- O registo, a consulta dos participantes antes da divisão, a edição e a desativação usavam a tarefa da interface para aceder ao MySQL. Passaram para o executor que já servia as séries. Enquanto decorre a operação, a View impede uma segunda submissão. A escolha de participantes continua a abrir na interface. Mantive os serviços, as transações e as regras existentes.
- No JavaFX ligado ao MySQL local, selecionei a segunda rubrica, recarreguei o catálogo e confirmei a seleção. Registei 13,02 €, editei a descrição, desativei o movimento e pesquisei o histórico. A consulta direta confirmou a descrição alterada, o valor e `ativo = 0`. Na divisão de 20 €, confirmei que 25% + 25% foi rejeitado e que a correção para 25% + 75% guardou a parcela de 5 € do autor.
- O campo de visibilidade do movimento serve as recorrências. Não há regra de privacidade individual para aplicar a partir dessa opção. A justificação de um movimento continua disponível no detalhe. Não assumi que uma nota sobre a divisão equivale à justificação de um alerta.

### Integrações e diagnóstico de recuperação

- A falta de configuração do NIF impedia avaliar o SMTP. A View agora apresenta os resultados em separado, reutilizando os validadores de configuração. Cada botão «Como configurar» explica os campos necessários. As credenciais ficam fora da interface.
- Dois testes confirmaram a independência das validações e a prioridade das variáveis de ambiente. No JavaFX com MySQL local, entrei como utilizador e administrador, abri as duas ajudas, repeti a verificação em janela compacta e terminei a sessão.
- O diagnóstico de base de dados e a vista do administrador consultam o modelo através do serviço de recuperação. No dump falta o marcador `{codigo}`. A consulta é informativa para permitir testar as outras funcionalidades. A equipa precisa de validar o modelo e o envio por e-mail. Não foram gerados códigos nem contactados serviços externos.

### Limites dos avisos e justificação no fecho mensal

- A indicação «Inativo» dava a entender que todos os avisos ficavam desligados. Segundo `AlertaService`, uma configuração inativa aplica os limites predefinidos do Model. As Definições distinguem agora «Personalizados» e «Predefinidos». A segunda opção mostra 80% e 100% em campos bloqueados, preservando os últimos valores personalizados guardados. O fecho usa o mesmo serviço que a análise e o registo.
- O resultado do fecho mensal mostra os movimentos em excesso ainda por justificar, além da contagem. Cada linha abre o detalhe autorizado. A consulta devolve o movimento relido juntamente com os dados associados. Se o mês estiver fechado, o detalhe permite justificar e bloqueia a edição e a desativação. A lista do resultado é limpa ao mudar o período. As justificações ficam disponíveis no detalhe pelo histórico.
- Em JavaFX com MySQL local, passei de 120% e 150% para os limites predefinidos, verifiquei a análise, fechei o mês e abri o excesso. Gravei uma justificação sem reabrir o mês. Após reiniciar confirmei a nota, o bloqueio e a recuperação dos valores personalizados. O teste JDBC verificou os avisos no registo, os excessos do fecho e a mudança após reabrir e voltar a fechar com os limites personalizados.

### Releitura das preferências por participação

- As Definições usavam os limites do MySQL juntamente com o rendimento e o tipo de trabalhador da cópia da sessão. O novo método `AgregadoService.consultarPreferenciasPersistidas` relê a participação autorizada, as preferências e o catálogo de tipos na mesma transação. As consultas ficam em segundo plano e os campos de edição permanecem vazios e desativados até ao carregamento.
- A opção «Não indicado» permite limpar o tipo de trabalhador. O Model aceita esse campo e o rendimento a nulo. O H2 de testes reproduz agora o catálogo de tipos e a referência opcional que o dump já contém. O esquema MySQL mantém-se intacto.
- Em três processos JavaFX com MySQL local, confirmei a leitura de um rendimento pessoal alterado depois do login, a gravação de valores diferentes no agregado partilhado e a limpeza dos dois opcionais após reiniciar. A troca para o contexto pessoal manteve os valores originais. Também confirmei que terminar a sessão durante o carregamento mantém a entrada aberta.
- Com a ligação de ensaio indisponível, a ação «Voltar a carregar» permitiu repetir a consulta depois de restabelecer a ligação. O teste JDBC rejeitou a consulta de outra conta e a combinação de um membro pessoal com o agregado partilhado.

### Integridade das gravações e reversão

- Acrescentei a representação de `documento_pdf` apenas à base H2 de testes, com o limite do caminho e a referência única por movimento definidos no dump. Em H2 e em MySQL local, confirmei dentro da transação a existência do fornecedor e do movimento antes de provocar uma falha no anexo. Depois da reversão, ambos desapareceram. Repeti a operação com um caminho válido e recuperei a referência numa sessão nova. Na primeira comparação do ensaio MySQL usei o NIF de teste sem a normalização de maiúsculas do serviço. Corrigi a comparação e repeti o percurso com sucesso.
- Enquanto lê o PDF, o formulário agora aguarda a conclusão da tarefa. Antes era possível editar ou guardar depois da captura do rascunho, enquanto a leitura ainda podia abrir a revisão com os valores anteriores. A seleção do método de divisão usa apenas a ligação do formulário funcional. O controlo da demonstração permanece em `--preview`.
- Em JavaFX com MySQL local, verifiquei a revisão dos dados lidos com e sem NIF, a conservação do fornecedor previamente preenchido e a alternância entre divisão e recorrência. A verificação da revisão usou PDFs locais e a chamada direta ao controlador. Não repetiu o diálogo nativo de escolha de ficheiro.

- `AgregadoDaoImpl` e `MembroDaoImpl` agora interrompem a inserção se o driver não devolver a chave gerada. Isto evita devolver à aplicação um objeto sem ID. O MySQL local devolveu as três chaves do registo. Forcei a interrupção antes do commit e confirmei, em consultas posteriores por ID, a ausência do utilizador, do agregado e da participação. A ausência de chave no próprio driver não foi reproduzida.
- Repeti o registo pela interface, a entrada num segundo processo, o arranque em memória e o aviso de servidor indisponível. O JAR contém os 28 FXML e exclui `db.properties`, `integracoes.properties` e a estrutura da base isolada.
- O primeiro teste de fecho com movimentos falhou por falta de `justificacao` no H2. Completei apenas `src/test/resources/persistencia-isolada.sql` com as duas tabelas de justificação presentes no dump, sem alterar o dump, a estrutura do MySQL ou a base partilhada.

| Operação composta do anexo | Evidência em `PersistenciaJdbcIT` |
| --- | --- |
| Registo pessoal e ligação partilhada | Uma falha interna tratada pelo chamador impede o commit exterior. Os três registos desaparecem e o mesmo endereço pode ser registado. Fechar a ligação entregue ao DAO preserva a transação. Uma ligação independente fecha normalmente. |
| Criação de agregado partilhado | Interrupção após gravar o gestor e o agregado. Só permanece a participação pessoal inicial. |
| Aceitação de convite | A falha ao atualizar o convite reverte a participação. O convite pode ser aceite numa nova tentativa. |
| Orçamento e linhas | A divergência entre revisão e cópia do ano anterior reverte o novo rascunho e as linhas. |
| Fornecedor, movimento e PDF | Um caminho com 501 caracteres reverte as duas inserções anteriores. Uma nova tentativa válida grava os três registos. |
| Edição com segundo PDF | A tentativa de substituir o documento reverte a edição do movimento e mantém o primeiro anexo. A consulta por uma conta fora do agregado é recusada. |
| Despesa dividida | A interrupção após reler a parcela na transação deixa as tabelas de movimentos e parcelas vazias. |
| Recuperação de conta | A reversão mantém o código por usar e a palavra-passe anterior. A repetição consome o código uma única vez. O teste usa entrega isolada e não valida SMTP. |
| Fecho e reabertura | A reversão do fecho retira a associação ao movimento. A reversão da reabertura mantém o mês fechado. O motivo e a nota da justificação persistem. |

### Expiração de convites

- Os convites fora do prazo desapareciam da lista, mas podiam ficar pendentes na base indefinidamente. Agora, ao abrir «Membros e convites», a consulta guarda o estado Expirado dos convites que a conta pode consultar. Reutiliza a regra de 21 dias do `ConviteService` e o catálogo de estados, sem alterar o SQL ou criar um prazo na base. O [cartão D06](https://trello.com/c/qIRzXIcw) remete a validade para a regra da aplicação.
- A atualização condicional só altera convites ainda pendentes. Não marca data de resposta nem cria participantes. O prazo é avaliado durante a consulta, resposta ou cancelamento. Não há tarefa agendada.
- No MySQL local, abri a interface com o destinatário, depois com o gestor e de novo com o gestor após reiniciar. Dos três convites preparados pelo DAO, a primeira consulta expirou apenas o convite do destinatário. A segunda expirou o outro convite antigo e manteve o recente disponível. Confirmei os estados por releitura. O teste JDBC isolado também confirmou a recusa de acesso à lista de enviados por quem não é gestor, o bloqueio de aceitação tardia e a preservação de um cancelamento.
- A leitura dos catálogos de `gerirConvites.AgregadoService.paraMySql` passou de 16 ligações para uma, medindo a diferença do contador MySQL `Connections` durante a criação do serviço local. A consulta do destinatário e a resolução dos nomes também partilham a ligação da transação.

### Proposta para o ano seguinte ao fecho

- O fecho só mostrava o número de rubricas propostas. Agora o gestor pode selecionar um ano fechado em Fechos e rever os valores para o ano seguinte, inclusive após reiniciar. A opção aparece no modo MySQL quando o ano seguinte é válido e ainda não tem orçamento, incluindo rascunhos desativados.
- A revisão usa a cópia do ano anterior de `PropostaOrcamentoService` e as rubricas elegíveis no momento da consulta. Não há gravação automática no fecho. Só após confirmação é que o serviço cria o rascunho e as linhas numa transação. Se as rubricas ou valores divergirem da revisão, a operação é revertida. A confirmação definitiva do orçamento continua separada, no detalhe.
- No JavaFX com MySQL local, fechei 2025, cancelei a proposta de 120 €, reiniciei e voltei a revê-la. A gravação abriu o rascunho editável de 2026. Num terceiro processo o ano anterior continuava fechado e a ação de criar de novo já não aparecia. O teste JDBC isolado de fecho anual passou a verificar a reversão de uma revisão divergente, os valores persistidos, o estado por confirmar e a rejeição de duplicados.

### Identificação da base de dados na entrada e no registo

- A indicação genérica de MySQL podia dar a impressão de que o servidor já tinha respondido. A entrada e o registo agora apresentam o nome da base devolvido por JDBC após ler os catálogos de autenticação. O nome identifica o destino confirmado no arranque. Não é um indicador contínuo de disponibilidade.
- A verificação usa a fila de trabalho existente, reaproveita o serviço de autenticação e preserva mensagens do formulário. Sem ligação, apresenta um aviso e permite voltar a tentar. O modo em memória mantém o aviso de dados temporários.
- No MySQL de ensaio, registei pela interface e confirmei por consulta que a conta, o agregado pessoal e o membro estavam associados uma única vez. Fechei a janela, iniciei outro processo e entrei com a mesma conta até ao painel. Também confirmei o aviso sem servidor, a indicação no modo em memória e a recusa de uma segunda instância.
- O lançador local de teste manual deste Mac seleciona uma base diferente da usada nos ensaios automáticos. Para reencontrar os dados, usa o mesmo lançador e confirma o nome apresentado antes de criar a conta. O diagnóstico de leitura na escola confirmou os três catálogos de registo e 21 rubricas ativas.

### Comparação com o ano anterior

- Em Análise, abaixo do gráfico, escolhe uma data e o período que a inclui (mês, trimestre, semestre ou ano). «Comparar com o ano anterior» consulta o agregado selecionado e mostra ganhos, despesas, saldo, taxa de poupança e execução das despesas nos dois períodos. As taxas sem denominador válido aparecem como «—», conforme o serviço.
- Mantive a comparação separada dos alertas e da previsão do mês em curso. A data delimita a comparação e o seletor junto de «Exportar execução CSV» escolhe o ano do ficheiro. A consulta corre em segundo plano e usa os cálculos de `AnaliseService`, incluindo `doAnoAnterior` (RF-DSH-05).
- No MySQL local, comparei os quatro períodos de dezembro de 2026 com 2025 e confirmei que o primeiro trimestre exclui os movimentos de dezembro. As despesas de 158,36 € sobre 120 € anuais deram 131,97% de execução. A altura fixa inicial cortava o resultado. O painel agora ajusta-se ao texto e confirmei que as linhas cabem em janela normal e compacta. Voltei ao histórico e confirmei os oito movimentos da conta de ensaio.

### Exportação da execução orçamental

- Em Análise, quando há orçamentos ativos no MySQL, o ano junto de «Exportar execução CSV» escolhe o orçamento do agregado atual. O gráfico mantém o período indicado no cabeçalho. A opção «Detalhe mensal» separa os valores pelos doze meses. Mantive o modo de demonstração em memória sem este controlo.
- A View chama `ExportarExecucaoService` para validar a participação, ler os dados e gravar o ficheiro em segundo plano. Não alterei o esquema, os DAOs nem as regras de cálculo.
- O teste JDBC isolado verificou os totais anuais, as doze linhas de uma rubrica e a rejeição sem sessão. No Mac, entrei na conta de ensaio e abri Análise. Na primeira tentativa o botão Guardar ficou inativo na pasta inicial. Cancelei e repeti numa subpasta vazia. O CSV gravado via JavaFX com MySQL local continha os doze meses de 2026, com os desvios corretos em todas as linhas. A causa do bloqueio inicial do seletor nativo ficou por confirmar.

### Desativação da própria conta

- Liguei o botão existente em Definições ao método eliminarContaPersistida de AuthService, conforme [D02b · UC06](https://trello.com/c/OhsLlCPt). O caminho pelo Perfil também chega a este botão. A confirmação identifica a conta e explica a perda de acesso e o encerramento das participações. Cancelar é a opção predefinida. A aplicação regressa à entrada com uma mensagem de confirmação após o commit.
- Mantive a restrição de GestaoContasService que impede um administrador de desativar a própria conta. O botão fica indisponível e o serviço volta a verificar o papel na conta bloqueada para escrita, caso este tenha mudado desde o login. Uma reativação administrativa não recupera participações, conforme decisão da equipa. A nova associação de uma conta sem participação pessoal ativa continua por definir.
- Na base MySQL local, validei o cancelamento e a confirmação pelo Perfil e Definições. Confirmei a conta inativa, a participação marcada como Removido e o agregado pessoal e movimento preservados. Após reiniciar, a entrada foi recusada. Outra conta, única gestora de um agregado partilhado ativo, manteve as duas participações e a sessão após a recusa. Testei ainda o botão desativado na conta administrativa.
- Nos testes JDBC, corrigi a suposição de que encerrar o agregado registava uma saída individual. Validei separadamente a preservação da data de uma participação já encerrada como Saiu, o encerramento das pendentes e ativas e as recusas sem confirmação, por gestor único e por administrador.

### Ajuda pública e catálogos pela VPN

- O comando de diagnóstico voltou a confirmar a ligação à escola, os quatro campos do dump, os catálogos do registo e 21 rubricas ativas. As medições usaram apenas consultas aos catálogos e à ajuda pública. Não foram efetuados logins nem alterações na base partilhada.
- A abertura dos três catálogos iniciais usa uma ligação transacional. Na pesquisa de ajuda, cada pergunta usava uma nova consulta para obter uma categoria já carregada. O serviço passou a ler as perguntas e as categorias na mesma transação e o DAO reutiliza as categorias por ID. O editor administrativo recebe a lista de categorias ativas sem nova chamada JDBC na thread do JavaFX.
- Em três medições antes e três depois, na base da escola, a mediana do carregamento dos catálogos passou de 3924 para 1514 ms e a pesquisa pública das seis perguntas passou de 10490 para 1463 ms. Num ensaio adicional do FXML da ajuda, a montagem demorou 155 ms e a espera pela resposta assíncrona cerca de 1514 ms. Estes tempos podem variar com a rede.
- Liguei os filtros de categoria e texto e a ação de limpar filtros. A sugestão usa responderChatbot, que procura nas perguntas publicadas. Só apresenta uma resposta quando há correspondência. Não envia a dúvida a um serviço externo. Mantive indisponível o envio de mensagens ao suporte.
- No MySQL local, validei a pesquisa combinada, a reposição da lista, uma sugestão com resultado, outra sem resultado, o regresso ao login e a abertura dos formulários de administração. No teste JDBC, o filtro e a sugestão respeitam a desativação de uma pergunta e da categoria superior.

### Consultas de movimentos no MySQL

- A consulta do histórico abria ligações independentes para obter os dados relacionados de cada movimento. ConsultaMovimentoService passou a usar uma única ligação através de DatabaseConnection.inTransaction. MovimentoDaoImpl reutiliza as referências por ID apenas dentro de uma leitura. Uma consulta seguinte volta a obter os dados atuais.
- Os filtros de agregado, visibilidade, datas inclusivas, autor, fornecedor, rubrica e necessidade reduzem as linhas lidas no MySQL. O serviço continua a validar o histórico das participações e a aplicar os filtros, incluindo a pesquisa e o tipo. Os indicadores mensais pedem apenas o mês selecionado e o gráfico pede os seis meses apresentados.
- Na base local de testes, medi cinco consultas antes e cinco depois, com os mesmos oito movimentos. A mediana do tempo do serviço passou de 30 para 6 ms. As diferenças nos contadores globais Connections e Com_select passaram de 41 e 82 para 1 e 17 por consulta. Comparei IDs, datas, valores, rubricas, autores e fornecedores. O CSV filtrado ficou idêntico ao da versão anterior. Estes números dependem dos dados de teste e da ligação local.
- Numa passagem no JavaFX local, a navegação até ao orçamento demorou 87 ms, até à análise 64 ms e até ao histórico 56 ms. Comparei as despesas do painel, do orçamento e da análise, a mudança para um mês sem gastos e os seis pontos do gráfico. O teste JDBC cobre intervalos com uma única data, a atualização do nome da rubrica entre leituras e a exclusão de um movimento oculto na sugestão do fornecedor.

### Desativação e reativação do orçamento

- Liguei a eliminação lógica do UC16 no detalhe, com confirmação do gestor. O rascunho desativado fica fora das consultas normais e da exportação. No detalhe do ano o gestor pode reativá-lo. Um orçamento confirmado não apresenta estas ações.
- A chave única por agregado e ano também se aplica aos registos inativos. Usei a indicação de reativação já dada por OrcamentoService e o método ativar do Model para recuperar o mesmo rascunho. A escrita passa pela transação existente, com nova verificação de permissões e do estado do orçamento. A consulta do detalhe passou a ler as linhas uma só vez.
- Em quatro arranques JavaFX com MySQL local, desativei, reativei, confirmei e voltei a consultar um orçamento com uma linha de 120 €. O teste JDBC verificou os IDs e o valor originais, a recusa de duplicação e de desativação após confirmação. Verificou também a recusa de acesso de uma conta externa e a distinção entre consulta e gestão para um membro ativo sem papel de gestor.

### Fecho anual e seletores do macOS

- A View permitia tentar o fecho anual com meses por fechar. A contagem e o botão de fecho usam agora a mesma consulta do FechoService que valida a operação. O gestor pode saltar para o primeiro mês por fechar que já começou. A confirmação explica que o fecho do ano impede a reabertura dos meses.
- Numa conta de teste em MySQL local, preparei o orçamento confirmado de 2025 e onze fechos mensais. Na View, confirmei o bloqueio com 11/12, usei o atalho para dezembro, fechei o mês e depois o ano. Após novo arranque e login, o ano continuou fechado e as ações ficaram desativadas. O teste JDBC cobre também a reabertura de junho antes de concluir o ano.
- Para operar os seletores do macOS, usei um pacote temporário de teste criado com jpackage. Testei a gravação CSV e a leitura de um PDF digital. A data de 16/12/2026 e o total de 34,56 € passaram para o formulário novo. Na edição de uma despesa dividida, o valor de 20,00 € manteve-se protegido na revisão e no regresso ao formulário. Não gravei alterações nessa despesa.

### Histórico e exportação CSV

- O período permite escolher datas inclusivas. «Mais filtros» mostra autores, fornecedores e tipos dos movimentos acessíveis ao membro e permite selecionar a necessidade. A consulta e a exportação recebem os mesmos campos de FiltroMovimentos. O histórico é atualizado a partir dos movimentos que o serviço usou para gerar o CSV, sem uma segunda leitura. Mantive a ordenação própria de cada apresentação.
- No JavaFX com MySQL local, combinei autor, tipo e fornecedor, repus a opção de todos os fornecedores e testei a pesquisa, as datas e a necessidade. Confirmei a recusa de datas invertidas e a mensagem de exportação vazia. Gravei pelo serviço um CSV de uma divisão e comparei o ficheiro com o resultado da consulta. Escolhi a pasta e o nome pelo seletor nativo do macOS e confirmei que o ficheiro ficou idêntico, byte a byte, ao produzido pelo serviço.
- O teste JDBC exclui compras de outro período, sem o fornecedor selecionado ou de necessidade diferente. A primeira execução revelou a ausência de fornecedor no ambiente H2. Reproduzi a tabela do dump apenas no recurso de testes. O esquema MySQL ficou intacto.

### Gestão do catálogo de rubricas

- Em Definições, o administrador pode editar o nome de uma rubrica e ativá-la ou desativá-la. Reutilizei o formulário da View com o campo de tipo bloqueado durante a edição. As novas rubricas continuam a ser criadas ativas segundo a regra existente.
- O método genérico de atualização escrevia a categoria derivada do tipo, mesmo ao alterar apenas o estado. Quando o tipo se mantém, o serviço usa `RubricaDaoImpl.atualizarNomeEEstado` e atualiza só `nome` e `ativo`. O Model, a estrutura SQL e a regra de criação mantêm-se. A transação valida o administrador e rejeita formulários desatualizados antes de escrever.
- Na base local de ensaios, alterei o nome de Gás e desativei a rubrica pela interface. Uma conta de adulto deixou de a ver no catálogo e no formulário de movimentos. Voltei a entrar como administrador, repus o nome e reativei a rubrica. Confirmei por SQL que Habitação se manteve em todas as etapas. O teste JDBC cobre também os conflitos de edição e a tentativa de gravar um nome repetido em conjunto com uma desativação.

### Recuperação de crianças e convites recebidos

- Em Membros e convites, o gestor pode redefinir a palavra-passe de uma criança ativa do próprio agregado. A operação JDBC existente passou a ser estática, pois recebe a sessão através do serviço de autenticação e não usa o serviço de e-mail, o template ou a chave dos códigos. A verificação de permissões e a gravação continuam na transação do serviço. Um teste JDBC confirmou que outro gestor não pode efetuar a alteração.
- Preparei contas e convites de teste através dos DAOs no MySQL isolado. Uma criança aceitou o convite e entrou no agregado sem participação pessoal. Outra recusou e regressou ao login. A consulta SQL confirmou os estados Aceite e Ativa no primeiro caso, Recusado e Saiu com conta desativada no segundo.
- Testei a rejeição de palavras-passe diferentes, a gravação pelo gestor, o login da criança numa nova execução e o cancelamento da edição. A criança não tem ações de redefinição ou saída autónoma. A confirmação de remoção pelo gestor avisa da desativação da conta.
- Os convites recebidos mostram o nome do agregado em vez do identificador numérico. Verifiquei o nome na conta convidada e a navegação entre dois agregados do mesmo gestor. O teste JDBC exclui convites de outra conta e convites já respondidos.
- O gestor mantém a recuperação de crianças. A recuperação pública por e-mail está descrita no início deste relatório.

### Divisão de despesas e respostas

- A divisão manual usa a validação de percentagens de `DespesaDivididaService` antes de fechar a janela e na gravação. Com duas pessoas a 25%, a janela indicou o erro e manteve os valores introduzidos. Corrigi a segunda para 75%. Na despesa de 20 €, confirmei 5 € e 15 € por SQL e a parcela da conta autenticada no detalhe.
- O ecrã de grupo apresenta data, percentagem e valor. Oculta a recusa da parcela do autor e permite atualizar a lista. A recusa pelo outro membro deixou 15 € em Rejeitada e 20 € em Pendente para o autor. A parcela rejeitada é histórica e não se soma ao valor imputado. Verifiquei o detalhe em ambas as contas.
- A confirmação podia aplicar-se a um valor diferente se outro participante recusasse entretanto. `responderParcela` relê o movimento e a parcela na transação, verifica a visibilidade e exige nova confirmação após alteração de valor ou percentagem. O teste JDBC rejeitou a aprovação antiga de 5 € e aceitou a de 20 € após nova consulta. Também verificou a rejeição de resposta a um movimento entretanto oculto.
- Confirmei que um membro sem papel de gestor não pode editar ou desativar um movimento de outro autor pela interface. Na edição pelo autor, a despesa dividida manteve o tipo e o total bloqueados, conforme a decisão de conservar o valor original. A transferência do total na revisão de PDF segue a mesma restrição, confirmada com o seletor nativo e uma fatura de 34,56 € para uma divisão de 20,00 €.

### Arranque limpo, metas e permissões

- Repeti o percurso numa cópia isolada do dump com zero contas, agregados, membros e movimentos. Após o registo e a criação de dados na interface, o MySQL apresentou uma conta, um agregado, uma participação e um movimento ativo. Parei a aplicação e o servidor local. Depois de reiniciar ambos, os totais mantiveram-se e a segunda sessão recuperou o perfil, movimento, orçamento e preferências. Passaram 30 verificações iniciais e cinco de releitura. As cópias de ensaio foram removidas. A base manual continuou com zero contas e movimentos.
- Na máquina de testes, os atalhos locais de arranque e paragem usam a pasta de suporte da aplicação no macOS, fora de diretórios temporários. Dependem da worktree de integração, de Maven, JDK 17 e MySQL local. Ficam fora do Git, tal como os dados e as credenciais. Com a primeira aplicação no login, a segunda execução pelo atalho encerrou sem abrir outra janela. A primeira continuou a funcionar.
- A seleção da meta procurava o primeiro orçamento do ano entre todos os agregados da conta. A View filtra também o agregado atual. Corrigi o preenchimento do valor decimal e o estado de edição que podia sobreviver à navegação. Adicionei cancelamento. Na conta com dois orçamentos de 2026, criei uma meta de 123,45 € no agregado partilhado, cancelei uma edição e guardei 210,09 €. A consulta SQL e a mudança entre os contextos confirmaram a separação.
- Alinhei os controlos de edição de orçamentos, propostas, metas e fechos com o papel de gestor que os serviços já exigem. Um membro ativo sem esse papel consultou a meta e não teve acesso a ações de escrita de metas, fechos ou criação de propostas. A autorização de escrita continua a ser validada pelos serviços.
- A interface criou um orçamento para 2028 e copiou as cinco linhas de 2027, mantendo o total anual de 1 400 € no MySQL local.

### Análise e preferências

- A consulta de alertas de execução usa o mês do documento, a rubrica e os movimentos ativos e visíveis da participação selecionada. A configuração efetiva é lida uma vez por abertura da análise. Os avisos, excessos e gastos sem orçamento permitem consultar os movimentos e abrir o detalhe com justificações. A View recalcula o estado atual, pois o esquema não conserva um histórico de alertas.
- Na interface com MySQL local, confirmei oito movimentos num excesso com limites de 80% e 100%. Com outra conta, confirmei os limites de 75% e 95%, uma despesa sem orçamento e a exclusão de um movimento desativado. Abri o detalhe em ambos os percursos. O teste JDBC confirma a separação por mês e rubrica.
- A máscara de aviso rejeitava valores acima de 100% e o excesso aceitava decimais. Os dois campos passam a aceitar inteiros de acordo com o Model e o SQL, que exigem aviso positivo inferior ao excesso. Verifiquei os valores de 120% e 150% em dois processos JavaFX sucessivos com MySQL.
- A gravação das preferências passou para `AgregadoService.guardarPreferenciasPersistidas`. Relê a participação ativa da sessão na transação, grava o membro e a configuração e só depois atualiza a cópia da interface. Um teste JDBC verifica criação, atualização, rejeição de limites iguais e recusa de alteração por outra conta.

### Administração, convites e propostas em JavaFX com MySQL local

- A criação de proposta permite pré-visualizar a distribuição igual ou individual antes de a gravar. A prévia reúne as linhas já guardadas e as novas, calculadas pelo serviço existente. Alterar a seleção ou as percentagens limpa a prévia. A gravação volta a consultar o orçamento e a validar a distribuição. A prévia não reserva os valores se outro utilizador alterar o orçamento entretanto.
- No detalhe recebido, repus os cartões do FXML para mostrar o resumo anual, a repartição por rubrica e a resposta. O seletor apresenta o ano ou um dos doze meses através de `LinhaOrcamento.getValorDoMes`. A participação pendente permite consultar apenas as linhas autorizadas pelo serviço de propostas. Uma proposta respondida noutra sessão entre a abertura da lista e a consulta do detalhe dá a opção de voltar à lista.
- Repeti o cenário de [D09](https://trello.com/c/4QxOTJTx) com 18 000 € e 80% por três rubricas. As percentagens de 26,67%, 26,67% e 26,66% corresponderam a 4 800,60 €, 4 800,60 € e 4 798,80 €. Em H2 comparei percentagens e meses com a releitura depois de novo login. Em JavaFX com MySQL local confirmei que a prévia não alterava a contagem de linhas e verifiquei a distribuição individual, o detalhe anual, janeiro, dezembro, janela compacta, aceitação e recusa noutra sessão.
- A repetição revelou que o MySQL podia arredondar a data do convite para o segundo seguinte e rejeitar uma resposta imediata. Ajustei o instante de criação para a precisão de segundos do dump, também na conta e participação de criança. Os dois testes de precisão falharam antes da correção e passaram depois. No MySQL local, enviei e aceitei um convite de adulto na segunda metade do mesmo segundo. Repeti com criação e cancelamento de convite de criança. O ensaio usou um canal de e-mail isolado.

- Em Utilizadores e permissões, criei outra conta de administrador, editei o nome, alterei o perfil para Adulto e confirmei o login dessa conta. A gestão de perfis usa o catálogo pelo nome e o serviço existente. A lista mantém o NIF fora das linhas de pesquisa.
- O gestor cancelou pela View um convite de adulto preparado pelo DAO. Confirmei o estado Cancelado no MySQL. O teste JDBC de convites passou a verificar que outro membro ativo não pode listar nem cancelar os convites enviados.
- Num orçamento de 1 000 € em preparação para 2027, o serviço rejeitou 35,5% para um limite de 30%. A correção para 14,5% e 15,5% gravou 145 € e 155 €. Outra distribuição de 10% em partes iguais gravou duas linhas de 50 €. Verifiquei os valores por SQL.
- A View oferecia propostas para 2026 já confirmado e abria esse ano depois de guardar 2027. Alinhei o filtro com a condição do serviço e passei a abrir o ano da proposta. Confirmei ambos os comportamentos ao repetir o percurso.

## Movimentos, séries e documentos

- [D15](https://trello.com/c/9QNFcU3Q) · A frequência vem de `PeriodicidadeDaoImpl`. A data final é exigida pelo Model para gerar as ocorrências. A opção mensal e anual usa provisoriamente o calendário já usado pelos fechos. A equipa ainda deve decidir entre calendário e dias fixos. Ao entrar na conta pessoal ou selecionar o agregado partilhado, o serviço atualiza as ocorrências elegíveis. O detalhe permite alterar uma ocorrência, alterar o valor e a descrição desta e das seguintes ou terminar a série com confirmação.
- Em MySQL local o JavaFX recusou a série sem data final e criou três mensalidades de 12,34 €. Só a primeira estava visível. Alterar a partir da primeira guardou 23,45 € nas três. Após ocultar a ocorrência atual na base de ensaio, o novo login recuperou apenas essa ocorrência. O encerramento desativou os três movimentos. O teste JDBC de regressão começa em 31 de janeiro e verifica o fim de fevereiro, o regresso ao dia 31 de março e a preservação da ocorrência anterior após alterar e terminar a série em fevereiro.
- [D13](https://trello.com/c/HNFw39lR) · A consulta por NIF usa o catálogo MySQL. A classificação sugerida vem do último movimento acessível desse fornecedor quando a rubrica ainda está vazia. O registo manual usa NIF, denominação e CAE e mantém o fornecedor sem validação externa. Confirmei a rejeição de NIF inválido, a reutilização do mesmo ID em dois movimentos simples, numa série e numa despesa dividida, e a reversão da criação de fornecedor quando o registo falhou.
- [D14](https://trello.com/c/aQUTBXfA) · O detalhe permite escolher um motivo do catálogo e adicionar uma nota opcional. A gravação usa a sessão e a participação validadas por `JustificacaoService`. Uma despesa apresentou o alerta de excesso e, depois de gravar, a nota apareceu no detalhe. Confirmei a ligação à despesa por consulta SQL.
- [M08](https://trello.com/c/bRAj74j8) · O botão Escolher PDF solicita confirmação antes de associar o nome e caminho local. Ler PDF continua a servir apenas para preencher o formulário. O anexo é de um movimento individual, incluindo uma ocorrência já criada. A referência fica na transação do movimento. No MySQL local confirmei a releitura e a reversão da edição ao tentar gravar um segundo PDF. No macOS, selecionei a fatura, confirmei o aviso do caminho e retirei o anexo do rascunho antes de gravar. O ficheiro não é enviado para outro computador.
- `DocumentoView` e `FornecedorView` são novos. As alterações desta fase abrangem `ContaController`, `AgregadosController`, `MovimentosController`, `ValidacaoCampos`, `ConsultaMovimentoService`, `MovimentoService`, `RegistoFaturaService` e `PersistenciaJdbcIT`. Reutilizei os DAOs, as validações e as transações existentes, sem mudar o esquema, o FXML ou o CSS.

## Funcionalidades e validação

| Ecrãs ou componentes | Ligações e comportamento | Validação |
| --- | --- | --- |
| Entrada, conta e perfil | Registo transacional, login, tentativas falhadas, perfil, palavra-passe e desativação da própria conta usam MySQL por padrão. `--memoria` mantém o modo temporário. | Registo, duplicado, bloqueio, nova sessão, alteração de perfil e novo login foram verificados em JDBC isolado e na interface JavaFX. Não foi criada conta na base partilhada. |
| Dashboard, atividade e análise | Atividade do histórico, ganhos, despesas, saldo e taxa de poupança calculados pelos Services. Análise mensal, comparação com o ano anterior, exportação CSV da execução anual ou mensal, gráfico de seis meses, previsão e estado de execução das rubricas. | Verifiquei o painel vazio, indicadores com um movimento, gráfico e valores de orçamento na análise. Comparei o dashboard em tamanhos normal e compacto. |
| Movimentos, formulário e detalhe | Pesquisa por descrição ou nome comercial, filtros por período, datas, rubrica, autor, fornecedor, tipo e necessidade, detalhes, registo simples de receitas e despesas, edição e desativação lógica. Usa os Services e recarrega a conta persistida. | Criação, abertura, edição, desativação após confirmação, filtros e reentrada foram confirmados no JavaFX isolado. |
| Exportação de movimentos | `ExportarMovimentosService` produz CSV do filtro atual. O utilizador escolhe o destino e vê o resultado da gravação. | Destino escolhido e conteúdo validado no macOS. A montagem e a gravação são delegadas ao serviço. |
| Registo e revisão de PDF | O leitor PDFBox extrai a camada de texto. `OcrService` interpreta o conteúdo e a revisão permite aplicar os valores ao formulário, preservando o rascunho. | Um PDF criado para o teste foi lido, tendo o serviço devolvido a data e o total esperados. Confirmei a abertura pelo seletor nativo, a aplicação dos dados revistos e a preservação da descrição. |
| Orçamento, detalhe e exportação | Filtros de ano e mês. Criação, desativação e reativação de rascunhos, confirmação do orçamento, adição, alteração e remoção de linhas anuais por rubrica. Projeção mensal e exportação CSV e PDF pelo Service existente, com leitura e gravação em MySQL no modo padrão. | No JavaFX isolado, verifiquei criação, linha anual, recarga após novo login, previsões, pré-visualização do CSV e confirmação. |
| Fechos | O `FechoService` usa a transação e os DAOs MySQL para fechar e reabrir o mês e fechar o ano. | Fecho e reabertura mensais e fecho anual confirmados na interface e em JDBC isolado. O ano fechado permaneceu bloqueado após reinício. A proposta do ano seguinte pode ser revista e guardada como rascunho. |
| Rubricas e ajuda | Lista de rubricas ativas, pesquisa de FAQs por categoria e texto e sugestão de resposta a partir das perguntas publicadas. A consulta pública omite perguntas ou categorias inativas. | O catálogo foi lido no formulário e no orçamento. Verifiquei pesquisa e visibilidade pública das FAQs com dados controlados. |
| Objetivos | Mostra métricas dos movimentos e lista, cria, edita e ativa/desativa objetivos pelo `ObjetivosPoupancaService` e DAOs existentes. Não inventa saldo individual por meta, que o Model não guarda. | Consulta e alterações de metas foram exercitadas pela interface e JDBC isolado. A criação requer orçamento anual editável no ano atual e permissão de Gestor. |
| Definições e integrações | Guarda tipo de trabalhador, rendimento mensal e limiares de alerta na participação e respetivos DAOs. A moeda permanece sem persistência no esquema. A configuração SMTP/NIF é apenas lida localmente. | Alterações e recarga das preferências foram verificadas na interface JavaFX e em JDBC isolado. A verificação de SMTP/NIF não invoca fornecedores nem mostra segredos. |
| Navegação e componentes comuns | Login como ponto de entrada, rotas privadas protegidas, navegação por teclado, seletor Pessoal/Agregado e ajuda pública sem menu privado. | Os 25 ecrãs foram carregados em três tamanhos. Verifiquei as rotas do percurso funcional e a separação de contexto entre Pessoal e Agregado. |

## Funcionalidades pendentes e motivos

| Área | Dependência |
| --- | --- |
| Recuperação e notificações | Recuperação de crianças pelo gestor e recuperação por e-mail validadas localmente. Falta configurar o modelo da escola, SMTP e HMAC e testar a entrega externa. |
| Membros e convites | Criação e seleção de agregado, consulta, saída, encerramento, remoção e respostas a convites ligadas. O gestor pode criar, consultar, reenviar e cancelar convites pendentes. Validei a resposta de crianças e a seleção entre dois agregados. |
| Propostas | Consulta, aceitação e recusa ligadas. Distribuições iguais e individuais com pré-visualização, cópia do ano anterior e projeção por mês validadas na interface. A equipa deve decidir como representar sugestões e eliminação sem uma tabela própria, conforme [D09](https://trello.com/c/4QxOTJTx). |
| Administração | A mudança de tipo de rubricas existentes aguarda decisão sobre M06. O dump guarda categorias como Habitação, enquanto o Model deriva a categoria do tipo. A edição do nome e do estado preserva ambas as colunas. |
| Movimentos | Divisões iguais e por percentagem validadas. A equipa definiu estes dois métodos. A introdução por valor e a alteração de totais já divididos requerem decisão. A série e a divisão são percursos separados. O armazenamento partilhado de anexos, o modo de cálculo mensal e anual, os limites de recorrência e o tratamento de digitalizações aguardam decisão. [D16](https://trello.com/c/kpjzpeM2) |
| Outras opções | Sem suporte aprovado para moeda ou histórico de alertas. O contacto de suporte usa SMTP e um endereço local configurado. O histórico de movimentos e a execução continuam a exportar CSV. |
| Ambientes | MySQL local validado. Medi os catálogos e a ajuda pública pela VPN. Os ecrãs privados foram testados localmente porque o login pode gravar dados na base da escola. |

## Alterações e deduções

- `AplicacaoPda` continua a abrir e redimensionar os FXML existentes. O modo normal liga-se ao MySQL. `ContaController`, `MovimentosController`, `OrcamentosController` e `AjudaController` ligam os controlos aos Services e mantêm o estado necessário à execução.
- O login persistido mantém a identidade como instância canónica do `AuthService`; perfil, participação e operações seguintes reutilizam a sessão. A edição do perfil grava pelo DAO dentro de uma transação.
- Fechos, metas e preferências usam os respetivos Services/DAOs existentes. Não é calculado um saldo individual por meta, pois o Model não guarda contribuições por objetivo, nem se persiste moeda sem suporte no esquema.
- Reutilizei o caminho em memória já implementado para as operações pessoais. Os dados vêm dos campos preenchidos pelo utilizador, dos catálogos consultados e dos cálculos do domínio. A View não cria identificadores persistidos nem atribui permissões para contornar os Services.
- Usei uma tarefa JavaFX para acessos JDBC, processamento de PDF e exportação de ficheiros. Os resultados de operações que terminam depois de sair do ecrã deixam de atualizar essa View. As operações de conta bloqueiam temporariamente a navegação até a sessão ficar consistente.
- Mantive o CSV de movimentos e acrescentei PDF ao orçamento anual, conforme o seletor do desenho original. Os valores mensais vêm da repartição da linha anual já definida no Model. O ficheiro PDF escolhido para leitura permanece no local de origem.
- As dependências de produção adicionadas são Apache PDFBox para PDF e Gson para JSON. A extração do PDF fica em `LeitorPdfDigital` e a interpretação da fatura continua em `OcrService`. A integração reutiliza os Models e os DAOs do projeto. Os ajustes aos DAOs estão discriminados no inventário.
- A View experimental original permanece na sua pasta e branch. A cópia da integração foi feita sobre `develop` e conserva os ficheiros locais que não constavam do remoto. A entrega está na worktree ligada à conversa para revisão GitFlow.

## Problemas encontrados e corrigidos

- Os botões de demonstração estavam desligados ou apenas navegavam. Os botões ligados no fluxo normal usam eventos JavaFX de ação e carregam estado real. O histórico abre o movimento escolhido.
- A lista de rubricas do formulário era fixa e variava por tipo com dados de demonstração. Agora carrega rubricas ativas e filtra pelo tipo de rubrica modelado. O formulário exige nova confirmação dos valores antes de registar um movimento a partir de PDF.
- O resumo de orçamento falhou no arranque do ecrã porque o seletor CSS não encontrava o rótulo do valor. Identifiquei os valores pelo ID do FXML e confirmei o arranque e a atualização através da navegação normal.
- A revisão de contexto identificou ecrãs com estrutura diferente da habitual. A mensagem de dependência mantém o cabeçalho, o menu e as rotas aplicáveis, sem deixar os dados de exemplo visíveis na execução normal.
- Corrigi o atalho que podia mostrar o histórico pessoal quando a View estava no contexto do agregado. A área partilhada bloqueia essa consulta enquanto a participação persistida estiver indisponível.
- A revisão das reentradas identificou que a identidade carregada pelo login MySQL não estava no índice canónico do `AuthService`, bloqueando operações posteriores de perfil. O login agora mantém a instância persistida durante a sessão, e perfil e palavra-passe são gravados pelo DAO.
- A validação visual mostrou que o texto de indisponibilidade do semáforo truncava. O estado sem orçamento usa um traço com descrição acessível. Quando há orçamento, a execução é calculada e tem texto que pode quebrar em mais de uma linha.

## Verificações e reprodução

Os caminhos em `target/` referem-se aos resultados locais da execução e não integram a branch.

- **Compilação e testes.** Com JDK 17, o empacotamento executou os 131 testes da aplicação. O perfil `jdbc-isolado` executou separadamente 41 testes H2. As duas execuções terminaram sem falhas, erros ou testes ignorados.
- **Arranque e pré-visualização.** `mvn -o -B -ntp javafx:run -Djavafx.args=--check` carregou 25 ecrãs em 1360×765, 1000×700 e 650×400, incluindo os componentes FXML partilhados. O verificador cobre ainda a troca de contexto e as proteções dos campos de entrada. `target/check-preview.log`
- **Integração de controlos.** O percurso JavaFX em H2 MySQL verificou cadastro, login, movimentos, orçamento, perfil, preferências, objetivos e fecho/reabertura. O H2 foi usado apenas localmente; a instância partilhada não recebeu gravações.
- **Revisão visual.** Comparei o dashboard funcional com as capturas da View de referência. Conferi a hierarquia, a grelha, os valores reais e a navegação em janela normal e compacta. `target/verificacao-view/dashboard-funcional-normal.png` · `target/verificacao-view/dashboard-funcional-compacto.png`

Depois de confirmar o destino JDBC de testes, a equipa também pode iniciar a aplicação pela raiz da worktree no Mac.

```sh
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
mvn javafx:run
```

O registo consulta os catálogos do servidor configurado. Fornece as variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` ou o `db.properties` local, seguindo o exemplo do projeto. O modo `mvn javafx:run -Djavafx.args=--preview` abre o desenho original com os seus valores de apresentação.

## Dúvidas e próximos passos

1. Antes de testar na escola, confirmar a ligação em leitura com `./TESTAR_PDA.command --verificar-bd`. As gravações dos ensaios devem continuar no ambiente isolado.
2. Continuar os percursos pendentes na base MySQL local, mantendo os dados de teste separados da instância partilhada.
3. Confirmar o modelo atualizado pelo António e testar a entrega autorizada. Rever com a equipa as propostas, o acesso a PDFs, os limites de recorrência e as restantes notificações.
4. Obter a revisão cruzada do PR #62 pelo GitFlow acordado. Validar em particular a paridade visual e os seletores de ficheiros nos outros sistemas operativos da equipa.

## Inventário e correções

- Criei `AgregadosController`, `PropostasController`, `DivisaoView` e `AdministracaoController`. Adaptei `AplicacaoPda`, `ControlosView`, `ContaController`, `MovimentosController`, `OrcamentosController` e `AjudaController`. Mantive os FXML e CSS. Os controlos de listas e formulários são preenchidos em Java com os registos disponíveis.
- `PropostaOrcamentoService` lista as propostas pendentes da própria conta e reutiliza a resposta transacional. `ConsultaMovimentoService` obtém os dados do detalhe. `PersistenciaJdbcIT` cobre o isolamento das propostas, a segunda resposta e a precisão do fecho.
- O login exigia uma participação pessoal também para administradores. O tipo da sessão passa a determinar a entrada. Quando só há um agregado partilhado ativo, a interface seleciona-o. Havendo vários, aguarda uma escolha explícita. As preferências dizem respeito à participação selecionada.
- O MySQL arredondava um fecho com 876 ms para o segundo seguinte. Reproduzi a rejeição de uma reabertura 10 ms depois. `FechoMensalDaoImpl` passou a enviar segundos inteiros, em conformidade com DATETIME do dump. A repetição imediata, o teste JDBC e o percurso JavaFX passaram sem alterar o esquema.

### Inventário do PR

O inventário completo, com os caminhos e alterações por ficheiro, está no GitHub. Em relação à base `e14b3273`, a branch acrescenta 108 ficheiros e altera 48. Os 71 recursos acrescentados incluem 28 FXML, um CSS, sete ficheiros de fontes e 35 ícones da View trazidos de `codigo-view`. Há 28 ficheiros Java novos e 46 alterados em `src/main/java`. O restante inclui código Java, os testes JDBC isolados, o lançador e a documentação. [Ficheiros do PR #62](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/62/files)

| DAOs alterados | Razão |
| --- | --- |
| `AgregadoDaoImpl` | Consulta parametrizada da associação pessoal e verificação do ID gerado. |
| `ConviteDaoImpl` | Atualização condicional de um convite ainda pendente. |
| `FechoMensalDaoImpl` | Precisão temporal do fecho e da reabertura alinhada com DATETIME do dump. |
| `MembroDaoImpl` | Proteção contra gravações sobre participações encerradas e gravação do estado sem alterar preferências e verificação do ID gerado. |
| `DespesaDivididaDaoImpl` | Consulta de parcelas pendentes por membro e agregado, com filtro de visibilidade do movimento. |
| `MovimentoDaoImpl` | Consulta de recorrências ocultas elegíveis no arranque, filtros do histórico e reutilização das referências dentro de cada lista. |
| `PerguntaFrequenteDaoImpl` | Leitura sob bloqueio antes de editar ou alterar a visibilidade e utilização do catálogo de categorias da mesma consulta. |
| `RubricaDaoImpl` | Leitura sob bloqueio e atualização específica do nome e estado, preservando a categoria original. |
| `CodigoRecuperacaoDaoImpl` | Gravação de tentativas, invalidação e consumo do código. |
| `TipoUtilizadorDaoImpl` e `UtilizadorDaoImpl` | Criação administrativa concorrente, bloqueios, atualização de credenciais, tratamento de e-mail duplicado e leitura do estado da conta. |

O esquema versionado mantém-se. Para obter a listagem de ficheiros no terminal, corre `git diff --name-status e14b3273...HEAD` na branch do PR.


## Histórico das fases anteriores

As notas seguintes registam o estado de cada fase. As validações e pendências atuais estão nas secções iniciais.

### Verificação posterior com a VPN da escola

A ligação à instância MySQL configurada em `codigo-view` foi confirmada com autenticação JDBC e `SELECT 1`. A instância contém os quatro campos recentes do dump e os catálogos de cadastro Adulto, Gestor e Ativa. Na primeira consulta a tabela de rubricas estava vazia e a consulta de perguntas frequentes públicas devolveu zero resultados. Uma verificação posterior encontrou 21 rubricas ativas. A verificação manteve a base partilhada em leitura.

Com a instância real como fonte dos catálogos, arranquei a janela normal, verifiquei o cadastro em memória, a rejeição de uma palavra-passe inválida, a entrada na área pessoal, o aviso de rubricas em falta e a saída. A configuração existente foi ligada localmente à worktree e fica ignorada pelo Git. Para os testes manuais no Mac, abre [TESTAR_PDA.command](TESTAR_PDA.command). `target/verificacao-view/entrada-mysql.log`

## Uma janela da aplicação por utilizador

O arranque normal adquire um bloqueio local do sistema operativo antes de abrir o ecrã de entrada. Uma segunda abertura termina com um aviso, preservando a sessão da primeira janela. Fechar a janela liberta o bloqueio. O modo automatizado `--check` continua a renderizar os ecrãs sem abrir uma segunda janela. `target/verificacao-view/instancia.log`

## Persistência disponível para testes

O arranque `./TESTAR_PDA.command` usa cadastro, login, perfil, movimentos, orçamento, metas, preferências e fechos persistidos. Usa-o com a configuração de uma **base MySQL de testes** com o esquema atualizado e rubricas ativas. `./TESTAR_PDA.command --memoria` ativa o fluxo temporário.

Foram verificados em JDBC isolado o cadastro atómico, rollback por e-mail repetido, tentativas falhadas, perfil e palavra-passe, movimento, orçamento, meta e fecho mensal; o percurso JavaFX confirmou a recarga após sair e voltar a entrar. As gravações destes testes foram feitas apenas na base isolada. Falta repetir a validação de escrita num MySQL de testes real.


## Revisão da consistência do perfil

- `AuthService` volta a ler a conta da sessão por ID antes de validar a palavra-passe atual. A leitura com bloqueio e as escritas usam a mesma transação. As novas informações só chegam à sessão depois do commit.
- `ContasMySql` reutiliza a consulta protegida para entrada por e-mail e edição por ID. Uma tentativa incorreta é gravada antes de devolver a mensagem de erro. Ao atingir o limite existente, a sessão termina e a próxima entrada encontra o bloqueio temporário guardado.
- A suite Maven passou os 122 testes. O percurso JDBC em H2 confirmou a alteração de credenciais, a contagem persistida de tentativas, o fim da sessão e a rejeição de nova entrada durante o bloqueio.
- A escrita na instância MySQL de testes e os restantes critérios do relatório JDBC continuam por validar.


## Gestão de agregados partilhados em JDBC

- `AgregadoService` carrega os catálogos existentes e usa a sessão ativa para identificar a conta. A criação grava agregado e gestor inicial na mesma transação e identifica o agregado pessoal pela chave explícita da conta.
- A consulta verifica a participação e a existência de um único gestor ativo. As cópias devolvidas omitem a palavra-passe e aplicam as mesmas restrições de acesso aos dados de participação que o fluxo em memória.
- Saída e remoção bloqueiam o agregado durante a transação e mantêm a participação histórica com o estado e a data de saída. A desativação da conta de criança, quando aplicável à remoção, faz parte da mesma transação.
- `AgregadoDaoImpl` consulta a associação pessoal com um parâmetro JDBC. O esquema e os ficheiros da View desta etapa continuam como estavam.
- A suite Maven passou os 122 testes. O percurso JDBC em H2 confirmou criação, leitura, rejeição de consulta sem participação e de remoção sem permissão, saída e remoção com histórico. A ligação dos ecrãs e a verificação de escrita em MySQL ainda estão pendentes.


## Respostas a convites e cancelamento em JDBC

- O serviço de gestão de convites usa os catálogos e DAOs existentes para consultar convites pendentes do destinatário e gravar aceitação, recusa ou cancelamento. Quando se tenta responder ou cancelar após o fim do prazo, grava a expiração.
- A aceitação de um adulto grava a participação pendente de proposta de orçamento. A lógica da criança reutiliza a participação existente e mantém as regras de ativação ou desativação da conta. A resposta e as alterações relacionadas pertencem à mesma transação. O DAO atualiza apenas convites que ainda estão pendentes.
- A suite Maven passou os 122 testes. O percurso JDBC em H2 confirmou a aceitação de adulto, rejeição de outro destinatário e da segunda resposta, expiração, cancelamento e rollback do membro quando falha a escrita do convite. A validação posterior de contas de criança cobre a aceitação e a recusa.
- Na fase inicial, a lista omitia convites fora do prazo e só a tentativa de resposta ou cancelamento gravava a expiração. A validação atual no início do relatório descreve a correção. A opção B e os testes posteriores estão descritos no início do relatório.


## Encerramento de conta e agregado partilhado em JDBC

- `AuthService` valida a confirmação, bloqueia os agregados da conta por ordem de ID e desativa a conta na mesma transação em que encerra as participações abertas. A sessão termina após o commit. A operação é recusada se deixar um agregado partilhado ativo sem o seu único gestor.
- `AgregadoService` permite ao gestor encerrar logicamente o agregado partilhado e resolver os convites pendentes na mesma transação. Cancela os válidos e marca como expirados os que passaram do prazo. Os convites com estado terminal e o histórico financeiro são preservados.
- `UtilizadorDaoImpl` disponibiliza o bloqueio da conta para a resposta a convites e permite coordenar a criação da participação com a desativação da conta.
- Os 122 testes Maven passaram. No percurso JDBC em H2, verifiquei a confirmação obrigatória, a recusa de desativação do único gestor, a recusa de encerramento por uma conta sem autorização, a releitura dos estados finais, a preservação do histórico e o fim da sessão.
- A ligação dos botões da View e as gravações num MySQL de testes ainda estão por validar. O computador tem Homebrew, mas não encontrei um servidor MySQL local ou um motor de contentores instalado.


## Criação e bloqueio administrativo em JDBC

- `GestaoContasService` carrega os tipos de conta da base. A preparação explícita do primeiro Administrador bloqueia a linha do catálogo e verifica se já existe uma conta desse tipo, incluindo contas inativas ou bloqueadas.
- A criação por Administrador confirma a conta atual pela sessão e pelo registo guardado. Para um Adulto, `AuthService` reutiliza o registo atómico da conta, agregado pessoal e participação.
- O bloqueio administrativo grava a flag própria e substitui um eventual bloqueio temporário. O desbloqueio repõe as tentativas e limpa os campos dos bloqueios. A transação bloqueia as duas contas por ID e confirma que o Administrador continua ativo.
- Foram revistos `ContasMySql`, `UtilizadorDaoImpl` e `TipoUtilizadorDaoImpl`. Os 122 testes Maven passaram e o percurso JDBC em H2 confirmou a preparação do primeiro Administrador, a recusa da duplicação, a criação de Adulto com participação, as permissões e o login após desbloqueio.
- A inicialização é uma operação explícita do serviço. Ainda faltam a ligação ao ecrã administrativo, os restantes casos de gestão e a verificação num MySQL de testes. Não foram criadas contas na base partilhada.


## Edição, tipo e estado das contas em JDBC

- `GestaoContasService` guarda as alterações de nome, e-mail, NIF, tipo e estado ativo. A autorização volta a ler a conta do Administrador e a transação bloqueia as contas envolvidas por ordem de ID.
- `AuthService` e `ContasMySql` reutilizam a associação explícita ao agregado pessoal. A transição para Adulto cria agregado e participação Gestor se a associação ainda não existir, na mesma transação que altera o tipo. Quando já existe, verifica que continua utilizável.
- A promoção para Administrador é recusada se a conta ainda tiver uma participação de Gestor num agregado partilhado ativo. Esta proteção adicional no percurso JDBC evita deixar o agregado com um gestor que já não cumpre o requisito de ser Adulto.
- Os 122 testes Maven passaram. Em H2, confirmei edição e releitura, recusa de edição de conta inativa, desativação, reativação, criação do agregado pessoal na transição e reutilização do mesmo agregado ao repetir a transição. Verifiquei a recusa de despromoção da própria conta e da promoção de um gestor partilhado.
- As ações desta etapa estão no serviço e ainda não são chamadas pelo ecrã administrativo. Falta a validação de escrita num MySQL de testes.


## Recuperação de palavra-passe em JDBC

- O dump de 16/12 já inclui `codigo_recuperacao.tentativas_falhadas`. O serviço usa o DAO de recuperação para gravar o verificador HMAC, contar falhas, aplicar o limite existente e consumir o código. O segredo mantém-se na configuração externa.
- O código e a palavra-passe são alterados na mesma transação com a conta bloqueada por registo. O reset limpa tentativas e o bloqueio temporário identificado. Preserva bloqueios administrativos e bloqueios antigos sem classificação para evitar contornar uma decisão administrativa.
- O pedido guarda o código, chama o serviço de notificações e invalida pedidos anteriores na mesma transação. Uma exceção na notificação reverte o pedido e preserva o anterior. Depois de uma entrega real, uma falha de commit ainda pode exigir um novo pedido. A caixa de saída em memória permanece nos testes isolados.
- Os 122 testes Maven passaram. Em H2, confirmei HMAC sem OTP na tabela, rollback com falha simulada na notificação, cinco falhas persistidas entre instâncias, uso único, preservação do bloqueio administrativo e entrada com a nova palavra-passe após desbloqueio.
- A ligação ao ecrã e a escrita no MySQL local foram verificadas posteriormente. Falta testar a entrega externa.


## Recuperação de criança e validação de respostas a convites

- `RecuperacaoPasswordService` identifica o gestor pela sessão, bloqueia o agregado e as contas e consulta as duas participações ativas na base. O gestor tem de ser Adulto e exercer o papel Gestor. O alvo tem de ser uma criança do mesmo agregado. A operação grava apenas o novo hash e o estado de autenticação permitido pelo fluxo.
- O serviço de convites termina a sessão da criança após confirmar a recusa que desativou a sua conta.
- Os 122 testes Maven passaram. Em H2, verifiquei aceitação com ativação da participação existente, recusa com encerramento da participação, desativação da conta e término da sessão. Verifiquei também a recusa da recuperação por uma conta alheia ao agregado, a recusa de pedir OTP para a criança e o login com a palavra-passe redefinida pelo gestor.
- A recuperação pelo gestor e a resposta da criança foram depois verificadas no JavaFX com MySQL local.


## Diagnóstico reproduzível da configuração MySQL

Corre `./TESTAR_PDA.command --verificar-bd` na raiz do repositório. O diagnóstico usa a mesma configuração JDBC que a aplicação e abre a ligação em leitura. Confirma `isValid`, `SELECT 1`, campos recentes do dump, catálogos do registo e rubricas ativas. Dá um estado de erro distinto se a ligação falhar ou a base abrir sem os catálogos e campos necessários ao percurso pessoal.

- Na instância configurada, o diagnóstico confirmou os quatro campos do dump, Adulto, Gestor, Ativa e 21 rubricas ativas.
- A falha de ligação foi exercitada num endereço local sem servidor, com configuração de teste. A saída mostrou SQLState e código e omitiu a palavra-passe de teste.
- `mvn package` passou os 122 testes. A inspeção do JAR confirmou a classe de diagnóstico e a ausência de `db.properties`.
- O diagnóstico comprova a ligação e as leituras descritas. Falta a validação de gravações e permissões de escrita num MySQL de testes.


## Geração e resposta a propostas de orçamento

- `PropostaOrcamentoService` carrega o orçamento em preparação, as linhas existentes e as rubricas pelos DAOs. A proposta usa as tabelas de orçamento atuais. A cópia do ano anterior, a divisão em partes iguais e a distribuição por rubrica reutilizam os cálculos existentes.
- A geração bloqueia o agregado e o orçamento durante a gravação, confirma a permissão de gestor pelo serviço de orçamento e persiste todas as novas linhas na mesma transação. Não confirma automaticamente o orçamento.
- O membro pendente autenticado pode ler a proposta confirmada do seu agregado e só ele pode aceitá-la ou recusá-la. A recusa grava `Rejeitada` sem preencher a data de saída.
- A suite Maven passou os 122 testes. Em H2, confirmei os três modos, a releitura dos valores, o rollback da primeira linha quando falha a segunda, a consulta pelo convidado, a recusa de acesso por outro utilizador e as duas respostas.
- Ainda faltam a ligação dos ecrãs de proposta, a notificação real e a validação de gravações num MySQL de testes.


## Gravação de movimentos compostos

- `MovimentoService` regista uma despesa com fornecedor opcional e as suas parcelas na mesma transação. As partes iguais e as percentagens escolhidas reutilizam `DespesaDivididaService`, com as regras existentes de autorização, estado e arredondamento.
- Os 122 testes Maven passaram. Em H2, forcei uma falha na segunda parcela e confirmei a reversão da primeira parcela e do próprio movimento. Verifiquei os valores guardados em partes iguais e por percentagem, o fornecedor associado, a transferência da parcela recusada para o autor e o bloqueio de alteração do total já dividido.
- Em H2, validei ainda a gravação e consulta de uma justificação e o ciclo de uma série mensal, incluindo criação, edição das ocorrências seguintes e desativação da ocorrência futura.
- Os controlos para estas operações ainda dependem da ligação ao ecrã. O armazenamento de anexos e a validação de gravações num MySQL de testes continuam pendentes.


## Confirmação e consulta de faturas PDF

- `RegistoFaturaService` consulta a referência PDF apenas depois de confirmar o acesso ao movimento. A resposta contém o ID, o nome e o caminho registados. O serviço de consulta reutiliza as regras do histórico para selecionar a última classificação desse fornecedor no agregado.
- O modelo atual guarda metadados e caminho em `documento_pdf`. O fluxo não abre, copia nem distribui o ficheiro indicado pelo caminho. A definição do armazenamento e acesso aos ficheiros fica como decisão da equipa.
- Os 122 testes Maven passaram. Em H2, confirmei a referência e a sugestão de classificação, a rejeição do acesso por um não membro, a rejeição de um segundo anexo e a reversão da fatura e do fornecedor quando a escrita do PDF falha.
- Falta ligar ao ecrã o uso da referência e da sugestão. A validação num MySQL de testes e a conservação do ficheiro entre computadores continuam por fechar.


## Templates de notificações guardados

- `CatalogoNotificacoes` usa os DAOs existentes para resolver o tipo pela designação, omitir tipos e templates inativos e devolver apenas uma correspondência. O serviço de recuperação exige o marcador `{codigo}` no corpo. O serviço de orçamento aceita os assuntos indicados pela equipa para os três eventos distintos e exige um template próprio para cada um.
- Na base MySQL configurada, a leitura encontrou um template ativo para cada tipo Convite, RecuperacaoPassword, Orcamento e Movimento. O de recuperação não contém `{codigo}`; o único template de orçamento não satisfaz os três eventos. São lacunas de configuração de conteúdo, sem necessidade de alterar o esquema.
- Os 122 testes Maven passaram. Em H2, verifiquei a seleção por tipo e assunto, a exclusão de registos inativos, o preenchimento dos marcadores do orçamento na caixa de saída de teste e a rejeição de um template de recuperação sem o marcador obrigatório.
- A entrega real continua dependente de canal e templates aprovados. A leitura da base partilhada não alterou templates nem enviou mensagens.


## Testes JDBC reproduzíveis

O perfil Maven de teste `jdbc-isolado` executa `PersistenciaJdbcIT` com H2 em modo MySQL. Cada caso usa uma base em memória com nome próprio e um esquema mínimo em `src/test/resources/persistencia-isolada.sql`. A configuração de testes é explícita e não usa `db.properties`.

```sh
mvn -Pjdbc-isolado test
```

- Os catorze casos passaram. Cobrem registo e login, tentativas no perfil, aceitação de convite, recuperação, rubricas, atualização de recorrências, concorrência no orçamento, fecho anual, alertas no registo de despesas, preferências após encerramento da participação, gestão de FAQs, consulta de parcelas pendentes, recusas concorrentes e alterações de objetivos entre orçamentos.
- Nesta fase, a suite normal executou 122 testes sem o perfil. A escrita no MySQL real continua a exigir um ambiente de testes autorizado.


## Gestão de rubricas em JDBC

- `CatalogoRubricasService` confirma a conta de Administrador sob bloqueio e grava na mesma transação. Uma desativação ou mudança de tipo concorrente não pode ocorrer entre essa confirmação e a gravação.
- `RubricaDaoImpl` lê a rubrica sob bloqueio durante a edição e a alteração de estado. Assim, alterar o estado de uma rubrica a partir de uma seleção antiga preserva o nome e o tipo entretanto gravados.
- O teste JDBC isolado confirmou criação, rejeição de nome repetido, edição, desativação lógica, rollback de uma criação e recusa de escrita após desativar a conta noutra ligação. A validação posterior pela interface consta da secção de gestão do catálogo.


## Ocorrências recorrentes ao reabrir a aplicação

- `FechoService.tornarVisiveisNoArranque` tem uma versão JDBC que confirma a participação ativa da sessão no agregado e reutiliza a regra de recorrência para disponibilizar os movimentos até ao fim do mês atual. A autorização de Gestor continua a ser exigida para fechar e reabrir meses.
- `MovimentoDaoImpl` carrega apenas ocorrências ativas, ocultas e elegíveis do agregado. A transação guarda as alterações de visibilidade em conjunto, sem criar fechos nem mexer nas ocorrências eliminadas ou futuras.
- O teste JDBC isolado confirmou a releitura das novas flags, o rollback quando a gravação da segunda ocorrência falha, a recusa de acesso sem participação e a repetição sem alterações adicionais. Falta chamar o serviço no arranque da View e validar a escrita num MySQL de testes.


## Gravações concorrentes de orçamento e fecho anual

- `OrcamentoService` bloqueia o agregado antes do orçamento e confirma a participação do Gestor dentro da transação. A criação, a edição de linhas, a confirmação, a eliminação e a geração de propostas seguem a mesma ordem que o fecho anual.
- O teste de concorrência em H2 confirmou que uma edição aguarda o agregado bloqueado por outra ligação. Após o encerramento do agregado, uma nova tentativa é recusada e os dados ficam como estavam. O teste de fecho anual confirmou a exigência dos doze meses, a releitura da data de fecho e a recusa da reabertura. A proposta calculada continua a ser devolvida para confirmação posterior, conforme o comportamento existente.
- O percurso JavaFX em JDBC isolado confirmou o cadastro, a autenticação, o orçamento e a releitura após nova entrada. Os três modos de proposta e o rollback das respetivas linhas voltaram a passar no percurso isolado. A validação de gravações num MySQL de testes permanece pendente.

## Registo, diagnóstico e embalagem

- `UtilizadorDaoImpl` distingue e-mail duplicado de falha de ligação ou de gravação. A View existente apresenta o motivo da recusa. O DAO exige a chave gerada pela inserção da conta antes de continuar a transação do registo.
- O percurso JavaFX em H2 confirmou a mensagem ao repetir um e-mail com maiúsculas e o login com a conta inicial. O teste JDBC confirmou que a tentativa repetida não deixou um agregado nem uma participação extra na base isolada.
- O Maven exclui `db.properties` da cópia de recursos e do JAR. Num projeto temporário, coloquei um ficheiro de teste com o mesmo nome em `target/classes` e confirmei que ficou fora do JAR.
- Numa verificação anterior da base configurada, o JDBC devolveu `08S01` porque o endereço não resolveu por DNS. O diagnóstico agora identifica esse caso sem imprimir o endereço nem as credenciais. A leitura tinha sido confirmada anteriormente com a VPN ligada. A ligação foi restabelecida. Os testes de escrita decorreram apenas no MySQL local.


## Persistência após encerrar e abrir de novo

Executei dois processos JavaFX sucessivos sobre a mesma base H2 em ficheiro, em modo MySQL e numa pasta de teste isolada. O primeiro registou a conta, gravou e editou dados nos ecrãs existentes e fechou a janela. O segundo arrancou no ecrã de entrada com os campos vazios, autenticou-se com o e-mail e a palavra-passe alterados e voltou a mostrar o movimento de 13,00 €, o rendimento de 2 400,00 €, os limiares 75/95 e a projeção mensal de 10,00 € da rubrica orçamentada a 120,00 € por ano. Ambas as execuções terminaram com sucesso. Evidência local em `target/verificacao-view/reinicio-jdbc-view.log`. A repetição com MySQL continua pendente.

## Alertas calculados no registo de despesas

- `MovimentoService.registarMovimentoComAlerta` guarda a despesa e devolve o aviso calculado na mesma transação. A avaliação usa o histórico autorizado do mês e da rubrica, as linhas do orçamento anual e os limiares da participação guardados na base. O cálculo continua em `AlertaService`, segundo a regra existente do UC20.
- O teste JDBC isolado confirmou o aviso no primeiro limiar, o excesso no segundo, a ausência de repetição depois de atingir o excesso, a exclusão de movimentos de outro mês e o caso de despesa sem orçamento.
- O registo simples apresenta o aviso. A análise mensal permite consultar os alertas atuais de execução e abrir o detalhe dos movimentos. Os avisos de receitas ou recorrências em falta e a distribuição de notificações continuam pendentes.


## Preferências e encerramento de participações

- Uma gravação das preferências a partir de uma instância antiga podia repor o estado anterior e apagar a data de saída. `MembroDaoImpl` só atualiza participações ainda abertas. A aceitação de convites de criança, as saídas e as remoções usam uma escrita limitada ao estado e à data de saída, preservando as preferências guardadas noutra operação.
- O teste JDBC isolado reproduziu a sequência com duas cópias da mesma participação. O encerramento preservou o rendimento gravado entretanto e a gravação posterior pela cópia antiga foi recusada. Repeti os percursos de aceitação e recusa de convites, encerramento de conta e releitura das preferências depois de fechar e abrir o JavaFX.


## Gestão de perguntas frequentes

- A criação, a edição e a alteração de visibilidade de FAQs voltam a confirmar a conta de Administrador sob bloqueio e gravam na mesma transação. As alterações a uma FAQ existente usam o registo bloqueado para evitar sobrescrever texto ou visibilidade com uma versão anterior.
- O teste JDBC isolado confirmou a criação e pesquisa pública, a edição, a desativação e reativação e a ocultação da FAQ quando uma categoria ancestral está inativa. Uma desativação concorrente da conta impediu a gravação, tal como uma tentativa posterior com a sessão anterior.
- A ajuda pública já lê o catálogo pelo serviço. A ligação dos controlos administrativos e a validação de gravações num MySQL de testes continuam pendentes.


## Consulta das parcelas pendentes

- `DespesaDivididaService.listarParcelasPendentes` usa a conta autenticada e uma participação ativa no agregado. O DAO filtra as parcelas pendentes e o serviço aplica as regras do histórico de movimentos. A resposta contém o movimento, a descrição, a data, a percentagem e o valor, sem expor dados de outras contas.
- Em JDBC isolado, confirmei a consulta pelo destinatário, a ausência de parcelas de outro agregado e de movimentos ocultos, a recusa da consulta sem participação e o desaparecimento da parcela da lista após resposta. Duas recusas concorrentes imputaram ao autor os 100,01 € da despesa com a percentagem total de 100%.
- A ligação ao ecrã e a gravação no MySQL local foram verificadas. Falta a notificação aos intervenientes. [Cartão D16](https://trello.com/c/kpjzpeM2)


## Gravação de objetivos de poupança

- As gravações de objetivos seguem a mesma ordem de bloqueios que os fechos e as alterações de orçamento. Uma mudança de orçamento bloqueia a origem e o destino e confirma que o objetivo ainda pertence à origem antes de gravar.
- O teste JDBC isolado confirmou que uma alteração aguarda o desbloqueio do agregado de destino. Após uma tentativa que excedeu esse prazo, o objetivo continuou no orçamento de origem. Ao repetir, a mudança e a desativação foram gravadas e relidas. O percurso JavaFX confirmou a criação e a leitura das metas.

## Opções do lançador

`./TESTAR_PDA.command --ajuda` mostra os modos disponíveis. O lançador encaminha `--memoria`, `--preview` e `--check` para o JavaFX e mantém `--verificar-bd` para o diagnóstico em leitura. Uma opção desconhecida ou vários argumentos fazem o comando terminar com código 2 antes de abrir a aplicação. Foram verificados oito percursos do lançador. A execução real com `--check` confirmou a verificação de 25 ecrãs.

## Verificação de retoma

Após a retoma do trabalho, a suite JDBC isolada voltou a passar com 14 casos e a suite Maven completa voltou a passar com 122 casos. O checkout permanece limpo à exceção do `AGENTS.md` local já existente e não versionado. O PR continua aberto na branch `feature/integracao-view-pda`, com destino `develop`.
