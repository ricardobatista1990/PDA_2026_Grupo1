# Margem · PDA 2026 · Grupo 1

A aplicação usa Java 17, JavaFX e Maven. A classe de arranque é `com.gestaofinanceira.view.AplicacaoPda`. Para usar duas contas no mesmo computador, executa o mesmo comando de arranque em dois terminais. Cada janela tem a sua própria sessão.

## Testar com histórico no Mac

Na pasta do projeto, com JDK 17, Maven e MySQL 8.4 instalado através do Homebrew, executa `./DEMO_PDA.command`. O primeiro arranque instala o esquema do projeto numa instância exclusiva em `127.0.0.1:33467`. Espera pelo título **Margem — Demonstração local**. Não é preciso VPN.

Abre `~/.pda-margem/demo/contas.txt` no teu Mac para consultar as palavras-passe geradas localmente. Cada instalação cria credenciais próprias. Mantém esse ficheiro fora do Git e do Trello.

| Conta fictícia | Percurso sugerido |
|---|---|
| ana@pda.invalid | Gestora da Casa da Ria. Comparar o painel pessoal e o partilhado. |
| bruno@pda.invalid | Consultar o histórico, abrir uma divisão pendente e responder. |
| clara@pda.invalid | Editar o orçamento pessoal em rascunho. Alternar entre Gasto e Rendimento. |

Cada conta tem 144 movimentos pessoais distribuídos por 12 meses. A Casa da Ria tem 156 movimentos. Há quatro orçamentos do ano atual, 48 linhas e quatro objetivos. Os dados são fictícios. A demonstração ignora a configuração da escola e desativa as integrações externas de e-mail e NIF.

- `./DEMO_PDA.command --preparar` prepara a base sem abrir a janela. Reabrir mantém as alterações. O gerador recusa uma base com utilizadores existentes.
- Para abrir uma segunda sessão de demonstração, espera que a primeira janela apareça e executa `./DEMO_PDA.command` noutro terminal. Ambas usam a mesma base local.
- Depois de fechar todas as janelas de demonstração, usa `./DEMO_PDA.command --parar` para parar este MySQL local. O próximo arranque volta a iniciá-lo.
- O António pode repetir o mesmo procedimento num Mac com as dependências indicadas. Cada instalação é independente. Não executar o esquema ou o gerador sobre a base partilhada.

## Testar com a base da equipa

A equipa já confirmou o acesso simultâneo em macOS e Windows. **A base da escola já inclui notas e avisos. Não executes scripts SQL nem importes o dump para atualizar o código.**

1. Na raiz do projeto confirma o JDK 17 e o Maven com `java -version`, `javac -version` e `mvn -version`. Liga a VPN da universidade se necessário.
2. Mantém os teus ficheiros locais. Numa cópia nova, copia `src/main/resources/db.properties.example` para `src/main/resources/db.properties` e preenche a ligação autorizada. As variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` têm prioridade.
3. Para nif.pt, correio e suporte, copia `integracoes.properties.example` para `integracoes.properties` na raiz e preenche os serviços que vais usar. No VS Code, abre a pasta que contém o `pom.xml` para a aplicação encontrar este ficheiro.
4. Faz o diagnóstico de leitura e depois abre a aplicação na mesma pasta.

| Sistema | Verificar a ligação | Abrir a aplicação |
|---|---|---|
| macOS | `./TESTAR_PDA.command --verificar-bd` | `./TESTAR_PDA.command` |
| Windows (PowerShell) | `.\TESTAR_PDA.cmd --verificar-bd` | `.\TESTAR_PDA.cmd` |

### Recuperar a palavra-passe no VS Code e nos lançadores

A aplicação Java lê a chave da equipa pela seguinte ordem. Primeiro consulta a propriedade `recuperacao.otp.hmac.secret`, depois a variável `RECUPERACAO_OTP_HMAC_SECRET` e, se ambas estiverem vazias, o ficheiro local do utilizador.

| Sistema | Ficheiro local |
|---|---|
| macOS | `~/Library/Application Support/PDA/recuperacao.key` |
| Windows | `%APPDATA%\PDA\recuperacao.key` |
| Linux | `~/.config/PDA/recuperacao.key` |

O ficheiro contém apenas a chave da equipa em Base64, com pelo menos 32 bytes aleatórios antes da codificação. Usa a mesma chave nos computadores que partilham a base. Guarda-a fora do projeto. Se uma definição prioritária estiver preenchida mas for inválida, corrige-a antes de voltar a pedir o código. O diagnóstico `--verificar-bd` indica se a app conseguiu ler a chave e a configuração SMTP sem enviar e-mails.

### Instalações independentes

Para instalar numa base MySQL vazia, usa `database/gestao_financeira_sql.sql`. Já inclui `movimento.nota` e `aviso_utilizador`. Só em bases anteriores sem estes campos, o responsável deve selecionar a base certa e executar `database/PDA_D08_D10.sql`. Confirma o nome da base e os dois resultados `nota_ok = 1` e `avisos_ok = 1`. O [relatório de decisões](RELATORIO_DECISOES_TRELLO.md) descreve os testes e as regras aplicadas.

## Editar um orçamento em rascunho

Adiciona uma categoria no formulário. Para mudar o valor mais tarde, clica no montante anual ou no lápis da tabela. Prime **Enter** ou clica fora para atualizar o rascunho, a média mensal e os totais. **Esc** cancela a edição dessa linha.

As alterações ficam na janela até saíres do ecrã ou confirmares o orçamento. Se outra sessão tiver guardado mudanças entretanto, a aplicação recusa a gravação e avisa para reveres os valores. Um orçamento confirmado fica bloqueado para edição.

## Exportar e validar

Em **Orçamento → Exportar** ou **Análise**, escolhe Excel e guarda com a extensão `.xlsx`. As folhas Orçamento, Execução e Desvios incluem o ano. A opção mensal acrescenta os doze meses. Os totais anuais e mensais representam os mesmos movimentos, por isso não os somes entre si. O histórico de movimentos mantém a exportação CSV.

Nos ecrãs e nas exportações, **Tipo** indica Gasto ou Rendimento e **Categoria** identifica a escolha, como Água ou Salário. **Previsto** indica uma estimativa e **Orçamentado** indica o valor definido no orçamento. A ordem das colunas mantém-se. Se importas os ficheiros por nome de coluna, atualiza os cabeçalhos antigos. No Excel, filtra as linhas de detalhe por Gasto ou Rendimento para excluir os totais.

Na raiz do projeto, corre os três comandos numa sessão gráfica. No Linux sem ambiente gráfico usa `xvfb-run -a` nos dois últimos.

```sh
mvn -B -ntp clean package
mvn -B -ntp -Pjdbc-isolado test
mvn -B -ntp javafx:run -Djavafx.args=--check
```

O perfil isolado usa H2. A verificação visual automática abre os ecrãs com dados de demonstração. Para repetir testes de envio real, usa apenas caixas autorizadas conforme o [Trello](https://trello.com/b/AmqzS2Dv/pda-app-financas).

Para medir oito ecrãs com dados fictícios, executa `mvn -Pjdbc-isolado "-Dtest=MedirCarregamentoIT" test` numa sessão gráfica. O [mapa de desempenho](docs/reports/PDA-desempenho.md) reúne o método, a comparação das versões e os materiais para a apresentação.

## Leitura de faturas e integrações

Em **Registar movimento**, escolhe um PDF local até 10 MB. A leitura começa logo após a seleção. Revê os campos e usa **Aplicar dados revistos**. Cada PDF substitui os dados da fatura anterior, mesmo com o mesmo NIF. A descrição começa vazia e podes escrevê-la durante a revisão. Preenche os dados em falta e confirma a nova categoria. Mantêm-se o agregado, a nota e a opção de gasto necessário. Um gasto já dividido mantém o total.

**Substituir PDF** permite escolher outra fatura. Se cancelares a leitura ou o PDF for inválido, recuperas o rascunho anterior. Em edição, **Manter original** repõe os dados de antes da primeira troca. Só ao guardar o movimento é que a app substitui o anexo e atualiza o fornecedor. Se aplicares o PDF sem fornecedor, a loja anterior deixa de estar associada a esse movimento. O nome comercial aparece no formulário e no CSV. No modo em memória apenas podes ler o documento.

Cada instalação precisa da sua configuração local. O ficheiro privado `integracoes.properties` fica na pasta de execução, ao lado do `pom.xml`. Deixa-o fora dos pacotes de entrega. Se um convite ficou pendente por falha de envio, verifica o SMTP e usa **Reenviar**. Confirma também a pasta de spam.

Para instalações antigas, a equipa pode aplicar [a atualização da rubrica 16](database/PDA_SERVICOS_FINANCEIROS.sql) na base selecionada após rever o catálogo. As instalações novas já incluem «Serviços financeiros». As [notas para o relatório e a V2](docs/reports/PDA-notas-para-o-relatorio-e-V2.md) incluem as verificações de Windows.

O Margem lê o NIF do emitente, a data e o total a partir do QR fiscal com PDFBox e ZXing. Sem QR válido, preenche estes dados manualmente. A sugestão de categoria dá prioridade ao histórico das outras compras do fornecedor, depois ao CAE e por fim aos produtos ou serviços reconhecidos no texto do PDF. Sem fornecedor nem indícios no texto, escolhe a categoria manualmente. A sugestão «Outras despesas» pode aparecer quando falta uma correspondência específica. Podes alterá-la antes de guardar. O texto é analisado localmente, sem OCR de imagens. Para testar, executa `mvn -Dtest=QrFiscalTest,ClassificacaoFaturaTest,PrioridadeRubricaTest,DocumentoViewTest test`.
