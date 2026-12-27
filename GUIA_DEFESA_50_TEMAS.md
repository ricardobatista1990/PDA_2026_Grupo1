# Margem · 50 perguntas para a defesa

Comecem pelas dez primeiras perguntas. Uma pessoa faz a pergunta e outra explica o exemplo sem ler a resposta. Depois abram o método indicado e troquem de papéis. Quando todos conseguirem alterar um pormenor do exemplo e prever o efeito, avancem.

As linhas referem-se à versão de entrega. Se entretanto mudarem o código, pesquisem pelo nome do método. Um DAO é a classe que lê e grava na base de dados. FXML é o ficheiro que descreve os elementos do ecrã.

## 1–10 · O caminho de uma despesa

### 1. O que acontece quando clicamos em Guardar?

O formulário valida o tipo e o destino, converte o valor e a data, verifica a rubrica e pede confirmação. Segue uma despesa de 12,50 € e mostra em que passo uma data impossível a faria parar.

Ver [`FormularioMovimento.reverEGuardar`](src/main/java/com/gestaofinanceira/view/FormularioMovimento.java#L304) · linhas 304–321.

### 2. Porque existem um formulário, uma classe de gravação e um serviço?

O formulário recolhe campos. A gravação junta os dados, o fornecedor e os anexos. O serviço aplica as regras do movimento. O DAO faz a operação na base de dados. Na defesa, aponta cada passagem no editor.

Ver [`GravacaoMovimento.guardarNovo`](src/main/java/com/gestaofinanceira/view/GravacaoMovimento.java#L71) · linhas 71–75.

### 3. O que acontece se a gravação falhar a meio?

Uma transação reúne alterações que devem ficar gravadas em conjunto. No fim, commit confirma as operações. Se ocorrer uma falha, rollback desfaz as alterações dessa transação. Usem o exemplo de um movimento com uma nota.

Ver [`DatabaseConnection.inTransaction`](src/main/java/com/gestaofinanceira/dao/DatabaseConnection.java#L99) · linhas 99–132.

### 4. Como é que um objeto Java se torna uma linha da tabela?

O DAO prepara o INSERT e preenche cada ponto de interrogação pela sua posição. Depois executa a instrução e recolhe o identificador gerado. Escolhe uma coluna e encontra o respetivo set no código.

Ver [`MovimentoDaoImpl.inserir`](src/main/java/com/gestaofinanceira/dao/movimentos/MovimentoDaoImpl.java#L41) · linhas 41–90.

### 5. Como é reconstruído o movimento que aparece no histórico?

O ResultSet representa os resultados da consulta. O método lê os campos da linha atual, encontra os objetos associados e chama o construtor de Movimento. Explica por que o fornecedor pode faltar e a rubrica é necessária.

Ver [`MovimentoDaoImpl.mapear`](src/main/java/com/gestaofinanceira/dao/movimentos/MovimentoDaoImpl.java#L314) · linhas 314–360.

### 6. Um valor SQL nulo e o número zero são iguais?

Ao ler uma coluna numérica com getLong, o Java pode devolver zero nos dois casos. wasNull esclarece se a última coluna lida era nula. Procura a verificação feita logo depois de ler fornecedor_id.

Ver [`MovimentoDaoImpl.mapear`](src/main/java/com/gestaofinanceira/dao/movimentos/MovimentoDaoImpl.java#L314) · linhas 314–360.

### 7. Por que guardar objetos já lidos num mapa?

Se dez movimentos apontam para o mesmo utilizador, o primeiro pode exigir uma consulta. Os restantes podem reutilizar o objeto pela chave. Mostra onde o método procura, carrega e guarda o valor e quando o mapa deixa de ser usado.

Ver [`JdbcHelper.obterReferencia`](src/main/java/com/gestaofinanceira/dao/JdbcHelper.java#L28) · linhas 28–36.

### 8. O que determina se uma despesa aparece no histórico?

Verificam-se o estado, a visibilidade, o agregado e a participação do autor na altura do registo. Uma saída posterior do grupo não apaga por si só o histórico desse autor.

Ver [`ConsultaMovimentoService.visivelPara`](src/main/java/com/gestaofinanceira/service/ConsultaMovimentoService.java#L289) · linhas 289–307.

### 9. Qual é a diferença entre a data da compra e a data de registo?

Uma compra de 31 de março introduzida a 2 de abril conta para março na análise. Para confirmar a participação do autor, o serviço consulta o instante do registo. Explica o que muda se o autor só entrou em abril.

Ver [`ConsultaMovimentoService.autorParticipavaNoRegisto`](src/main/java/com/gestaofinanceira/service/ConsultaMovimentoService.java#L309) · linhas 309–328.

### 10. Posso corrigir hoje uma despesa de um mês fechado?

A verificação usa a data do documento. Um ano fechado impede a alteração. Com o ano aberto, ainda é preciso consultar o fecho do mês. Testa oralmente os casos de mês aberto, fechado e reaberto.

Ver [`FechoService.podeAlterar`](src/main/java/com/gestaofinanceira/controller/fecho/FechoService.java#L312) · linhas 312–322.

## 11–20 · Java e JavaFX na aplicação

### 11. Como se escolhe o modo de execução?

No arranque, os argumentos determinam se há pré-visualização, verificação de ecrãs, uso de memória ou persistência. O modo --check percorre ecrãs de exemplo. A abertura normal ativa o acesso aos dados persistidos.

Ver [`AplicacaoPda.start`](src/main/java/com/gestaofinanceira/view/AplicacaoPda.java#L129) · linhas 129–176.

### 12. Como é que um ficheiro FXML ganha comportamento?

O FXML define os controlos. A aplicação escolhe o ecrã e o switch chama o método que liga esses controlos às ações. Procura registar-movimento e segue a chamada até ligarFormulario.

Ver [`AplicacaoPda.ligarEcra`](src/main/java/com/gestaofinanceira/view/AplicacaoPda.java#L342) · linhas 342–405.

### 13. Porque validar enquanto se escreve e voltar a validar ao guardar?

O filtro impede caracteres e formatos indevidos. Ao sair do campo, o formulário verifica limites e obrigatoriedade. O serviço ainda tem de aplicar as regras quando o pedido vem de outro ponto da aplicação.

Ver [`ValidacaoCampos.configurarCampoNumerico`](src/main/java/com/gestaofinanceira/view/ValidacaoCampos.java#L25) · linhas 25–69.

### 14. Por que uma consulta não deve bloquear a janela?

Uma tarefa corre em segundo plano. Quando acaba, a interface recebe o resultado ou o erro. Encontra onde o botão fica temporariamente bloqueado e explica o que o utilizador vê durante a espera.

Ver [`ControlosView.executar`](src/main/java/com/gestaofinanceira/view/ControlosView.java#L179) · linhas 179–206.

### 15. O que acontece se eu mudar de ecrã antes de chegar a resposta?

A consulta pode acabar depois da navegação. O código verifica se a vista ainda é a atual antes de aplicar o resultado. Imagina abrir o histórico e saltar imediatamente para o perfil.

Ver [`ControlosView.vistaAtual`](src/main/java/com/gestaofinanceira/view/ControlosView.java#L213) · linhas 213–215.

### 16. Como explicar Supplier e a seta em Java?

Supplier representa uma operação que devolve um valor quando é chamada. Aqui passa-se a operação de registo ao código dos anexos. A seta permite dizer o que fazer mais tarde. Identifica o ponto em que a operação é efetivamente executada.

Ver [`GravacaoMovimento.guardarNovoComAnexos`](src/main/java/com/gestaofinanceira/view/GravacaoMovimento.java#L118) · linhas 118–121.

### 17. Para que serve um record neste projeto?

Rascunho agrupa os campos que vão ser necessários ao regressar da pré-visualização. Tem métodos para consultar esses valores. Se um campo referir um objeto mutável, esse objeto continua a poder mudar.

Ver [`FormularioMovimento.guardarRascunho`](src/main/java/com/gestaofinanceira/view/FormularioMovimento.java#L296) · linhas 296–302.

### 18. O que significa a letra T em GenericDao e JdbcHelper?

É um tipo que fica definido em cada utilização. Ao passar um DAO de rubricas, o mapa e o resultado usam Rubrica. O limite EntidadeIdentificavel exige que o objeto tenha identificador.

Ver [`JdbcHelper.obterReferencia`](src/main/java/com/gestaofinanceira/dao/JdbcHelper.java#L28) · linhas 28–36.

### 19. Porque se devolve Optional em vez de uma empresa vazia?

Pode não existir fornecedor para o NIF indicado. Optional representa a presença ou ausência de um resultado. Mostra os dois caminhos no formulário e distingue uma pesquisa sem correspondência de uma falha da consulta.

Ver [`ConsultaMovimentoService.consultarFornecedor`](src/main/java/com/gestaofinanceira/service/ConsultaMovimentoService.java#L68) · linhas 68–73.

### 20. Porque existe a variável aLimpar?

Limpar vários controlos pode disparar vários eventos. Enquanto aLimpar está ativa, os eventos intermédios não voltam a consultar a lista. No fim, uma só atualização aplica o conjunto de filtros.

Ver [`FiltrosHistorico.ligar`](src/main/java/com/gestaofinanceira/view/FiltrosHistorico.java#L63) · linhas 63–98.

## 21–30 · Contas, famílias e partilhas

### 21. Qual é a diferença entre utilizador, membro e agregado?

O utilizador é a conta de uma pessoa. O agregado é o grupo. O membro liga ambos e guarda o papel, o estado e as datas dessa participação. Desenha uma pessoa ligada a dois agregados.

Ver [`Membro.getAgregado`](src/main/java/com/gestaofinanceira/model/membro/Membro.java#L140) · linhas 140–142.

### 22. O que distingue uma conta guardada de uma sessão ativa?

Uma conta pode existir sem uma sessão aberta. O início de sessão verifica os dados da conta e as credenciais e produz uma sessão. Mostra como a aplicação recupera essa sessão para outros pedidos.

Ver [`AuthService.iniciarSessaoPersistida`](src/main/java/com/gestaofinanceira/service/AuthService.java#L441) · linhas 441–462.

### 23. Como verifica a aplicação uma palavra-passe?

O registo guarda o resultado de uma derivação com um valor aleatório próprio, chamado salt. Na entrada, a aplicação usa os parâmetros guardados para calcular e comparar o resultado. Explica por que duas contas podem guardar resultados diferentes para a mesma palavra-passe.

Ver [`HashPalavraPasse.verificar`](src/main/java/com/gestaofinanceira/service/HashPalavraPasse.java#L43) · linhas 43–71.

### 24. Como se decide se um código de recuperação ainda serve?

São selecionados os códigos válidos naquele instante. Se nenhum corresponder, o serviço regista as tentativas falhadas. Localiza o limite de tentativas e distingue a validação do passo posterior de mudar a palavra-passe.

Ver [`RecuperacaoPasswordService.validarCodigoGuardado`](src/main/java/com/gestaofinanceira/service/recuperarpassword/RecuperacaoPasswordService.java#L224) · linhas 224–245.

### 25. Quem pode gerir os convites de um agregado?

O serviço confirma a pessoa autenticada e procura uma participação ativa com o papel de gestor no agregado em causa. Para convidar ou voltar a convidar um adulto, o endereço tem de corresponder a uma conta de adulto ativa. Para uma criança, o gestor indica um endereço livre e cria a conta ao enviar o convite.

Ver [`PermissoesConvite.validarGestor`](src/main/java/com/gestaofinanceira/service/gerirconvites/PermissoesConvite.java#L51) · linhas 51–74.

### 26. Porque aceitar um convite pode envolver mais de uma tabela?

O convite guarda o pedido e a participação liga a pessoa ao agregado. Segue a resposta e descreve o estado de ambos antes e depois. Inclui os casos de convite recusado e de resposta repetida.

Ver [`GerirConvitesService.responderConvitePersistido`](src/main/java/com/gestaofinanceira/service/gerirconvites/GerirConvitesService.java#L301) · linhas 301–303.

### 27. Que dados deve receber quem consulta os membros?

O serviço identifica a conta e a participação, confirma o acesso e constrói o detalhe a devolver. Compara o que é preparado para o gestor e para outro participante do mesmo grupo.

Ver [`AgregadoService.consultarAgregadoPersistido`](src/main/java/com/gestaofinanceira/service/AgregadoService.java#L243) · linhas 243–273.

### 28. Porque se criam cópias de membros?

Se uma vista recebesse o próprio objeto interno, uma alteração local poderia mudar dados mantidos pelo serviço. A cópia separa a consulta do original e permite escolher os dados a incluir. Segue também a cópia do utilizador associado.

Ver [`CopiasAgregado.copiarMembro`](src/main/java/com/gestaofinanceira/service/CopiasAgregado.java#L208) · linhas 208–212.

### 29. Como se dividem 10 € por três pessoas sem perder um cêntimo?

Convertem-se 10 € em 1 000 cêntimos. Cada pessoa recebe 333 e sobra um, atribuído à primeira. As parcelas ficam em 3,34 €, 3,33 € e 3,33 €. Explica também o caso de dois cêntimos para três pessoas.

Ver [`DespesaDivididaService.calcularValoresIguais`](src/main/java/com/gestaofinanceira/service/DespesaDivididaService.java#L414) · linhas 414–430.

### 30. Porque é que uma parcela pendente pode não aparecer?

O serviço cruza as parcelas com os movimentos que a pessoa pode consultar. Só inclui as que têm um movimento visível associado. Mostra como se usam os identificadores para fazer essa comparação.

Ver [`DespesaDivididaService.listarParcelasPendentes`](src/main/java/com/gestaofinanceira/service/DespesaDivididaService.java#L244) · linhas 244–271.

## 31–40 · Orçamentos, contas e previsões

### 31. O que distingue uma rubrica de uma linha de orçamento?

A rubrica identifica uma categoria, por exemplo Água. A linha associa essa rubrica a um orçamento anual e a um valor previsto. O método recebe meses de 1 a 12 e converte o número na posição da lista, que começa em zero.

Ver [`LinhaOrcamento.getValorDoMes`](src/main/java/com/gestaofinanceira/model/orcamento/LinhaOrcamento.java#L156) · linhas 156–161.

### 32. Como repartir 1 000 € por 12 meses sem erros de arredondamento?

O código usa BigDecimal, arredonda a base para baixo e distribui os quatro cêntimos que sobram. Os primeiros quatro meses ficam com 83,34 € cada e os restantes com 83,33 €. Faz a soma à mão.

Ver [`LinhaOrcamento.getValoresMensais`](src/main/java/com/gestaofinanceira/model/orcamento/LinhaOrcamento.java#L138) · linhas 138–153.

### 33. Porque se usa uma percentagem acumulada?

A percentagem da proposta é repartida por rubricas. Para calcular a linha atual, arredonda-se o total acumulado e subtrai-se o valor já atribuído. Assim, os pequenos arredondamentos não se somam de forma independente.

Ver [`PropostaOrcamentoService.gerarEmPartesIguais`](src/main/java/com/gestaofinanceira/controller/orcamento/PropostaOrcamentoService.java#L312) · linhas 312–347.

### 34. Por que percorrer as rubricas duas vezes?

A primeira passagem verifica rubricas e percentagens. Só depois de confirmar que a soma cabe no limite se criam as linhas. Experimenta distribuir 80% por duas rubricas de 50% e 40%.

Ver [`PropostaOrcamentoService.gerarPorRubrica`](src/main/java/com/gestaofinanceira/controller/orcamento/PropostaOrcamentoService.java#L356) · linhas 356–391.

### 35. O que pode acontecer se duas pessoas alterarem o mesmo orçamento?

As duas operações podem tentar trabalhar sobre os mesmos registos. O serviço agrupa os identificadores sem repetições num TreeSet e pede os bloqueios por ordem crescente, primeiro dos agregados e depois dos orçamentos.

Ver [`ObjetivosPoupancaService.gravarComBloqueios`](src/main/java/com/gestaofinanceira/controller/gerirobjetivospoupanca/ObjetivosPoupancaService.java#L370) · linhas 370–393.

### 36. Em que difere o fecho do ano do fecho de um mês?

Um fecho mensal bloqueia um período do agregado. O anual altera o estado do orçamento e impede alterações ao ano. Segue as verificações dos meses em falta e mostra onde se impede uma alteração posterior.

Ver [`FechoService.fecharAno`](src/main/java/com/gestaofinanceira/controller/fecho/FechoService.java#L376) · linhas 376–428.

### 37. Se uma despesa começa a 31 de janeiro, que dia terá em março?

No modo mensal por calendário, cada data parte da data inicial. Fevereiro ajusta-se ao último dia disponível e março pode voltar ao dia 31. Compara com somar um número fixo de dias.

Ver [`DespesaRecorrenteService.calcularDatas`](src/main/java/com/gestaofinanceira/controller/movimentos/DespesaRecorrenteService.java#L45) · linhas 45–56.

### 38. Porque pode o semáforo parecer diferente da percentagem apresentada?

O número mostrado é arredondado. A decisão compara os valores sem arredondar a taxa, usando os limites do membro. Explica o que acontece quando o gasto atinge exatamente o limite de excesso.

Ver [`AlertaService.corDoGasto`](src/main/java/com/gestaofinanceira/controller/alertas/AlertaService.java#L139) · linhas 139–153.

### 39. O que significam saldo e desvio no painel?

O saldo real é o que entrou menos o que saiu. O desvio é o saldo real menos o saldo orçamentado. Se o orçamento apontava para um saldo de 300 € e sobraram 250 €, o desvio é −50 €. Se sobraram 350 €, o desvio é +50 €.

Ver [`MovimentosController.mostrarIndicadores`](src/main/java/com/gestaofinanceira/view/MovimentosController.java#L1078) · linhas 1078–1100.

### 40. Como é calculada a previsão de gastos?

O método projeta a média diária dos gastos até hoje para a duração do período. Num mês de 30 dias, 100 € gastos até ao dia 10 dão uma previsão de 300 €. Uma despesa extraordinária pode distorcer essa estimativa.

Ver [`AnaliseService.prever`](src/main/java/com/gestaofinanceira/controller/analise/AnaliseService.java#L142) · linhas 142–163.

## 41–50 · Faturas, exportação e prova do funcionamento

### 41. O que a aplicação consegue ler de uma fatura em PDF?

Procura códigos QR fiscais. Com um código válido, propõe o NIF, a data e o total. Sem código, passa ao preenchimento manual. Se encontrar faturas distintas no mesmo ficheiro, pede uma de cada vez.

Ver [`LeituraFatura.lerFatura`](src/main/java/com/gestaofinanceira/service/lerpdf/LeituraFatura.java#L28) · linhas 28–44.

### 42. Como se distingue um QR fiscal utilizável de outro código?

O método separa os campos e verifica, entre outros dados, o NIF, o tipo de documento, a data e o formato do total. Um conteúdo inválido produz um resultado vazio. Mostra o tratamento de uma data impossível.

Ver [`QrFiscal.interpretar`](src/main/java/com/gestaofinanceira/service/lerpdf/QrFiscal.java#L32) · linhas 32–52.

### 43. Porque pode ser ignorada uma resposta que chegou com sucesso?

O utilizador pode ter trocado o NIF ou escolhido uma rubrica enquanto esperava. A resposta é comparada com a versão da consulta e o fornecedor atual. Uma escolha manual deve ser respeitada.

Ver [`FornecedorView.sugerirRubrica`](src/main/java/com/gestaofinanceira/view/FornecedorView.java#L184) · linhas 184–207.

### 44. Como se usa o código de atividade económica do fornecedor?

O CAE principal tem prioridade se estiver no catálogo. Sem essa correspondência, o serviço só sugere uma categoria quando as correspondências alternativas apontam para uma única categoria. Duas categorias diferentes deixam a decisão ao utilizador.

Ver [`CategoriasCae.classificar`](src/main/java/com/gestaofinanceira/service/lerpdf/CategoriasCae.java#L37) · linhas 37–55.

### 45. Como se escolhe entre histórico, atividade e texto?

Primeiro filtram-se rubricas de gasto ativas e compatíveis. O histórico tem prioridade sobre a atividade, que precede o indício textual quando este existe. No registo atual, o formulário envia esse indício vazio. Mostra por que duas opções válidas podem exigir escolha manual.

Ver [`ClassificacaoFatura.escolher`](src/main/java/com/gestaofinanceira/service/lerpdf/ClassificacaoFatura.java#L51) · linhas 51–93.

### 46. Como se relaciona o anexo com a despesa?

Depois de validar o PDF, o serviço grava o movimento, cria o anexo e guarda os bytes usando o identificador desse anexo. Os três passos estão na mesma transação. Explica o que acontece se o último falhar.

Ver [`RegistoFaturaService.guardarComPdf`](src/main/java/com/gestaofinanceira/service/lerpdf/RegistoFaturaService.java#L373) · linhas 373–389.

### 47. Porque é que o total de uma exportação depende dos filtros?

A exportação trabalha sobre os movimentos selecionados. O código constrói as linhas do CSV e soma gastos e rendimentos. Compara uma exportação de todo o mês com outra limitada a uma rubrica.

Ver [`ExportarMovimentosService.exportar`](src/main/java/com/gestaofinanceira/service/exportarmovimentos/ExportarMovimentosService.java#L57) · linhas 57–68.

### 48. Para que serve testar a identidade de dois objetos?

Dois objetos podem ter o mesmo identificador e ocupar lugares diferentes na memória. O teste usa assertSame para verificar a reutilização na mesma consulta e assertNotSame para verificar que uma nova consulta obtém outro objeto.

Ver [`JdbcHelperTest.mesmaRubricaSoEReutilizadaDentroDaMesmaConsulta`](src/test/java/com/gestaofinanceira/dao/JdbcHelperTest.java#L23) · linhas 23–35.

### 49. O que provam os testes com H2?

Criam uma base temporária e exercitam o código de acesso a dados. Permitem repetir operações sem usar a base da equipa. Ainda é necessário distinguir o comportamento do H2 das particularidades do MySQL, sobretudo na concorrência.

Ver [`PersistenciaJdbcIT.abrirBaseIsolada`](src/test/java/com/gestaofinanceira/integracao/PersistenciaJdbcIT.java#L154) · linhas 154–167.

### 50. Como demonstrar que a aplicação continua a funcionar depois de simplificar o código?

Mostra uma regra isolada num teste unitário, uma gravação num teste de integração e um percurso no JavaFX. A comparação dos ecrãs complementa estes testes. Uma imagem igual, por si só, não prova que os dados foram gravados.

Ver [`NavegacaoIT.verificarExecucaoEHistorico`](src/test/java/com/gestaofinanceira/view/NavegacaoIT.java#L651) · linhas 651–799.
