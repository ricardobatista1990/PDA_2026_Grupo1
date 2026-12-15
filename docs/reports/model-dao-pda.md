# Revisão do Model e dos DAOs do PDA

Revisão em `Codigo-Bidu`, a 15 de dezembro de 2026. A branch `bugfix/model-dao-persistencia` parte de `develop` no commit `4457781`. O [PR #61](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/61) tem como destino `develop` e fica para revisão independente da equipa.

## Fontes e decisões confirmadas

- `Dump20261215.sql` representa a estrutura atual da base de dados. O relatório v15 serve de contexto histórico. O dump, o relatório antigo e o esquema do repositório foram preservados.
- **Recuperação da palavra-passe.** Mantém-se como está, por decisão do Ryan. Os códigos têm validade e limite de tentativas, mas o contador por código existe apenas em memória. A tabela `codigo_recuperacao` não disponibiliza um campo para preservar esse contador ao reiniciar. A equipa deve decidir como o guardar antes de ligar este fluxo ao MySQL.
- **Agregado pessoal.** Mantêm-se o fluxo de registo e a estrutura da base. A tabela `agregado` não distingue o agregado pessoal de um agregado normal. A equipa precisa de definir, mais tarde, como reconhecer o agregado pessoal ao reabrir a aplicação. O nome, a data e a ordem de criação não são usados para deduzir essa identidade.
- **Credenciais do e-mail e da API de NIF.** Por decisão do Ryan, a aplicação continua a ler estas credenciais da configuração local. Esta revisão não as grava no MySQL. A equipa deve definir como proteger e gerir esses segredos antes de alterar esse fluxo. [Trello D24](https://trello.com/c/MWnaze6Y)
- **Templates de e-mail.** As notificações mantêm o fluxo atual, por decisão do Ryan. Uma consulta de leitura ao MySQL encontrou zero tipos de notificação ativos e zero templates ativos. A equipa fica de definir e disponibilizar os assuntos e textos para cada evento, por exemplo a confirmação ou a alteração de um orçamento, antes de a aplicação os passar a ler da base. [Trello D11](https://trello.com/c/6brzjp8m)
- **Convites.** Por decisão do Ryan, mantém-se o fluxo atual. Os convites tratados pelo serviço ficam em memória e não são recuperados depois de fechar a aplicação. A gravação no MySQL fica para uma próxima fase. Antes de a ligar, a equipa deve definir como recuperar de falhas entre a gravação e o envio, por exemplo quando a pessoa já recebeu o e-mail mas a aplicação não conseguiu guardar o convite. O caso descreve um risco da integração futura. [Trello D06](https://trello.com/c/qIRzXIcw)
- **Despesas divididas.** Uma despesa mantém o seu valor depois de ser dividida. A edição direta e a edição de ocorrências futuras de uma série aplicam essa regra. Mantém-se a escolha das pessoas e das percentagens, conforme confirmado pelo Ryan. A divisão automática por igual é uma opção adicional do serviço para as pessoas selecionadas. Com três pessoas, as percentagens guardadas podem ser 33,34%, 33,33% e 33,33%, para que a soma seja 100%. Os valores são divididos diretamente em cêntimos, por exemplo 33,34 €, 33,33 € e 33,33 € para 100 €. Se a equipa vier a permitir corrigir o total depois da divisão, o comportamento descrito é voltar a pedir a divisão ou a confirmação. Este trabalho conserva o total bloqueado e não reabre aprovações automaticamente. Em MySQL, `Rejeitada` é o nome do estado que o código em memória chama `Recusada`.

## Estado inicial e alterações

Os DAOs já implementavam grande parte das consultas e escritas simples em JDBC. Validavam o mapeamento com `PreparedStatement`, usavam `Long` para identificadores e `BigDecimal` para dinheiro. Faltava ligar vários desses DAOs aos serviços. As regras já implementadas de validação, autorização e cálculo foram reaproveitadas.

| Área | Alteração | Evidência e justificação |
|---|---|---|
| Participação e propostas | A consulta de participação ativa verifica o estado `Ativa` e a ausência de data de saída. A resposta muda apenas uma participação ainda pendente. | Uma participação pendente ou rejeitada também pode não ter data de saída. A resposta depende do estado e do orçamento gravados. |
| Rubricas e objetivos | Os serviços podem ler e gravar pelos DAOs. A edição do objetivo também grava o orçamento de destino. | O serviço já permitia mudar o orçamento se o gestor tivesse autorização. O `UPDATE` anterior omitia a chave do orçamento. |
| Orçamento | O serviço pode gravar o orçamento anual, editar as linhas na preparação, confirmar e desativar. | O SQL guarda um orçamento por agregado e ano. As linhas mantêm valores anuais. A remoção de uma linha durante a preparação já estava prevista no serviço e no DAO. |
| Movimentos, séries e divisão | As operações podem usar dados gravados. A edição, a divisão e os fechos coordenam escritas pelo mesmo agregado. As parcelas da divisão são gravadas juntas. | A mudança de valor depois da divisão deixaria as parcelas com o total anterior. Se houver erro ao transferir uma parcela recusada para o autor, todas as alterações dessa resposta são desfeitas. Continua a ser a configuração da recorrência a escolher calendário ou dias fixos. |
| Fechos | O fecho mensal guarda o registo, a associação dos movimentos e a visibilidade das ocorrências recorrentes na mesma transação. O fecho anual grava a data de fecho. | O fecho mensal segue o mês da data do documento. A proposta do ano seguinte continua a ser devolvida para confirmação posterior. |
| Faturas e justificações | A confirmação de fatura guarda fornecedor, movimento e referência ao PDF juntos. A justificação guarda o motivo e a nota sem mudar valores do movimento. | O SQL permite um PDF por movimento, fornecedor opcional e nota opcional. O NIF continua no fornecedor e o nome comercial no movimento. |
| Consultas e ajuda | O histórico de movimentos e justificações, a consulta administrativa de utilizadores e as FAQs têm um caminho JDBC. | Os filtros e as permissões anteriores são reutilizados. Os dados administrativos devolvidos não incluem palavras-passe nem hashes. A ajuda continua pública para as perguntas ativas nas categorias ativas. |
| Exportações | A exportação de movimentos consulta os mesmos filtros e permissões do histórico. A exportação da execução lê orçamento, linhas e movimentos do ano. | D19b e D23. Os cálculos, os ficheiros CSV e os caminhos locais são os mesmos dos serviços existentes. Os valores mensais continuam a ser calculados a partir da previsão anual. |

## Limites aprovados e validações pendentes

Os serviços ligados ao MySQL precisam de uma sessão de uma conta já guardada, identificada pelo ID da base de dados. O fluxo atual de autenticação consulta as contas em memória. Para ligar o login ao MySQL e preservar o comportamento atual, é necessário saber distinguir um bloqueio temporário por tentativas erradas de um bloqueio feito por um administrador. O código guarda a diferença apenas em memória. A tabela `utilizador` guarda se a conta está bloqueada, a data e as tentativas, mas não guarda o motivo. Tratar os dois bloqueios da mesma forma pode desbloquear uma conta que devia continuar bloqueada ou deixar permanentemente bloqueada uma conta cujo prazo já terminou. O Ryan autorizou deixar o login atual e registar esta limitação.

- A View e os controladores de ecrã não foram alterados. Os novos caminhos JDBC ficam disponíveis nos serviços. Ainda falta ligar os ecrãs a esses caminhos e verificar a experiência completa com uma sessão de conta guardada.
- Registo, recuperação, gestão de contas, agregados e convites continuam a usar os fluxos existentes. A substituição integral do catálogo de categorias de ajuda fica limitada ao modo local. O caminho JDBC lê as categorias guardadas e permite criar, editar e desativar as FAQs. O contacto de suporte conserva o canal e o histórico local existentes.
- A confirmação da fatura grava a referência ao ficheiro. A existência do PDF e os direitos de leitura do ficheiro continuam a depender do fluxo de ficheiros. O serviço também permite anexar um único PDF a um movimento gravado, com as permissões e os limites de fecho da edição de movimentos. A restrição de unicidade no SQL protege contra anexos duplicados.

## Deduções para conferir

| Lacuna | Dedução | Evidência | Solução | Justificação |
|---|---|---|---|---|
| Participação sem data de saída | Uma data nula não basta para indicar participação ativa. | `Membro.isAtivo()` e catálogo na base. | Consultar também o estado `Ativa`. | Mantém a regra do Model quando se usa o DAO. |
| Recusa com nomes diferentes | A mesma decisão chama-se `Rejeitada` no MySQL e `Recusada` no caminho antigo de despesas. | Dump e leitura do catálogo pela VPN. | Ler o nome real pelo DAO, sem ID fixo. | Preserva os estados e admite IDs diferentes por instalação. |
| Três parcelas iguais | O arredondamento da percentagem e o dos montantes são problemas separados. | `DECIMAL(5,2)` para percentagem, dinheiro com dois decimais. | Distribuir separadamente os centésimos de percentagem e os cêntimos. | O saldo fica certo, mesmo com despesas altas. |
| Alteração de data após reabrir mês | O fecho anterior deixa de corresponder se o movimento passar para outro mês. | Regra de mês do documento no Model e no Trello D18/D21. | Desligar o fecho anterior quando a data muda de mês e o mês de destino está aberto. | Evita associar o movimento ao mês errado. |
| Fecho e edição em simultâneo | Ambos dependem dos mesmos movimentos e podem correr por ligações diferentes. | D18/D21 e referência `fecho_mensal_id`. | Usar a transação existente e bloquear o registo do agregado antes das escritas relacionadas. | A validação consulta o estado depois da operação anterior terminar. |
| Participação rejeitada no histórico | Uma recusa da proposta não equivale a uma participação que esteve ativa. | Estado `Rejeitada` sem data de saída. | Excluir esse estado da validação de vigência no histórico. | Impede que uma participação nunca aceite dê visibilidade a movimentos. |
| Categorias de ajuda ligadas em ciclo | A chave estrangeira não impede loops de vários registos. | Relação reflexiva em `categoria_ajuda`. | Guardar os IDs já visitados e indicar o erro de dados. | Evita uma consulta recursiva sem fim e mantém a regra de visibilidade das categorias superiores. |
| Permissões de uma conta alteradas depois do login | Uma sessão em memória pode ficar com o tipo anterior da conta. | As regras de sessão verificam conta, bloqueio e tipo ativo. | Revalidar estes dados do MySQL nos serviços ligados aos DAOs, incluindo as permissões de administrador para editar rubricas. | Uma conta suspensa ou um tipo desativado não mantém autorização só por ter uma sessão aberta. |
| Remoção de uma participação já encerrada | A remoção não pode apagar a distinção entre saída, recusa e remoção. | Estados do catálogo e `data_saida` no Model. | Atualizar apenas participações ativas ou pendentes, sem data de saída. | Mantém o histórico, em particular quando se repete um pedido. |
| Movimento ligado a um registo inexistente | Uma chave estrangeira preenchida não deve ser interpretada como uma associação opcional em branco. | Relações SQL para fornecedor, série e fecho mensal. | Assinalar a inconsistência no DAO. | Evita interpretar, por exemplo, um movimento como se nunca tivesse sido fechado. |
| Fecho durante a confirmação de uma fatura | A primeira leitura podia usar um estado anterior ao fecho, se a fatura ainda estivesse à espera do agregado. | O fecho e a criação do movimento pertencem ao mesmo agregado. | Obter o bloqueio do agregado antes de ler o fornecedor e validar o movimento. | A criação da despesa não usa o estado anterior a um fecho concorrente. |
| Chave gerada em falta | Um objeto sem ID não pode ser usado como referência de outro inserido a seguir. | `AUTO_INCREMENT` e chaves estrangeiras do MySQL. | Interromper a operação se o driver não devolver o ID. | Permite desfazer a transação sem deixar metade de uma operação composta. |

## Verificação

- Foram lidos os exemplos dos 15 PDFs de `Materia.zip`, incluindo encapsulamento (aula 04), dependências (aula 05), listas (aula 13), interfaces (aula 17) e exceções (aula 23).
- A revisão verificou as operações modificadas, os estados e as restrições do dump. A verificação de espaços passou com `git -c core.whitespace=cr-at-eol diff --check`. A compilação limpa com o JDK 17 e `mvn -B -Dmaven.test.skip=true clean compile` compilou 179 fontes. O Maven avisou que a dependência MySQL preexistente mudou de coordenadas.
- A ligação JDBC autenticada pela VPN executou `SELECT 1` e leu os catálogos de participação e divisão em modo de leitura. `Rejeitada` está nos dois catálogos. A ligação e a leitura foram verificadas. As escritas da aplicação, as reversões de transações, os ecrãs e a revisão pela equipa continuam por validar.
- Não foram criados, alterados ou executados testes. A base partilhada recebeu apenas consultas de leitura. A configuração local da View foi consultada sem a publicar ou alterar.

## Para a defesa académica

- **Model, DAO e serviço.** O Model aplica as regras de cada objeto. O DAO transforma campos em linhas do MySQL. O serviço decide que operações executar, com que autorização e em que ordem. Esta divisão usa encapsulamento (aula 04), dependências (aula 05) e interfaces (aula 17).
- **Como se dividem 100 € por três?** Dividem-se 10 000 cêntimos em três partes de 3 333 e atribui-se o cêntimo sobrante à primeira pessoa da lista. A lista e o ciclo tornam a ordem explícita (aulas 13 e 26).
- **Porque é que a despesa e o PDF entram juntos?** O serviço usa a transação JDBC já existente. As chamadas DAO reutilizam a ligação. Se uma escrita falhar, a exceção chega ao componente que abre a transação e este faz rollback. O serviço não pode prometer que um ficheiro externo é revertido pelo MySQL.
- **Porque é que não se usa `double` para dinheiro?** `BigDecimal` representa os decimais usados pela aplicação de forma exata. Os DAO lêem e escrevem esses montantes pelas operações decimais do JDBC.
- **Quem fecha cada recurso?** Cada DAO usa try-with-resources para fechar as instruções e os resultados. A ligação física de uma operação composta pertence ao gestor de transações. A aula 23 ajuda a explicar o fluxo quando ocorre uma exceção. JDBC, transações, chaves geradas e `FOR UPDATE` são matéria adicional necessária por causa da base de dados.

## Balanço da revisão

- Em condições de revisão no GitHub: rubricas, objetivos, orçamentos, respostas a propostas, movimentos, recorrências, divisão, fechos, referências a PDFs, justificações, consultas, exportações e FAQs. Os caminhos JDBC foram comparados com o esquema, as chaves geradas e as regras de estado.
- Mantidos por decisão da equipa: login, registo com agregado pessoal, recuperação de palavra-passe, configuração local das credenciais, templates de notificação e fluxo atual dos convites. A ligação dos ecrãs e a integração do fluxo de contas, agregados e convites com o MySQL ficam pendentes. A consulta de alertas continua a apresentar dados calculados, sem tabela de registos de alertas no esquema atual.
- Verificação por realizar numa fase própria: gravar e reler dados num ambiente de validação, executar os fluxos com uma conta autenticada e verificar reversões sem afetar a base partilhada. A aprovação independente e a integração em `develop` cabem à equipa.

## Estado da entrega

- Branch de destino: `develop`. Branch de trabalho: `bugfix/model-dao-persistencia`. A verificação da base remota confirmou que `4457781` continua a ser a versão de `develop` usada neste PR.
- O diff completo foi conferido contra `develop`. Contém apenas Java do âmbito Model/DAO e serviços associados e este relatório. Não há ficheiros de View, testes, configuração local ou SQL no PR.
- Commits iniciais: `ac49fbd` para a integração de serviços e DAOs e `9c55c35` para o relatório inicial. Os commits seguintes no PR completam as consultas, FAQs, exportações e anexos, e registam as decisões confirmadas e os ajustamentos encontrados na revisão.
- O PR está aberto para revisão da equipa. A abertura do PR e a compilação não validam a execução funcional das operações JDBC nem integram as alterações em `develop`.
