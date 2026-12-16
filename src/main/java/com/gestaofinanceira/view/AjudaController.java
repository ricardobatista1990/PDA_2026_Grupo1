package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

final class AjudaController {
    private final AjudaESuporteService ajuda = AjudaESuporteService.consultaPublica();

    void ligar(BorderPane vista, boolean autenticado) {
        var cartao = (VBox) vista.lookup("#faq-card");
        cartao.getChildren().removeIf(no -> no.getId() != null && no.getId().startsWith("sample-faq-"));
        var resultados = (VBox) vista.lookup("#faq-results");
        var pesquisa = (TextField) vista.lookup("#faq-search");
        var pesquisar = (Button) vista.lookup("#faq-find");
        var estado = ControlosView.mensagem("");
        var suporte = (Label) vista.lookup("#support-status");
        suporte.setText("O canal de envio de mensagens ainda não está configurado.");
        var voltar = vista.lookup("#go-entrar");
        voltar.setVisible(!autenticado);
        voltar.setManaged(!autenticado);
        resultados.getChildren().add(estado);
        ControlosView.acao(pesquisar, () -> {
            String termo = pesquisa.getText();
            resultados.getChildren().setAll(estado);
            ControlosView.executar(vista, pesquisar, estado,
                    () -> ajuda.consultarFaqs(null, null, termo, false), perguntas -> {
                        if (perguntas.isEmpty()) {
                            estado.setText("Nenhuma pergunta encontrada.");
                            return;
                        }
                        resultados.getChildren().clear();
                        for (var pergunta : perguntas) {
                            var titulo = new Label(pergunta.getPergunta());
                            titulo.setWrapText(true);
                            titulo.getStyleClass().addAll("small", "strong");
                            resultados.getChildren().add(new VBox(4, titulo,
                                    ControlosView.mensagem(pergunta.getResposta())));
                        }
                    });
        });
        pesquisa.setOnAction(e -> pesquisar.fire());
        pesquisar.fire();
    }
}
