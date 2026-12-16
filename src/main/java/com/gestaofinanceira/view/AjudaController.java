package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.layout.FlowPane;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.FaqItem;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.CategoriaAjuda;
import com.gestaofinanceira.service.Sessao;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

final class AjudaController {
    void ligar(BorderPane vista, ContaController conta) {
        boolean autenticado = conta.sessao().isPresent();
        boolean gerir = conta.usaPersistencia() && conta.administrador();
        var sessao = gerir ? conta.sessao().orElseThrow() : null;
        var ajuda = gerir ? new AjudaESuporteService(conta.autenticacao(), null)
                : AjudaESuporteService.consultaPublica();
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
        var editor = new VBox(8);
        if (gerir) {
            cartao.getChildren().add(2, ControlosView.botao("Nova pergunta",
                    () -> editar(vista, editor, ajuda, sessao, null, pesquisar)));
            cartao.getChildren().add(3, editor);
        }
        resultados.getChildren().add(estado);
        ControlosView.acao(pesquisar, () -> {
            String termo = pesquisa.getText();
            resultados.getChildren().setAll(estado);
            ControlosView.executar(vista, pesquisar, estado,
                    () -> ajuda.consultarFaqs(sessao, null, termo, gerir), perguntas -> {
                        if (perguntas.isEmpty()) {
                            estado.setText("Nenhuma pergunta encontrada.");
                            return;
                        }
                        resultados.getChildren().clear();
                        for (var pergunta : perguntas) {
                            var titulo = new Label(pergunta.getPergunta());
                            titulo.setWrapText(true);
                            titulo.getStyleClass().addAll("small", "strong");
                            var linha = new VBox(4, titulo, ControlosView.mensagem(pergunta.getResposta()));
                            resultados.getChildren().add(linha);
                            if (gerir) {
                                var botoes = new FlowPane(8, 6);
                                String texto = pergunta.isAtivo() ? "Desativar" : "Ativar";
                                var aviso = ControlosView.mensagem("");
                                botoes.getChildren().addAll(ControlosView.botao("Editar",
                                        () -> editar(vista, editor, ajuda, sessao, pergunta, pesquisar)),
                                        ControlosView.confirmar(vista, aviso, texto, texto + " esta pergunta?",
                                                () -> ajuda.alternarAtivoFaq(sessao, pergunta.getId()), pesquisar::fire));
                                linha.getChildren().addAll(botoes, aviso);
                            }
                        }
                    });
        });
        pesquisa.setOnAction(e -> pesquisar.fire());
        pesquisar.fire();
    }

    private void editar(BorderPane vista, VBox editor, AjudaESuporteService ajuda, Sessao sessao,
                        FaqItem atual, Button pesquisar) {
        var categoria = new ComboBox<CategoriaAjuda>();
        categoria.setPromptText("Categoria");
        categoria.getItems().setAll(ajuda.listarCategorias(sessao, false));
        var pergunta = new TextField();
        pergunta.setPromptText("Pergunta");
        var resposta = new TextArea();
        resposta.setPromptText("Resposta");
        resposta.setWrapText(true);
        resposta.setPrefRowCount(3);
        if (atual != null) {
            pergunta.setText(atual.getPergunta());
            resposta.setText(atual.getResposta());
            categoria.getItems().stream().filter(c -> c.id().equals(atual.getCategoriaAjudaId()))
                    .findFirst().ifPresent(categoria::setValue);
        }
        var guardar = new Button("Guardar pergunta");
        guardar.getStyleClass().add("action-button");
        var estado = ControlosView.mensagem("");
        ControlosView.acao(guardar, () -> {
            if (categoria.getValue() == null) {
                estado.setText("Seleciona uma categoria.");
                return;
            }
            var id = categoria.getValue().id();
            var titulo = pergunta.getText();
            var corpo = resposta.getText();
            ControlosView.executarConta(vista, guardar, estado, () -> atual == null
                    ? ajuda.criarFaq(sessao, id, titulo, corpo)
                    : ajuda.editarFaq(sessao, atual.getId(), id, titulo, corpo), resultado -> {
                editor.getChildren().clear();
                pesquisar.fire();
            });
        });
        editor.getChildren().setAll(categoria, pergunta, resposta, guardar,
                ControlosView.botao("Cancelar", () -> editor.getChildren().clear()), estado);
        pergunta.requestFocus();
    }
}
