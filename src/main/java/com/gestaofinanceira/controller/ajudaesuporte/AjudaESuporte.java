package com.gestaofinanceira.controller.ajudaesuporte;

import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.CategoriaAjuda;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.FaqItem;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.PedidoSuporte;
import com.gestaofinanceira.model.utilizador.Utilizador;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.Objects;

/**
 * Controller JavaFX para Ajuda e Suporte (D26 / PK9 · UC68-70).
 *
 * Sem JDBC/SQL nesta fase: delega consulta de FAQs, gestao de FAQs (admin),
 * atendimento por chatbot e contacto de suporte (incluindo antes do login)
 * para AjudaESuporteService. Caso a equipa decida repartir UC68-70 entre
 * cartoes/tarefas, este servico permite desativar/ocultar os blocos de chatbot
 * ou contacto no FXML sem alterar a base.
 *
 * Ponto de integracao previsto: associar ao FXML de Ajuda e Suporte
 * (fx:controller="com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporte")
 * e abrir a partir do ecra de login (ajuda antes do login) ou do menu principal
 * da aplicacao, injetando o servico via setServico(AjudaESuporteService) e,
 * quando autenticado, o utilizador via setUtilizadorAtual(Utilizador).
 */
public class AjudaESuporte {

    @FXML
    private ComboBox<CategoriaAjuda> cbCategoria;

    @FXML
    private TextField txtPesquisa;

    @FXML
    private TextField txtPergunta;

    @FXML
    private TextArea txtResposta;

    @FXML
    private TextField txtMensagemChatbot;

    @FXML
    private TextArea txtRespostaChatbot;

    @FXML
    private TextField txtContactoEmail;

    @FXML
    private TextField txtAssuntoSuporte;

    @FXML
    private TextArea txtMensagemSuporte;

    @FXML
    private CheckBox chkMostrarInativas;

    @FXML
    private Label lblMensagem;

    @FXML
    private TableView<FaqItem> tabelaFaqs;

    @FXML
    private TableColumn<FaqItem, Long> colId;

    @FXML
    private TableColumn<FaqItem, String> colCategoria;

    @FXML
    private TableColumn<FaqItem, String> colPergunta;

    @FXML
    private TableColumn<FaqItem, Boolean> colAtivo;

    private final ObservableList<FaqItem> dadosFaqs = FXCollections.observableArrayList();

    private AjudaESuporteService servico;
    private Utilizador utilizadorAtual;
    private FaqItem faqSelecionada;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        if (tabelaFaqs != null) {
            tabelaFaqs.setItems(dadosFaqs);
        }
        sincronizarEstadoSePronto();
    }

    public void setServico(AjudaESuporteService servico) {
        this.servico = Objects.requireNonNull(servico, "O servico de ajuda e suporte e obrigatorio.");
        sincronizarEstadoSePronto();
    }

    /**
     * Pode ser null quando o ecra e aberto antes do login.
     */
    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
    }

    private void sincronizarEstadoSePronto() {
        if (servico == null) {
            return;
        }
        if (cbCategoria != null) {
            cbCategoria.setItems(FXCollections.observableArrayList(servico.listarCategorias(false)));
        }
        carregarFaqs();
    }

    private void configurarColunas() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        }
        if (colCategoria != null) {
            colCategoria.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getCategoriaNome()));
        }
        if (colPergunta != null) {
            colPergunta.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getPergunta()));
        }
        if (colAtivo != null) {
            colAtivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().isAtivo()));
        }
    }

    private void configurarComboBox() {
        if (cbCategoria == null) {
            return;
        }
        cbCategoria.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(CategoriaAjuda item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.nome());
            }
        });
        cbCategoria.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(CategoriaAjuda item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.nome());
            }
        });
    }

    private void configurarSelecaoTabela() {
        if (tabelaFaqs == null) {
            return;
        }
        tabelaFaqs.getSelectionModel().selectedItemProperty().addListener((obs, antiga, nova) -> {
            faqSelecionada = nova;
            if (nova != null) {
                if (txtPergunta != null) {
                    txtPergunta.setText(nova.getPergunta());
                }
                if (txtResposta != null) {
                    txtResposta.setText(nova.getResposta());
                }
                if (cbCategoria != null) {
                    for (CategoriaAjuda op : cbCategoria.getItems()) {
                        if (op.id() != null && op.id().equals(nova.getCategoriaAjudaId())) {
                            cbCategoria.setValue(op);
                            break;
                        }
                    }
                }
            }
        });
    }

    @FXML
    public void onPesquisar() {
        carregarFaqs();
    }

    @FXML
    public void onLimparPesquisa() {
        if (txtPesquisa != null) {
            txtPesquisa.clear();
        }
        if (cbCategoria != null) {
            cbCategoria.getSelectionModel().clearSelection();
        }
        limparFormulario();
        carregarFaqs();
    }

    @FXML
    public void onEnviarChatbot() {
        try {
            exigirServico();
            String pergunta = txtMensagemChatbot != null ? txtMensagemChatbot.getText() : null;
            String resposta = servico.responderChatbot(pergunta);
            if (txtRespostaChatbot != null) {
                txtRespostaChatbot.setText(resposta);
            }
        } catch (IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onEnviarContactoSuporte() {
        try {
            exigirServico();
            String email = txtContactoEmail != null ? txtContactoEmail.getText() : null;
            String assunto = txtAssuntoSuporte != null ? txtAssuntoSuporte.getText() : null;
            String mensagem = txtMensagemSuporte != null ? txtMensagemSuporte.getText() : null;

            PedidoSuporte pedido = servico.enviarContactoSuporte(utilizadorAtual, email, assunto, mensagem);

            if (txtAssuntoSuporte != null) {
                txtAssuntoSuporte.clear();
            }
            if (txtMensagemSuporte != null) {
                txtMensagemSuporte.clear();
            }
            mostrarInfo("Pedido de suporte registado com o protocolo #" + pedido.protocolo() + ".");
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onCriarFaq() {
        try {
            exigirServico();
            CategoriaAjuda categoria = cbCategoria != null ? cbCategoria.getValue() : null;
            Long categoriaId = categoria != null ? categoria.id() : null;
            String pergunta = txtPergunta != null ? txtPergunta.getText() : null;
            String resposta = txtResposta != null ? txtResposta.getText() : null;

            servico.criarFaq(utilizadorAtual, categoriaId, pergunta, resposta);

            limparFormulario();
            carregarFaqs();
            mostrarInfo("Pergunta frequente criada com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onEditarFaq() {
        try {
            exigirServico();
            if (faqSelecionada == null) {
                throw new IllegalArgumentException("Seleciona uma pergunta na tabela para editar.");
            }
            CategoriaAjuda categoria = cbCategoria != null ? cbCategoria.getValue() : null;
            Long categoriaId = categoria != null ? categoria.id() : null;
            String pergunta = txtPergunta != null ? txtPergunta.getText() : null;
            String resposta = txtResposta != null ? txtResposta.getText() : null;

            servico.editarFaq(utilizadorAtual, faqSelecionada, categoriaId, pergunta, resposta);

            carregarFaqs();
            mostrarInfo("Pergunta frequente atualizada com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        try {
            exigirServico();
            if (faqSelecionada == null) {
                throw new IllegalArgumentException("Seleciona uma pergunta na tabela.");
            }
            boolean estavaAtiva = faqSelecionada.isAtivo();
            servico.alternarAtivoFaq(utilizadorAtual, faqSelecionada);

            carregarFaqs();
            mostrarInfo(estavaAtiva ? "Pergunta frequente desativada." : "Pergunta frequente ativada.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private void carregarFaqs() {
        if (servico == null) {
            return;
        }
        boolean mostrarInativas = chkMostrarInativas != null && chkMostrarInativas.isSelected();
        CategoriaAjuda categoriaFiltro = cbCategoria != null ? cbCategoria.getValue() : null;
        Long categoriaId = categoriaFiltro != null ? categoriaFiltro.id() : null;
        String termo = txtPesquisa != null ? txtPesquisa.getText() : null;

        dadosFaqs.setAll(servico.consultarFaqs(categoriaId, termo, mostrarInativas));
    }

    private void exigirServico() {
        if (servico == null) {
            throw new IllegalStateException("O ecra ainda nao foi ligado ao servico de ajuda e suporte.");
        }
    }

    private void limparFormulario() {
        if (txtPergunta != null) {
            txtPergunta.clear();
        }
        if (txtResposta != null) {
            txtResposta.clear();
        }
        if (tabelaFaqs != null) {
            tabelaFaqs.getSelectionModel().clearSelection();
        }
        faqSelecionada = null;
    }

    private void mostrarInfo(String mensagem) {
        if (lblMensagem != null) {
            lblMensagem.setText(mensagem);
        }
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Informacao");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }

    private void mostrarErro(String mensagem) {
        if (lblMensagem != null) {
            lblMensagem.setText(mensagem);
        }
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erro");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }
}