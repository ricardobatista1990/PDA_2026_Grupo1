package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.service.Sessao;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Controller JavaFX para Gerir Objetivos de Poupanca (D22 / PK5).
 *
 * <p>Ao abrir o ecra, injetar:
 * <ul>
 *   <li>a sessao do login via setSessao(Sessao): a que AuthService.iniciarSessao devolveu (PK1, PR #44);</li>
 *   <li>o servico partilhado via setServico(ObjetivosPoupancaService), criado uma vez no arranque com
 *       new ObjetivosPoupancaService(authService, participacoes, orcamentos, objetivos), em que
 *       participacoes e a mesma ParticipacoesEmMemoria usada pela gestao de membros.</li>
 * </ul>
 * O controller nunca constroi identidades nem decide permissoes: o servico valida a sessao e
 * confirma o papel atual em cada operacao.
 */
public class GerirObjetivosPoupanca {

    @FXML
    private ComboBox<OrcamentoAnual> cbOrcamento;

    @FXML
    private TextField txtDescricao;

    @FXML
    private TextField txtValorAlvo;

    @FXML
    private DatePicker dpPrazo;

    @FXML
    private CheckBox chkMostrarInativos;

    @FXML
    private Label lblMensagem;

    @FXML
    private TableView<ObjetivoPoupanca> tabelaObjetivos;

    @FXML
    private TableColumn<ObjetivoPoupanca, Long> colId;

    @FXML
    private TableColumn<ObjetivoPoupanca, String> colOrcamento;

    @FXML
    private TableColumn<ObjetivoPoupanca, String> colDescricao;

    @FXML
    private TableColumn<ObjetivoPoupanca, BigDecimal> colValorAlvo;

    @FXML
    private TableColumn<ObjetivoPoupanca, LocalDate> colPrazo;

    @FXML
    private TableColumn<ObjetivoPoupanca, Boolean> colAtivo;

    private final ObservableList<ObjetivoPoupanca> dadosObjetivos = FXCollections.observableArrayList();

    private ObjetivosPoupancaService servico;
    private Sessao sessao;
    private ObjetivoPoupanca objetivoSelecionado;

    public GerirObjetivosPoupanca() {
    }

    public GerirObjetivosPoupanca(ObjetivosPoupancaService servico) {
        setServico(servico);
    }

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        configurarCheckBoxInativos();
        if (tabelaObjetivos != null) {
            tabelaObjetivos.setItems(dadosObjetivos);
        }
        sincronizarEstadoSePronto();
    }

    public void setServico(ObjetivosPoupancaService servico) {
        this.servico = Objects.requireNonNull(servico, "O servico de objetivos de poupanca e obrigatorio.");
        sincronizarEstadoSePronto();
    }

    /** Sessao devolvida por AuthService.iniciarSessao (PK1, PR #44). */
    public void setSessao(Sessao sessao) {
        this.sessao = sessao;
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico != null && sessao != null) {
            carregarOrcamentosAcessiveis();
            carregarObjetivos();
        }
    }

    private void configurarColunas() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        }
        if (colOrcamento != null) {
            colOrcamento.setCellValueFactory(cell -> new SimpleStringProperty(
                    formatarOrcamento(cell.getValue().getOrcamentoAnual())
            ));
        }
        if (colDescricao != null) {
            colDescricao.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getDescricao()));
        }
        if (colValorAlvo != null) {
            colValorAlvo.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getValorAlvo()));
        }
        if (colPrazo != null) {
            colPrazo.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getPrazo()));
        }
        if (colAtivo != null) {
            colAtivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().isAtivo()));
        }
    }

    private void configurarComboBox() {
        if (cbOrcamento == null) {
            return;
        }
        cbOrcamento.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(OrcamentoAnual item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatarOrcamento(item));
            }
        });
        cbOrcamento.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(OrcamentoAnual item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatarOrcamento(item));
            }
        });
        cbOrcamento.valueProperty().addListener((obs, antigo, novo) -> {
            if (servico != null && sessao != null) {
                carregarObjetivos();
            }
        });
    }

    private void configurarSelecaoTabela() {
        if (tabelaObjetivos == null) {
            return;
        }
        tabelaObjetivos.getSelectionModel().selectedItemProperty().addListener((obs, antiga, nova) -> {
            objetivoSelecionado = nova;
            if (nova != null) {
                if (txtDescricao != null) {
                    txtDescricao.setText(nova.getDescricao());
                }
                if (txtValorAlvo != null) {
                    txtValorAlvo.setText(String.valueOf(nova.getValorAlvo()));
                }
                if (dpPrazo != null) {
                    dpPrazo.setValue(nova.getPrazo());
                }
                if (cbOrcamento != null && nova.getOrcamentoAnual() != null) {
                    cbOrcamento.setValue(nova.getOrcamentoAnual());
                }
            }
        });
    }

    private void configurarCheckBoxInativos() {
        if (chkMostrarInativos != null) {
            chkMostrarInativos.selectedProperty().addListener((obs, antigo, novo) -> {
                if (servico != null && sessao != null) {
                    carregarObjetivos();
                }
            });
        }
    }

    @FXML
    public void onCarregarObjetivos() {
        carregarObjetivos();
    }

    @FXML
    public void onCriarObjetivo() {
        try {
            exigirServico();
            OrcamentoAnual orcamento = cbOrcamento != null ? cbOrcamento.getValue() : null;
            String descricao = txtDescricao != null ? txtDescricao.getText() : null;
            BigDecimal valorAlvo = converterValorAlvo(txtValorAlvo != null ? txtValorAlvo.getText() : null);
            LocalDate prazo = dpPrazo != null ? dpPrazo.getValue() : null;

            servico.criar(sessao, orcamento, descricao, valorAlvo, prazo);

            limparFormulario();
            carregarObjetivos();
            mostrarInfo("Objetivo de poupanca criado com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onEditarObjetivo() {
        try {
            exigirServico();
            if (objetivoSelecionado == null) {
                throw new IllegalArgumentException("Seleciona um objetivo na tabela para editar.");
            }

            OrcamentoAnual orcamento = cbOrcamento != null ? cbOrcamento.getValue() : null;
            String descricao = txtDescricao != null ? txtDescricao.getText() : null;
            BigDecimal valorAlvo = converterValorAlvo(txtValorAlvo != null ? txtValorAlvo.getText() : null);
            LocalDate prazo = dpPrazo != null ? dpPrazo.getValue() : null;

            servico.editar(sessao, objetivoSelecionado, orcamento, descricao, valorAlvo, prazo);

            carregarObjetivos();
            mostrarInfo("Objetivo de poupanca atualizado com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        try {
            exigirServico();
            if (objetivoSelecionado == null) {
                throw new IllegalArgumentException("Seleciona um objetivo na tabela.");
            }

            boolean estavaAtivo = objetivoSelecionado.isAtivo();
            servico.alternarAtivo(sessao, objetivoSelecionado);

            carregarObjetivos();
            mostrarInfo(estavaAtivo ? "Objetivo desativado." : "Objetivo ativado.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onLimpar() {
        limparFormulario();
    }

    private void carregarOrcamentosAcessiveis() {
        try {
            exigirServico();
            List<OrcamentoAnual> opcoes = servico.listarOrcamentosAcessiveis(sessao);
            if (cbOrcamento != null) {
                cbOrcamento.setItems(FXCollections.observableArrayList(opcoes));
                if (!opcoes.isEmpty() && (cbOrcamento.getValue() == null || !opcoes.contains(cbOrcamento.getValue()))) {
                    cbOrcamento.setValue(opcoes.get(0));
                } else if (opcoes.isEmpty()) {
                    cbOrcamento.setValue(null);
                }
            }
        } catch (SecurityException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private void carregarObjetivos() {
        try {
            exigirServico();
            servico.validarSessao(sessao, "consultar objetivos de poupanca");

            OrcamentoAnual orcamentoSelecionado = cbOrcamento != null ? cbOrcamento.getValue() : null;
            Long agregadoFiltroId = (orcamentoSelecionado != null && orcamentoSelecionado.getAgregado() != null)
                    ? orcamentoSelecionado.getAgregado().getId()
                    : null;
            boolean mostrarInativos = chkMostrarInativos != null && chkMostrarInativos.isSelected();

            List<ObjetivoPoupanca> lista = servico.listarObjetivos(sessao, agregadoFiltroId, mostrarInativos);
            dadosObjetivos.setAll(lista);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private String formatarOrcamento(OrcamentoAnual orcamento) {
        if (orcamento == null) {
            return "";
        }
        String nomeAgregado = orcamento.getAgregado() != null ? orcamento.getAgregado().getNome() : "Agregado";
        return nomeAgregado + " (" + orcamento.getAno() + ")";
    }

    private BigDecimal converterValorAlvo(String textoValor) {
        if (textoValor == null || textoValor.isBlank()) {
            throw new IllegalArgumentException("O valor alvo e obrigatorio.");
        }
        try {
            return new BigDecimal(textoValor.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("O valor alvo tem de ser um numero valido.");
        }
    }

    private void exigirServico() {
        if (servico == null) {
            throw new IllegalStateException("O ecra ainda nao foi ligado ao servico de objetivos de poupanca.");
        }
    }

    private void limparFormulario() {
        if (txtDescricao != null) {
            txtDescricao.clear();
        }
        if (txtValorAlvo != null) {
            txtValorAlvo.clear();
        }
        if (dpPrazo != null) {
            dpPrazo.setValue(null);
        }
        if (tabelaObjetivos != null) {
            tabelaObjetivos.getSelectionModel().clearSelection();
        }
        objetivoSelecionado = null;
    }

    private void mostrarInfo(String mensagem) {
        mostrarAlerta(Alert.AlertType.INFORMATION, "Informacao", mensagem);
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