# Margem · Mapa de desempenho e carregamento dos ecrãs

**Pontos 1, 11 e 12 · PDA · V1 · 27 de dezembro de 2026**

Ao abrir oito ecrãs, a aplicação passou de **332 para 179 consultas de leitura** e de **22 para 14 ligações à base de dados**. No ensaio local, o tempo mediano das oito aberturas passou de **202,9 para 186,5 ms**. A rede da escola e o Windows continuam por medir.

![Comparação de consultas por ecrã, ligações e tempo local](PDA-desempenho.png)

[Gráfico panorâmico para a apresentação](PDA-desempenho.png) · [480 medições em CSV](PDA-desempenho.csv)

[Rascunho do orçamento](#rascunho-local-do-orçamento--pontos-1-e-12) · Ver o diagrama, a demonstração e os testes dos pontos 1 e 12. As tabelas iniciais referem-se à abertura dos ecrãs no ponto 11.

## O exemplo para explicar à turma

Uma pessoa tem o seu espaço pessoal e participa em três agregados partilhados. Ao abrir **Agregado**, a aplicação precisa de saber quais pode mostrar, quem é o gestor e quais os dados que cada pessoa pode ver.

- **Antes**, lia quatro listas de membros para validar os gestores. Voltava a pedir as três listas dos agregados partilhados para preparar os detalhes. Eram sete pedidos de listas de membros.
- **Agora**, identifica os agregados da conta, obtém as participações desses agregados num único pedido e separa-as por agregado. Usa cada lista para validar o gestor e preparar a vista com os dados permitidos.
- **Na entrada seguinte**, volta a verificar a conta e as participações. Se um membro tiver sido removido, já não recebe o detalhe nem o orçamento do agregado.

A passagem de sete pedidos para um refere-se **só às listas de membros**. A abertura completa de Agregado ainda trata das permissões, das recorrências da seleção, dos movimentos, dos alertas e das parcelas. No cenário ensaiado, o total desse ecrã passou de 90 para 48 consultas.

## Mapa do carregamento

```mermaid
flowchart TD
    A["Entrar ou voltar ao ecrã"] --> B["JavaFX inicia a leitura em segundo plano"]
    B --> C["Serviços verificam o acesso aplicável à operação"]
    C --> D{"Acesso permitido?"}
    D -->|Não| E["Recusar e não mostrar dados protegidos"]
    D -->|Sim| F["Consultar os dados necessários nesta abertura"]
    F --> G["Agregado e Membros<br/>Agrupar participações por agregado"]
    F --> H["Orçamento e painéis<br/>Agrupar linhas por ano e reutilizar categorias"]
    F --> I["Registar movimento<br/>Partilhar uma ligação entre as listas"]
    G --> J["Preencher o ecrã e calcular os valores"]
    H --> J
    I --> J
    J --> K{"Ação seguinte"}
    K -->|Filtro local do painel| J
    K -->|Mudar de agregado ou voltar| A
    K -->|Guardar| L["Revalidar a escrita nos serviços e gravar"]
    L --> M["Atualizar a vista ou voltar a consultar os dados"]
    M --> J
```

O diagrama junta percursos alternativos. Cada ecrã executa o ramo que lhe corresponde. O trabalho em segundo plano e o mecanismo de transações já existiam. A alteração concentra as leituras dentro de cada operação. Uma ligação pode servir várias consultas e um ecrã pode ter várias operações.

## Resultados por abertura

Cada par mostra **antes → depois**. A coluna de tempo mostra a mediana em milissegundos.

| Ecrã | Consultas SELECT | Ligações JDBC | Tempo local (ms) |
| --- | ---: | ---: | ---: |
| Agregado com Casa A selecionada | 90 → 48 | 6 → 3 | 28,2 → 25,4 |
| Membros e convites | 81 → 44 | 8 → 5 | 22,1 → 19,3 |
| Visão geral pessoal | 53 → 23 | 1 → 1 | 25,4 → 22,3 |
| Análise | 53 → 23 | 1 → 1 | 41,0 → 38,0 |
| Orçamento, resumo | 15 → 8 | 1 → 1 | 17,8 → 16,2 |
| Orçamento, detalhe | 15 → 8 | 1 → 1 | 14,3 → 13,0 |
| Registar movimento | 11 → 11 | 3 → 1 | 26,2 → 24,4 |
| Movimentos, histórico | 14 → 14 | 1 → 1 | 27,9 → 26,7 |
| **Percurso de oito aberturas** | **332 → 179** | **22 → 14** | **202,9 → 186,5** |
| **Redução observada** | **46,1%** | **36,4%** | **8,1%** |

**Como interpretar.** A maior redução em número de consultas foi em Agregado, com menos 42. A maior redução proporcional foi na Visão geral e na Análise, com menos 56,6% em cada uma. No formulário, as mesmas onze consultas usam agora uma única ligação. O histórico serviu de comparação e manteve as contagens. O seu tempo também variou, o que recomenda cautela ao atribuir diferenças de poucos milissegundos à alteração.

A mediana do percurso foi calculada somando os oito tempos de cada ronda e tomando a mediana dessas somas. Somar as medianas de cada linha pode dar outro valor. As percentagens usam os tempos antes do arredondamento.

## O que mudou no código

Os caminhos seguintes partem de `src/main/java/com/gestaofinanceira/`. Um DAO é a classe que executa as operações de acesso à base.

| Ficheiros | Alteração | Regra preservada |
| --- | --- | --- |
| `view/AgregadosController.java` e `service/AgregadoService.java` | `lerGrupos` recebe os detalhes de `listarAgregadosPartilhadosPersistidos`. A validação e a construção do detalhe usam as mesmas participações. | Conta e participação ativas, gestor válido, privacidade dos dados do membro e exclusão do espaço pessoal. A seleção anterior é mantida se continuar válida. As recorrências continuam associadas ao grupo escolhido. |
| `dao/membro/MembroDao.java` e `MembroDaoImpl.java` | `listarPorAgregados` usa um `IN` com parâmetros JDBC para os identificadores obtidos pela conta. Reutiliza os agregados e as referências comuns nessa leitura. | A lista mantém os membros de cada grupo separados e ordenados pela data de entrada. Sem agregados, não executa o pedido em lote. |
| `controller/orcamento/OrcamentoService.java` e `view/OrcamentosController.java` | `consultarComLinhas` reúne os anos ativos e as linhas numa transação. `consultarAno` distingue resumo, detalhe e gestão. O catálogo da leitura também serve para determinar as categorias disponíveis para edição. | A gestão exige o gestor. Só o resumo passa ao ano ativo mais recente se o pedido faltar. A gestão pode identificar um rascunho desativado sem expor as linhas. |
| `dao/orcamento/LinhaOrcamentoDao.java` e `LinhaOrcamentoDaoImpl.java` | `listarPorOrcamentos` obtém as linhas dos anos autorizados num pedido parametrizado. Reutiliza os planos e as categorias. Para um ano, conserva o filtro por igualdade. | Mantém anos sem linhas, categorias históricas inativas e a ordem dos anos. Em lotes, ordena as linhas pela chave do orçamento e da categoria. |
| `view/MovimentosController.java` e `dao/alertas/ConfiguracaoAlertasDaoImpl.java` | `lerParaPainel` recebe o membro do painel. Relê os limiares sem voltar a construir o membro e as suas relações. | Sem configuração ativa, continuam a aplicar-se os valores por omissão. O acesso pelo identificador mantém-se disponível para os restantes usos. |
| `view/FormularioMovimento.java` | Usa a opção transacional de `ControlosView.carregarPagina` com persistência. A criação reúne categorias, periodicidades e destinos. Na edição, a referência do PDF pode usar a mesma ligação. | O modo em memória continua disponível. A medição cobre a criação. A leitura do PDF e a consulta de NIF são operações separadas. |

**Limites da mudança do ponto 11.** A aplicação não guarda uma cópia global entre ecrãs. Os filtros locais do painel continuam a trabalhar com o que já foi carregado. Ao voltar a entrar, a aplicação pede dados atuais. Um ecrã que fica aberto não recebe automaticamente as alterações de outro computador. A nova leitura não dá autorização para uma escrita posterior. O ponto 11 manteve o esquema da base e as regras de confirmação. A gravação conjunta do rascunho foi implementada a seguir, nos pontos 1 e 12.

## Como medimos e o que foi verificado

1. Guardámos a versão anterior à intervenção. Executámos o mesmo `MedirCarregamentoIT.java` sobre o código anterior e o final, sem alterar a base partilhada. O teste pertence a `src/test/java/com/gestaofinanceira/view/` e só corre quando pedido explicitamente.
2. Usámos macOS em Apple Silicon, JDK 17, JavaFX 21.0.13 e H2 2.4.240 em memória, em modo de compatibilidade MySQL. O ensaio cria uma conta de teste, um espaço pessoal, três agregados partilhados e limiares personalizados. Há três orçamentos pessoais confirmados, com uma linha de 120 € em cada ano. Um movimento pessoal de 13,20 € e outro familiar de 27,50 € permitem detetar trocas de contexto.
3. Na série A correu primeiro a versão anterior. Na B, primeiro a otimizada. Cada execução teve três rondas de aquecimento excluídas e quinze medidas. Oito ecrãs × 30 rondas × duas versões deram **480 aberturas medidas**. As contagens foram constantes para cada ecrã de cada versão.
4. Cada tempo começa antes do carregamento do FXML. Inclui a criação da cena de 1150 × 760, o controlador, as leituras assíncronas, a saída do estado de espera e o cálculo final de CSS e disposição. O teste aguarda entre verificações com uma pausa pedida de 0,5 ms. Login, criação dos dados, consultas de instrumentação, cliques humanos, apresentação física do monitor e tempo de rede ficam de fora.
5. O teste conta a diferença nas execuções de `SELECT` registadas pelo H2, excluindo o esquema de instrumentação. Um controlador JDBC exclusivo do teste conta as aberturas físicas da aplicação. As contagens não medem linhas, bytes, operações de escrita nem pacotes de rede. Uma ligação transacional partilhada conta uma vez.

| Verificação | Evidência |
| --- | --- |
| Mudança de dados e contexto | Depois das rondas, uma nova despesa de 1 € faz o saldo pessoal passar de −13,20 € para −14,20 €. Ao reabrir Casa A, o saldo mantém-se em −27,50 €. Alterar o limiar de 75 para 65 reflete-se na leitura seguinte. |
| Permissões | O novo teste em `src/test/java/com/gestaofinanceira/integracao/PersistenciaJdbcIT.java` confirma que um membro comum pode consultar o plano e que a gestão lhe é recusada. Depois de removido, perde o grupo e o acesso ao plano. O espaço pessoal fica fora da lista partilhada. |
| Histórico orçamental | O segundo teste cobre vários anos, um ano sem linhas, um pedido de ano inexistente e um rascunho desativado. Verifica que as linhas continuam associadas ao ano certo. |
| Verificação do ponto 11 | Passaram 154 testes unitários e 66 de integração. A verificação JavaFX percorreu 26 ecrãs. O compilador Java do VS Code terminou sem erros nem avisos. O ensaio de tempos é separado destes 220 testes. |

## Membros e convites · atualização do ponto 17

O gestor consultava os convites recebidos e enviados em operações separadas. A aplicação agora verifica o acesso ao agregado selecionado e lê os convites e as entradas por concluir em conjunto. A consulta em `ConviteDaoImpl.listarEntradas` verifica se existe uma proposta disponível. Mesmo com dois planos confirmados, aparece uma única linha por entrada. `GerirConvitesService.consultarCaixa` separa os destinatários e limita a informação dos outros participantes ao gestor.

Repetimos `MedirCarregamentoIT` em H2 no Mac com a entrega imediatamente antes e depois dos pontos 15 a 17. As 15 rondas de cada versão deram as mesmas contagens após o aquecimento.

| Percurso | Leituras antes → depois | Ligações antes → depois |
| --- | --- | --- |
| Membros e convites | 44 → 42 | 5 → 3 |
| Oito ecrãs | 179 → 177 | 14 → 12 |

Estas contagens complementam o ensaio histórico do ponto 11. Reservar os tempos do CSV e do gráfico para as versões que foram medidas nesse ensaio. A diferença na rede da escola continua por medir.

## Instruções para repetir o ensaio

Abrir a pasta `PDA-COD-ENTREGAR` que contém o `pom.xml`, com JDK 17, Maven e uma sessão gráfica. Na primeira execução, o Maven poderá precisar de obter dependências. Para medir a versão atual em macOS ou Windows PowerShell, executar em separado dos restantes testes.

```sh
mvn -Pjdbc-isolado "-Dtest=MedirCarregamentoIT" test
```

Uma linha como `PDA_MEDICAO|agregado|1|48|3|36.171` indica, pela ordem, o marcador, o ecrã FXML, a ronda, as consultas, as ligações e os milissegundos. O exemplo ilustra o formato. Os tempos variam. O ensaio usa uma base em memória mesmo no Windows.

**Reproduzir a comparação do ponto 11 no Mac.** Executar o bloco completo na raiz da entrega. O ensaio trabalha numa pasta temporária. Na cópia, o primeiro passo repõe os controladores de orçamento, fecho e membros e a consulta de convites anteriores aos pontos 16 e 17. Assim, a nova leitura conjunta dos convites fica fora da comparação histórica do ponto 11. A seguir, o bloco repõe o editor anual anterior à validação conjunta do ponto 14. Depois inverte a alteração do rascunho (`PDA-rascunho.patch`) e mede a versão do ponto 11. Por fim, inverte `PDA-desempenho.patch` para medir a versão anterior à otimização. Se a verificação de um patch falhar numa entrega futura, parar e usar os ficheiros desta revisão.

```sh
(
  set -eu
  pasta=$(mktemp -d)
  teste=src/test/java/com/gestaofinanceira/view
  mkdir -p "$pasta/$teste" "$pasta/src/test/resources" "$pasta/src/main/resources"
  cp pom.xml docs/reports/PDA-desempenho.patch docs/reports/PDA-rascunho.patch docs/reports/PDA-interface-16-17.patch "$pasta/"
  cp -R src/main/java "$pasta/src/main/"
  cp -R src/main/resources/com "$pasta/src/main/resources/"
  cp src/test/resources/persistencia-isolada.sql "$pasta/src/test/resources/"
  cp "$teste/MedirCarregamentoIT.java" "$pasta/$teste/"
  cd "$pasta"
  echo "Ensaio temporário em $pasta"
  git apply --reverse --check PDA-interface-16-17.patch
  git apply --reverse PDA-interface-16-17.patch
  # Na cópia temporária, repor o editor que existia antes da validação conjunta.
  campo=src/main/java/com/gestaofinanceira/view/CamposOrcamento.java
  mv "$campo" CamposOrcamento.atual
  git apply --include="$campo" PDA-rascunho.patch
  git apply --reverse --check PDA-rascunho.patch
  git apply --reverse PDA-rascunho.patch
  echo "Depois da otimização dos ecrãs, antes do rascunho local"
  mvn -Pjdbc-isolado -Dtest=MedirCarregamentoIT test
  git apply --reverse --check PDA-desempenho.patch
  git apply --reverse PDA-desempenho.patch
  echo "Antes da otimização dos ecrãs"
  mvn -Pjdbc-isolado -Dtest=MedirCarregamentoIT test
)
```

Em Windows, usar o mesmo bloco em Git Bash com o JDK e o Maven disponíveis, ou comparar com a coluna `antes` do CSV para conferir apenas as contagens. **Para comparar tempos, medir as duas versões na mesma máquina.** O bloco foi verificado no Mac, onde reproduziu o código original e as contagens iniciais.

**Conferir os resultados no Excel.** Importar `PDA-desempenho.csv` em UTF-8 com ponto e vírgula como separador e vírgula decimal. Cada linha corresponde a uma abertura.

1. Filtrar por `versao` e `ecra_fxml`. Conferir 30 valores e calcular a mediana de `tempo_ms`.
2. Para o percurso, somar os oito valores em cada combinação de `serie`, `versao` e `ronda`. Calcular a mediana dos 30 totais de cada versão. Fazer o mesmo para `selects` e `ligacoes_jdbc`.
3. Calcular a redução com `(antes − depois) / antes × 100`. As séries A e B têm ambas rondas de 1 a 15.

Para repetir as verificações gerais, executar um comando de cada vez.

```sh
mvn test
mvn -Pjdbc-isolado test
mvn javafx:run "-Djavafx.args=--check"
```

## Texto para o relatório

> Na V1 da Margem, identificámos consultas repetidas ao preparar a lista de membros e ao obter os orçamentos de vários anos. Agrupámos as leituras por identificadores autorizados e reutilizámos os resultados durante a preparação de cada ecrã. O formulário passou a partilhar uma ligação entre as consultas das suas listas. Mantivemos a verificação de permissões e testámos a remoção de um membro e a atualização dos saldos após um novo registo. Num ensaio JavaFX com H2 em memória, com 30 rondas por versão, o percurso de oito ecrãs passou de 332 para 179 consultas de leitura e de 22 para 14 ligações. O tempo mediano local desceu de 202,9 para 186,5 ms. A avaliação em Windows e com o servidor MySQL da escola continua pendente.

## Guião de apresentação · 45 segundos

1. **Mostrar o gráfico e apontar para Agregado.** “Com três agregados familiares e um espaço pessoal, íamos buscar sete listas de membros. Agora fazemos um pedido para essas listas e usamos os resultados para verificar o gestor e mostrar os membros.”
2. **Apontar para Registar movimento.** “Aqui continuamos a fazer onze consultas. A vantagem é que abrimos uma ligação em vez de três.”
3. **Fechar com a prova.** “No percurso completo reduzimos as consultas em 46% e o tempo mediano local em 8%. Voltámos a abrir o ecrã depois de alterar um saldo e depois de remover um membro. O saldo atualizou e o acesso foi retirado.”

**Se perguntarem por que razão os tempos não desceram 46%.** O JavaFX continua a construir campos, gráficos e estilos. A base local responde em memória. O custo de uma consulta a um servidor remoto depende da rede e do servidor.

**Se perguntarem por que não guardamos tudo em memória.** Entre aberturas, outra pessoa pode alterar o orçamento ou remover um membro. A reutilização fica limitada à operação em curso. Ao voltar a entrar, a aplicação lê o estado atual.

## Rascunho local do orçamento · pontos 1 e 12

**V1 implementada em 27 de dezembro de 2026.** A edição de valores deixou de depender de uma resposta do servidor a cada alteração. O rascunho existe na memória desta janela até a gravação terminar com sucesso. Os valores pendentes podem perder-se se o computador se desligar ou se o utilizador forçar o encerramento da aplicação.

![Rascunho em edição com dados fictícios](PDA-rascunho.png)

### Explicação para a apresentação

> Ao alterar Água de 120 € para 121 €, 122 € e finalmente 123 €, o gestor vê logo os totais. A aplicação só envia o resultado final quando o gestor sai do ecrã ou confirma o orçamento. Ao sair, o plano continua editável. Ao confirmar, o gestor revê os totais, guarda e bloqueia a edição. Se outra pessoa tiver alterado o plano, a aplicação avisa antes de substituir dados.

```mermaid
flowchart TD
    A["Abrir o detalhe e conservar os valores iniciais"] --> B["Editar, retirar ou importar categorias"]
    B --> C["Aplicar o campo e atualizar o resumo local"]
    C -->|Continuar| B
    C -->|Sair com alterações| D["Guardar o rascunho"]
    C -->|Confirmar| E["Rever os totais e autorizar o bloqueio"]
    D --> F["Verificar gestor, estado e linhas originais"]
    E --> F
    F -->|Conflito ou erro| G["Manter o rascunho na janela e avisar"]
    G -->|Rever ou tentar de novo| B
    F -->|Válido| H["Gravar as diferenças e a decisão numa transação"]
    H -->|Sucesso| I["Preparar os avisos uma vez e libertar a ligação"]
    I --> J["Tentar enviar o email e concluir a navegação"]
```

### Comparação específica da edição

Ensaio isolado com JavaFX e H2 numa conta fictícia de gestor com uma categoria e um destinatário. Partimos do detalhe já aberto, mudámos a mesma linha três vezes e guardámos o resultado. O percurso antigo inclui as três reaberturas automáticas do detalhe. No novo, medimos até a gravação de saída e os avisos terminarem. Excluímos a abertura do próximo ecrã em ambos.

| Operação | Antes | Com rascunho |
| --- | ---: | ---: |
| Ligações JDBC durante as três edições | 18 | 0 |
| Ligações no percurso completo, incluindo a gravação | 18 | 2 |
| Consultas SELECT no percurso completo | 90 | 16 |
| Atualizações da linha | 3 | 1 |
| Avisos internos para o destinatário | 3 | 1 |
| Envios simulados para o destinatário | 3 | 1 |

A primeira ligação grava o plano numa única transação. A segunda prepara os avisos depois da gravação. A aplicação lê os modelos de email uma vez e fecha a ligação antes de tentar o envio. Uma falha de email gera um aviso e não repete a gravação. As contagens foram obtidas por instrumentação temporária do JDBC e das estatísticas H2, com o envio substituído por um contador. Variam com os dados do agregado. Ainda falta cronometrar a gravação efetiva em Windows e na rede da escola.

### Onde está implementado

- `RascunhoOrcamento` mantém os valores iniciais e as linhas atuais por categoria. Se o gestor repuser o mesmo valor, a aplicação reconhece que deixou de haver alteração.
- `CamposOrcamento` aplica o valor anual ao sair do campo, premir Enter ou mudar de seleção. `OrcamentosController` atualiza a tabela, a média mensal e os totais, e recolhe também o último campo antes de sair. Importar exige a leitura do ano anterior e só acrescenta ao rascunho as categorias em falta.
- `AplicacaoPda` verifica o rascunho antes de navegar, mudar de contexto, exportar ou fechar normalmente a janela. Sair sem mudanças dispensa a gravação.
- `OrcamentoService` bloqueia o agregado e o plano, verifica o gestor e compara os identificadores, os valores e as percentagens com o estado inicial. Grava as diferenças e, se pedido, confirma ou desativa na mesma transação. Uma falha antes da conclusão reverte a operação. O esquema da base permanece igual.
- `AvisosFinanceiros`, `CatalogoNotificacoes` e `NotificacaoOrcamentoService` preparam os destinatários e os modelos para o conjunto guardado. Os avisos são independentes da transação do plano.

### Como demonstrar e testar

1. Num ambiente de teste com um rascunho editável, escolher uma categoria e alterar o valor. Premir Enter e conferir o total e a média mensal. Repetir e verificar «Alterações por guardar».
2. Mudar de ecrã. Voltar ao orçamento e conferir o último valor e o estado «Em preparação». Importar o ano anterior deve conservar os valores já escritos.
3. Testar a perda da ligação numa base isolada. A janela deve continuar aberta. Repor a ligação e tentar sair de novo. Se outra sessão gravou, rever os montantes antes de escolher «Descartar alterações locais», que exige confirmação e volta a ler o plano.
4. Num plano de teste, escrever o valor final e clicar diretamente em «Confirmar orçamento». Conferir os totais do diálogo, confirmar e verificar «Orçamento confirmado · edição bloqueada».
5. Repetir os testes automáticos com `mvn test`, `mvn -Pjdbc-isolado test` e `mvn javafx:run "-Djavafx.args=--check"`. A revisão passou em 159 testes unitários, 70 de integração e 26 ecrãs no Mac. A bateria inclui falha de ligação, concorrência, reversão, permissões e confirmação do último campo.

## Validação pendente com a equipa

- [ ] **Edição do orçamento.** Em Windows, verificar Enter, saída do campo, mudança de agregado e fecho da janela. Na rede da escola, com dados de teste autorizados, cronometrar em separado as três edições e a saída até o próximo ecrã estar utilizável. Registar se o envio de email está ativo e repetir nas mesmas condições para ambas as versões.

- [ ] **Windows, ponto 10.** Executar o ensaio isolado e registar o JDK, a máquina, os resultados e qualquer diferença de contagem. Confirmar que os seletores, saldos e categorias aparecem corretamente.
- [ ] **Rede da escola.** Em ambiente de teste autorizado, usar os mesmos dados e o mesmo computador para as duas versões. Repetir a sequência, alternar a ordem e medir até o conteúdo ficar utilizável. Registar a rede, o servidor, o volume de dados e a mediana de cada versão. O comando de H2 não mede a rede.
- [ ] **Demonstração funcional.** Com contas fictícias, mudar de agregado e voltar, registar uma despesa pessoal e verificar os dois saldos. Remover o membro de teste e confirmar que o acesso desaparece quando volta a entrar.
- [ ] **Relatório e diagramas.** Na revisão final, mostrar a consulta agrupada e a verificação de acesso no diagrama de sequência. O modelo de dados permanece igual. Manter separadas a edição local do orçamento do ponto 1 e a eventual leitura do histórico apenas para o intervalo visível.
