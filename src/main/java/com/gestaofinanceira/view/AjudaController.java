package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService;
import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.service.NotificacaoService;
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

import java.util.List;

final class AjudaController {
    void ligar(BorderPane vista, ContaController conta) {
        boolean autenticado = conta.sessao().isPresent();
        boolean gerir = conta.usaPersistencia() && conta.administrador();
        var sessao = conta.sessao().orElse(null);
        var canal = conta.usaPersistencia() ? canalSuporte() : null;
        var ajuda = autenticado ? new AjudaESuporteService(conta.autenticacao(), canal)
                : AjudaESuporteService.consultaPublica(canal);
        var cartao = (VBox) vista.lookup("#faq-card");
        cartao.getChildren().removeIf(no -> no.getId() != null && no.getId().startsWith("sample-faq-"));
        var resultados = (VBox) vista.lookup("#faq-results");
        var pesquisa = (TextField) vista.lookup("#faq-search");
        var pesquisar = (Button) vista.lookup("#faq-find");
        var estado = ControlosView.mensagem("");
        var suporte = (Label) vista.lookup("#support-status");
        ligarSuporte(vista, suporte, ajuda, sessao);
        ligarSugestao(vista, (VBox) suporte.getParent(), ajuda);
        var voltar = vista.lookup("#go-entrar");
        voltar.setVisible(!autenticado);
        voltar.setManaged(!autenticado);
        var filtro = new ComboBox<CategoriaAjuda>();
        filtro.setId("faq-category");
        filtro.setPromptText("Todas as categorias");
        filtro.setAccessibleText("Filtrar perguntas por categoria");
        filtro.getStyleClass().add("soft-field");
        filtro.disableProperty().bind(pesquisar.disabledProperty());
        pesquisa.disableProperty().bind(pesquisar.disabledProperty());
        var limpar = ControlosView.botao("Limpar filtros", () -> {
            filtro.getSelectionModel().clearSelection();
            pesquisa.clear();
            pesquisar.fire();
        });
        limpar.setId("faq-clear");
        limpar.disableProperty().bind(pesquisar.disabledProperty());
        var limparPesquisa = ControlosView.botao("Limpar pesquisa", () -> {
            pesquisa.clear();
            pesquisar.fire();
            pesquisa.requestFocus();
        });
        limparPesquisa.setId("faq-clear-search");
        limparPesquisa.disableProperty().bind(pesquisar.disabledProperty().or(pesquisa.textProperty().isEmpty()));
        filtro.setMaxWidth(Double.MAX_VALUE);
        filtro.setMinWidth(0);
        javafx.scene.layout.HBox.setHgrow(filtro, javafx.scene.layout.Priority.ALWAYS);
        limpar.getStyleClass().setAll("button", "text-link");
        limparPesquisa.getStyleClass().setAll("button", "text-link");
        var linhaFiltro = new javafx.scene.layout.HBox(8, filtro, limpar);
        linhaFiltro.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        cartao.getChildren().add(1, linhaFiltro);
        cartao.getChildren().add(3, limparPesquisa);
        pesquisa.setMinWidth(0);
        var editor = new VBox(8);
        if (gerir) {
            var nova = ControlosView.botao("Nova pergunta",
                    () -> editar(vista, editor, ajuda, sessao, null, pesquisar, filtro.getItems()));
            nova.disableProperty().bind(pesquisar.disabledProperty().or(
                    javafx.beans.binding.Bindings.isEmpty(filtro.getItems())));
            cartao.getChildren().add(3, nova);
            cartao.getChildren().add(4, editor);
        }
        resultados.getChildren().add(estado);
        ControlosView.acao(pesquisar, () -> {
            String termo = pesquisa.getText();
            Long categoriaId = filtro.getValue() == null ? null : filtro.getValue().id();
            resultados.getChildren().setAll(estado);
            ControlosView.executar(vista, pesquisar, estado,
                    () -> ajuda.consultarAjuda(sessao, categoriaId, termo, gerir), consulta -> {
                        filtro.getItems().setAll(consulta.categorias());
                        filtro.setValue(consulta.categorias().stream().filter(c -> c.id().equals(categoriaId))
                                .findFirst().orElse(null));
                        if (categoriaId != null && filtro.getValue() == null) {
                            estado.setText("A categoria já não está disponível. Volta a pesquisar.");
                            return;
                        }
                        var perguntas = consulta.perguntas();
                        if (perguntas.isEmpty()) {
                            estado.setText("Sem resultados. Altera a pesquisa ou limpa os filtros.");
                            return;
                        }
                        resultados.getChildren().clear();
                        var grupos = new java.util.LinkedHashMap<String, VBox>();
                        for (var pergunta : perguntas) {
                            var grupo = grupos.computeIfAbsent(pergunta.getCategoriaNome(), nome -> {
                                var categoria = new Label(nome);
                                categoria.setWrapText(true);
                                categoria.getStyleClass().addAll("caption", "strong");
                                var bloco = new VBox(8, categoria);
                                bloco.getStyleClass().add("faq-group");
                                resultados.getChildren().add(bloco);
                                return bloco;
                            });
                            var linha = new VBox(8, ControlosView.mensagem(pergunta.getResposta()));
                            var perguntaVisivel = new javafx.scene.control.TitledPane(pergunta.getPergunta(), linha);
                            perguntaVisivel.setWrapText(true);
                            perguntaVisivel.setAnimated(false);
                            perguntaVisivel.setExpanded(perguntas.size() == 1);
                            perguntaVisivel.setMaxWidth(Double.MAX_VALUE);
                            grupo.getChildren().add(perguntaVisivel);
                            if (gerir) {
                                var botoes = new FlowPane(8, 6);
                                String texto = pergunta.isAtivo() ? "Desativar" : "Ativar";
                                var aviso = ControlosView.mensagem("");
                                botoes.getChildren().addAll(ControlosView.botao("Editar",
                                        () -> editar(vista, editor, ajuda, sessao, pergunta, pesquisar, filtro.getItems())),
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

    private AjudaESuporteService.CanalEntregaSuporte canalSuporte() {
        try {
            String destino = IntegracoesConfig.enderecoSuporte();
            if (destino == null) return null;
            var email = NotificacaoService.paraSmtp();
            return pedido -> email.enviarSuporte(destino, pedido.contactoEmail(), pedido.mensagem());
        } catch (IllegalArgumentException | IllegalStateException erro) {
            return null;
        }
    }

    private void ligarSuporte(BorderPane vista, Label estado, AjudaESuporteService ajuda, Sessao sessao) {
        var painel = (VBox) estado.getParent();
        var mensagem = (TextArea) painel.lookup(".text-area");
        var enviar = (Button) painel.lookup(".action-button");
        enviar.setId("support-send");
        if (!ajuda.isIntegracaoSuporteDisponivel()) {
            mensagem.setDisable(true);
            enviar.setDisable(true);
            estado.setText("O canal de envio de mensagens ainda não está configurado.");
            return;
        }
        var contacto = new TextField();
        if (sessao == null) {
            contacto.setId("support-email");
            contacto.setPromptText("O teu e-mail para resposta");
            contacto.getStyleClass().add("soft-field");
            painel.getChildren().add(painel.getChildren().indexOf(mensagem), contacto);
        }
        estado.setText(sessao == null ? "" : "O suporte receberá o e-mail da tua conta para responder.");
        ControlosView.acao(enviar, () -> {
            String texto = mensagem.getText();
            String email = sessao == null ? contacto.getText() : null;
            ControlosView.executar(vista, enviar, estado,
                    () -> ajuda.enviarContactoSuporte(sessao, email, "Pedido de suporte PDA", texto), pedido -> {
                        if (pedido.estadoEntrega() == AjudaESuporteService.EstadoEntregaSuporte.ENVIADO) {
                            mensagem.clear();
                            estado.setText("Mensagem enviada ao suporte.");
                        } else {
                            estado.setText("Não foi possível enviar a mensagem. Tenta novamente mais tarde.");
                        }
                    });
        });
        mensagem.disableProperty().bind(enviar.disabledProperty());
        contacto.disableProperty().bind(enviar.disabledProperty());
    }

    private void ligarSugestao(BorderPane vista, VBox painel, AjudaESuporteService ajuda) {
        var titulo = new Label("Encontra uma resposta");
        titulo.getStyleClass().add("section-title");
        titulo.setWrapText(true);
        var duvida = new TextField();
        duvida.setId("faq-question");
        duvida.setPromptText("Escreve a tua dúvida ou palavra-chave");
        duvida.getStyleClass().add("soft-field");
        var resposta = ControlosView.mensagem("");
        resposta.setId("faq-answer");
        var sugerir = new Button("Sugerir resposta");
        sugerir.setId("faq-suggest");
        sugerir.getStyleClass().add("outline-button");
        ControlosView.acao(sugerir, () -> {
            String texto = duvida.getText();
            ControlosView.executar(vista, sugerir, resposta, () -> ajuda.responderChatbot(texto), resposta::setText);
        });
        duvida.disableProperty().bind(sugerir.disabledProperty());
        duvida.setOnAction(e -> sugerir.fire());
        painel.getChildren().addAll(0, List.of(titulo, duvida, sugerir, resposta, new javafx.scene.control.Separator()));
    }

    private void editar(BorderPane vista, VBox editor, AjudaESuporteService ajuda, Sessao sessao,
                        FaqItem atual, Button pesquisar, List<CategoriaAjuda> categorias) {
        var categoria = new ComboBox<CategoriaAjuda>();
        categoria.setPromptText("Categoria");
        categoria.getItems().setAll(categorias);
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
