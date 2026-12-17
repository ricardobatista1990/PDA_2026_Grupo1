# Decisões do PDA em 17 de dezembro de 2026

Cruzei os comentários da lista [Dúvidas e decisões da equipa](https://trello.com/b/AmqzS2Dv/pda-app-financas) com o código. As opções adotadas onde os comentários não fecham a regra estão identificadas abaixo.

## Estado da instalação

A base da escola já tem `movimento.nota` e `aviso_utilizador`. A equipa pode atualizar o código seguindo o [README](README.md). Não é preciso repetir a migração nem importar contas.

O esquema inicial já inclui as duas alterações. Para bases anteriores, a versão 2 de `database/PDA_D08_D10.sql` copia as notas da tabela antiga, se existir, apenas ao criar a coluna. Mantém a tabela antiga para conferência. A demonstração local aplica a mesma versão com `./DEMO_PDA.command`.

## Cruzamento e implementação

- [D01](https://trello.com/c/ZX6gqqfX) e [D02](https://trello.com/c/5fTKjE2T) — O membro com proposta pendente pode escolher um mês na previsão e sugerir um valor por rubrica. O gestor recebe a sugestão no histórico. A sugestão não altera valores nem responde à proposta. Aceitar ou recusar requer confirmação e avisa o gestor. A recusa altera a participação para Rejeitada e retira a proposta da lista do membro. As respostas diferem quanto à eliminação pelo autor. Mantive a regra existente que reserva ao gestor a retirada do rascunho e protege o plano confirmado. A participação é por agregado, pelo que a resposta afeta a lista desse agregado. Só o gestor reabre meses elegíveis.
- [D03](https://trello.com/c/7ksNSZrL) e [D04](https://trello.com/c/ai4DqaEQ) — Anexar um PDF inicia a revisão dos dados. Também se pode ler sem anexar. A consulta do NIF exige confirmação do utilizador. Para empresas, o formulário seleciona Gasto e consulta primeiro a BD. Quando falta o fornecedor, consulta nif.pt. A classificação anterior do fornecedor tem prioridade. Para um novo CAE procura-se uma única rubrica ativa nos gastos acessíveis do agregado com esse código. Na ausência de consenso, a escolha é manual. Esta regra evita inventar uma tabela de correspondência. O PDF continua no computador de origem. Não houve decisão sobre alojamento partilhado. Para imagens é necessário Tesseract com idioma por disponível no PATH. Se a leitura falhar, o preenchimento é manual.
- [D05](https://trello.com/c/miU1AW80), [D06](https://trello.com/c/hWl4Qk3Y) e [D07](https://trello.com/c/4ZSSlPKN) — Mantive partes iguais por defeito, percentagens que somam 100 e resposta individual. O formulário consulta os membros ativos para novas divisões. As parcelas antigas permanecem. A proporção é definida antes do envio. Os comentários não definem como substituir respostas já dadas, pelo que mantive o total bloqueado e a divisão separada da recorrência. A criação, o arranque e o fecho passam a mostrar ocorrências apenas até ao dia devido. O calendário parte da data inicial, recuperando o dia original depois de um mês curto. Não reclassifiquei movimentos antigos.
- [D08](https://trello.com/c/Nane0XyS) — Em Análise, abrir Histórico de notificações. A consulta usa a conta autenticada. Carregar mais mostra os 50 avisos seguintes a partir do último apresentado. Guarda sugestões e respostas, convites para contas existentes, avisos de execução ao registar movimentos, eventos de orçamento e parcelas. Não guarda códigos de recuperação. Os avisos de orçamento e parcelas são gravados após a operação financeira, antes do envio por e-mail. Uma falha nessa fase dá um aviso e não desfaz a operação. O painel calculado ao abrir o ecrã não gera registos repetidos.
- [D09](https://trello.com/c/dzWKbM3m) — Português de Portugal e euro. Se o leitor reconhecer moeda estrangeira, o valor fica por preencher e é preciso indicar o equivalente em euros.
- [D10](https://trello.com/c/DSIPyTXF) — Nota opcional no registo, divisão, série e edição. A nota acompanha a transação do movimento e aparece no detalhe. Apagar o texto remove a nota. A justificação de excesso mantém o formulário próprio.
- [D11](https://trello.com/c/xAqQmBVf) — O filtro por tipo já usa a relação entre rubrica e tipo. Mantive uma tabela com essa relação, sem duplicar o catálogo em tabelas de gastos e rendimentos. Renda da casa continua a ser um gasto da categoria Habitação.

## Verificações e limites

- Maven com Java 17, 133 testes unitários, 45 testes de integração e navegação em ambiente isolado, 25 ecrãs no modo `--check`. Os testes cobrem permissões e estado das propostas, isolamento dos avisos, notas e reversão, sugestão por CAE, moedas e dia da recorrência.
- MySQL local com execução repetida do script numa base temporária e gravação de uma nota e de um aviso na demonstração com reversão. Navegação nas três contas locais, incluindo gráficos e fim do histórico de movimentos.
- Instalei o Tesseract 5.5.5 com português no Mac. O teste com um PDF gerado só com imagem leu o NIF 509442013, a data 16/12/2026 e o total de 123,45 €. Passaram 22 testes de OCR e nif.pt, incluindo o teste opcional com o motor real. A qualidade de fotografias e digitalizações de outras origens pode variar.
- A API real devolveu Nexperience, Unipessoal, Lda e quatro CAE. Testei a gravação do fornecedor validado, a sugestão de rubrica pelo histórico e a correção manual numa base MySQL temporária.
- Em 17/12/2026 os serviços Java enviaram cinco mensagens via SMTP para a caixa autorizada. Confirmei no Gmail a chegada à caixa de entrada de recuperação, convite, confirmação de orçamento, criação de parcela e suporte. Os testes usaram cópias dos modelos com indicação de teste e um destino de suporte temporário. A base de ensaio foi eliminada. A conta real ficou intacta.
- O diagnóstico de leitura da escola confirmou a ligação, os campos das notas e dos avisos, 21 rubricas ativas e os modelos de recuperação e convite. A equipa confirmou o arranque em Windows e o acesso simultâneo com o Mac antes desta atualização.
- A instalação de raiz num MySQL 8.4 isolado criou 33 tabelas com 186 colunas e 37 chaves estrangeiras. Os nomes, tipos e possibilidade de valores nulos das colunas coincidiram com o dump de 17/12. Duas execuções seguidas da migração devolveram `nota_ok = 1` e `avisos_ok = 1`.

## Teste em equipa

1. Com uma participação pendente, sugerir um valor. Confirmar que o gestor vê a mensagem e que o valor anual se mantém. Recusar e verificar o novo aviso.
2. Criar uma despesa com nota, voltar a entrar e editar a nota. Conferir separadamente a justificação de excesso.
3. Criar uma série mensal com a próxima data no futuro. Conferir que essa ocorrência não entra no gasto real antes do vencimento.
4. Dividir uma despesa em 50%, 25% e 25%. Responder nas outras contas e verificar os avisos do autor.
5. Rever um PDF em euros e outro em moeda estrangeira. Confirmar o NIF do fornecedor e verificar a rubrica antes de guardar.
