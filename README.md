# Margem · PDA 2026 · Grupo 1

A aplicação usa Java 17, JavaFX e Maven. A classe de arranque é `com.gestaofinanceira.view.AplicacaoPda`. Fecha a janela anterior antes de mudar de base. A aplicação só permite uma instância por utilizador.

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
- `./DEMO_PDA.command --parar` para apenas este MySQL local depois de fechar a aplicação. O próximo arranque volta a iniciá-lo.
- O António pode repetir o mesmo procedimento num Mac com as dependências indicadas. Cada instalação é independente. Não executar o esquema ou o gerador sobre a base partilhada.

## Testar com a base da equipa

A equipa já confirmou o acesso simultâneo em macOS e Windows. **A base da escola já inclui notas e avisos. Não executes scripts SQL nem importes o dump para atualizar o código.**

1. Na raiz do projeto confirma o JDK 17 e o Maven com `java -version`, `javac -version` e `mvn -version`. Liga a VPN da universidade se necessário.
2. Mantém os teus ficheiros locais. Numa cópia nova, copia `src/main/resources/db.properties.example` para `src/main/resources/db.properties` e preenche a ligação autorizada. As variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` têm prioridade.
3. Para nif.pt, correio e suporte, copia `integracoes.properties.example` para `integracoes.properties` na raiz e preenche os serviços que vais usar. Para a recuperação, define `RECUPERACAO_OTP_HMAC_SECRET` com a chave da equipa (pelo menos 32 bytes aleatórios em Base64). Para pedir o código num computador e validá-lo noutro, ambos precisam da mesma chave. No Mac, o lançador também lê `~/Library/Application Support/PDA/recuperacao.key` se a variável estiver vazia. Partilha as credenciais apenas em privado.
4. Faz o diagnóstico de leitura e depois abre a aplicação na mesma pasta.

| Sistema | Verificar a ligação | Abrir a aplicação |
|---|---|---|
| macOS | `./TESTAR_PDA.command --verificar-bd` | `./TESTAR_PDA.command` |
| Windows (PowerShell) | `.\TESTAR_PDA.cmd --verificar-bd` | `.\TESTAR_PDA.cmd` |

### Instalações independentes

Para instalar numa base MySQL vazia, usa `database/gestao_financeira_sql.sql`. Já inclui `movimento.nota` e `aviso_utilizador`. Só em bases anteriores sem estes campos, o responsável deve selecionar a base certa e executar `database/PDA_D08_D10.sql`. Confirma o nome da base e os dois resultados `nota_ok = 1` e `avisos_ok = 1`. O [relatório de decisões](RELATORIO_DECISOES_TRELLO.md) descreve os testes e as regras aplicadas.

## Exportar e validar

Em **Orçamento → Exportar** ou **Análise**, escolhe Excel e guarda com a extensão `.xlsx`. As folhas Orçamento, Execução e Desvios incluem o ano. A opção mensal acrescenta os doze meses. Os totais anuais e mensais representam os mesmos movimentos, por isso não os somes entre si. O histórico de movimentos mantém a exportação CSV.

Na raiz do projeto, corre os três comandos numa sessão gráfica. No Linux sem ambiente gráfico usa `xvfb-run -a` nos dois últimos.

```sh
mvn -B -ntp clean package
mvn -B -ntp -Pjdbc-isolado test
mvn -B -ntp javafx:run -Djavafx.args=--check
```

O perfil isolado usa H2. A verificação visual automática abre os ecrãs com dados de demonstração. Para repetir testes de envio real, usa apenas caixas autorizadas conforme o [Trello](https://trello.com/b/AmqzS2Dv/pda-app-financas).

## Leitura de faturas e integrações

O PDF digital usa PDFBox. Para ler um PDF só com imagem, instala o Tesseract com português. No Mac usa `brew install tesseract tesseract-lang`. No Windows coloca o executável no PATH e instala o idioma português. Confirma que `tesseract --list-langs` inclui `por`. Reinicia a aplicação depois da instalação. Se a leitura falhar, podes preencher os campos manualmente.

O comando `mvn -Dtest=LeitorPdfDigitalizadoIT test` cria um PDF temporário só com imagem e verifica o NIF, a data e o total. Não envia e-mail nem consulta o nif.pt.
