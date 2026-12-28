package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.analise.IndicadorRubrica;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AgregadoService.DetalheAgregado;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.service.DespesaDivididaService;
import com.gestaofinanceira.service.DespesaDivididaService.ParcelaPendente;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.CaixaConvites;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.ConviteRecebido;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.EntradaPendente;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.ResultadoEnvio;
import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Consumer;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import static com.gestaofinanceira.view.ControlosView.*;

final class AgregadosController {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final String AVISO_DESATIVACAO_CRIANCA =
            " A conta da criança será desativada definitivamente. O e-mail ficará reservado.";
    private String avisoConvite;
    private String avisoParcela;
    private final ContaController conta;
    private final MovimentosController movimentos;
    private final OrcamentosController orcamentos;

    AgregadosController(ContaController conta, MovimentosController movimentos, OrcamentosController orcamentos) {
        this.conta = conta;
        this.movimentos = movimentos;
        this.orcamentos = orcamentos;
    }

    void pedirSelecao(BorderPane vista, Consumer<String> navegar) {
        ((Label) vista.lookup("#page-subtitle")).setText("Seleciona primeiro o agregado partilhado.");
        VBox corpo = (VBox) vista.lookup(".page-body");
        if (corpo == null) corpo = (VBox) vista.getCenter();
        corpo.getChildren().setAll(botao("Escolher agregado", () -> navegar.accept("membros")));
    }

    private record Grupo(DetalheAgregado detalhe, Membro proprio, boolean escolhido) {
        @Override public String toString() {
            return detalhe.getAgregado().getNome();
        }
    }

    private List<Grupo> lerGrupos(Membro anterior) {
        AgregadoService servico = conta.servicos().agregados();
        Long pessoal = null;
        if (conta.temPessoal()) pessoal = conta.membroPersistido().getAgregado().getId();

        List<DetalheAgregado> partilhados = servico.listarAgregadosPartilhadosPersistidos(pessoal);
        Long utilizadorId = conta.sessao().orElseThrow().getUtilizador().getId();
        List<Grupo> resultado = new ArrayList<>();
        for (DetalheAgregado detalhe : partilhados) {
            Membro proprio = procurarParticipacao(detalhe, utilizadorId);
            boolean escolhido = partilhados.size() == 1;
            if (!escolhido && anterior != null) {
                escolhido = anterior.getId().equals(proprio.getId());
            }
            if (escolhido) conta.atualizarRecorrencias(detalhe.getAgregado().getId());
            resultado.add(new Grupo(detalhe, proprio, escolhido));
        }
        return resultado;
    }

    private Membro procurarParticipacao(DetalheAgregado detalhe, Long utilizadorId) {
        for (Membro membro : detalhe.getMembrosAtivos()) {
            if (membro.getUtilizador().getId().equals(utilizadorId)) return membro;
        }
        throw new NoSuchElementException();
    }

    void ligar(BorderPane vista, String ecra, Consumer<String> navegar) {
        VBox corpo = (VBox) vista.getCenter();
        Membro anterior = movimentos.partilhado();
        movimentos.selecionarAgregado(null);
        carregarPagina(vista, () -> lerGrupos(anterior), grupos -> mostrarGrupos(vista, corpo, ecra, navegar, grupos));
    }

    private void mostrarGrupos(BorderPane vista, VBox corpo, String ecra, Consumer<String> navegar, List<Grupo> grupos) {
        if (ecra.equals("group")) {
            mostrarVisaoGeral(vista, corpo, navegar, grupos);
            return;
        }
        Label estado = (Label) vista.lookup("#page-subtitle");
        FlowPane barra = new FlowPane(10, 10);
        corpo.getChildren().add(1, barra);
        AgregadoService servico = conta.servicos().agregados();
        DetalheAgregado atual = null;
        if (!grupos.isEmpty()) {
            atual = prepararSeletor(vista, barra, ecra, navegar, grupos);
        }
        if (conta.adulto()) {
            prepararCriacao(vista, barra, estado, servico, navegar, grupos.isEmpty());
        }

        if (atual != null) {
            estado.setText(atual.getAgregado().getNome());
        } else if (grupos.isEmpty()) {
            estado.setText("Sem agregado partilhado ativo.");
        } else {
            estado.setText("Escolhe um agregado.");
        }
        membros(vista, estado, atual, servico, navegar);
    }

    private void mostrarVisaoGeral(BorderPane vista, VBox corpo, Consumer<String> navegar, List<Grupo> grupos) {
        FlowPane filtros = (FlowPane) vista.lookup("#dashboard-filters");
        DetalheAgregado atual = grupos.isEmpty() ? null : prepararSeletor(vista, filtros, "group", navegar, grupos);
        if (atual != null) {
            painel(vista, corpo, atual.getAgregado().getId(), navegar);
            return;
        }

        // Sem participação escolhida, nunca carregar os movimentos pessoais como alternativa.
        corpo.getChildren().remove(vista.lookup("#dashboard-grid"));
        filtros.getChildren().remove(vista.lookup("#dashboard-period"));
        Label estado = mensagem(grupos.isEmpty() ? "Ainda não tens um agregado partilhado. Consulta os teus convites."
                : "Escolhe um agregado para consultar a atividade e o orçamento.");
        FlowPane acoes = new FlowPane(12, 8);
        if (grupos.isEmpty() && conta.adulto()) {
            prepararCriacao(vista, acoes, estado, conta.servicos().agregados(), navegar, true);
        }
        acoes.getChildren().add(botao("Membros e convites", () -> navegar.accept("membros")));
        VBox escolha = new VBox(12, estado, acoes);
        escolha.getStyleClass().add("card");
        corpo.getChildren().add(escolha);
    }

    private DetalheAgregado prepararSeletor(BorderPane vista, FlowPane barra, String ecra,
                                             Consumer<String> navegar, List<Grupo> grupos) {
        ComboBox<Grupo> seletor = new ComboBox<>();
        seletor.setId("group-selector");
        seletor.setPromptText("Escolher agregado");
        seletor.setAccessibleText("Agregado ativo");
        seletor.setPrefWidth(240);
        seletor.getStyleClass().add("soft-field");
        seletor.getItems().setAll(grupos);

        // A escolha inicial deve aparecer sem voltar a carregar o ecrã.
        DetalheAgregado atual = null;
        for (Grupo grupo : grupos) {
            if (!grupo.escolhido()) continue;
            atual = grupo.detalhe();
            movimentos.selecionarAgregado(grupo.proprio());
            seletor.setValue(grupo);
            if (vista.lookup("#context-subtitle") instanceof Label titulo) {
                titulo.setText(atual.getAgregado().getNome());
            }
        }
        seletor.setOnAction(evento -> {
            Grupo escolhido = seletor.getValue();
            if (escolhido == null) return;
            movimentos.selecionarAgregado(escolhido.proprio());
            navegar.accept(ecra);
        });
        if (ecra.equals("group")) {
            seletor.getStyleClass().add("dashboard-period");
            barra.getChildren().add(0, seletor);
        } else {
            barra.getChildren().add(seletor);
        }
        return atual;
    }

    private void prepararCriacao(BorderPane vista, FlowPane barra, Label estado, AgregadoService servico,
                                 Consumer<String> navegar, boolean primeiroAgregado) {
        TextField nome = new TextField();
        nome.setId("group-name");
        nome.setPromptText("Nome do novo agregado");
        nome.getStyleClass().add("soft-field");
        Button criar = new Button("Criar agregado");
        criar.setId("group-create");
        criar.getStyleClass().add(primeiroAgregado ? "action-button" : "outline-button");
        acao(criar, () -> {
            String texto = nome.getText();
            executarConta(vista, criar, estado, () -> servico.criarAgregadoPersistido(texto), resultado -> {
                movimentos.selecionarAgregado(resultado.getMembroGestor());
                navegar.accept("membros");
            });
        });

        FlowPane formulario = new FlowPane(8, 8, nome, criar);
        if (primeiroAgregado) {
            barra.getChildren().add(formulario);
            return;
        }
        TitledPane novo = new TitledPane("Criar outro agregado", formulario);
        novo.setExpanded(false);
        novo.setAnimated(false);
        novo.getStyleClass().add("optional-section");
        barra.getChildren().add(novo);
    }

    private record Convites(GerirConvitesService servico, CaixaConvites caixa) {}

    private boolean souGestor(DetalheAgregado atual) {
        if (atual == null) return false;
        Long gestorId = atual.getGestorAtivo().getId();
        return gestorId.equals(movimentos.partilhado().getId());
    }

    private void membros(BorderPane vista, Label estado, DetalheAgregado atual,
                         AgregadoService servico, Consumer<String> navegar) {
        Long gerido = souGestor(atual) ? atual.getAgregado().getId() : null;
        carregarPagina(vista, true, () -> {
            GerirConvitesService convites = GerirConvitesService.paraMySql(conta.autenticacao());
            return new Convites(convites, convites.consultarCaixa(gerido));
        }, dados -> mostrarMembros(vista, estado, atual, servico, navegar, dados));
    }

    private static Label rotulo(String texto, String... classes) {
        Label rotulo = new Label(texto);
        rotulo.setWrapText(true);
        rotulo.getStyleClass().addAll(classes);
        return rotulo;
    }

    private static VBox linhaConvite(String classe, String nome, String detalhe) {
        VBox linha = new VBox(6, rotulo(nome, "strong"), mensagem(detalhe));
        linha.getStyleClass().addAll("data-row", classe);
        return linha;
    }

    private void mostrarMembros(BorderPane vista, Label estado, DetalheAgregado atual,
                                AgregadoService servico, Consumer<String> navegar, Convites dados) {
        VBox lista = (VBox) vista.lookup("#members-active");
        VBox painel = (VBox) vista.lookup("#members-invites");
        VBox acoes = (VBox) vista.lookup("#members-actions");
        GridPane formulario = (GridPane) painel.lookup("#invite-form");
        Button enviar = (Button) painel.lookup(".action-button");
        lista.getChildren().setAll(rotulo("Membros ativos", "section-title"));
        painel.getChildren().clear();
        acoes.getChildren().setAll(botao("Visão geral", () -> navegar.accept("group")));

        // Uma resposta a um convite pode encerrar a sessão de uma criança.
        Runnable recarregar = () -> navegar.accept(conta.sessao().isPresent() ? "membros" : "entrar");
        if (atual != null) {
            mostrarParticipantes(vista, estado, lista, acoes, atual, servico, recarregar);
        } else if (conta.adulto()) {
            lista.getChildren().add(mensagem("Seleciona ou cria um agregado para consultar os membros."));
        } else {
            lista.getChildren().add(mensagem("Consulta os convites para entrar num agregado."));
        }

        mostrarRecebidos(vista, estado, painel, dados, recarregar);
        if (conta.adulto()) {
            mostrarEntradas(painel, dados.caixa(), true);
            painel.getChildren().add(botao(tituloPropostas(), () -> navegar.accept("propostas")));
        }
        if (souGestor(atual)) {
            Long grupoId = atual.getAgregado().getId();
            mostrarEnviados(vista, estado, painel, grupoId, dados, recarregar);
            mostrarEntradas(painel, dados.caixa(), false);
            painel.getChildren().add(rotulo("Convidar para " + atual.getAgregado().getNome(), "section-title"));
            ligarEnvio(vista, painel, formulario, enviar, grupoId, dados.servico(), recarregar);
        }
    }

    private void mostrarParticipantes(BorderPane vista, Label estado, VBox lista, VBox dados,
                                      DetalheAgregado atual, AgregadoService servico, Runnable recarregar) {
        Membro proprio = movimentos.partilhado();
        boolean gestor = souGestor(atual);
        Agregado grupo = atual.getAgregado();
        VBox recuperacao = new VBox(8);
        for (Membro membro : atual.getMembrosAtivos()) {
            String nome = membro.getUtilizador().getNome();
            String papel = membro.getPapelAgregado().getDesignacao();
            boolean crianca = PapelAgregado.CRIANCA.equalsIgnoreCase(papel);
            boolean eu = membro.getId().equals(proprio.getId());
            VBox linha = new VBox(6, rotulo(nome + (eu ? " (tu)" : ""), "strong"),
                    rotulo((crianca ? "Criança" : papel) + " · Participação ativa", "small", "positive"));
            linha.getStyleClass().addAll("data-row", "active-member");
            if (gestor && !eu) {
                FlowPane acoes = new FlowPane(16, 8);
                String pergunta = "Remover " + nome + " de " + grupo.getNome() + "?";
                if (crianca) {
                    acoes.getChildren().add(botao("Redefinir palavra-passe", () ->
                            mostrarRecuperacao(vista, recuperacao, membro)));
                    pergunta += AVISO_DESATIVACAO_CRIANCA;
                }
                acoes.getChildren().add(confirmarPerigo(vista, estado, "Remover", pergunta,
                        () -> servico.removerMembroPersistido(grupo.getId(), membro.getId()), recarregar));
                linha.getChildren().add(acoes);
            }
            lista.getChildren().add(linha);
        }
        if (gestor) {
            lista.getChildren().add(recuperacao);
            dados.getChildren().add(confirmarPerigo(vista, estado, "Encerrar agregado",
                    "Encerrar " + grupo.getNome() + "? Todos os membros perdem o acesso e os convites pendentes são cancelados.",
                    () -> servico.eliminarAgregadoPersistido(grupo.getId()), recarregar));
        } else if (conta.adulto()) {
            dados.getChildren().add(confirmarPerigo(vista, estado, "Sair do agregado",
                    "Sair de " + grupo.getNome() + "? Vais perder o acesso a este agregado.",
                    () -> servico.sairDoAgregadoPersistido(grupo.getId()), recarregar));
        }
    }

    private void mostrarRecebidos(BorderPane vista, Label estado, VBox painel, Convites dados, Runnable recarregar) {
        painel.getChildren().add(rotulo("Convites recebidos", "section-title"));
        if (dados.caixa().recebidos().isEmpty()) painel.getChildren().add(mensagem("Sem convites por responder."));
        GerirConvitesService servico = dados.servico();
        for (ConviteRecebido convite : dados.caixa().recebidos()) {
            String grupo = convite.agregado();
            VBox linha = linhaConvite("invite-received", grupo, "Por responder · " + DATA.format(convite.dataEnvio()));
            String proximo = conta.adulto() ? "A entrada só fica concluída quando aceitares a proposta de orçamento."
                    : "Ao aceitar, entras no agregado.";
            linha.getChildren().add(mensagem(proximo));
            Button aceitar = confirmar(vista, estado, "Aceitar", "Aceitar o convite para " + grupo + "? " + proximo,
                    () -> servico.responderConvitePersistido(convite.id(), true), recarregar);
            String pergunta = "Recusar o convite para " + grupo + "?";
            if (!conta.adulto()) pergunta += AVISO_DESATIVACAO_CRIANCA;
            Button recusar = confirmarPerigo(vista, estado, "Recusar", pergunta,
                    () -> servico.responderConvitePersistido(convite.id(), false), recarregar);
            linha.getChildren().add(new FlowPane(16, 8, aceitar, recusar));
            painel.getChildren().add(linha);
        }
    }

    private String tituloPropostas() {
        return PropostasController.tituloLista(movimentos.gestorAtual());
    }

    private void mostrarEntradas(VBox painel, CaixaConvites caixa, boolean proprias) {
        boolean mostrarTitulo = true;
        for (EntradaPendente entrada : caixa.entradas()) {
            if (entrada.propria() != proprias) continue;
            if (mostrarTitulo) {
                painel.getChildren().add(rotulo(proprias ? "A tua entrada" : "Entradas por concluir", "section-title"));
                mostrarTitulo = false;
            }
            boolean pronta = entrada.temProposta();
            String classe;
            String instrucoes;
            if (proprias) {
                classe = pronta ? "entry-review-budget" : "entry-awaiting-budget";
                instrucoes = pronta ? "Abre «" + tituloPropostas() + "» para aceitar ou recusar a entrada."
                        : "Aguarda que o gestor confirme um orçamento.";
            } else {
                classe = pronta ? "manager-awaiting-answer" : "manager-awaiting-budget";
                instrucoes = pronta ? "A aguardar a resposta do convidado à proposta de orçamento."
                        : "Confirma um orçamento para o convidado poder responder.";
            }
            VBox linha = linhaConvite(classe, proprias ? entrada.agregado() : entrada.nome(), "Convite aceite");
            linha.getChildren().add(rotulo(instrucoes, "small", "warning"));
            painel.getChildren().add(linha);
        }
    }

    private static Label estadoConvite() {
        Label estado = mensagem("");
        estado.visibleProperty().bind(estado.textProperty().isNotEmpty());
        estado.managedProperty().bind(estado.visibleProperty());
        return estado;
    }

    private void mostrarEnviados(BorderPane vista, Label estado, VBox painel, Long grupoId,
                                 Convites dados, Runnable recarregar) {
        painel.getChildren().add(rotulo("Convites enviados", "section-title"));
        if (avisoConvite != null) {
            painel.getChildren().add(mensagem(avisoConvite));
            avisoConvite = null;
        }
        if (dados.caixa().enviados().isEmpty()) painel.getChildren().add(mensagem("Sem convites a aguardar resposta."));
        GerirConvitesService servico = dados.servico();
        for (Convite convite : dados.caixa().enviados()) {
            String email = convite.getEmail();
            boolean crianca = servico.isConviteCrianca(convite);
            VBox linha = linhaConvite("invite-sent", email, (crianca ? "Criança" : "Adulto")
                    + " · A aguardar resposta · " + DATA.format(convite.getDataEnvio()));
            Button reenviar = new Button("Reenviar");
            reenviar.getStyleClass().add("outline-button");
            Label estadoReenvio = estadoConvite();
            acao(reenviar, () -> executarConta(vista, reenviar, estadoReenvio,
                    () -> servico.reenviarConvitePersistido(grupoId, convite.getId()),
                    resultado -> concluirEnvio(resultado, recarregar)));
            String pergunta = "Cancelar o convite para " + email + "?";
            if (crianca) pergunta += AVISO_DESATIVACAO_CRIANCA;
            Button cancelar = confirmarPerigo(vista, estado, "Cancelar convite", pergunta,
                    () -> servico.cancelarConvitePersistido(convite.getId()), recarregar);
            linha.getChildren().addAll(new FlowPane(16, 8, reenviar, cancelar), estadoReenvio);
            painel.getChildren().add(linha);
        }
    }

    @SuppressWarnings("unchecked")
    private void ligarEnvio(BorderPane vista, VBox painel, GridPane formulario, Button enviar,
                            Long grupoId, GerirConvitesService servico,
                            Runnable recarregar) {
        ComboBox<String> papel = (ComboBox<String>) formulario.lookup("#member-role");
        papel.getItems().setAll("Adulto", "Criança");
        papel.setValue("Adulto");
        TextField email = (TextField) formulario.lookup(".text-field");
        email.setId("invite-email");
        TextField nome = new TextField();
        nome.setPromptText("Nome da criança");
        CampoSenha senha = new CampoSenha("invite-password", "Palavra-passe inicial", "Pelo menos 8 caracteres");
        nome.getStyleClass().add("soft-field");
        VBox dados = new VBox(8, nome, senha);
        dados.visibleProperty().bind(papel.valueProperty().isEqualTo("Criança"));
        dados.managedProperty().bind(dados.visibleProperty());
        Label estado = estadoConvite();
        estado.setId("invite-status");
        enviar.setId("invite-send");
        email.promptTextProperty().bind(javafx.beans.binding.Bindings.when(dados.visibleProperty())
                .then("pessoa@exemplo.pt").otherwise("E-mail já registado"));
        email.textProperty().addListener((campo, anterior, atual) -> estado.setText(""));
        papel.valueProperty().addListener((campo, anterior, atual) -> estado.setText(""));
        painel.getChildren().addAll(formulario, dados, estado, enviar);
        acao(enviar, () -> {
            String destino = email.getText();
            String nomeCrianca = nome.getText();
            String inicial = senha.campo().getText();
            boolean crianca = dados.isVisible();
            executarConta(vista, enviar, estado, () -> {
                if (crianca) return servico.convidarCriancaPersistida(grupoId, nomeCrianca, destino, inicial);
                return servico.convidarAdultoPersistido(grupoId, destino);
            }, resultado -> concluirEnvio(resultado, recarregar));
        });
    }

    private void concluirEnvio(ResultadoEnvio resultado, Runnable recarregar) {
        avisoConvite = resultado.enviado() ? "Convite enviado por e-mail. A aguardar resposta."
                : "Convite guardado. Não foi possível confirmar o envio por e-mail. Escolhe «Reenviar» para tentar de novo.";
        recarregar.run();
    }

    private void mostrarRecuperacao(BorderPane vista, VBox formulario, Membro membro) {
        Utilizador crianca = membro.getUtilizador();
        CampoSenha novaSenha = new CampoSenha("child-password", "Nova palavra-passe", "Pelo menos 8 caracteres");
        CampoSenha confirmacao = new CampoSenha("child-password-confirm", "Confirmar palavra-passe", "Repete a palavra-passe");
        PasswordField nova = novaSenha.campo();
        PasswordField confirmar = confirmacao.campo();
        Label estado = mensagem("");
        estado.setId("child-password-status");
        Button guardar = new Button("Guardar nova palavra-passe");
        guardar.setId("child-password-save");
        guardar.getStyleClass().add("action-button");
        acao(guardar, () -> {
            String senha = nova.getText();
            boolean coincide = senha.equals(confirmar.getText());
            nova.clear();
            confirmar.clear();
            if (!coincide) {
                estado.setText("As palavras-passe têm de coincidir.");
                nova.requestFocus();
                return;
            }
            executarConta(vista, guardar, estado, () -> {
                RecuperacaoPasswordService.redefinirPeloGestorPersistido(conta.autenticacao(),
                        membro.getAgregado().getId(), crianca.getId(), senha);
                return true;
            }, resultado -> {
                estado.setText("Palavra-passe de " + crianca.getNome() + " atualizada.");
                formulario.getChildren().setAll(estado);
            });
        });
        Button cancelar = botao("Cancelar", () -> formulario.getChildren().clear());
        formulario.getChildren().setAll(mensagem("Redefinir a palavra-passe de " + crianca.getNome()),
                novaSenha, confirmacao, new FlowPane(8, 6, guardar, cancelar), estado);
        nova.requestFocus();
    }

    private record DadosGrupo(MovimentosController.DadosPainel painel, List<ParcelaPendente> parcelas) {}

    private void painel(BorderPane vista, VBox corpo, Long grupo, Consumer<String> navegar) {
        DespesaDivididaService servico = new DespesaDivididaService(conta.autenticacao());
        carregarPagina(vista, conta.usaPersistencia(),
                () -> new DadosGrupo(movimentos.lerAnalise(orcamentos.linhasPessoais()),
                        servico.listarParcelasPendentes(grupo)),
                dados -> {
                    mostrarParcelas(vista, corpo, grupo, navegar, servico, dados.parcelas());
                    VBox plano = new VBox(12);
                    plano.setId("group-budget");
                    TitledPane rubricas = new TitledPane("Orçamento por categoria", plano);
                    rubricas.setExpanded(false);
                    rubricas.setAnimated(false);
                    rubricas.getStyleClass().add("optional-section");
                    corpo.getChildren().add(rubricas);
                    movimentos.mostrarPainel(vista, navegar, dados.painel(), totais -> {
                        mostrarRubricas(plano, totais, dados.painel().alertas());
                        ((Button) vista.lookup("#go-budget")).setOnAction(e -> {
                            orcamentos.selecionarAno(totais.inicio().getYear());
                            navegar.accept("budget");
                        });
                    });
                });
    }

    static void limitarRubricas(VBox linhas, FlowPane acoes) {
        int restantes = linhas.getChildren().size() - 3;
        if (restantes <= 0) return;
        List<Node> extras = linhas.getChildren().subList(3, linhas.getChildren().size());
        for (Node linha : extras) {
            linha.setVisible(false);
            linha.managedProperty().bind(linha.visibleProperty());
        }
        String texto = "▾  Ver mais (" + restantes + ")";
        Button alternar = new Button(texto);
        alternar.setId("group-budget-more");
        alternar.getStyleClass().add("text-link");
        ControlosView.acao(alternar, () -> {
            boolean mostrar = !extras.get(0).isVisible();
            for (Node linha : extras) linha.setVisible(mostrar);
            alternar.setText(mostrar ? "▴  Ver menos" : texto);
        });
        acoes.getChildren().add(0, alternar);
    }

    private void mostrarRubricas(VBox plano, Indicadores totais, ConfiguracaoAlertas alertas) {
        VBox linhas = new VBox(12);
        plano.getChildren().setAll(linhas);
        for (IndicadorRubrica rubrica : totais.rubricas()) {
            linhas.getChildren().add(movimentos.linhaExecucao(rubrica, alertas));
        }
        if (totais.rubricas().isEmpty()) linhas.getChildren().add(mensagem("Sem valores neste período."));
        FlowPane acoes = new FlowPane(12, 8);
        limitarRubricas(linhas, acoes);
        if (!acoes.getChildren().isEmpty()) plano.getChildren().add(acoes);
    }

    private void mostrarParcelas(BorderPane vista, VBox corpo, Long grupo, Consumer<String> navegar,
                                 DespesaDivididaService servico, List<ParcelaPendente> parcelas) {
        if (parcelas.isEmpty() && avisoParcela == null) return;
        Label titulo = new Label("Gastos partilhados");
        titulo.getStyleClass().add("section-title");
        Label estado = mensagem(avisoParcela == null ? "" : avisoParcela);
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        avisoParcela = null;
        Runnable atualizar = () -> navegar.accept("group");
        FlowPane cabecalho = new FlowPane(12, 8, titulo, botao("Atualizar parcelas", atualizar));
        VBox despesas = new VBox(12, cabecalho, estado);
        despesas.setId("shared-expenses");
        despesas.getStyleClass().add("card");
        corpo.getChildren().add(despesas);
        if (parcelas.isEmpty()) despesas.getChildren().add(mensagem("Sem parcelas por responder."));
        for (ParcelaPendente parcela : parcelas) {
            String percentagem = parcela.percentagem().stripTrailingZeros().toPlainString().replace('.', ',');
            String descricao = parcela.descricao() + " · " + DATA.format(parcela.dataDocumento())
                    + " · " + percentagem + "% · " + movimentos.moeda(parcela.valor());
            despesas.getChildren().add(mensagem(descricao));
            FlowPane acoes = new FlowPane(8, 6);
            acoes.getChildren().add(confirmar(vista, estado, "Aceitar", "Aceitar " + descricao + "?",
                    () -> responderParcela(servico, grupo, parcela, true), atualizar));
            if (parcela.podeRecusar()) {
                acoes.getChildren().add(confirmarPerigo(vista, estado, "Recusar", "Recusar " + descricao + "?",
                        () -> responderParcela(servico, grupo, parcela, false), atualizar));
            }
            despesas.getChildren().add(acoes);
        }
    }

    private void responderParcela(DespesaDivididaService servico, Long grupo, ParcelaPendente parcela,
                                  boolean aceitar) {
        DespesaDividida resposta = servico.responderParcela(grupo, parcela, aceitar);
        avisoParcela = AvisosFinanceiros.resposta(resposta);
    }
}
