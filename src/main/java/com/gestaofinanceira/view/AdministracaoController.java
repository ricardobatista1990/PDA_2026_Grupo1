package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import com.gestaofinanceira.service.ConsultaUtilizadoresService;
import com.gestaofinanceira.service.GestaoContasService;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.util.Locale;

final class AdministracaoController {
    private final ContaController conta;

    AdministracaoController(ContaController conta) {
        this.conta = conta;
    }

    void ligar(BorderPane vista) {
        ((Label) vista.lookup("#page-subtitle")).setText("Gestão de contas · MySQL");
        var cartao = (VBox) vista.lookup(".page-body .card");
        var pesquisa = new TextField();
        pesquisa.setPromptText("Pesquisar por nome ou e-mail");
        pesquisa.getStyleClass().add("soft-field");
        var estado = ControlosView.mensagem("");
        var linhas = new VBox(8);
        var atualizar = new Button("Atualizar");
        atualizar.getStyleClass().add("outline-button");
        var formulario = new VBox(8);
        var criar = ControlosView.botao("Nova conta", () ->
                abrirFormulario(vista, formulario, null, atualizar));
        cartao.getChildren().setAll(cartao.getChildren().get(0), pesquisa,
                new FlowPane(10, 6, atualizar, criar), formulario, estado, linhas);
        var auth = conta.autenticacao();
        var sessao = conta.sessao().orElseThrow();
        ControlosView.acao(atualizar, () -> {
            formulario.getChildren().clear();
            linhas.getChildren().clear();
            ControlosView.executar(vista, atualizar, estado,
                    () -> new ConsultaUtilizadoresService(auth).listar(null), contas -> {
                for (var alvo : contas) {
                    var dados = alvo.getNome() + " · " + alvo.getEmail();
                    var linha = new FlowPane(10, 6);
                    linha.getStyleClass().add("data-row");
                    linha.getChildren().addAll(new Label(dados), ControlosView.mensagem(alvo.getTipo()
                            + (alvo.isAtivo() ? " · Ativo" : " · Inativo") + (alvo.isBloqueado() ? " · Bloqueado" : "")));
                    linha.setUserData(dados.toLowerCase(Locale.ROOT));
                    if (!alvo.getId().equals(sessao.getUtilizador().getId())) {
                        String acao = alvo.isAtivo() ? "Desativar" : "Reativar";
                        linha.getChildren().add(ControlosView.confirmar(vista, estado, acao, acao + " " + dados + "?", () -> {
                            var servico = GestaoContasService.paraMySql(auth);
                            if (alvo.isAtivo()) servico.desativarContaPersistida(sessao, alvo.getId());
                            else servico.reativarContaPersistida(sessao, alvo.getId());
                        }, atualizar::fire));
                        if (alvo.isAtivo()) {
                            linha.getChildren().add(ControlosView.botao("Editar", () ->
                                    abrirFormulario(vista, formulario, alvo, atualizar)));
                            String destino = destinoDisponivel(alvo.getTipo());
                            if (destino != null) {
                                linha.getChildren().add(ControlosView.confirmar(vista, estado, "Mudar para " + destino,
                                        "Alterar o perfil de " + dados + " para " + destino + "?",
                                        () -> GestaoContasService.paraMySql(auth)
                                                .alterarTipoPersistido(sessao, alvo.getId(), tipo(destino)), atualizar::fire));
                            }
                            String bloqueio = alvo.isBloqueado() ? "Desbloquear" : "Bloquear";
                            linha.getChildren().add(ControlosView.confirmar(vista, estado, bloqueio,
                                    bloqueio + " " + dados + "?", () -> {
                                var servico = GestaoContasService.paraMySql(auth);
                                if (alvo.isBloqueado()) servico.desbloquearContaPersistida(sessao, alvo.getId());
                                else servico.bloquearContaPersistida(sessao, alvo.getId());
                            }, atualizar::fire));
                        }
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
        var nome = new TextField(criar ? "" : alvo.getNome());
        var email = new TextField(criar ? "" : alvo.getEmail());
        var nif = new TextField(criar ? "" : alvo.getNif());
        var senha = new PasswordField();
        var perfil = new ComboBox<String>();
        perfil.getItems().addAll(TipoUtilizador.DESIGNACAO_ADULTO, TipoUtilizador.DESIGNACAO_ADMINISTRADOR);
        perfil.getSelectionModel().selectFirst();
        nome.setId("admin-nome");
        email.setId("admin-email");
        nif.setId("admin-nif");
        senha.setId("admin-senha");
        perfil.setId("admin-perfil");
        nome.setPromptText("Nome");
        email.setPromptText("E-mail");
        nif.setPromptText("NIF (opcional)");
        senha.setPromptText("Palavra-passe");
        for (var campo : java.util.List.of(nome, email, nif, senha)) campo.getStyleClass().add("soft-field");
        var campos = new FlowPane(10, 6, nome, email, nif);
        if (criar) campos.getChildren().addAll(senha, perfil);
        var aviso = ControlosView.mensagem("");
        var guardar = new Button(criar ? "Criar conta" : "Guardar alterações");
        guardar.getStyleClass().add("outline-button");
        var sessao = conta.sessao().orElseThrow();
        ControlosView.acao(guardar, () -> {
            String novoNome = nome.getText();
            String novoEmail = email.getText();
            String novoNif = nif.getText() == null || nif.getText().isBlank() ? null : nif.getText().strip();
            String palavraPasse = senha.getText();
            String designacao = perfil.getValue();
            senha.clear();
            ControlosView.executarConta(vista, guardar, aviso, () -> {
                var servico = GestaoContasService.paraMySql(conta.autenticacao());
                if (criar) {
                    return servico.criarContaPersistida(sessao, novoNome, novoEmail, novoNif,
                            palavraPasse, tipo(designacao));
                }
                return servico.editarContaPersistida(sessao, alvo.getId(), novoNome, novoEmail, novoNif);
            }, resultado -> atualizar.fire());
        });
        var cancelar = ControlosView.botao("Cancelar", () -> formulario.getChildren().clear());
        formulario.getChildren().setAll(new Label(criar ? "Nova conta" : "Editar " + alvo.getEmail()),
                campos, new FlowPane(10, 6, guardar, cancelar), aviso);
        nome.requestFocus();
    }

    private void filtrar(VBox linhas, String texto) {
        String filtro = texto.strip().toLowerCase(Locale.ROOT);
        for (var linha : linhas.getChildren()) {
            boolean mostrar = linha.getUserData().toString().contains(filtro);
            linha.setVisible(mostrar);
            linha.setManaged(mostrar);
        }
    }
}
