package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.diagnostico.VerificarBaseDados;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.VBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;

import java.util.Optional;
import java.util.function.Consumer;

final class ContaController {
    private AuthService autenticacao;
    private ServicosMySql servicos;
    private boolean persistencia;
    private com.gestaofinanceira.model.membro.Membro membroPersistido;

    void ativarPersistencia() {
        persistencia = true;
    }

    boolean usaPersistencia() {
        return persistencia;
    }

    com.gestaofinanceira.model.membro.Membro membroPersistido() {
        return java.util.Objects.requireNonNull(membroPersistido);
    }

    void atualizarRecorrencias(Long agregadoId) {
        servicos().fechos.tornarVisiveisNoArranque(agregadoId, java.time.LocalDate.now());
    }

    ServicosMySql servicos() {
        if (servicos == null) throw new IllegalStateException("Inicia sessão para continuar.");
        return servicos;
    }

    void terminarSessao() {
        autenticacao.terminarSessao();
        membroPersistido = null;
        servicos = null;
    }

    boolean temPessoal() {
        return membroPersistido != null;
    }

    boolean administrador() {
        return temTipo(com.gestaofinanceira.model.utilizador.TipoUtilizador.DESIGNACAO_ADMINISTRADOR);
    }

    boolean adulto() {
        return temTipo(com.gestaofinanceira.model.utilizador.TipoUtilizador.DESIGNACAO_ADULTO);
    }

    private boolean temTipo(String tipo) {
        return sessao().map(s -> tipo.equalsIgnoreCase(
                s.getUtilizador().getTipoUtilizador().getDesignacao())).orElse(false);
    }

    String inicio() {
        if (administrador()) return "utilizadores-admin";
        return persistencia && !temPessoal() ? "membros" : "dashboard";
    }

    private String emailRegistado;
    private boolean contaDesativada;

    AuthService autenticacao() {
        if (autenticacao == null) {
            autenticacao = DatabaseConnection.inTransaction(this::carregarAutenticacao);
        }
        return autenticacao;
    }

    private AuthService carregarAutenticacao() {
        var adulto = new TipoUtilizadorDaoImpl().procurarPorDesignacao("Adulto").orElseThrow(
                () -> new IllegalStateException("O catálogo não contém o tipo Adulto."));
        var gestor = new PapelAgregadoDaoImpl().procurarPorDesignacao("Gestor").orElseThrow(
                () -> new IllegalStateException("O catálogo não contém o papel Gestor."));
        var ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow(
                () -> new IllegalStateException("O catálogo não contém o estado Ativa."));
        return new AuthService(adulto, gestor, ativa);
    }

    Optional<Sessao> sessao() {
        return autenticacao == null ? Optional.empty() : autenticacao.obterSessaoAtiva();
    }

    private void indicarBase(BorderPane vista, Label estado, String instrucao) {
        if (!persistencia) return;
        Button repetir = (Button) vista.lookup("#verificar-ligacao");
        repetir.managedProperty().bind(repetir.visibleProperty());
        ControlosView.acao(repetir, () -> verificarBase(estado, instrucao, repetir));
        verificarBase(estado, instrucao, repetir);
    }

    private void verificarBase(Label estado, String instrucao, Button repetir) {
        repetir.setVisible(false);
        estado.getStyleClass().remove("feedback-error");
        String aviso = "A verificar a ligação…";
        estado.setText(aviso);
        var tarefa = new Task<String>() {
            @Override
            protected String call() {
                return DatabaseConnection.inTransaction(() -> {
                    try (var ligacao = DatabaseConnection.getConnection()) {
                        String nome = ligacao.getCatalog();
                        if (nome == null || nome.isBlank()) {
                            throw new IllegalStateException("Seleciona uma base de dados na configuração MySQL.");
                        }
                        // Carrega os catálogos na mesma ligação que confirmou o destino.
                        autenticacao();
                        return DatabaseConnection.demonstracaoLocal() ? "Demonstração local" : "Ligação disponível";
                    }
                });
            }
        };
        tarefa.setOnSucceeded(e -> {
            // Uma resposta tardia não deve apagar mensagens do formulário.
            if (aviso.equals(estado.getText())) {
                estado.setText(tarefa.getValue() + " · " + instrucao);
            }
        });
        tarefa.setOnFailed(e -> {
            if (!aviso.equals(estado.getText())) return;
            Throwable erro = tarefa.getException();
            ControlosView.erro(estado, erro instanceof IllegalStateException && erro.getCause() == null
                    ? erro.getMessage()
                    : VerificarBaseDados.mensagemLigacao(erro));
            repetir.setVisible(true);
        });
        ControlosView.executarEmSegundoPlano(tarefa);
    }

    void ligarEntrada(BorderPane vista, Consumer<String> navegar) {
        TextField email = campo(vista, "login-email");
        TextField senha = campo(vista, "login-password");
        Button entrar = (Button) vista.lookup("#login-submit");
        Label estado = (Label) vista.lookup("#login-status");
        indicarBase(vista, estado, "Introduz o e-mail e a palavra-passe.");
        if (contaDesativada) {
            estado.setText("Conta desativada. A sessão foi encerrada.");
            contaDesativada = false;
        }
        if (emailRegistado != null) {
            email.setText(emailRegistado);
            estado.setText(persistencia ? "Conta guardada. Introduz a palavra-passe para entrar."
                    : "Conta criada para esta execução. Introduz a palavra-passe para entrar.");
            emailRegistado = null;
        }
        ControlosView.acao(entrar, () -> {
            String endereco = email.getText();
            String palavraPasse = senha.getText();
            senha.clear();
            ControlosView.executarConta(vista, entrar, estado,
                    () -> {
                        if (!persistencia) {
                            return autenticacao().iniciarSessao(endereco, palavraPasse);
                        }
                        var sessao = autenticacao().iniciarSessaoPersistida(endereco, palavraPasse);
                        try {
                            servicos = new ServicosMySql(autenticacao);
                            membroPersistido = adulto() ? autenticacao.consultarParticipacaoPessoalPersistida() : null;
                            if (temPessoal()) atualizarRecorrencias(membroPersistido.getAgregado().getId());
                            return sessao;
                        } catch (RuntimeException erro) {
                            terminarSessao();
                            throw erro;
                        }
                    },
                    sessao -> navegar.accept(inicio()));
        });
        email.setOnAction(e -> senha.requestFocus());
        senha.setOnAction(e -> entrar.fire());
    }

    void ligarRegisto(BorderPane vista, Consumer<String> navegar) {
        TextField nome = campo(vista, "register-name");
        TextField email = campo(vista, "register-email");
        TextField senha = campo(vista, "register-password");
        TextField confirmar = campo(vista, "register-confirm");
        Button criar = (Button) vista.lookup("#register-submit");
        Label estado = (Label) vista.lookup("#register-status");
        indicarBase(vista, estado, "A tua conta inclui um espaço pessoal.");
        ControlosView.acao(criar, () -> {
            if (!senha.getText().equals(confirmar.getText())) {
                ControlosView.erro(estado, "As palavras-passe têm de coincidir.");
                confirmar.requestFocus();
                confirmar.selectAll();
                return;
            }
            String nomeConta = nome.getText();
            String endereco = email.getText();
            String palavraPasse = senha.getText();
            senha.clear();
            confirmar.clear();
            ControlosView.executarConta(vista, criar, estado,
                    () -> persistencia ? autenticacao().registarContaPersistida(nomeConta, endereco, palavraPasse)
                            : autenticacao().registarConta(nomeConta, endereco, palavraPasse), resultado -> {
                        emailRegistado = resultado.getUtilizador().getEmail();
                        navegar.accept("entrar");
                    });
        });
        nome.setOnAction(e -> email.requestFocus());
        email.setOnAction(e -> senha.requestFocus());
        senha.setOnAction(e -> confirmar.requestFocus());
        confirmar.setOnAction(e -> criar.fire());
    }

    void ligarPerfil(BorderPane vista, Consumer<String> navegar) {
        Utilizador conta = sessao().orElseThrow().getUtilizador();
        TextField nome = campo(vista, "profile-name");
        TextField email = campo(vista, "profile-email");
        TextField nif = campo(vista, "profile-nif");
        TextField senha = campo(vista, "profile-password");
        TextField novaSenha = campo(vista, "profile-new-password");
        Button guardar = (Button) vista.lookup("#profile-save");
        Label estado = (Label) vista.lookup("#profile-status");
        nome.setText(conta.getNome());
        email.setText(conta.getEmail());
        nif.setText(conta.getNif());
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        estado.setText(persistencia ? ""
                : "As alterações ficam em memória até fechares a aplicação.");
        ControlosView.acao(guardar, () -> {
            String nomeConta = nome.getText();
            String endereco = email.getText();
            String nifConta = nif.getText();
            String palavraPasse = senha.getText();
            String nova = novaSenha.getText().isEmpty() ? null : novaSenha.getText();
            senha.clear();
            novaSenha.clear();
            ControlosView.executarConta(vista, guardar, estado, () -> {
                try {
                    return persistencia
                            ? autenticacao().editarPerfilPersistido(conta, palavraPasse, nomeConta, endereco, nifConta, nova)
                            : autenticacao().editarPerfil(conta, palavraPasse, nomeConta, endereco, nifConta, nova);
                } finally {
                    if (!autenticacao.temSessaoAtiva()) {
                        javafx.application.Platform.runLater(() -> navegar.accept("entrar"));
                    }
                }
            }, atualizado -> {
                nome.setText(atualizado.getNome());
                email.setText(atualizado.getEmail());
                nif.setText(atualizado.getNif());
                estado.setText(persistencia ? "Perfil atualizado." : "Perfil atualizado nesta execução.");
            });
        });
    }

    void ligarDesativacao(BorderPane vista, Consumer<String> navegar) {
        var painel = (VBox) vista.lookup(".settings-risk");
        var botao = (Button) painel.lookup(".danger-button");
        botao.setId("account-deactivate");
        var estado = ControlosView.mensagem("");
        estado.setId("account-deactivate-status");
        painel.getChildren().add(estado);
        if (!persistencia || administrador()) {
            estado.setText(administrador() ? "Um administrador não pode desativar a própria conta."
                    : "Só podes desativar uma conta permanente.");
            return;
        }

        ControlosView.acao(botao, () -> {
            var aviso = confirmarDesativacao(vista, sessao().orElseThrow().getUtilizador().getEmail());
            if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
            ControlosView.executarConta(vista, botao, estado, () -> autenticacao().eliminarContaPersistida(true),
                    conta -> {
                        servicos = null;
                        membroPersistido = null;
                        contaDesativada = true;
                        navegar.accept("entrar");
                    });
        });
    }

    static Alert confirmarDesativacao(BorderPane vista, String email) {
        var aviso = new Alert(Alert.AlertType.CONFIRMATION);
        aviso.initStyle(javafx.stage.StageStyle.TRANSPARENT);
        ControlosView.prepararConfirmacao(vista, aviso, "Desativar conta");
        aviso.setTitle("Desativar conta");
        aviso.setHeaderText(null);
        var painel = aviso.getDialogPane();
        painel.getScene().setFill(javafx.scene.paint.Color.TRANSPARENT);
        painel.getStyleClass().add("deactivate-dialog");
        painel.setPrefWidth(464);

        var icone = new Label("!");
        icone.getStyleClass().add("warning-mark");
        var titulo = new Label("Desativar conta?");
        titulo.getStyleClass().add("section-title");
        var endereco = ControlosView.mensagem(email);
        endereco.setMinWidth(0);
        var identidade = new VBox(4, titulo, endereco);
        var topo = new HBox(12, icone, identidade);
        topo.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        var efeito = ControlosView.mensagem("Vais perder o acesso à conta e sair dos agregados. "
                + "As participações pendentes também serão encerradas.");
        var historico = ControlosView.mensagem("O histórico financeiro fica guardado. "
                + "Se reativares a conta, terás de voltar a aderir aos agregados.");
        painel.setContent(new VBox(16, topo, efeito, historico));

        var confirmar = (Button) painel.lookupButton(ButtonType.OK);
        confirmar.getStyleClass().setAll("button", "logout-button");
        confirmar.setDefaultButton(false);
        var cancelar = (Button) painel.lookupButton(ButtonType.CANCEL);
        cancelar.setDefaultButton(true);
        aviso.setOnShown(e -> cancelar.requestFocus());
        return aviso;
    }

    private TextField campo(BorderPane vista, String id) {
        return (TextField) vista.lookup("#" + id);
    }
}
