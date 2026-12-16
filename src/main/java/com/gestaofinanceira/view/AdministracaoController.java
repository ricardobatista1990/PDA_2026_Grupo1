package com.gestaofinanceira.view;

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
        cartao.getChildren().setAll(cartao.getChildren().get(0), pesquisa, atualizar, estado, linhas);
        var auth = conta.autenticacao();
        var sessao = conta.sessao().orElseThrow();
        ControlosView.acao(atualizar, () -> {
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

    private void filtrar(VBox linhas, String texto) {
        String filtro = texto.strip().toLowerCase(Locale.ROOT);
        for (var linha : linhas.getChildren()) {
            boolean mostrar = linha.getUserData().toString().contains(filtro);
            linha.setVisible(mostrar);
            linha.setManaged(mostrar);
        }
    }
}
