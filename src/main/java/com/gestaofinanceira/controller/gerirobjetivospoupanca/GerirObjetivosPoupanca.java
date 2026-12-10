package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.controller.gerirobjetivospoupanca.ObjetivosPoupancaService.OrcamentoAnualResumo;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * Controller JavaFX para Gerir Objetivos de Poupanca (D22 / PK5).
 *
 * Trabalha diretamente com o modelo ObjetivoPoupanca e delega as regras de
 * negocio, isolamento por agregado e armazenamento em memoria para
 * ObjetivosPoupancaService (sem JDBC/SQL nesta fase).
 *
 * Ponto de integracao previsto: associar ao FXML de gestao de objetivos de poupanca
 * (fx:controller="com.gestaofinanceira.controller.gerirobjetivospoupanca.GerirObjetivosPoupanca")
 * e abrir/inicializar a partir do menu/ecra de Planeamento ou Orcamentos da aplicacao,
 * injetando o utilizador autenticado via setUtilizadorAtual(Utilizador)
 * e o servico partilhado via setServico(ObjetivosPoupancaService).
 */
public class GerirObjetivosPoupanca {

    @FXML
    private ComboBox<OrcamentoAnualResumo> cbOrcamento;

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
    private Utilizador utilizadorAtual;
    private ObjetivoPoupanca objetivoSelecionado;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        if (tabelaObjetivos != null) {
            tabelaObjetivos.setItems(dadosObjetivos);
        }
        sincronizarEstadoSePronto();
    }

    public void setServico(ObjetivosPoupancaService servico) {
        this.servico = Objects.requireNonNull(servico, "O servico de objetivos de poupanca e obrigatorio.");
        sincronizarEstadoSePronto();
    }

    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico != null && utilizadorAtual != null) {
            carregarOrcamentosAcessiveis();
            carregarObjetivos();
        }
    }

    private void configurarColunas() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        }
        if (colOrcamento != null) {
            colOrcamento.setCellValueFactory(cell -> {
                Long orcId = servico != null ? servico.obterOrcamentoAnualId(cell.getValue()) : null;
                Long agrId = servico != null ? servico.obterAgregadoId(cell.getValue()) : null;
                String rotulo = "";
                if (servico != null && orcId != null) {
                    for (OrcamentoAnualResumo o : servico.listarOrcamentosAcessiveis(utilizadorAtual)) {
                        if (o.orcamentoId().equals(orcId)) {
                            rotulo = o.rotulo();
                            break;
                        }
                    }
                }
                if (rotulo.isEmpty() && agrId != null) {
                    rotulo = "Agregado #" + agrId;
                }
                return new SimpleStringProperty(rotulo);
            });
        }
        if (colDescricao != null) {
            colDescricao.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getDescricao()));
        }
        if (colValorAlvo != null) {
            colValorAlvo.setCellValueFactory(cell -> {
                Object val = cell.getValue().getValorAlvo();
                BigDecimal bd = (val instanceof BigDecimal b) ? b : BigDecimal.valueOf(((Number) val).doubleValue());
                return new SimpleObjectProperty<>(bd);
            });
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
            protected void updateItem(OrcamentoAnualResumo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.rotulo());
            }
        });
        cbOrcamento.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(OrcamentoAnualResumo item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.rotulo());
            }
        });
        cbOrcamento.valueProperty().addListener((obs, antigo, novo) -> {
            if (servico != null && utilizadorAtual != null) {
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
                if (cbOrcamento != null && servico != null) {
                    Long orcId = servico.obterOrcamentoAnualId(nova);
                    if (orcId != null) {
                        for (OrcamentoAnualResumo op : cbOrcamento.getItems()) {
                            if (op.orcamentoId().equals(orcId)) {
                                cbOrcamento.setValue(op);
                                break;
                            }
                        }
                    }
                }
            }
        });
    }

    @FXML
    public void onCarregarObjetivos() {
        carregarObjetivos();
    }

    @FXML
    public void onCriarObjetivo() {
        try {
            exigirServico();
            OrcamentoAnualResumo orcamento = cbOrcamento != null ? cbOrcamento.getValue() : null;
            String descricao = txtDescricao != null ? txtDescricao.getText() : null;
            BigDecimal valorAlvo = converterValorAlvo(txtValorAlvo != null ? txtValorAlvo.getText() : null);
            LocalDate prazo = dpPrazo != null ? dpPrazo.getValue() : null;

            servico.criar(utilizadorAtual, orcamento, descricao, valorAlvo, prazo);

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

            OrcamentoAnualResumo orcamento = cbOrcamento != null ? cbOrcamento.getValue() : null;
            String descricao = txtDescricao != null ? txtDescricao.getText() : null;
            BigDecimal valorAlvo = converterValorAlvo(txtValorAlvo != null ? txtValorAlvo.getText() : null);
            LocalDate prazo = dpPrazo != null ? dpPrazo.getValue() : null;

            servico.editar(utilizadorAtual, objetivoSelecionado, orcamento, descricao, valorAlvo, prazo);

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
            servico.alternarAtivo(utilizadorAtual, objetivoSelecionado);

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
            List<OrcamentoAnualResumo> opcoes = servico.listarOrcamentosAcessiveis(utilizadorAtual);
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
            servico.validarSessaoUtilizador(utilizadorAtual, "consultar objetivos de poupanca");

            OrcamentoAnualResumo orcamentoSelecionado = cbOrcamento != null ? cbOrcamento.getValue() : null;
            Long agregadoFiltroId = orcamentoSelecionado != null ? orcamentoSelecionado.agregadoId() : null;
            boolean mostrarInativos = chkMostrarInativos != null && chkMostrarInativos.isSelected();

            List<ObjetivoPoupanca> lista = servico.listarObjetivos(utilizadorAtual, agregadoFiltroId, mostrarInativos);
            dadosObjetivos.setAll(lista);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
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