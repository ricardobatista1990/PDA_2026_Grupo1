# Revisão final da integração JavaFX, DAOs e MySQL

> **Atualização do [PR #65](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/65)** · Consulta o [README](README.md) para os comandos atuais, demonstração MySQL local e Excel. As referências a PRs anteriores abaixo documentam as fases em que foram recolhidas as evidências.


16 de dezembro de 2026 · PR [#62](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/62) · branch `feature/integracao-view-pda` para `develop`

## Resultado e limites

A revisão partiu de `67b9665`, a versão analisada no relatório da equipa `RELATORIO_MUDANCAS_DAO_BD_CODEX.md`. A ligação entre a View e o MySQL já existia nessa versão. O trabalho desta fase incidiu na organização do acesso a dados, no tempo de resposta da interface, no primeiro administrador e na entrega de e-mails. O [relatório anterior](RELATORIO_INTEGRACAO_VIEW_PDA.md) documenta a passagem da View de demonstração para a aplicação com persistência.

O código passou nos testes locais descritos abaixo. A entrega real por e-mail depende de configuração local e de dados da escola. A equipa autorizou alterar consultas JDBC em Java e reservou os scripts e a manutenção da BD ao António. Não alterei qualquer ficheiro SQL, FXML ou CSS nesta fase, nem escrevi na BD da escola. Preparei a mensagem com o SQL separadamente para o Ryan encaminhar. Os exemplos e as credenciais de teste ficaram fora do Git.

## Decisões do Ryan

- A criação inicial do administrador é uma operação explícita no terminal. O registo público mantém o perfil de adulto.
- Em M06 a categoria apresentada pelo Java continua a derivar do tipo. Na edição de nome e estado, o DAO preserva a categoria original da BD. Assim, alterar o nome de uma rubrica de despesa não substitui «Habitação» por «Despesa». A mudança de tipo permanece bloqueada.
- SMTP e NIF ficam em configuração local. Os dois DAOs de configurações existem para compatibilidade com o esquema e não são uma forma de distribuir chaves aos clientes. O endereço de suporte também é local.
- O suporte só pode enviar quando houver uma configuração de SMTP e um destinatário válidos. O envio de convites conserva a opção anterior de guardar e permitir reenvio.
- Nas despesas divididas, só os titulares das parcelas recebem o aviso de criação. Cada resposta gera um aviso ao autor. Um movimento corrente sem divisão não gera estes e-mails.

## Alterações em Java

### Contas, transações e recuperação

1. Transferi para `UtilizadorDao` e `UtilizadorDaoImpl` as consultas de associação pessoal, autenticação e bloqueio. A leitura com bloqueio agora devolve a conta e o estado administrativo e temporário numa consulta. `ContasMySql` coordena a criação do agregado, utilizador, membro e associação dentro da mesma transação. As atualizações de estado continuam específicas para evitar que uma edição de perfil altere bloqueios.
2. As leituras compostas de orçamentos, propostas, agregados, objetivos de poupança, movimento, justificações e exportação de execução usam a transação da operação. A ligação física é reutilizada na mesma thread. Os modos em memória mantêm os seus percursos.
3. Os DAOs de convite, rubrica, template, configuração de API, configuração de e-mail e código de recuperação passaram a usar `JdbcHelper.extrairIdGerado`. Uma chave ausente, nula ou não positiva origina erro. Uma transação exterior consegue assim reverter uma operação composta.
4. Em membros, parcelas e linhas do orçamento, mapas locais reutilizam as referências já lidas para o mesmo ID. Não há cache entre sessões. Ainda são necessárias consultas para referências distintas. Não medi o ganho em milissegundos na VPN.
5. A fábrica MySQL de recuperação deixou de instanciar armazenamento em memória. A chamada acidental dos métodos que dependem desse armazenamento é recusada. O modelo e o DAO reconstituem o contador de tentativas, mantendo o incremento atómico na BD. A consulta do último código válido recebe a hora da aplicação. O código continua a seguir exclusivamente por e-mail e o utilizador introduz o valor na app. A BD guarda o hash.

### JavaFX

O executor já existente em `ControlosView` passa a tratar também o carregamento inicial das páginas. A aplicação oculta os dados de exemplo durante a consulta, mostra o estado de processamento e só aplica o resultado à vista que continua ativa. Durante uma operação que exige contexto estável, a vista fica temporariamente desativada. As consultas continuam a demorar o tempo da rede. Os pedidos são processados em série.

| Área | Operações passadas para segundo plano |
| --- | --- |
| Movimentos e documentos | Histórico, filtros, preparação da exportação, detalhe, consulta da referência do PDF |
| Painel, análise e poupança | Movimentos, indicadores, linhas orçamentais, preferências de alerta e leitura, criação, edição e mudança de estado de metas |
| Orçamentos | Resumo por período, detalhe, criação, adição, alteração e remoção de linhas, confirmação e dados da exportação |
| Fechos | Situação do período, fecho e reabertura mensal, fecho anual e disponibilidade da proposta seguinte |
| Agregados | Consulta dos agregados e membros, atualização de recorrências, convites, resumo financeiro e parcelas |
| Propostas | Lista, detalhe e carregamento de rubricas e planos para criação |

As ações recolhem valores dos controlos na thread JavaFX antes da operação. Os resultados atualizam a interface em callbacks. Mantive os controladores em memória usados em testes e demonstrações. No histórico, a lista de membros em memória só é obtida quando esse modo está ativo. A revisão cobriu os fluxos assinalados pela auditoria, sem certificar a ausência de chamadas síncronas em todos os caminhos da aplicação.

### E-mails após a gravação

`AvisosFinanceiros` reutiliza os serviços, o catálogo e o transporte SMTP existentes. A confirmação, a edição manual das linhas, a desativação e a reativação de um orçamento iniciam os avisos após a operação do serviço terminar. A desativação lógica usa o evento de eliminação e a reativação usa o de edição. A aplicação não envia avisos só por abrir o editor ou pré-visualizar propostas. Os destinatários são selecionados pelo serviço de orçamento existente. Mantive a criação de rascunhos e a geração de propostas separadas da confirmação.

Os três assuntos do tipo `Orcamento` são `Orçamento confirmado`, `Orçamento alterado` e `Orçamento desativado`. O modelo único do tipo `Movimento` pode incluir `{evento}` para distinguir a criação de uma parcela da resposta. O texto genérico antigo não distingue estes eventos. Cada destinatário recebe a sua mensagem individualmente. Se um envio falhar, tenta-se o seguinte e a View avisa que a operação foi gravada. Estes avisos financeiros não têm fila persistente nem reenvio automático. Não repitas a operação financeira para tentar reenviar um e-mail.

Na Ajuda, o visitante indica um e-mail para resposta. Com sessão iniciada usa-se o endereço da conta. O destinatário de suporte é fixado pela instalação. O formulário conserva a mensagem se a entrega falhar e limpa-a após aceitação pelo servidor. A aceitação SMTP não garante a chegada à caixa de entrada.

## Instalação e teste manual

Executar na pasta do projeto com JDK 17 e Maven. Confirmar previamente a configuração local da BD. O clone não contém credenciais. A configuração pode ser fornecida por variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` ou pelo ficheiro local ignorado `src/main/resources/db.properties`.

```bash
./TESTAR_PDA.command --verificar-bd
./TESTAR_PDA.command --criar-admin
./TESTAR_PDA.command
```

O segundo comando é opcional, só para o responsável pela instalação e apenas numa base autorizada que ainda não tenha administrador. Confirma o nome da base apresentado no terminal ou carrega em Enter para cancelar. Indica nome, e-mail, NIF opcional e palavra-passe duas vezes. A palavra-passe não aparece no terminal nem é um argumento. A operação reutiliza o bloqueio e a verificação de existência do serviço da equipa. O acesso ao terminal e à configuração da instalação deve estar reservado ao responsável. A confirmação do nome evita enganos e não substitui esse controlo de acesso.

Para testar no Mac do Ryan com a base manual, usa o atalho `ABRIR_PDA_LOCAL.command`. Atualizei a referência local ao lançador para abrir esta pasta `Codigo`. O atalho é externo ao repositório. O modo `--memoria` é temporário e `--preview` apresenta exemplos.

Para o suporte, define `suporte.email` em `integracoes.properties` ou `SUPORTE_EMAIL` no ambiente. Configura SMTP seguindo `integracoes.properties.example`. Para recuperação também são necessários o marcador `{codigo}` e `RECUPERACAO_OTP_HMAC_SECRET`. Não partilhar estes valores no PR, capturas ou relatórios.

## Evidências e problemas corrigidos

| Verificação | Evidência nesta revisão |
| --- | --- |
| Compilação limpa e testes JDBC | `mvn -o -B -ntp clean -Pjdbc-isolado test` passou nos 41 testes H2, incluindo a recusa de um segundo administrador e a releitura de uma tentativa de recuperação falhada |
| Empacotamento | `mvn -o -B -ntp package` passou nos 131 testes da aplicação. O JAR contém 28 FXML e exclui os dois ficheiros locais de configuração |
| JavaFX | `./TESTAR_PDA.command --check` verificou 25 ecrãs em três tamanhos. O teste estrutural é distinto do percurso funcional |
| Diagnóstico local | `--verificar-bd` confirmou ligação local. O atalho manual identificou `pda_manual` com 21 rubricas ativas. O diagnóstico da base de ensaio assinalou a falta de marcador e segredo de recuperação |
| Administrador | No terminal com MySQL local validei o cancelamento e a recusa de nova criação numa base com administrador. A primeira criação bem-sucedida foi exercitada pelo serviço em H2 |
| Percurso JavaFX com MySQL local | Registo de contas de teste pelo serviço, login pela interface, painel, filtro, detalhe e edição com controlo PDF, análise, metas, fechos, orçamento com criação e linha persistida, abertura da exportação, agregado, propostas, ajuda, saída e entrada com outra conta |
| SMTP isolado em TLS | O recetor local recebeu pedidos de suporte com e sem sessão. Com modelos temporários e três membros, confirmou os destinatários dos três eventos de orçamento, duas parcelas e duas respostas dirigidas ao autor. Repus o modelo de movimento e desativei os modelos temporários |
| Falha de entrega | Sem os três modelos de orçamento, confirmei a existência da linha gravada e do aviso visível depois do recarregamento do catálogo |

O primeiro arranque encontrou `NoClassDefFoundError: Catalogos`. Passei o registo local para a classe do controlador. O diretório de saída aberto no editor também impediu uma limpeza Maven. Repeti a compilação limpa numa cópia temporária dos fontes sem credenciais e confirmei de novo o arranque na pasta de trabalho. Na revisão do aviso de e-mail, separei a mensagem do estado de carregamento do catálogo para que a atualização não a apagasse.

Os percursos MySQL e SMTP usaram auxiliares temporários e dados de ensaio em `pda_local`. Não fazem parte dos testes Maven. Não executei o SQL preparado para o António, nem usei o SMTP externo. Não medi latência remota, nem confirmei presencialmente todos os diálogos, alterações e permissões em cada tamanho de janela.

## Entrega à equipa

1. O António deve confirmar o modelo de recuperação, os três assuntos de orçamento e o marcador de movimento. Na BD da escola os ajustes identificados são de conteúdo. O script de instalação antigo e o esquema H2 têm instruções distintas na mensagem privada.
2. O script versionado ainda precisa das colunas de associação, bloqueios e tentativas, dos estados de recusa e dos catálogos. O H2 precisa do estado de recusa de participação, dos comprimentos de descrição e nome comercial e das restrições de fecho mensal. Os testes passaram no H2 atual. Repeti-los depois da sincronização.
3. Depois da configuração externa, testar com contas e endereços autorizados a receção, o código expirado, o reenvio de convite e a falha parcial de SMTP. Medir a navegação pela VPN com dados representativos.
4. Mantêm-se as decisões anteriores sobre sugestões e eliminação de propostas, alojamento de anexos, notas de movimentos, preferência de idioma e moeda. Não foram criadas tabelas ou regras alternativas.

Para obter o inventário exato desta fase sem incluir alterações anteriores da equipa, usar `git diff --name-status 67b9665..HEAD` na branch do PR.
