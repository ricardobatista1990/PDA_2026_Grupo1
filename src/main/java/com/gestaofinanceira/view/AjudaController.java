package com.gestaofinanceira.view;

import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.CanalEntregaSuporte;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.CategoriaAjuda;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.ConsultaAjuda;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.FaqItem;
import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.service.Sessao;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class AjudaController {
    void ligar(BorderPane vista, ContaController conta) {
        boolean autenticado = conta.sessao().isPresent();
        boolean gerir = conta.usaPersistencia() && conta.administrador();
        Sessao sessao = conta.sessao().orElse(null);
        CanalEntregaSuporte canal = conta.usaPersistencia() ? canalSuporte() : null;
        AjudaESuporteService ajuda = autenticado ? new AjudaESuporteService(conta.autenticacao(), canal)
                : AjudaESuporteService.consultaPublica(canal);
        VBox cartao = (VBox) vista.lookup("#faq-card");
        cartao.getChildren().removeIf(no -> no.getId() != null && no.getId().startsWith("sample-faq-"));
        VBox resultados = (VBox) vista.lookup("#faq-results");
        TextField pesquisa = (TextField) vista.lookup("#faq-search");
        Button pesquisar = (Button) vista.lookup("#faq-find");
        Label estado = ControlosView.mensagem("");
        Label suporte = (Label) vista.lookup("#support-status");
        ligarSuporte(vista, suporte, ajuda, sessao);
        ligarSugestao(vista, (VBox) suporte.getParent(), ajuda);
        Node voltar = vista.lookup("#go-entrar");
        voltar.setVisible(!autenticado);
        voltar.setManaged(!autenticado);
        ComboBox<CategoriaAjuda> filtro = prepararFiltro(cartao, pesquisa, pesquisar);
        VBox editor = new VBox(8);
        if (gerir) {
            Button nova = ControlosView.botao("Nova pergunta",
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
                        if (!temResultados(consulta, categoriaId, filtro, estado)) return;
                        resultados.getChildren().clear();
                        Map<String, VBox> grupos = new HashMap<>();
                        boolean abrirResposta = consulta.perguntas().size() == 1;
                        for (FaqItem pergunta : consulta.perguntas()) {
                            VBox grupo = grupoDaPergunta(pergunta.getCategoriaNome(), grupos, resultados);
                            VBox resposta = mostrarPergunta(grupo, pergunta, abrirResposta);
                            if (gerir) {
                                Button botaoEditar = ControlosView.botao("Editar",
                                        () -> editar(vista, editor, ajuda, sessao, pergunta, pesquisar, filtro.getItems()));
                                ligarGestao(vista, resposta, botaoEditar, pergunta, ajuda, sessao, pesquisar);
                            }
                        }
                    });
        });
        pesquisa.setOnAction(e -> pesquisar.fire());
        pesquisar.fire();
    }

    private ComboBox<CategoriaAjuda> prepararFiltro(VBox cartao, TextField pesquisa, Button pesquisar) {
        ComboBox<CategoriaAjuda> filtro = new ComboBox<CategoriaAjuda>();
        filtro.setId("faq-category");
        filtro.setPromptText("Todas as categorias");
        filtro.setAccessibleText("Filtrar perguntas por categoria");
        filtro.getStyleClass().add("soft-field");
        filtro.disableProperty().bind(pesquisar.disabledProperty());
        pesquisa.disableProperty().bind(pesquisar.disabledProperty());
        Button limpar = ControlosView.botao("Limpar tudo", () -> {
            filtro.getSelectionModel().clearSelection();
            pesquisa.clear();
            pesquisar.fire();
        });
        limpar.setId("faq-clear");
        limpar.disableProperty().bind(pesquisar.disabledProperty());
        Button limparPesquisa = ControlosView.botao("Limpar pesquisa", () -> {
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
        HBox linhaFiltro = new javafx.scene.layout.HBox(8, filtro, limpar);
        linhaFiltro.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        cartao.getChildren().add(1, linhaFiltro);
        cartao.getChildren().add(3, limparPesquisa);
        pesquisa.setMinWidth(0);
        return filtro;
    }

    private boolean temResultados(ConsultaAjuda consulta, Long categoriaId,
                                  ComboBox<CategoriaAjuda> filtro, Label estado) {
        filtro.getItems().setAll(consulta.categorias());
        filtro.setValue(null);
        for (CategoriaAjuda categoria : consulta.categorias()) {
            if (categoria.id().equals(categoriaId)) {
                filtro.setValue(categoria);
                break;
            }
        }
        if (categoriaId != null && filtro.getValue() == null) {
            estado.setText("A categoria já não está disponível. Volta a pesquisar.");
            return false;
        }
        if (consulta.perguntas().isEmpty()) {
            estado.setText("Sem resultados. Altera a pesquisa ou escolhe «Limpar tudo».");
            return false;
        }
        return true;
    }

    private VBox grupoDaPergunta(String nome, Map<String, VBox> grupos, VBox resultados) {
        VBox grupo = grupos.get(nome);
        if (grupo == null) {
            Label categoria = new Label(nome);
            categoria.setWrapText(true);
            categoria.getStyleClass().addAll("caption", "strong");
            grupo = new VBox(8, categoria);
            grupo.getStyleClass().add("faq-group");
            grupos.put(nome, grupo);
            resultados.getChildren().add(grupo);
        }
        return grupo;
    }

    private VBox mostrarPergunta(VBox grupo, FaqItem pergunta, boolean abrirResposta) {
        VBox resposta = new VBox(8, ControlosView.mensagem(pergunta.getResposta()));
        TitledPane painel = new TitledPane(pergunta.getPergunta(), resposta);
        painel.setWrapText(true);
        painel.setAnimated(false);
        painel.setExpanded(abrirResposta);
        painel.setMaxWidth(Double.MAX_VALUE);
        grupo.getChildren().add(painel);
        return resposta;
    }

    private void ligarGestao(BorderPane vista, VBox resposta, Button botaoEditar, FaqItem pergunta,
                             AjudaESuporteService ajuda, Sessao sessao, Button pesquisar) {
        Label aviso = ControlosView.mensagem("");
        Runnable alternar = () -> ajuda.alternarAtivoFaq(sessao, pergunta.getId());
        Button alterarEstado = pergunta.isAtivo()
                ? ControlosView.confirmarPerigo(vista, aviso, "Desativar",
                        "Ocultar esta pergunta aos utilizadores? Podes voltar a ativá-la depois.", alternar, pesquisar::fire)
                : ControlosView.confirmar(vista, aviso, "Ativar",
                        "Voltar a mostrar esta pergunta aos utilizadores?", alternar, pesquisar::fire);
        FlowPane botoes = new FlowPane(20, 8, botaoEditar, alterarEstado);
        resposta.getChildren().addAll(botoes, aviso);
    }

    private AjudaESuporteService.CanalEntregaSuporte canalSuporte() {
        try {
            String destino = IntegracoesConfig.enderecoSuporte();
            if (destino == null) return null;
            NotificacaoService email = NotificacaoService.paraSmtp();
            return pedido -> email.enviarSuporte(destino, pedido.contactoEmail(), pedido.mensagem());
        } catch (IllegalArgumentException | IllegalStateException erro) {
            return null;
        }
    }

    private void ligarSuporte(BorderPane vista, Label estado, AjudaESuporteService ajuda, Sessao sessao) {
        VBox painel = (VBox) estado.getParent();
        TextArea mensagem = (TextArea) painel.lookup(".text-area");
        Button enviar = (Button) painel.lookup(".action-button");
        enviar.setId("support-send");
        if (!ajuda.isIntegracaoSuporteDisponivel()) {
            mensagem.setDisable(true);
            enviar.setDisable(true);
            estado.setText("O envio de mensagens ao suporte ainda não está configurado.");
            return;
        }
        TextField contacto = new TextField();
        if (sessao == null) {
            contacto.setId("support-email");
            contacto.setPromptText("O teu e-mail para resposta");
            contacto.getStyleClass().add("soft-field");
            painel.getChildren().add(painel.getChildren().indexOf(mensagem), contacto);
        }
        estado.setText(sessao == null ? "" : "O suporte vai responder para o e-mail da tua conta.");
        ControlosView.acao(enviar, () -> {
            String texto = mensagem.getText();
            String email = sessao == null ? contacto.getText() : null;
            ControlosView.executar(vista, enviar, estado,
                    () -> ajuda.enviarContactoSuporte(sessao, email, NotificacaoService.ASSUNTO_SUPORTE, texto), pedido -> {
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
        Label titulo = new Label("Encontra uma resposta");
        titulo.getStyleClass().add("section-title");
        titulo.setWrapText(true);
        TextField duvida = new TextField();
        duvida.setId("faq-question");
        duvida.setPromptText("Escreve a tua dúvida ou palavra-chave");
        duvida.getStyleClass().add("soft-field");
        Label resposta = ControlosView.mensagem("");
        resposta.setId("faq-answer");
        Button sugerir = new Button("Sugerir resposta");
        sugerir.setId("faq-suggest");
        sugerir.getStyleClass().add("outline-button");
        ControlosView.detalhe(sugerir, "Procura uma resposta nas perguntas frequentes. Para contactar o suporte, usa o formulário abaixo.");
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
        ComboBox<CategoriaAjuda> categoria = new ComboBox<CategoriaAjuda>();
        categoria.setPromptText("Categoria");
        categoria.getItems().setAll(categorias);
        TextField pergunta = new TextField();
        pergunta.setPromptText("Pergunta");
        TextArea resposta = new TextArea();
        resposta.setPromptText("Resposta");
        resposta.setWrapText(true);
        resposta.setPrefRowCount(3);
        if (atual != null) {
            pergunta.setText(atual.getPergunta());
            resposta.setText(atual.getResposta());
            categoria.getItems().stream().filter(opcao -> opcao.id().equals(atual.getCategoriaAjudaId()))
                    .findFirst().ifPresent(categoria::setValue);
        }
        Button guardar = new Button("Guardar pergunta");
        guardar.getStyleClass().add("action-button");
        Label estado = ControlosView.mensagem("");
        ControlosView.acao(guardar, () -> {
            if (categoria.getValue() == null) {
                estado.setText("Seleciona uma categoria.");
                return;
            }
            Long id = categoria.getValue().id();
            String titulo = pergunta.getText();
            String corpo = resposta.getText();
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
