# Margem · Notas para o relatório e para a segunda versão

## Decisões da entrega

- **Faturas.** Cada PDF aplicado substitui a data, o valor, a descrição, o NIF, o nome comercial e o CAE. Os dados em falta ficam por preencher. A categoria volta a ser calculada, mesmo com o mesmo NIF, excluindo o movimento em edição do histórico. Mantêm-se o agregado, a nota e a marca de gasto necessário. O total de um gasto já dividido continua bloqueado.
- **Substituição.** Cancelar a leitura ou escolher um ficheiro inválido preserva o rascunho. «Manter original» repõe os dados anteriores à primeira troca. Ao guardar, o movimento, a associação ao fornecedor e o PDF são atualizados na mesma transação. Se a nova fatura for guardada sem fornecedor, remove-se apenas a associação anterior. A loja continua no catálogo.
- **Leitura.** A app lê o QR fiscal localmente. O texto extraível do PDF pode ajudar na classificação. Um documento sem QR legível requer preenchimento manual. A consulta externa do fornecedor é uma etapa separada.
- **Exportação.** No CSV de movimentos, a quinta coluna contém o nome comercial e a sexta identifica o fornecedor. O Excel de execução orçamental agrega montantes por categoria.
- **Orçamento.** A confirmação bloqueia a edição. O fecho de períodos tem regras próprias. A tabela mostra tipo, categoria, anual e média mensal. A média arredondada serve para consulta. A distribuição dos cêntimos pelos meses mantém a soma anual.
- **Agregado.** A mesma estrutura da Visão geral pessoal mostra os dados do agregado escolhido. A atividade recente identifica o autor. A consulta de membros, convites, parcelas e categorias mantém-se disponível.
- **Objetivos.** O contador indica quantas metas estão ativas em orçamentos ainda abertos. O saldo do mês, por si só, não mede o progresso de uma meta.
- **Análise.** O primeiro gráfico compara os totais reais de rendimentos e gastos do mês ou ano selecionado e mostra o saldo. O segundo permite seguir gastos, rendimentos ou saldo com valores junto aos pontos. O terceiro compara os dois fluxos mês a mês.
- **Catálogo.** A rubrica de gasto 16 passa de «Poupança» para «Serviços financeiros». A alteração mantém a identidade da rubrica e as referências existentes. O histórico passa a apresentar a nova designação. A taxa de poupança e os objetivos mantêm o significado original.

### Desempenho da V1 · ponto 11

Em oito ecrãs, a reutilização dos dados na mesma abertura e as consultas agrupadas reduziram as leituras de 332 para 179 e as ligações de 22 para 14. A mediana do percurso no Mac com H2 em memória passou de 202,9 para 186,5 ms. A medição local inclui 30 rondas por versão. Falta validar em Windows e na rede da escola.

Consultar o [mapa de desempenho](PDA-desempenho.md) para o diagrama, as decisões por ficheiro, o texto para o relatório, o guião da defesa e os testes. O [gráfico](PDA-desempenho.png) e as [medições](PDA-desempenho.csv) acompanham o mapa.

### Edição e confirmação do orçamento · pontos 1 e 12

Ao premir Enter ou sair do campo, o gestor vê de imediato os totais recalculados. A aplicação guarda as alterações em conjunto ao sair e mantém o orçamento editável. Confirmar apresenta os totais e grava a decisão e os valores na mesma transação. Em caso de conflito ou falha da ligação, a janela conserva o rascunho em memória. Forçar o fecho pode perder alterações pendentes.

Num ensaio local com três alterações à mesma categoria, as ligações passaram de 18 para 2 e as consultas de 90 para 16. Os avisos são preparados uma vez após a gravação. Ver [diagrama e guião do rascunho](PDA-desempenho.md#rascunho-local-do-orçamento--pontos-1-e-12). Falta cronometrar a gravação na rede da escola.

### Entrada no agregado · ponto 13

Depois de aceitar o convite, o adulto consulta o orçamento confirmado por categoria, no ano completo ou em cada mês. Aceitar a proposta ativa a participação. Recusá-la termina essa tentativa de entrada e permite um novo convite. A resposta avisa o gestor e preserva os valores do orçamento. Consultar os valores mantém a participação pendente e não gera avisos.

Na revisão do relatório, atualizar UC10 e RF-ORC-11. A sugestão de valores descrita nos registos de dezembro foi retirada da V1 porque o orçamento apresentado ao convidado já está bloqueado. Em DA02 e DE03, distinguir a resposta do convidado de uma votação dos membros atuais.

### Validação dos formulários · ponto 14

Ao tentar avançar, a aplicação assinala em conjunto os campos que precisam de correção, desloca a página até ao primeiro e mantém o que foi preenchido. As mensagens acompanham a escrita. A validação local abrange registo, início de sessão, perfil, recuperação, movimentos, valor anual e distribuição de propostas. A base de dados continua a validar permissões, conflitos e dados partilhados. Nos ecrãs de entrada, registo e perfil, as palavras-passe são limpas quando os dados válidos seguem para o serviço.

Para demonstrar, escolher Gasto, preencher a data e escrever 25,00 €. Deixar em branco o agregado, a descrição e a categoria. Ao clicar em «Rever movimento», os três avisos aparecem juntos. Corrigir um campo de cada vez e confirmar que o valor se mantém. Uma vírgula final em `25,` exige correção tanto à saída do campo como na revisão. Num orçamento, retirar a opção de percentagens individuais deixa de exigir as parcelas ocultas.

### Revisão do movimento e fatura · ponto 15

A janela «Rever movimento» identifica o nome comercial e o NIF quando preenchidos. Mostra o nome do anexo atual ou a guardar. Numa troca, apresenta o PDF anterior e o que vai substituí-lo. «Voltar a editar» permite corrigir antes da gravação.

Na importação, a aplicação lê para memória uma cópia do PDF de até 10 MB. O leitor de QR e o registo usam o mesmo conteúdo. Antes, a gravação voltava a abrir o caminho original, que já podia apontar para outra fatura. O teste de integração troca o ficheiro nesse caminho antes de confirmar e compara o anexo guardado com o primeiro PDF, byte a byte. Um PDF legível sem QR continua a permitir preenchimento manual.

### Ações e linguagem da interface · ponto 16

A Visão geral distingue «Gasto previsto» de «Gasto orçamentado» e identifica rendimentos e gastos por texto, ícone e cor. Na Análise, o total realizado identifica os gastos reais do período. Nos desvios, um valor positivo significa um resultado favorável e um valor negativo indica um resultado desfavorável.

O gestor pode apagar definitivamente um rascunho e as respetivas linhas após confirmação. O ano volta a ficar disponível. A aplicação protege orçamentos confirmados, fechados, com objetivos associados ou alterados noutra sessão. Os rascunhos desativados em versões anteriores continuam recuperáveis. Descartar alterações locais conserva a versão guardada. Nas confirmações de risco, a opção inicial permite voltar atrás. No detalhe de uma despesa recorrente, desativar a ocorrência afeta só o registo selecionado. Terminar a série afeta esse registo e os seguintes.

### Membros e convites · ponto 17

O gestor só pode convidar um adulto que já tenha uma conta de adulto ativa. A aplicação valida o destinatário antes de guardar o convite e repete a validação ao reenviar. Se o endereço não estiver registado, mostra «Esta conta não existe.» junto ao botão e não envia email. Um convite antigo permanece pendente até haver resposta, cancelamento ou expiração. Para uma criança, o gestor usa um endereço livre, define uma palavra-passe inicial e cria a conta com o convite.

Um convite aceite podia desaparecer da lista antes de o adulto passar a membro ativo. O ecrã agora mostra a etapa e quem precisa de agir. O gestor vê os convites enviados do agregado selecionado e o convidado vê os seus recebidos. Os dados são lidos em conjunto após verificar o acesso.

| Situação | Próxima ação |
| --- | --- |
| Convite por responder | O destinatário aceita ou recusa. O gestor pode reenviar ou cancelar. |
| Adulto aceitou o convite e ainda não há proposta disponível | O gestor confirma um orçamento. |
| Proposta disponível | O adulto consulta e responde em «Propostas de orçamento». Aceitar conclui a entrada. |
| Criança aceita o convite | A participação fica ativa sem uma proposta de orçamento. |
| Membro ativo | O ecrã indica o papel e a participação ativa. |

Num ensaio separado em H2, a abertura de Membros e convites passou de 44 para 42 consultas de leitura e de cinco para três ligações. A medição cobre 15 rondas antes e 15 depois desta revisão.

Na apresentação, mostrar os dois perfis a acompanhar a mesma entrada. No relatório, distinguir a resposta do adulto que pretende entrar de uma votação de membros ativos. Manter a revisão futura de RF-AGR-03, RF-ORC-10, UC44, UC09–11, DA02 e DE03.

## Ideias para a V2

| Tema | Proposta | O que falta decidir ou validar |
| --- | --- | --- |
| Progresso de metas | Calcular o progresso e avaliar o cumprimento a partir do saldo real disponível. | Definir o período de referência e o efeito de correções ou de um saldo negativo. |
| Várias metas | Distribuir um montante de poupança por várias metas. | Evitar que o mesmo euro conte para duas metas. Decidir entre prioridades, percentagens e escolha manual. |
| Rendimentos | Comparar a execução com o rendimento orçamentado por categoria e mostrar desvios. | Distinguir a ausência de orçamento de um orçamento de zero. |
| Gastos partilhados | Evoluir a divisão e a aprovação de parcelas já disponíveis. | Definir o que acontece quando alguém recusa, corrige ou cancela uma parcela depois de outra ter sido aceite. |
| Discussão do orçamento | Durante a preparação, os membros adultos podem sugerir valores ao gestor antes da confirmação. | Definir quem pode ver cada rascunho e como o gestor analisa e incorpora as sugestões. |
| Agregados | Avaliar um acesso mais direto à criação de agregado. | Validar a utilidade com quem usa vários agregados. |
| Carregamento | Medir o tempo de abertura e reduzir o volume de dados lidos. | Comparar os mesmos ecrãs com a mesma conta e o mesmo histórico no Mac e em Windows. |

### Possível passo seguinte · limitar o histórico da Análise ao intervalo necessário

A Análise obtém o histórico antes de escolher o intervalo a mostrar. Começar por pedir à base apenas os movimentos necessários para o período visível. Em modo mensal, incluir os seis meses do gráfico e todos os meses desde janeiro para o desvio acumulado. Em modo anual, pedir o ano selecionado. Obter a lista de anos disponíveis separadamente para manter a navegação. Repetir a consulta ao mudar de agregado ou período e depois de uma alteração.

Medir cinco aberturas antes e depois com os mesmos dados. Comparar o tempo mediano até os valores ficarem visíveis, o número de linhas lidas e os totais apresentados. Incluir janeiro para verificar a passagem de ano. Só depois avaliar alterações maiores ao acesso à base.

## Vocabulário dos ecrãs e das exportações

| Termo | Significado |
| --- | --- |
| Tipo | Gasto ou Rendimento. Os totais aparecem como «Gastos» e «Rendimentos». |
| Categoria | Nome escolhido para o movimento, como Água, Habitação ou Salário. |
| Previsto | Estimativa, como a projeção dos gastos até ao fim do mês. |
| Orçamentado | Montante definido no orçamento para o período. |

O nome apresentado em «Categoria» corresponde a `rubrica.nome`. A classificação interna `rubrica.categoria` continua a agrupar opções para as sugestões por CAE. O formulário e as exportações mostram o nome da opção selecionada.

### Sinais dos desvios orçamentais

O desvio dos rendimentos é o valor real menos o orçamentado. O dos gastos é o orçamentado menos o real. A soma dos dois dá o desvio total, calculado como saldo real menos saldo orçamentado. Se os rendimentos coincidirem com o orçamento e os gastos ficarem 20 € abaixo, tanto o desvio dos gastos como o do saldo são **+20 €**. Se os gastos ultrapassarem o orçamento em 20 €, ambos são **−20 €**.

## Verificações a repetir em Windows

1. Abrir a pasta de entrega no IDE e usar a raiz do projeto como diretório de execução. Configurar as integrações localmente. Nunca incluir os ficheiros com credenciais na entrega.
2. Executar `TESTAR_PDA.cmd --testes` numa cópia de teste. Verificar os ecrãs com ampliação de 100% e 125%.
3. Escolher uma fatura, aplicar os dados e trocar de agregado. Confirmar NIF, nome comercial, categoria, data e total. Guardar e abrir o anexo.
4. Substituir por uma fatura de outra loja e confirmar que o detalhe e o CSV mostram os novos dados. Repetir com o mesmo NIF e uma categoria manual anterior, depois com um PDF sem QR. Confirmar que os dados fiscais em falta ficam vazios. Verificar «Cancelar substituição», «Manter original» e a rejeição de um PDF inválido.
5. Abrir o CSV no Excel com acentos, vírgula decimal e ponto e vírgula num nome. Conferir os totais mensais e anuais dos dois ambientes.
6. Nos testes de email autorizados, distinguir falha de configuração, aceitação pelo servidor e receção efetiva. Verificar também a pasta de spam. Um convite já guardado pode ser reenviado sem criar outro.
7. Em orçamentos de teste, editar várias vezes, mudar de agregado e voltar. Confirmar o último valor sem sair do campo e verificar o bloqueio. Testar a repetição da gravação após falha de ligação numa base isolada.
8. Numa cópia de teste, escolher um PDF e trocar o ficheiro por outro com o mesmo nome no Explorador. Em «Rever movimento», conferir loja, NIF e nome do anexo. Abrir o registo guardado e verificar que contém o PDF lido inicialmente.
9. Verificar os botões do orçamento e do detalhe de uma despesa recorrente. Abrir a confirmação de desativação e premir Enter sem mudar o foco. O registo deve manter-se ativo.
10. Conferir os estados de um convite com um adulto, o gestor e uma criança. Repetir com dois agregados, verificando que os convites enviados são os do agregado selecionado.
