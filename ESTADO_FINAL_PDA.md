# PDA — preparação para os testes de 16/12/2026

> **Atualização do [PR #65](https://github.com/ricardobatista1990/PDA_2026_Grupo1/pull/65)** · Consulta o [README](README.md) para os comandos atuais, demonstração MySQL local e Excel. As referências a PRs anteriores abaixo documentam as fases em que foram recolhidas as evidências.


A aplicação está pronta para testes manuais no MySQL local. A ligação à escola e a entrega de e-mails reais ainda precisam de validação.

## O que fiz

- Recuperei a configuração da BD da escola do ZIP original da View e a configuração do NIF da pasta de integração. Os ficheiros locais ficaram excluídos do Git e do JAR.
- Gerei uma chave HMAC aleatória de 32 bytes para este Mac, guardada fora do repositório, e configurei o lançador para a ler. A variável de ambiente da equipa tem prioridade. Para validar o mesmo pedido de recuperação em computadores diferentes é necessário usar a mesma chave nas instalações autorizadas.
- Atualizei a base local de testes manuais através dos DAOs. A operação verificou primeiro o catálogo antigo, atualizou dois textos e acrescentou os três modelos de orçamento numa transação. Confirmei que os sete assuntos e conteúdos ativos coincidem com o novo dump. Não importei contas, não executei o dump, não alterei ficheiros SQL nem gravei na base da escola.
- Acrescentei ao diagnóstico a indicação de NIF, SMTP, suporte e HMAC mesmo quando a BD está inacessível. Após a ligação, o diagnóstico também indica se já existe administrador.
- Preparei um atalho para a criação do primeiro administrador local e deixei os campos de e-mail por preencher em `integracoes.properties`.

## Como abrir no Mac do Ryan

Na pasta `Documentos/ChatGPT/Projeto de PDA`, abrir `ABRIR_PDA_LOCAL.command` para entrar ou registar uma conta. A base local é `pda_manual`. As contas locais não aparecem na escola.

Para criar o primeiro administrador local, abrir `CRIAR_ADMIN_LOCAL.command`, confirmar `pda_manual` e preencher os dados no terminal. A palavra-passe não aparece no ecrã. Testei o cancelamento e não criei uma conta em teu nome. Os atalhos são locais e não acompanham o clone.

Para a escola, ligar a VPN e executar na pasta `Codigo`:

```bash
./TESTAR_PDA.command --verificar-bd
```

Quando a ligação estiver confirmada, usar `./TESTAR_PDA.command` para abrir a aplicação. O modo normal usa a base configurada e pode gravar dados. A criação do administrador da escola deve ser feita pelo responsável autorizado, uma única vez.

## Verificações e pendências

| Verificação | Resultado |
| --- | --- |
| MySQL local | Ligação válida, 21 rubricas ativas, modelos de recuperação e convite válidos |
| Testes | 131 testes da aplicação e 41 JDBC isolados sem falhas |
| JavaFX | 25 ecrãs verificados em três tamanhos |
| JAR | Sem db.properties, integracoes.properties ou chave HMAC |
| NIF | Configuração local válida. Não foi feita uma nova consulta externa |
| Escola | O endereço do servidor não foi resolvido. Falta repetir o diagnóstico com acesso à rede da escola |
| E-mail | Faltam os dados SMTP da equipa e o endereço de suporte. Preencher apenas no ficheiro local ignorado e repetir o diagnóstico. Confirmar a entrega com uma conta de teste autorizada |

O dump atualizado confirma os modelos da escola à data da exportação. A atualização dos scripts de instalação e dos testes H2 continua a cargo do António. O PR #62 aguarda revisão da equipa.
