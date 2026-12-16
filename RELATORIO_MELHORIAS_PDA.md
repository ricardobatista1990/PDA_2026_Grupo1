# PDA · Relatório de melhorias e validação

> **Atualização do [PR #65](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/65)** · Consulta o [README](README.md) para os comandos atuais, demonstração MySQL local e Excel. As referências a PRs anteriores abaixo documentam as fases em que foram recolhidas as evidências.


16 de dezembro de 2026 · [PR #64](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/64) · base develop d8d444c · código a04ed85

## O que já pode ser demonstrado

O Mac abriu o login, recusou uma segunda instância e voltou a abrir depois do fecho. No MySQL descartável, um processo registou um adulto, recusou o mesmo e-mail, alterou o nome e guardou uma despesa. Uma segunda JVM autenticou-se e leu o nome e o movimento no agregado pessoal. A consulta final contou uma conta e um movimento. O ensaio de persistência usou serviços e DAOs. Ainda é necessário repetir o percurso na interface.

| Verificação | Evidência | Limite |
|---|---|---|
| macOS 27.2.1, JDK 17.0.21.1, Maven 3.10.2 | 131 testes unitários e 43 de integração H2 passaram sem omissões. JAR sem db.properties, integracoes.properties ou recuperacao.key | O perfil JDBC corre em separado |
| JavaFX 21.0.13 | 25 ecrãs × 4 tamanhos, 100 capturas. 1366 × 768, 1360 × 765, 1000 × 700 e 650 × 400 | O modo --check usa dados de demonstração e testa estrutura, contexto e validações. Não exercita todos os botões |
| MySQL 8.4.13 temporário | 32 tabelas, 32 listagens DAO sem erro. Nas pesquisas por ID, 18 executadas e 14 sem dados | Outras rondas também omitiram casos sem registos. Não contam como aprovações |
| Mesmos 43 cenários JDBC em MySQL | Passaram após correção. Bases isoladas por caso com estrutura MySQL e dados iniciais dos testes | Execução adicional em cópia temporária. Adaptaram-se o comando de espera por bloqueio, erro 1205 e SQLState 23000. Não somar aos 43 casos H2 |
| Escola | SELECT 1, campos de conta, registo, 21 rubricas, administrador existente, modelos de convite e recuperação válidos | Apenas leitura. NIF, SMTP, suporte e HMAC configurados neste Mac. Entrega externa de e-mails por confirmar. A consulta empresarial foi testada separadamente |
| Study-PC · Windows 11 Pro, Temurin 25.0.5.1, Maven portátil 3.9.11 | No PR 5723777 passaram 131 testes unitários e 43 de integração H2. Os 25 ecrãs geraram 100 PNG válidos. Login, bloqueio da segunda instância e reabertura confirmados | Sem BD da escola. O diagnóstico com um destino local indisponível devolveu o erro esperado. O GitHub recusou criar o fluxo automático por falta de permissão workflow. Não foi incluído no PR |

No Study-PC, a árvore de acessibilidade mostrou o login e o aviso de indisponibilidade da BD. A captura da janela ao vivo apareceu branca. Um segundo ensaio Windows em memória, sem --check, confirmou o PasswordField #login-password e 11 755 píxeis não brancos na Scene JavaFX de 1440 × 816. No Mac, a cena de login de 1360 × 765 também continha o campo e conteúdo visível. No teste Mac, uma saída forçada com Platform.exit gerou uma exceção do JavaFX numa execução. O fecho normal do Stage terminou sem erro. As amostras do modo --check foram legíveis, incluindo as vistas pequenas com deslocamento vertical.

Os 16 resultados automáticos estão em [T00](https://trello.com/c/nvj3mHYI). Cada cartão identifica a parte manual em falta. Só cada colega assinala o próprio nome depois de verificar o cenário completo.

## Verificação adicional das integrações

A consulta Java a nif.pt para a empresa de ensaio devolveu a denominação esperada e quatro CAE. Não houve gravação na escola. Ainda falta repetir a consulta através do formulário e comprovar a reutilização do fornecedor já gravado.

No Mac, uma caixa SMTP descartável aceitou **20 mensagens** com STARTTLS e autenticação. O cliente usou EnvioSmtp, os modelos do instalador e o MySQL local. Não foram enviadas mensagens externas. O ensaio verifica os serviços e o conteúdo recebido localmente. Não comprova entregabilidade externa, pastas de spam ou todos os eventos dos botões.

| Percurso | Mensagens | Resultado |
|---|---:|---|
| Ajuda | 2 | Confirmados os contactos de visitante e da conta autenticada |
| Recuperação | 1 | Uma segunda JVM usou a mensagem recebida com chave de ensaio comum. Senha nova aceite, anterior e código reutilizado recusados |
| Convites | 2 | Convite e reenvio entregues ao mesmo endereço de ensaio |
| Orçamento | 9 | Três eventos chamados diretamente, cada um com três destinatários ativos |
| Divisão | 6 | Duas parcelas individuais, duas respostas ao autor e uma divisão 40/60 com dois destinatários. A soma manteve os 100,01 € |

## Ficheiros e atualização entre clientes

Num MySQL descartável, criei dois movimentos em meses diferentes. O filtro de janeiro, por rubrica e texto, produziu uma única linha CSV com «Água janeiro» e 23,45 €. A referência do anexo voltou a apontar para o mesmo PDF em disco. Os dois PDF de orçamento abriram com uma página, o ano e a rubrica acentuada. Verifiquei o estado confirmado após recarregar o plano. Os 12 meses no CSV de execução somaram 360,00 € de orçamento e 24,45 € de gastos. O desvio de 335,55 € coincidiu com o total anual. Este ensaio usou os serviços, sem manipular o seletor nativo.

Em T15, duas JVMs abertas ao mesmo tempo usaram contas diferentes na mesma base local. Após o gestor gravar, a sessão do membro releu apenas o movimento partilhado. O pessoal permaneceu separado. A consulta do histórico devolveu um movimento em 12,79, 10,83 e 9,18 ms. Mediana de **10,83 ms**, sem tempo de desenho da janela. Falta a medição Mac–Windows na VPN com a mesma base de testes autorizada.

## Problemas reproduzidos e corrigidos

1. **Código de recuperação ainda válido no limite.** Em CodigoRecuperacao.java, linha 316, a comparação anterior aceitava o instante exato do prazo, ao contrário da consulta JDBC. O novo teste falhou antes da alteração e passou quando se exigiu um instante anterior ao limite. Confirma também a preservação da senha após a recusa, um novo pedido entre instâncias com a mesma chave e a utilização única. O envio é em memória.
2. **Participação aparentemente criada no futuro.** MembroDaoImpl.java, linha 55. Uma entrada às 18:12:51,900 foi lida como 18:12:52 no MySQL. A remoção imediata podia falhar antes da regra do único gestor. O DAO passa segundos inteiros ao DATETIME. O teste com 900 milissegundos reproduziu a diferença em MySQL e agora passa nos dois motores.
3. **Origem incorreta nos testes manuais.** TestarTodosOsDaos e TestarProcuraPorId diziam sempre que a base era a da UA, mesmo na instância local. As mensagens passaram a referir a configuração JDBC.
4. **Compatibilidade.** Acrescentou-se o tamanho de RNF-COM-02 ao teste da View, um lançador Windows e a identificação Maven com.mysql/mysql-connector-j. Mantiveram-se o driver 8.0.33, a arquitetura, o desenho e o SQL existente.

## Prioridades antes da entrega

- **PDF digitalizado** — MovimentosController.java, linha 385, fornece ao leitor de imagens uma função que devolve texto vazio. Usar um PDF só com imagem e verificar NIF, data e total. RF-DOC-03 exige OCR. RF-DOC-08 exige ainda verificar a decomposição de recibos de rendimento.
- **Exportações** — O histórico mantém CSV. O orçamento e a análise geram Excel com três folhas. Confirmar no T13 a abertura manual e os totais em cada sistema operativo.
- **Propostas** — a confirmação e a recusa estão no percurso de PropostasController.java, linha 107. Validar o aviso ao gestor e a sugestão de valores em UC10. Não eliminar o plano do agregado.
- **Cópias de segurança** — [F02](https://trello.com/c/TRZnThrz). RF-ADM-04 descreve ações do administrador e RNF-FIA-05 pede cópias diárias no servidor, externas à aplicação. São duas verificações diferentes. A equipa deve confirmar o âmbito e ensaiar o restauro numa base descartável.
- **Permissões e configuração** — comparar RN-05 com os limiares por participação e RF-ADM-02 com as integrações locais. Manter a decisão atual até à confirmação da equipa. Verificar T06 com criança, adulto e gestor e T16 com um administrador de ensaio.
- **Compatibilidade** — RNF-COM-01 refere Windows e Linux. Mac é a plataforma adicional pedida nesta ronda. Falta evidência em Linux. O teste de concorrência SQL não mede a atualização do painel entre clientes na VPN.

## Recomendações para decisão da equipa

- [D01](https://trello.com/c/ZX6gqqfX) — RF-ORC-11 e UC10 pedem sugestões ao gestor. Recomendo deixar o membro propor valores por mês e rubrica antes de aceitar. Enviar ao gestor sem guardar uma segunda proposta. O gestor edita o orçamento se concordar.
- [D02](https://trello.com/c/5fTKjE2T) — RF-ORC-10 e UC11 tratam eliminar como recusar a proposta recebida. Confirmar com o membro, retirar dos pendentes e avisar o gestor. Preservar orçamento e histórico. A recusa já tem cobertura H2. Falta comprovar o aviso.
- [D03](https://trello.com/c/7ksNSZrL) — Uma referência local não abre o PDF noutro PC. Recomendo mostrar «ficheiro indisponível neste computador» e só implementar armazenamento partilhado se a equipa exigir acesso remoto, com permissões por agregado.
- [D04](https://trello.com/c/ai4DqaEQ) — RF-DOC-03 exige PDF digitalizado. MovimentosController passa ao OCR uma função que devolve texto vazio. Recomendo um leitor de imagem local e revisão manual do NIF, data e total antes de gravar. Testar com um PDF sem camada de texto.
- [D05](https://trello.com/c/miU1AW80) — UC23 prevê percentagem ou valor. Recomendo entrada por montante em cêntimos com soma exata ao total. Manter divisão igual e percentagens. Impedir gravação enquanto houver diferença.
- [D06](https://trello.com/c/hWl4Qk3Y) — MovimentoService.java, linhas 472–475, já impede alterar o total logo após a divisão. Recomendo manter essa regra mesmo antes da primeira resposta. Não recalcular parcelas sem definir o efeito nas respostas e nos meses fechados.
- [D07](https://trello.com/c/4ZSSlPKN) — UC21 e UC23 descrevem ações separadas. Recomendo manter os fluxos separados nesta entrega. Se forem combinados, decidir antes quem participa quando há entradas e saídas do agregado.
- [D08](https://trello.com/c/Nane0XyS) — UC31 e UC32 preveem alertas atuais calculados no momento, filtros e detalhe com o movimento de origem. Recomendo verificar esses percursos sem criar histórico permanente nem tabela adicional.
- [D09](https://trello.com/c/dzWKbM3m) — O âmbito do v15 fixa português e euro. Recomendo manter pt-PT e EUR e retirar da entrega a conversão de moeda e a tradução, salvo alteração formal da equipa.
- [D10](https://trello.com/c/DSIPyTXF) — UC18 já prevê descrição e UC22 tem justificação de exceções. Recomendo manter os dois campos existentes e só criar notas adicionais se houver finalidade e permissões próprias.
- [D11](https://trello.com/c/xAqQmBVf) — Manter M06 como acordado. Renda continua Despesa na categoria Habitação. A edição conserva a categoria e não muda o tipo. O teste JDBC confirmou a preservação da categoria e a recusa de um formulário desatualizado.

## Instalação para os seis

1. Usar a mesma revisão do PR. Usar JDK 17 como referência de compilação. O ensaio Windows também passou com JDK 25. Confirmar as versões com `java -version` e `mvn -v`. O Maven resolve JavaFX. No Mac, verificar também `/usr/libexec/java_home -v 17`. No Windows, ter java e mvn.cmd no PATH.
2. Escolher a base antes de arrancar. Para uma instalação nova e descartável usar MySQL 8 e o script database/gestao_financeira_sql.sql, que seleciona gestao_financeira. Na escola ligar a VPN e usar a configuração fornecida. Nunca executar o instalador sobre a base partilhada.
3. Copiar src/main/resources/db.properties.example para db.properties na mesma pasta e integracoes.properties.example para integracoes.properties na raiz, apenas se os destinos ainda não existirem. Preencher localmente a ligação, NIF, SMTP e suporte. Para alternar a base usar DB_URL, DB_USER e DB_PASSWORD no processo. Evitar misturar servidores durante um teste.
4. O responsável distribui por canal privado a mesma RECUPERACAO_OTP_HMAC_SECRET a quem usa a mesma base. Usar a chave existente em Base64 com pelo menos 32 bytes descodificados. O lançador Mac só usa a chave pessoal se faltar a variável. Não gerar uma chave diferente por computador. Não publicar os valores. Pedir um código num cliente e usá-lo no outro com uma conta autorizada. Confirmar que a reutilização falha.
5. Correr os comandos a partir da raiz. A abertura normal pode gravar. Na escola já existe administrador. Só numa instalação nova, o responsável usa --criar-admin e confirma a base no terminal.

| Objetivo | macOS | Windows PowerShell |
|---|---|---|
| Testes isolados | `mvn package`, `mvn -Pjdbc-isolado test` e `./TESTAR_PDA.command --check` | `.\TESTAR_PDA.cmd --testes` |
| Diagnóstico | `./TESTAR_PDA.command --verificar-bd` | `.\TESTAR_PDA.cmd --verificar-bd` |
| Login | `./TESTAR_PDA.command` | `.\TESTAR_PDA.cmd` |
| Administrador inicial | `./TESTAR_PDA.command --criar-admin` | `.\TESTAR_PDA.cmd --criar-admin` |

Cada colega regista em P02 o sistema, a versão e se o diagnóstico passou. Em P04, testar os seletores nativos, letras acentuadas, datas, redimensionamento, anexos e exportações. Em T15, confirmar a atualização a partir do outro cliente, medir três aberturas de cada vista e registar a mediana. Se um envio falhar, confirmar o estado gravado antes de repetir a ação.

## Revisão de POO e ensaio da defesa

As aulas 02, 04, 05, 11, 13, 17, 18, 21 e 23 de Materia.zip orientam os temas abaixo. A revisão foi dirigida aos percursos testados. MovimentosController e AplicacaoPda ultrapassam 1200 linhas cada. Recomendo manter os eventos curtos e extrair a leitura do documento para DocumentoView quando for ligado o OCR. Os cálculos ficam nos serviços. Evitar uma reescrita geral antes da defesa.

| Percurso para demonstrar | Pergunta | O que explicar |
|---|---|---|
| ContaController → AuthService → UtilizadorDaoImpl | Se o agregado pessoal falhar, fica uma conta incompleta? | A transação reúne as gravações e reverte a operação. Distinguir objeto em memória e registo carregado |
| RecuperacaoView → RecuperacaoPasswordService → CodigoRecuperacaoDaoImpl | Como testar sem esperar 15 minutos? | Injetar Clock, validar o limite e explicar a utilização única sem mostrar o código |
| AgregadosController → AgregadoService → MembroDaoImpl | Porque não pode sair o último gestor? | Revalidar o papel no agregado e explicar a data de entrada com precisão de segundos |
| MovimentosController → MovimentoService → MovimentoDaoImpl | Como evitar contar uma parcela duas vezes? | Distinguir autor, destinatário, estado e soma das parcelas. Demonstrar duas respostas concorrentes |
| PropostasController → PropostaOrcamentoService → MembroDaoImpl | Recusar é sair do agregado? | Passar de pendente a rejeitada sem inventar uma saída. A prévia não grava o plano |
| OrcamentosController → FechoService → FechoMensalDaoImpl | Porque não existem dois fechos do mesmo mês? | Combinar validação, transação e unicidade por agregado, ano e mês |

Em cada percurso, mostrar uma validação recusada e um resultado persistido. Explicar o encapsulamento do modelo, a interface DAO e o tratamento de exceções. Rodar os seis percursos entre os colegas. O ensaio individual fica por realizar.

## Como ler a cobertura

A fonte funcional disponível foi o relatório do grupo v15, cruzado com o Trello e o código. Não foi localizado um enunciado docente autónomo. Dos 92 identificadores RF, o documento retira RF-AUT-05 e RF-RUB-04. Os restantes 90 aparecem na matriz de 70 casos. A associação aos cartões serve para organizar a validação. Não significa que os 90 requisitos tenham passado.

- RN-01 a RN-09 e RN-14 a RN-15 — testar rubricas, competência, sinais, limites, confirmação de OCR, séries, euros e repartições em T07–T10, T12 e T16.
- RN-10 a RN-13 e RN-16 a RN-18 — testar bloqueios, gestor, eliminação lógica, visibilidade, criança, parcelas e agregado pessoal em T02, T05, T06, T11, T12 e T16.
- RNF-USA e RNF-COM — P04 e T01, incluindo acessibilidade, idioma, número de interações e tempo de configuração. RNF-FIA — T02, T07, T08, T15 e F02. RNF-POR — T13 e P04. RNF-MAN — P05. RNF-SEG e RNF-PRI — T03, T04, T06, T16 e F02. RNF-SEG-04 foi retirado. Não foi feita uma auditoria de conformidade.

## Matriz de verificação do v15

Os nomes de ecrã identificam onde testar. Um teste de serviço cobre apenas a operação descrita na última coluna. A coluna RF conserva as abreviaturas da tabela de casos de uso do grupo.

| UC | Operação | RF | Ecrã | Trello | Evidência ou próximo ensaio |
|---|---|---|---|---|---|
| UC01 | Registar conta de utilizador | RF-AUT-01 | criar-conta | [T02](https://trello.com/c/srHXzrVS) | Registo e duplicado validados no MySQL |
| UC02 | Editar perfil | RF-AUT-04 | perfil | [T02](https://trello.com/c/srHXzrVS) | Nome confirmado noutra JVM. Repetir pela interface |
| UC03 | Iniciar sessão | RF-AUT-02 | entrar | [T01](https://trello.com/c/FmqOI0WP), [T02](https://trello.com/c/srHXzrVS) | Login visual e autenticação por serviço |
| UC04 | Terminar sessão | RF-AUT-07 | perfil | [T06](https://trello.com/c/sOxwyUkF) | Verificar fim de sessão por inatividade |
| UC05 | Recuperar palavra-passe | RF-AUT-03 | recuperar-senha | [T03](https://trello.com/c/Ag7kY4qy), [T04](https://trello.com/c/lGTGqhW2) | Limite, consumo e nova senha por JDBC. Falta entrega real |
| UC06 | Eliminar conta | RF-AUT-06 | perfil | [T02](https://trello.com/c/srHXzrVS) | Desativação, histórico e único gestor por JDBC |
| UC07 | Definir orçamento anual | RF-ORC-01, 02, 04, 06, 07, 08, RF-RUB-03, RF-AGR-04 | budget | [T09](https://trello.com/c/BouREHj0) | Verificar diferença entre montante anual e edição mensal |
| UC08 | Notificar membros do orçamento anual | RF-ORC-05, 09, RF-AGR-06 | budget | [T09](https://trello.com/c/BouREHj0) | Destinatários confirmados localmente. Falta receção real |
| UC09 | Aceitar proposta de orçamento anual | RF-ORC-05 | propostas | [T10](https://trello.com/c/P8yoNjxR) | Aceitação persistida e segunda resposta recusada |
| UC10 | Sugerir alterações à proposta de orçamento anual | RF-ORC-11 | proposta-detalhe | [T10](https://trello.com/c/P8yoNjxR) | Lacuna D01. Enviar sugestão ao gestor |
| UC11 | Eliminar proposta de orçamento anual | RF-ORC-10 | proposta-detalhe | [T10](https://trello.com/c/P8yoNjxR) | Recusa testada. Confirmar aviso ao gestor em D02 |
| UC12 | Gerar proposta de orçamento anual | RF-ORC-03, 12 | proposta-criar | [T10](https://trello.com/c/P8yoNjxR) | Prévia e repartição por rubrica testadas |
| UC13 | Consultar orçamentos | RF-ORC-01 | budget / orcamento-detalhe | [T09](https://trello.com/c/BouREHj0) | Verificar lista e detalhe com dois agregados |
| UC14 | Visualizar detalhe do orçamento | RF-ORC-01 | budget / orcamento-detalhe | [T09](https://trello.com/c/BouREHj0) | Verificar lista e detalhe com dois agregados |
| UC15 | Editar orçamento anual | RF-ORC-06, 07, 09 | orcamento-detalhe | [T09](https://trello.com/c/BouREHj0) | Edição bloqueada e desativação lógica testadas |
| UC16 | Eliminar orçamento anual | RF-ORC-09 | orcamento-detalhe | [T09](https://trello.com/c/BouREHj0) | Edição bloqueada e desativação lógica testadas |
| UC17 | Exportar orçamentos para Excel | RF-REL-03 | orcamento-exportar | [T13](https://trello.com/c/9JbfY9YX) | PDF e CSV reabertos. XLSX gerado e reaberto com Apache POI. Falta a abertura manual no Excel |
| UC18 | Registar movimento (manual ou por OCR) | RF-MOV-01, 02, 03, 06, 07, RF-VAL-02, 03, 04, RF-DOC-01, 02, 03, 06, 07, 08, RF-CRI-03 | registar-movimento / ocr-preview | [T07](https://trello.com/c/ehv2zp4l) | Movimento persistido. PDF digitalizado pendente em D04 |
| UC19 | Validar fornecedor pelo NIF | RF-DOC-04, 05 | registar-movimento | [T07](https://trello.com/c/ehv2zp4l) | API real confirmada. Falta testar cache na interface |
| UC20 | Gerar alerta | RF-VAL-01, 05, 06, RF-AGR-06 | dashboard | [T08](https://trello.com/c/9jaJDo9U) | Limiares JDBC. Testar fronteiras e destinatários |
| UC21 | Registar despesa recorrente | RF-REC-01, 02 | registar-movimento | [T08](https://trello.com/c/9jaJDo9U) | Série, preservação das ocorrências anteriores e fim |
| UC22 | Justificar movimento excecional | RF-DES-03 | fecho | [T12](https://trello.com/c/kBq2gdDO) | Justificação associada ao movimento em JDBC |
| UC23 | Dividir despesa comum | RF-AGR-05, 08 | registar-movimento | [T11](https://trello.com/c/tnNyNl0A) | D05 a D07. Falta introdução por montante |
| UC24 | Notificar membros da despesa imputada | RF-AGR-11 | registar-movimento | [T11](https://trello.com/c/tnNyNl0A) | Destinatários com parcela confirmados em SMTP local |
| UC25 | Aceitar ou rejeitar despesa imputada | RF-AGR-11 | movements | [T11](https://trello.com/c/tnNyNl0A) | Recusas concorrentes e conservação do total. Falta e-mail |
| UC26 | Consultar histórico de movimentos | RF-MOV-05, RF-AGR-05, RF-CRI-05 | movements / movimento-detalhe | [T07](https://trello.com/c/ehv2zp4l) | Conferir filtros, detalhe e permissões após alteração |
| UC27 | Visualizar movimento | RF-MOV-05, RF-DES-05 | movements / movimento-detalhe | [T07](https://trello.com/c/ehv2zp4l) | Conferir filtros, detalhe e permissões após alteração |
| UC28 | Editar movimento | RF-MOV-04, RF-REC-04 | movements / movimento-detalhe | [T07](https://trello.com/c/ehv2zp4l) | Conferir filtros, detalhe e permissões após alteração |
| UC29 | Eliminar movimento | RF-MOV-04, RF-REC-05 | movements / movimento-detalhe | [T07](https://trello.com/c/ehv2zp4l) | Conferir filtros, detalhe e permissões após alteração |
| UC30 | Exportar movimentos para Excel | RF-REL-01 | movements | [T13](https://trello.com/c/9JbfY9YX) | CSV filtrado confirmado com uma linha em dois movimentos |
| UC31 | Consultar alertas | RF-VAL-05, RF-AGR-06 | dashboard / analysis | [T08](https://trello.com/c/9jaJDo9U) | D08. Validar filtros e ligação ao movimento |
| UC32 | Visualizar detalhe do alerta | RF-VAL-05 | dashboard / analysis | [T08](https://trello.com/c/9jaJDo9U) | D08. Validar filtros e ligação ao movimento |
| UC33 | Consultar dashboard | RF-DSH-01 a 05, RF-DES-01, 02, RF-CRI-02, 04 | dashboard | [T06](https://trello.com/c/sOxwyUkF), [T15](https://trello.com/c/VjWQdfco) | Verificar dados por perfil e tempos em dois clientes |
| UC34 | Fazer o fecho do mês | RF-DES-04, RF-REC-03, RF-POU-04 | fecho | [T12](https://trello.com/c/kBq2gdDO) | Fecho, reversão e reabertura testados |
| UC35 | Fazer o fecho do ano | RF-ORC-04, 08 | fecho | [T12](https://trello.com/c/kBq2gdDO) | Exigência dos doze meses testada |
| UC36 | Criar objetivos de poupança | RF-POU-01, 06, RF-AGR-04 | goals | [T08](https://trello.com/c/9jaJDo9U) | Metas por agregado testadas. Validar progresso e eliminação na interface |
| UC37 | Editar objetivos de poupança | RF-POU-07 | goals | [T08](https://trello.com/c/9jaJDo9U) | Metas por agregado testadas. Validar progresso e eliminação na interface |
| UC38 | Eliminar objetivos de poupança | RF-POU-07 | goals | [T08](https://trello.com/c/9jaJDo9U) | Metas por agregado testadas. Validar progresso e eliminação na interface |
| UC39 | Consultar objetivos de poupança | RF-POU-02, 03 | goals | [T08](https://trello.com/c/9jaJDo9U) | Metas por agregado testadas. Validar progresso e eliminação na interface |
| UC40 | Visualizar detalhe do objetivo | RF-POU-02, 05 | goals | [T08](https://trello.com/c/9jaJDo9U) | Metas por agregado testadas. Validar progresso e eliminação na interface |
| UC41 | Exportar execução orçamental para Excel | RF-REL-02 | analysis | [T13](https://trello.com/c/9JbfY9YX) | CSV anual e mensal conciliados. XLSX com três folhas reaberto em teste automático |
| UC42 | Criar agregado | RF-AGR-01 | group | [T05](https://trello.com/c/6JIA07YV) | Criação de agregado e reversão testadas |
| UC43 | Convidar membro | RF-AGR-02, 03, RF-CRI-01 | membros / group | [T05](https://trello.com/c/6JIA07YV) | Falha, reenvio e reversão testados. Confirmar entrega |
| UC44 | Responder ao convite | RF-AGR-02, 03, RF-CRI-01, RF-ORC-05 | membros / group | [T05](https://trello.com/c/6JIA07YV) | Falha, reenvio e reversão testados. Confirmar entrega |
| UC45 | Consultar agregados | RF-AGR-09 | group | [T06](https://trello.com/c/sOxwyUkF) | Validar dados e permissões ao alternar |
| UC46 | Visualizar detalhe do agregado | RF-AGR-09 | group | [T06](https://trello.com/c/sOxwyUkF) | Validar dados e permissões ao alternar |
| UC47 | Eliminar agregado | RF-AGR-10 | group | [T06](https://trello.com/c/sOxwyUkF) | Verificar desativação e conservação das contas |
| UC48 | Consultar membros do agregado | RF-AGR-09 | membros | [T06](https://trello.com/c/sOxwyUkF) | Conferir privacidade e detalhe por perfil |
| UC49 | Visualizar detalhe do membro | RF-AGR-09 | membros | [T06](https://trello.com/c/sOxwyUkF) | Conferir privacidade e detalhe por perfil |
| UC50 | Remover membro | RF-AGR-10 | membros / group | [T06](https://trello.com/c/sOxwyUkF) | Histórico e proteção do único gestor testados |
| UC51 | Sair do agregado | RF-AGR-07 | membros / group | [T06](https://trello.com/c/sOxwyUkF) | Histórico e proteção do único gestor testados |
| UC52 | Criar cópia de segurança | RF-ADM-04 | Sem ecrã confirmado | [F02](https://trello.com/c/TRZnThrz) | Decidir cópias manuais e automáticas separadamente |
| UC53 | Consultar cópias de segurança | RF-ADM-04 | Sem ecrã confirmado | [F02](https://trello.com/c/TRZnThrz) | Decidir cópias manuais e automáticas separadamente |
| UC54 | Visualizar detalhe da cópia | RF-ADM-04 | Sem ecrã confirmado | [F02](https://trello.com/c/TRZnThrz) | Decidir cópias manuais e automáticas separadamente |
| UC55 | Restaurar cópia de segurança | RF-ADM-04 | Sem ecrã confirmado | [F02](https://trello.com/c/TRZnThrz) | Decidir cópias manuais e automáticas separadamente |
| UC56 | Descarregar cópia de segurança | RF-ADM-04 | Sem ecrã confirmado | [F02](https://trello.com/c/TRZnThrz) | Decidir cópias manuais e automáticas separadamente |
| UC57 | Criar rubrica | RF-ADM-01, RF-RUB-01, 02 | rubricas | [T16](https://trello.com/c/A1JJ7TrA) | Permissões e categoria testadas. Verificar operações visuais |
| UC58 | Consultar rubricas | RF-ADM-01, RF-RUB-02 | rubricas | [T16](https://trello.com/c/A1JJ7TrA) | Permissões e categoria testadas. Verificar operações visuais |
| UC59 | Visualizar detalhe da rubrica | RF-ADM-01 | rubricas | [T16](https://trello.com/c/A1JJ7TrA) | Permissões e categoria testadas. Verificar operações visuais |
| UC60 | Editar rubrica | RF-ADM-01, RF-RUB-02 | rubricas | [T16](https://trello.com/c/A1JJ7TrA) | Permissões e categoria testadas. Verificar operações visuais |
| UC61 | Eliminar rubrica | RF-ADM-01 | rubricas | [T16](https://trello.com/c/A1JJ7TrA) | Permissões e categoria testadas. Verificar operações visuais |
| UC62 | Configurar integrações | RF-ADM-02 | integracoes | [T16](https://trello.com/c/A1JJ7TrA) | Diagnóstico de configuração local. Validar âmbito de RF-ADM-02 |
| UC63 | Consultar utilizadores | RF-ADM-03 | utilizadores-admin | [T16](https://trello.com/c/A1JJ7TrA) | Gestão de contas testada em parte. Repetir operações pela interface |
| UC64 | Visualizar detalhe do utilizador | RF-ADM-03 | utilizadores-admin | [T16](https://trello.com/c/A1JJ7TrA) | Gestão de contas testada em parte. Repetir operações pela interface |
| UC65 | Criar utilizador | RF-ADM-03 | utilizadores-admin | [T16](https://trello.com/c/A1JJ7TrA) | Gestão de contas testada em parte. Repetir operações pela interface |
| UC66 | Editar utilizador | RF-ADM-03 | utilizadores-admin | [T16](https://trello.com/c/A1JJ7TrA) | Gestão de contas testada em parte. Repetir operações pela interface |
| UC67 | Eliminar utilizador | RF-ADM-03 | utilizadores-admin | [T16](https://trello.com/c/A1JJ7TrA) | Gestão de contas testada em parte. Repetir operações pela interface |
| UC68 | Consultar ajuda | RF-AJD-01 | help | [T14](https://trello.com/c/5fod1ME2) | Pesquisa de FAQ e resposta do chatbot em JDBC. Verificar manual |
| UC69 | Consultar ajuda (chatbot) | RF-AJD-03 | help | [T14](https://trello.com/c/5fod1ME2) | Pesquisa de FAQ e resposta do chatbot em JDBC. Verificar manual |
| UC70 | Contactar o suporte | RF-AJD-02 | help | [T14](https://trello.com/c/5fod1ME2) | Dois contactos recebidos em SMTP local. Falta entrega externa |

## Validação do PR #65 em 16 de dezembro

A compilação limpa, 132 testes unitários, 44 testes de integração e interface e a verificação de 25 ecrãs passaram no Mac. O teste Excel reabre o ficheiro, confirma os três nomes, as células numéricas, o sinal do desvio e a inclusão opcional dos meses. O teste JavaFX verifica a reconexão, os seletores de rubrica e a navegação durante uma leitura.

Nas páginas com várias consultas, o programa reutiliza a ligação da transação. As listas de movimentos e de linhas de orçamento carregam as rubricas em conjunto. O catálogo é consultado ao abrir o formulário e ao pedir uma atualização. A navegação continua disponível durante as leituras e a aplicação só mostra o resultado se o ecrã ainda estiver aberto. Uma consulta anterior pode atrasar a seguinte.

Medição inicial do commit `e5b7fdf`, antes de retirar a cache de rubricas e o cancelamento de tarefas. No MySQL local, as três contas abriram o painel, movimentos, orçamento, análise, detalhe e exportação. Com 588 movimentos na base e uma passagem por conta, os tempos observados foram 36–91 ms em Movimentos, 21–36 ms em Orçamento e 21–59 ms em Análise. São tempos locais até terminar a leitura da vista. Falta medir a VPN com dois clientes no T15, confirmar a entrega real de mensagens e executar os testes manuais no Windows.
