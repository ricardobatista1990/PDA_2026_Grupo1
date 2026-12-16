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

Usa `./TESTAR_PDA.command --verificar-bd` e depois `./TESTAR_PDA.command` no Mac. No Windows usa `TESTAR_PDA.cmd`. Configura a ligação com os dados autorizados da equipa e liga a VPN se necessário. As contas locais só existem na demonstração.

## Exportar e validar

Em **Orçamento → Exportar** ou **Análise**, escolhe Excel e guarda com a extensão `.xlsx`. As folhas Orçamento, Execução e Desvios incluem o ano. A opção mensal acrescenta os doze meses. Os totais anuais e mensais representam os mesmos movimentos, por isso não os somes entre si. O histórico de movimentos mantém a exportação CSV.

Na raiz do projeto, corre os três comandos numa sessão gráfica. No Linux sem ambiente gráfico usa `xvfb-run -a` nos dois últimos.

```sh
mvn -B -ntp clean package
mvn -B -ntp -Pjdbc-isolado test
mvn -B -ntp javafx:run -Djavafx.args=--check
```

O perfil isolado usa H2. A verificação visual automática abre os ecrãs com dados de demonstração. Os testes da VPN e as entregas reais de correio continuam a exigir dois clientes ou caixas autorizadas conforme o [Trello](https://trello.com/b/AmqzS2Dv/pda-app-financas).
