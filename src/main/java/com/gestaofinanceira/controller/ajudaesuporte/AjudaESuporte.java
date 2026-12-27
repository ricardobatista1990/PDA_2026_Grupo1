package com.gestaofinanceira.controller.ajudaesuporte;

import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.CategoriaAjuda;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.FaqItem;
import com.gestaofinanceira.controller.ajudaesuporte.AjudaESuporteService.PedidoSuporte;
import com.gestaofinanceira.service.Sessao;

import java.util.Objects;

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

/**
 * Controller JavaFX para Ajuda e Suporte (D26 / PK9 · UC68-70).
 *
 * <p>Ao abrir o ecra, injetar o servico partilhado via setServico(AjudaESuporteService), criado uma vez
 * no arranque com new AjudaESuporteService(authService, canal, categorias) usando o mesmo authService do
 * ecra de login, e a sessao via setSessao(Sessao): a que AuthService.iniciarSessao devolveu (PK1, PR #44),
 * ou null antes do login. Ao trocar ou perder a sessao, o ecra apaga a tabela, a selecao e o formulario
 * antes de carregar os dados da sessao nova.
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
    private Sessao sessaoAtual;
    private FaqItem faqSelecionada;

    /**
     * Construtor por omissao exigido pelo FXMLLoader.
     */
    public AjudaESuporte() {
    }

    /**
     * Construtor sobrecarregado para injeccao direta do servico.
     */
    public AjudaESuporte(AjudaESuporteService servico) {
        setServico(servico);
    }

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        configurarCheckBoxInativas();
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
     * Sessao obtida no login: a que {@code AuthService.iniciarSessao} devolveu (PK1, PR #44), ou
     * {@code null} antes do login. O controller nunca constroi identidades; o servico confirma em cada
     * operacao que e a sessao ativa do login.
     *
     * <p>Com outra sessao ou com {@code null} (logout), os dados mostrados para a sessao anterior
     * (FAQs, incluindo inativas, selecao e formulario) sao apagados antes de carregar os novos.
     */
    public void setSessao(Sessao sessao) {
        boolean mudou = sessao != this.sessaoAtual;
        if (mudou) {
            limparFormulario();
            dadosFaqs.clear();
        }
        this.sessaoAtual = sessao; // antes de mexer na checkbox: o listener dela ja usa a sessao nova
        if (mudou && chkMostrarInativas != null) {
            chkMostrarInativas.setSelected(false);
        }
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico == null) {
            return;
        }
        boolean podeVerInativas = servico.isAdministradorAtivo(sessaoAtual);
        if (chkMostrarInativas != null) {
            if (!podeVerInativas) {
                chkMostrarInativas.setSelected(false);
            }
            chkMostrarInativas.setDisable(!podeVerInativas);
        }
        if (cbCategoria != null) {
            CategoriaAjuda selecionadaAnterior = cbCategoria.getValue();
            cbCategoria.setItems(FXCollections.observableArrayList(servico.listarCategorias(sessaoAtual, podeVerInativas)));
            if (selecionadaAnterior != null) {
                selecionarCategoriaPorId(selecionadaAnterior.id());
            }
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
                selecionarCategoriaPorId(nova.getCategoriaAjudaId());
            }
        });
    }

    private void configurarCheckBoxInativas() {
        if (chkMostrarInativas == null) {
            return;
        }
        chkMostrarInativas.selectedProperty().addListener((obs, antigo, novo) -> {
            if (servico != null && !servico.isAdministradorAtivo(sessaoAtual) && Boolean.TRUE.equals(novo)) {
                chkMostrarInativas.setSelected(false);
                return;
            }
            carregarFaqs();
        });
    }

    @FXML
    public void onPesquisar() {
        carregarFaqs();
    }

    @FXML
    public void onAlternarMostrarInativas() {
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

            PedidoSuporte pedido = servico.enviarContactoSuporte(sessaoAtual, email, assunto, mensagem);

            switch (pedido.estadoEntrega()) {
                case ENVIADO -> {
                    if (txtAssuntoSuporte != null) {
                        txtAssuntoSuporte.clear();
                    }
                    if (txtMensagemSuporte != null) {
                        txtMensagemSuporte.clear();
                    }
                    mostrarInfo(pedido.detalheEstado());
                }
                case NAO_ENVIADO_INTEGRACAO_INDISPONIVEL -> mostrarAviso(pedido.detalheEstado());
                case FALHA_ENVIO -> mostrarErro(pedido.detalheEstado());
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onCriarFaq() {
        try {
            exigirServico();
            Long categoriaId = obterCategoriaIdSelecionada();
            String pergunta = txtPergunta != null ? txtPergunta.getText() : null;
            String resposta = txtResposta != null ? txtResposta.getText() : null;

            servico.criarFaq(sessaoAtual, categoriaId, pergunta, resposta);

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
            FaqItem selecionada = obterFaqSelecionadaObrigatoria("Seleciona uma pergunta na tabela para editar.");
            Long faqId = selecionada.getId();
            Long categoriaId = obterCategoriaIdSelecionada();
            String pergunta = txtPergunta != null ? txtPergunta.getText() : null;
            String resposta = txtResposta != null ? txtResposta.getText() : null;

            servico.editarFaq(sessaoAtual, selecionada, categoriaId, pergunta, resposta);

            carregarFaqs();
            atualizarSelecaoAposOperacao(faqId);
            mostrarInfo("Pergunta frequente atualizada com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        try {
            exigirServico();
            FaqItem selecionada = obterFaqSelecionadaObrigatoria("Seleciona uma pergunta na tabela.");
            Long faqId = selecionada.getId();
            boolean estavaAtiva = selecionada.isAtivo();
            servico.alternarAtivoFaq(sessaoAtual, selecionada);

            carregarFaqs();
            atualizarSelecaoAposOperacao(faqId);
            mostrarInfo(estavaAtiva ? "Pergunta frequente desativada." : "Pergunta frequente ativada.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private void carregarFaqs() {
        if (servico == null) {
            return;
        }
        boolean podeVerInativas = servico.isAdministradorAtivo(sessaoAtual);
        boolean mostrarInativas = podeVerInativas && chkMostrarInativas != null && chkMostrarInativas.isSelected();
        Long categoriaId = obterCategoriaIdSelecionada();
        String termo = txtPesquisa != null ? txtPesquisa.getText() : null;

        dadosFaqs.setAll(servico.consultarFaqs(sessaoAtual, categoriaId, termo, mostrarInativas));
    }

    private Long obterCategoriaIdSelecionada() {
        CategoriaAjuda categoria = cbCategoria != null ? cbCategoria.getValue() : null;
        return categoria != null ? categoria.id() : null;
    }

    private FaqItem obterFaqSelecionadaObrigatoria(String mensagemErro) {
        if (faqSelecionada == null) {
            throw new IllegalArgumentException(mensagemErro);
        }
        return faqSelecionada;
    }

    private void atualizarSelecaoAposOperacao(Long faqId) {
        if (faqId == null) {
            limparFormulario();
            return;
        }
        for (FaqItem item : dadosFaqs) {
            if (faqId.equals(item.getId())) {
                faqSelecionada = item;
                if (tabelaFaqs != null) {
                    tabelaFaqs.getSelectionModel().select(item);
                }
                return;
            }
        }
        limparFormulario();
    }

    private void selecionarCategoriaPorId(Long categoriaId) {
        if (cbCategoria == null) {
            return;
        }
        if (categoriaId == null) {
            cbCategoria.getSelectionModel().clearSelection();
            return;
        }
        for (CategoriaAjuda categoria : cbCategoria.getItems()) {
            if (categoriaId.equals(categoria.id())) {
                cbCategoria.setValue(categoria);
                return;
            }
        }
        cbCategoria.getSelectionModel().clearSelection();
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
        mostrarAlerta(Alert.AlertType.INFORMATION, "Informacao", mensagem);
    }

    private void mostrarAviso(String mensagem) {
        mostrarAlerta(Alert.AlertType.WARNING, "Envio pendente", mensagem);
    }

    private void mostrarErro(String mensagem) {
        mostrarAlerta(Alert.AlertType.ERROR, "Erro", mensagem);
    }

    private void mostrarAlerta(Alert.AlertType tipo, String titulo, String mensagem) {
        if (lblMensagem != null) {
            lblMensagem.setText(mensagem);
        }
        Alert alert = new Alert(tipo);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }
}