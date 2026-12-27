# Margem · Revisão da cópia de entrega

**Conclusão para o grupo.** Já é possível explicar o registo de uma despesa seguindo uma sequência de métodos curtos. Os serviços de contas e agregados continuam a exigir estudo. Para a defesa, comecem por um exemplo de 12,50 €, mostrem o caminho até à tabela e voltem ao histórico. Depois mudem apenas um dado, como a data para um mês fechado, e expliquem onde a operação para.

[50 perguntas para a defesa](GUIA_DEFESA_50_TEMAS.md) · [Matriz de revisão de todos os Java](docs/revisao/revisao-java.tsv) · [Instruções de instalação do projeto](README.md)

## Como abrir a versão certa

Abram a pasta **PDA-COD-ENTREGAR** que contém este ficheiro e o pom.xml. Um atalho que aponte para Codigo continuará a abrir a versão anterior. A cópia inclui os ficheiros da aplicação, as alterações locais ainda por guardar no Git, os testes, recursos, documentação, scripts, esquema e arquivo histórico.

Ficaram de fora o histórico .git, a pasta target, metadados do Finder e as configurações locais db.properties e integracoes.properties. Os dois modelos .example foram mantidos. Os relatórios anteriores continuam como registos das versões em que foram escritos. Esta revisão cobre a legibilidade e o funcionamento dos percursos testados.

Com o JDK 17 e o Maven, executem os comandos na pasta desta cópia. O primeiro compila, corre os testes unitários e constrói o JAR. O segundo usa a base temporária H2 e testa também o JavaFX. O terceiro abre a pré-visualização com exemplos.

```sh
mvn package
mvn -Pjdbc-isolado test
mvn javafx:run -Djavafx.args="--preview"
```

O último comando é uma opção de estudo. A verificação automatizada usou o modo --check. A aplicação em modo normal exige uma ligação configurada e o ficheiro JAR produzido pelo Maven depende das bibliotecas do projeto.

## Percurso recomendado

| Passo | Onde procurar | O que explicar |
|---|---|---|
| 1 | [MovimentosController](src/main/java/com/gestaofinanceira/view/MovimentosController.java) · ligarFormulario | Escolhe os dados iniciais e entrega o ecrã ao formulário. |
| 2 | [FormularioMovimento](src/main/java/com/gestaofinanceira/view/FormularioMovimento.java) · reverEGuardar | Verifica o destino, converte o dinheiro e a data, valida a rubrica e pede confirmação. |
| 3 | [GravacaoMovimento](src/main/java/com/gestaofinanceira/view/GravacaoMovimento.java) · guardarNovo | Junta o fornecedor, a nota e o documento à operação. |
| 4 | [MovimentoService](src/main/java/com/gestaofinanceira/service/MovimentoService.java) · registarMovimentoComAlerta | Aplica as regras de registo e reúne o resultado e o eventual aviso. |
| 5 | [MovimentoDaoImpl](src/main/java/com/gestaofinanceira/dao/movimentos/MovimentoDaoImpl.java) · inserir e mapear | Escreve as colunas e reconstrói o objeto quando o histórico é consultado. |
| 6 | [ConsultaMovimentoService](src/main/java/com/gestaofinanceira/service/ConsultaMovimentoService.java) · visivelPara | Decide que movimentos podem ser apresentados ao membro. |

## O que mudou

Foram alterados 110 ficheiros da aplicação e 35 de testes. Foram acrescentados nove ficheiros de aplicação e dois de testes. Os 17 Java históricos foram compilados em separado e mantêm o conteúdo original. O total final é de 222 ficheiros na aplicação, 43 nos testes e 17 no arquivo.

| Medida na aplicação | Origem | Entrega |
|---|---:|---:|
| Declarações com var | 1 255 | 4 |
| Chamadas a stream | 99 | 22 |
| Chamadas a computeIfAbsent | 19 | 0 |
| Níveis de funções lambda dentro de outras, no máximo | 6 | 3 |
| Métodos com mais de 70 linhas | 23 | 0 |
| Maior método em linhas | 317 | 67 |
| Linhas físicas, incluindo comentários e espaços | 40 328 | 42 536 |

O código ficou mais extenso porque as etapas, os tipos e as condições passaram a aparecer explicitamente. A contagem de métodos inclui construtores e usa o intervalo da declaração até à última linha do corpo. Não inclui os programas de teste na tabela acima.

- Em movimentos, ligarFormulario passou de 317 para 14 linhas. mostrarDetalhe passou de 107 para 14, ligarAnalise de 158 para 44, mostrarMetas de 159 para 51 e atualizarPeriodo de 92 para 55. Cada um chama funções que tratam as restantes etapas.
- Em AplicacaoPda, a seleção do ecrã ficou separada dos exemplos, das definições e da verificação visual. Os fechos e a exportação de orçamentos têm classes próprias.
- Na base de dados, instrucao, resultado, ligacao e fechoMensalId ajudam a perceber quando se prepara, executa e lê uma consulta. JdbcHelper.obterReferencia reúne a reutilização de objetos pelo identificador durante uma leitura.
- As condições dos convites, as consultas, a divisão de despesas, as propostas e a classificação de faturas usam mais verificações e ciclos explícitos. A ordem das opções de classificação continua a ser histórico, atividade e indício textual quando disponível. A leitura atual do formulário trabalha com QR fiscal ou preenchimento manual. Não há extração geral de texto da fatura nesse percurso.
- Os sete novos testes cobrem a reutilização, separação e falta de referências e a seleção de rubricas, incluindo empates e opções inativas. As alterações aos testes antigos mantêm os 186 casos JUnit originais.

## Dez verificações por ficheiro

As dez passagens automáticas percorreram cada um dos 282 ficheiros Java. A [matriz TSV](docs/revisao/revisao-java.tsv) tem uma linha por ficheiro e colunas numeradas por passagem. São 2 820 verificações. A leitura manual concentrou-se nos métodos longos, nas alterações de regras e nos resultados que precisavam de interpretação. As contagens são sinais para guiar a leitura e não provam, isoladamente, a correção de um método.

| Passagem | Verificação |
|---|---|
| 1 | Leitura UTF-8, linhas, ficheiro vazio, conflitos de junção e caracteres invisíveis indevidos. |
| 2 | Correspondência entre caminho, pacote e nome do tipo principal. Identificação de tipos repetidos. |
| 3 | Resolução de tipos pelo compilador, importações repetidas e procura de nomes importados que ficaram sem uso. |
| 4 | Tipos inferidos e identificadores de uma letra em variáveis do modelo. Verificação das abreviações JDBC que dificultavam a leitura. |
| 5 | Localização, tamanho e número de métodos com corpo. Revisão dos maiores blocos da aplicação. |
| 6 | Níveis de expressões lambda, chamadas a stream e expressões condicionais. Análise dos blocos mais difíceis de seguir. |
| 7 | Recursos com fecho automático, blocos try e pontos de lançamento de exceções. |
| 8 | Chamadas resolvidas pelo compilador e dependências entre tipos. Separação do pacote histórico. |
| 9 | Comparação com a origem. Contratos dos tipos principais, compilação dos testes pré-existentes e identidade do arquivo. |
| 10 | Existência da classe Java 17, correspondência com a fonte efetivamente compilada e identificação SHA-256 da versão final. |

## Dez verificações de conjunto

Os resultados estão disponíveis por [caso de teste](docs/revisao/testes.tsv) e por [ecrã e resolução](docs/revisao/ecras.tsv). O segundo ficheiro compara o conteúdo das imagens na origem e na entrega, incluindo uma segunda execução da entrega pelo comando Maven do projeto. No ambiente isolado, foi preciso indicar ao JavaFX uma pasta temporária com permissão de escrita para a cache. Não houve alteração de configuração no projeto.

| N.º | Área | Resultado |
|---|---|---|
| 1 | Origem e cópia | 384 ficheiros de partida conferidos. Todos presentes. Fontes testadas iguais às da entrega. |
| 2 | Compilação e contratos | Java 17 e Maven. Assinaturas públicas e protegidas mantidas nos 227 tipos públicos de origem. Sem avisos de javac -Xlint:all. |
| 3 | DAO e SQL | Literais dos 71 ficheiros DAO, sequência das chamadas JDBC de preparação, escrita e execução e seis ficheiros SQL conferidos. |
| 4 | Testes unitários | 131 testes anteriores mantidos e sete novos. 138 passaram. |
| 5 | Persistência | 53 testes de integração JDBC em H2 passaram, com a rede bloqueada. |
| 6 | Navegação | Dois testes JavaFX passaram, incluindo o percurso de histórico e a navegação durante a leitura. |
| 7 | Regras complementares | 29 testes locais adicionais passaram com as mesmas classes. Conjunto externo ao projeto. |
| 8 | Ficheiros de interface | 29 FXML, 48 inclusões e 46 referências a estilos e imagens. As 26 rotas têm ficheiro. |
| 9 | Comparação visual | Modo --check. 26 ecrãs em quatro tamanhos. As 104 imagens coincidem byte a byte com as de origem. |
| 10 | Conteúdo da entrega | JAR com as 331 classes e 73 recursos da aplicação. As 50 referências de estudo e os 282 identificadores SHA-256 correspondem às fontes. |

Na comparação de assinaturas foram também revistos os tipos internos. Quatro registos privados passaram para as classes que os usam. O rascunho do movimento deixou de transportar um campo que recebia sempre null nas duas construções anteriores. A chamada ao fornecedor mantém esse valor. Uma comparação separada, com a informação de depuração desligada, confirmou que o lote de alterações de tipos e nomes produziu as mesmas classes compiladas antes e depois desse lote. A divisão de métodos e classes foi verificada pelos testes.

## Limites e pontos que exigem estudo

- AgregadoService ainda tem 2 790 linhas, MovimentosController tem 2 137 e AuthService tem 1 815. Para acompanhar um pedido nestes ficheiros, pesquisem o nome do método e sigam as chamadas. Os quatro usos de var que ficaram na aplicação evitam repetir nomes extensos de tipos com o mesmo nome ou declarar o tipo de uma classe anónima.
- As transações, os limites de acesso, os cálculos com BigDecimal, os genéricos e o trabalho em segundo plano do JavaFX continuam a precisar de explicação. Mantiveram-se as regras funcionais testadas.
- A execução foi isolada, com rede bloqueada. Foram executados 193 testes do projeto e 29 verificações externas. As últimas não fazem parte do Maven da entrega. Os programas manuais de acesso a bases reais e o arquivo histórico foram compilados, sem execução.
- Os tamanhos verificados foram 1366 × 768, 1360 × 765, 1000 × 700 e 650 × 400. O JavaFX emitiu o aviso de carregamento pelo classpath na execução isolada. Os testes e as capturas terminaram com sucesso.
- Não houve ligação ao MySQL da equipa, envio de correio, chamada real ao nif.pt ou ensaio em Windows. A igualdade das imagens cobre o estado de demonstração de cada ecrã. Não garante todas as combinações possíveis de dados, permissões e interações.
