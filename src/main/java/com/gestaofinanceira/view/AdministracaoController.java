package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.ConsultaUtilizadoresService;
import com.gestaofinanceira.service.ConsultaUtilizadoresService.DadosUtilizador;
import com.gestaofinanceira.service.GestaoContasService;
import com.gestaofinanceira.service.Sessao;

import java.util.Locale;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

final class AdministracaoController {
    private final ContaController conta;

    AdministracaoController(ContaController conta) {
        this.conta = conta;
    }

    void ligar(BorderPane vista) {
        ((Label) vista.lookup("#page-subtitle")).setText("Gestão de contas");
        VBox cartao = (VBox) vista.lookup(".page-body .card");
        TextField pesquisa = new TextField();
        pesquisa.setPromptText("Pesquisar por nome ou e-mail");
        pesquisa.getStyleClass().add("soft-field");
        Label estado = ControlosView.mensagem("");
        VBox linhas = new VBox(8);
        Button atualizar = new Button("Atualizar");
        atualizar.getStyleClass().add("outline-button");
        VBox formulario = new VBox(8);
        Button criar = ControlosView.botao("Nova conta", () ->
                abrirFormulario(vista, formulario, null, atualizar));
        criar.getStyleClass().setAll("button", "action-button");
        formulario.managedProperty().bind(javafx.beans.binding.Bindings.isNotEmpty(formulario.getChildren()));
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        cartao.getChildren().setAll(cartao.getChildren().get(0), pesquisa,
                new FlowPane(10, 6, atualizar, criar), formulario, estado, linhas);
        AuthService auth = conta.autenticacao();
        Sessao sessao = conta.sessao().orElseThrow();
        ControlosView.acao(atualizar, () -> {
            formulario.getChildren().clear();
            linhas.getChildren().clear();
            ControlosView.executar(vista, atualizar, estado,
                    () -> new ConsultaUtilizadoresService(auth).listar(null), contas -> {
                for (DadosUtilizador alvo : contas) {
                    String dados = alvo.getNome() + " · " + alvo.getEmail();
                    VBox linha = new VBox(8);
                    linha.getStyleClass().add("data-row");
                    String situacao = !alvo.isAtivo() ? "Inativo" : alvo.isBloqueado() ? "Bloqueado" : "Ativo";
                    Label pessoa = new Label(dados);
                    pessoa.setWrapText(true);
                    linha.getChildren().addAll(pessoa, ControlosView.mensagem(alvo.getTipo() + " · " + situacao));
                    linha.setUserData(dados.toLowerCase(Locale.ROOT));
                    if (alvo.isAtivo() && !alvo.getId().equals(sessao.getUtilizador().getId())) {
                        FlowPane acoes = new FlowPane(10, 8);
                        FlowPane risco = new FlowPane(16, 8);
                        linha.getChildren().addAll(acoes, risco);
                        acoes.getChildren().add(ControlosView.botao("Editar", () ->
                                abrirFormulario(vista, formulario, alvo, atualizar)));
                        String destino = destinoDisponivel(alvo.getTipo());
                        if (destino != null) {
                            acoes.getChildren().add(ControlosView.confirmar(vista, estado, "Mudar para " + destino,
                                    "Alterar o perfil de " + dados + " para " + destino + "?",
                                    () -> conta.servicos().contas()
                                            .alterarTipoPersistido(sessao, alvo.getId(), tipo(destino)), atualizar::fire));
                        }
                        if (alvo.isBloqueado()) {
                            acoes.getChildren().add(ControlosView.confirmar(vista, estado, "Desbloquear",
                                    "Permitir que " + dados + " volte a iniciar sessão?",
                                    () -> conta.servicos().contas().desbloquearContaPersistida(sessao, alvo.getId()),
                                    atualizar::fire));
                        } else {
                            risco.getChildren().add(ControlosView.confirmarPerigo(vista, estado, "Bloquear",
                                    "Impedir " + dados + " de iniciar sessão até ao desbloqueio?",
                                    () -> conta.servicos().contas().bloquearContaPersistida(sessao, alvo.getId()),
                                    atualizar::fire));
                        }
                        Button desativar = new Button("Desativar");
                        desativar.getStyleClass().add("danger-button");
                        ControlosView.acao(desativar, () -> {
                            var aviso = ContaController.confirmarDesativacao(vista, alvo.getEmail(), true);
                            if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
                            ControlosView.executarConta(vista, desativar, estado,
                                    () -> conta.servicos().contas().desativarContaPersistida(sessao, alvo.getId()),
                                    resultado -> atualizar.fire());
                        });
                        risco.getChildren().add(desativar);
                    }
                    linhas.getChildren().add(linha);
                }
                filtrar(linhas, pesquisa.getText());
            });
        });
        pesquisa.textProperty().addListener((obs, anterior, texto) -> filtrar(linhas, texto));
        atualizar.fire();
    }

    private String destinoDisponivel(String atual) {
        if (TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(atual)) return TipoUtilizador.DESIGNACAO_ADMINISTRADOR;
        if (TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(atual)) return TipoUtilizador.DESIGNACAO_ADULTO;
        return null;
    }

    private TipoUtilizador tipo(String nome) {
        return new TipoUtilizadorDaoImpl().procurarPorDesignacao(nome)
                .orElseThrow(() -> new IllegalStateException("Tipo de utilizador indisponível."));
    }

    private void abrirFormulario(BorderPane vista, VBox formulario,
                                 ConsultaUtilizadoresService.DadosUtilizador alvo, Button atualizar) {
        boolean criar = alvo == null;
        TextField nome = new TextField(criar ? "" : alvo.getNome());
        TextField email = new TextField(criar ? "" : alvo.getEmail());
        TextField nif = new TextField(criar ? "" : alvo.getNif());
        CampoSenha palavraPasseInicial = new CampoSenha("admin-senha", "Palavra-passe", "Pelo menos 8 caracteres");
        PasswordField senha = palavraPasseInicial.campo();
        ComboBox<String> perfil = new ComboBox<String>();
        perfil.getItems().addAll(TipoUtilizador.DESIGNACAO_ADULTO, TipoUtilizador.DESIGNACAO_ADMINISTRADOR);
        perfil.getSelectionModel().selectFirst();
        nome.setId("admin-nome");
        email.setId("admin-email");
        nif.setId("admin-nif");
        perfil.setId("admin-perfil");
        nome.setPromptText("Nome");
        email.setPromptText("E-mail");
        ValidacaoCampos.configurarNifPessoal(nif);
        for (TextField campo : java.util.List.of(nome, email, nif)) campo.getStyleClass().add("soft-field");
        FlowPane campos = new FlowPane(10, 6, nome, email, nif);
        if (criar) campos.getChildren().addAll(palavraPasseInicial, perfil);
        Label aviso = ControlosView.mensagem("");
        Button guardar = new Button(criar ? "Criar conta" : "Guardar alterações");
        guardar.getStyleClass().add("outline-button");
        Sessao sessao = conta.sessao().orElseThrow();
        ControlosView.acao(guardar, () -> {
            String novoNome = nome.getText();
            String novoEmail = email.getText();
            String novoNif = nif.getText() == null || nif.getText().isBlank() ? null : nif.getText().strip();
            String palavraPasse = senha.getText();
            String designacao = perfil.getValue();
            senha.clear();
            ControlosView.executarConta(vista, guardar, aviso, () -> {
                GestaoContasService servico = conta.servicos().contas();
                if (criar) {
                    return servico.criarContaPersistida(sessao, novoNome, novoEmail, novoNif,
                            palavraPasse, tipo(designacao));
                }
                return servico.editarContaPersistida(sessao, alvo.getId(), novoNome, novoEmail, novoNif);
            }, resultado -> atualizar.fire());
        });
        Button cancelar = ControlosView.botao("Cancelar", () -> formulario.getChildren().clear());
        formulario.getChildren().setAll(new Label(criar ? "Nova conta" : "Editar " + alvo.getEmail()),
                campos, new FlowPane(10, 6, guardar, cancelar), aviso);
        nome.requestFocus();
    }

    private void filtrar(VBox linhas, String texto) {
        String filtro = texto.strip().toLowerCase(Locale.ROOT);
        for (Node linha : linhas.getChildren()) {
            boolean mostrar = linha.getUserData().toString().contains(filtro);
            linha.setVisible(mostrar);
            linha.setManaged(mostrar);
        }
    }
}
