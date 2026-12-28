package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.diagnostico.VerificarBaseDados;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.StageStyle;

final class ContaController {
    private AuthService autenticacao;
    private ServicosMySql servicos;
    private boolean persistencia;
    private Membro membroPersistido;
    private String emailRegistado;
    private boolean contaDesativada;

    void ativarPersistencia() {
        persistencia = true;
    }

    boolean usaPersistencia() {
        return persistencia;
    }

    Membro membroPersistido() {
        return Objects.requireNonNull(membroPersistido);
    }

    void atualizarRecorrencias(Long agregadoId) {
        servicos().fechos.tornarVisiveisNoArranque(agregadoId, LocalDate.now());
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
        return temTipo(TipoUtilizador.DESIGNACAO_ADMINISTRADOR);
    }

    boolean adulto() {
        return temTipo(TipoUtilizador.DESIGNACAO_ADULTO);
    }

    private boolean temTipo(String tipo) {
        Optional<Sessao> atual = sessao();
        if (atual.isEmpty()) return false;
        Utilizador utilizador = atual.get().getUtilizador();
        return tipo.equalsIgnoreCase(utilizador.getTipoUtilizador().getDesignacao());
    }

    String inicio() {
        if (administrador()) return "utilizadores-admin";
        if (persistencia && !temPessoal()) return "membros";
        return "dashboard";
    }

    AuthService autenticacao() {
        if (autenticacao == null) {
            autenticacao = DatabaseConnection.inTransaction(this::carregarAutenticacao);
        }
        return autenticacao;
    }

    private AuthService carregarAutenticacao() {
        TipoUtilizador adulto = new TipoUtilizadorDaoImpl().procurarPorDesignacao("Adulto").orElseThrow(
                () -> new IllegalStateException("O catálogo não contém o tipo Adulto."));
        PapelAgregado gestor = new PapelAgregadoDaoImpl().procurarPorDesignacao("Gestor").orElseThrow(
                () -> new IllegalStateException("O catálogo não contém o papel Gestor."));
        EstadoParticipacao ativa = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow(
                () -> new IllegalStateException("O catálogo não contém o estado Ativa."));
        return new AuthService(adulto, gestor, ativa);
    }

    Optional<Sessao> sessao() {
        if (autenticacao == null) return Optional.empty();
        return autenticacao.obterSessaoAtiva();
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
        Task<String> tarefa = new Task<String>() {
            @Override
            protected String call() {
                return DatabaseConnection.inTransaction(ContaController.this::confirmarLigacao);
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
            if (erro instanceof IllegalStateException && erro.getCause() == null) {
                ControlosView.erro(estado, erro.getMessage());
            } else {
                ControlosView.erro(estado, VerificarBaseDados.mensagemLigacao(erro));
            }
            repetir.setVisible(true);
        });
        ControlosView.executarEmSegundoPlano(tarefa);
    }

    private String confirmarLigacao() throws SQLException {
        try (Connection ligacao = DatabaseConnection.getConnection()) {
            String nome = ligacao.getCatalog();
            if (nome == null || nome.isBlank()) {
                throw new IllegalStateException("Seleciona uma base de dados na configuração MySQL.");
            }
            // Carrega os catálogos na mesma ligação que confirmou o destino.
            autenticacao();
            if (DatabaseConnection.demonstracaoLocal()) return "Demonstração local";
            return "Ligação disponível";
        }
    }

    // Aplicar as regras de Utilizador sem alterar o perfil da sessão durante a edição.
    private static String erroDados(String valor, BiConsumer<Utilizador, String> definir) {
        try {
            definir.accept(new Utilizador(), valor);
            return null;
        } catch (IllegalArgumentException erro) {
            return erro.getMessage();
        }
    }

    static void validarEmail(ValidacaoFormulario campos, TextField email) {
        campos.adicionar(email, () -> erroDados(email.getText(), Utilizador::setEmail));
    }

    private static String erroNovaSenha(String valor) {
        int minimo = AuthService.MIN_TAMANHO_PALAVRA_PASSE;
        int maximo = AuthService.MAX_TAMANHO_PALAVRA_PASSE_TEXTO;
        if (valor.length() > maximo) return "A palavra-passe não pode exceder " + maximo + " caracteres.";
        if (valor.isBlank() || valor.length() < minimo) return "Pelo menos " + minimo + " caracteres";
        return null;
    }

    static void validarSenhaEConfirmacao(ValidacaoFormulario campos, TextField senha, TextField confirmar) {
        campos.adicionar(senha, () -> erroNovaSenha(senha.getText()));
        campos.adicionar(confirmar, () -> {
            if (confirmar.getText().isBlank()) return "Confirma a palavra-passe.";
            return confirmar.getText().equals(senha.getText()) ? null : "As palavras-passe têm de coincidir.";
        });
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
            estado.setText(persistencia ? "Conta criada. Introduz a palavra-passe para iniciar sessão."
                    : "Conta criada até fechares a aplicação. Introduz a palavra-passe para iniciar sessão.");
            emailRegistado = null;
        }
        ValidacaoFormulario campos = new ValidacaoFormulario(estado);
        validarEmail(campos, email);
        campos.adicionar(senha, () -> senha.getText().isBlank() ? "Indica a palavra-passe." : null);
        ControlosView.acao(entrar, () -> {
            if (!campos.validar()) return;
            String endereco = email.getText();
            String palavraPasse = senha.getText();
            senha.clear();
            ControlosView.executarConta(vista, entrar, estado,
                    () -> iniciarSessao(endereco, palavraPasse),
                    sessao -> navegar.accept(inicio()));
        });
        email.setOnAction(e -> senha.requestFocus());
        senha.setOnAction(e -> entrar.fire());
    }

    private Sessao iniciarSessao(String email, String palavraPasse) {
        if (!persistencia) return autenticacao().iniciarSessao(email, palavraPasse);

        Sessao atual = autenticacao().iniciarSessaoPersistida(email, palavraPasse);
        try {
            servicos = new ServicosMySql(autenticacao);
            membroPersistido = null;
            if (adulto()) {
                membroPersistido = autenticacao.consultarParticipacaoPessoalPersistida();
            }
            if (temPessoal()) atualizarRecorrencias(membroPersistido.getAgregado().getId());
            return atual;
        } catch (RuntimeException erro) {
            // Evita manter a sessão aberta se falhar a preparação do espaço pessoal.
            terminarSessao();
            throw erro;
        }
    }

    void ligarRegisto(BorderPane vista, Consumer<String> navegar) {
        TextField nome = campo(vista, "register-name");
        TextField email = campo(vista, "register-email");
        TextField senha = campo(vista, "register-password");
        TextField confirmar = campo(vista, "register-confirm");
        Button criar = (Button) vista.lookup("#register-submit");
        Label estado = (Label) vista.lookup("#register-status");
        indicarBase(vista, estado, "A tua conta inclui um espaço pessoal.");
        ValidacaoFormulario campos = new ValidacaoFormulario(estado);
        campos.adicionar(nome, () -> erroDados(nome.getText(), Utilizador::setNome));
        validarEmail(campos, email);
        validarSenhaEConfirmacao(campos, senha, confirmar);
        ControlosView.acao(criar, () -> {
            if (!campos.validar()) return;
            String nomeConta = nome.getText();
            String endereco = email.getText();
            String palavraPasse = senha.getText();
            senha.clear();
            confirmar.clear();
            ControlosView.executarConta(vista, criar, estado,
                    () -> registarConta(nomeConta, endereco, palavraPasse),
                    resultado -> {
                        emailRegistado = resultado.getUtilizador().getEmail();
                        navegar.accept("entrar");
                    });
        });
        nome.setOnAction(e -> email.requestFocus());
        email.setOnAction(e -> senha.requestFocus());
        senha.setOnAction(e -> confirmar.requestFocus());
        confirmar.setOnAction(e -> criar.fire());
    }

    private AuthService.ResultadoRegisto registarConta(String nome, String email, String palavraPasse) {
        if (persistencia) return autenticacao().registarContaPersistida(nome, email, palavraPasse);
        return autenticacao().registarConta(nome, email, palavraPasse);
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
        mostrarPerfil(conta, nome, email, nif);
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        estado.setText(persistencia ? ""
                : "As alterações ficam em memória até fechares a aplicação.");
        ValidacaoFormulario campos = new ValidacaoFormulario(estado);
        campos.adicionar(nome, () -> erroDados(nome.getText(), Utilizador::setNome));
        validarEmail(campos, email);
        campos.adicionar(nif, () -> erroDados(nif.getText(), Utilizador::setNif));
        campos.adicionar(senha, () -> senha.getText().isBlank() ? "Indica a palavra-passe atual." : null);
        campos.adicionar(novaSenha, () -> novaSenha.getText().isEmpty() ? null : erroNovaSenha(novaSenha.getText()));
        ControlosView.acao(guardar, () -> {
            if (!campos.validar()) return;
            String nomeConta = nome.getText();
            String endereco = email.getText();
            String nifConta = nif.getText();
            String palavraPasse = senha.getText();
            String nova = novaSenha.getText().isEmpty() ? null : novaSenha.getText();
            senha.clear();
            novaSenha.clear();
            ControlosView.executarConta(vista, guardar, estado,
                    () -> guardarPerfil(conta, palavraPasse, nomeConta, endereco, nifConta, nova, navegar),
                    atualizado -> {
                        mostrarPerfil(atualizado, nome, email, nif);
                        estado.setText(persistencia ? "Perfil atualizado." : "Perfil atualizado nesta execução.");
                    });
        });
    }

    private void mostrarPerfil(Utilizador utilizador, TextField nome, TextField email, TextField nif) {
        nome.setText(utilizador.getNome());
        email.setText(utilizador.getEmail());
        nif.setText(utilizador.getNif());
    }

    private Utilizador guardarPerfil(Utilizador conta, String palavraPasse, String nome, String email,
                                      String nif, String novaSenha, Consumer<String> navegar) {
        try {
            if (persistencia) {
                return autenticacao().editarPerfilPersistido(conta, palavraPasse, nome, email, nif, novaSenha);
            }
            return autenticacao().editarPerfil(conta, palavraPasse, nome, email, nif, novaSenha);
        } finally {
            // Mesmo quando a edição falha, a sessão pode ter terminado entretanto.
            if (!autenticacao.temSessaoAtiva()) {
                Platform.runLater(() -> navegar.accept("entrar"));
            }
        }
    }

    void ligarDesativacao(BorderPane vista, Consumer<String> navegar) {
        VBox painel = (VBox) vista.lookup(".settings-risk");
        Button botao = (Button) painel.lookup(".danger-button");
        botao.setId("account-deactivate");
        Label estado = ControlosView.mensagem("");
        estado.setId("account-deactivate-status");
        painel.getChildren().add(estado);
        if (!persistencia || administrador()) {
            botao.setDisable(true);
            estado.setText(administrador() ? "Um administrador não pode desativar a própria conta."
                    : "Só podes desativar uma conta permanente.");
            return;
        }

        ControlosView.acao(botao, () -> {
            Alert aviso = confirmarDesativacao(vista, sessao().orElseThrow().getUtilizador().getEmail(), false);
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

    static Alert confirmarDesativacao(BorderPane vista, String email, boolean peloAdministrador) {
        Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
        aviso.initStyle(StageStyle.TRANSPARENT);
        ControlosView.prepararConfirmacao(vista, aviso, "Desativar conta");
        aviso.setTitle("Desativar conta");
        aviso.setHeaderText(null);
        DialogPane painel = aviso.getDialogPane();
        painel.getScene().setFill(Color.TRANSPARENT);
        painel.getStyleClass().add("deactivate-dialog");
        painel.setPrefWidth(464);

        Label icone = new Label("!");
        icone.getStyleClass().add("warning-mark");
        Label titulo = new Label("Desativar conta definitivamente?");
        titulo.setWrapText(true);
        titulo.getStyleClass().add("section-title");
        Label endereco = ControlosView.mensagem(email);
        endereco.setMinWidth(0);
        VBox identidade = new VBox(4, titulo, endereco);
        HBox topo = new HBox(12, icone, identidade);
        topo.setAlignment(Pos.CENTER_LEFT);
        Label efeito = ControlosView.mensagem(peloAdministrador
                ? "Esta pessoa vai perder o acesso à conta. Para suspender o acesso temporariamente, usa «Bloquear»."
                : "Vais perder o acesso à conta e sair dos agregados. As participações pendentes também serão encerradas.");
        Label historico = ControlosView.mensagem("O histórico financeiro fica guardado. "
                + "Não será possível voltar a entrar nem criar outra conta com este e-mail.");
        painel.setContent(new VBox(16, topo, efeito, historico));

        Button confirmar = (Button) painel.lookupButton(ButtonType.OK);
        confirmar.getStyleClass().setAll("button", "logout-button");
        confirmar.setDefaultButton(false);
        Button cancelar = (Button) painel.lookupButton(ButtonType.CANCEL);
        cancelar.setDefaultButton(true);
        aviso.setOnShown(e -> cancelar.requestFocus());
        return aviso;
    }

    private TextField campo(BorderPane vista, String id) {
        return (TextField) vista.lookup("#" + id);
    }
}
