package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.service.Sessao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
 *
 * <p><b>Dados de outra sessao:</b> ao trocar ou perder a sessao, ou quando o servico deixa de aceitar
 * a sessao, o ecra apaga os objetivos, a selecao, os orcamentos e o formulario antes de carregar os
 * dados da sessao nova. Uma recusa so de permissao (por exemplo, nao ser Gestor) com a sessao ainda
 * valida mantem o ecra e apenas mostra o erro.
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
    /** Enquanto o ecra e limpo, os listeners nao recarregam dados (ainda com a sessao antiga). */
    private boolean aLimpar;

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
        ObjetivosPoupancaService novo = Objects.requireNonNull(servico, "O servico de objetivos de poupanca e obrigatorio.");
        if (novo != this.servico) {
            limparTudo();
        }
        this.servico = novo;
        sincronizarEstadoSePronto();
    }

    /**
     * Sessao devolvida por AuthService.iniciarSessao (PK1, PR #44). Com {@code null} (logout) ou com
     * outra sessao, o ecra e limpo primeiro; so depois sao carregados os dados da sessao nova.
     */
    public void setSessao(Sessao sessao) {
        if (sessao != this.sessao) {
            limparTudo();
        }
        this.sessao = sessao;
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico == null || sessao == null) {
            limparTudo();
            return;
        }
        if (carregarOrcamentosAcessiveis()) {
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
            if (!aLimpar && servico != null && sessao != null) {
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
            if (nova != null && !aLimpar) {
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
                if (!aLimpar && servico != null && sessao != null) {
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
        } catch (SecurityException e) {
            tratarRecusa(e);
        } catch (IllegalArgumentException | IllegalStateException e) {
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
        } catch (SecurityException e) {
            tratarRecusa(e);
        } catch (IllegalArgumentException | IllegalStateException e) {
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
        } catch (SecurityException e) {
            tratarRecusa(e);
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onLimpar() {
        limparFormulario();
    }

    /** @return {@code true} se os orcamentos foram carregados; {@code false} se o servico recusou. */
    private boolean carregarOrcamentosAcessiveis() {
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
            return true;
        } catch (SecurityException | IllegalStateException e) {
            limparTudo(); // sem orcamentos validos para esta sessao, nada do que estava pode ficar visivel
            mostrarErro(e.getMessage());
            return false;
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
        } catch (SecurityException e) {
            tratarRecusa(e);
        } catch (IllegalArgumentException | IllegalStateException e) {
            limparObjetivos(); // os objetivos mostrados ja nao correspondem ao pedido
            mostrarErro(e.getMessage());
        }
    }

    /**
     * Recusa do servico. Se a sessao ja nao e aceite, apaga tudo o que pertence a ela; se e so
     * falta de permissao (por exemplo, deixou de ser Gestor), mantem o ecra e mostra o erro.
     */
    private void tratarRecusa(SecurityException e) {
        if (!sessaoAindaValida()) {
            limparTudo();
        } else {
            retirarOrcamentosQueDeixaramDeSerAcessiveis();
        }
        mostrarErro(e.getMessage());
    }

    private boolean sessaoAindaValida() {
        if (servico == null || sessao == null) {
            return false;
        }
        try {
            servico.validarSessao(sessao, "consultar objetivos de poupanca");
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /**
     * Sessao valida, mas a participacao pode ter mudado: se o orcamento escolhido deixou de ser
     * acessivel, apaga os objetivos mostrados e atualiza a lista de orcamentos, sem recarregar.
     */
    private void retirarOrcamentosQueDeixaramDeSerAcessiveis() {
        List<OrcamentoAnual> acessiveis;
        try {
            acessiveis = servico.listarOrcamentosAcessiveis(sessao);
        } catch (SecurityException | IllegalStateException e) {
            limparTudo();
            return;
        }
        OrcamentoAnual escolhido = cbOrcamento != null ? cbOrcamento.getValue() : null;
        boolean perdeuOEscolhido = escolhido != null
                && acessiveis.stream().noneMatch(orcamento -> orcamento.getId().equals(escolhido.getId()));
        if (!perdeuOEscolhido) {
            return;
        }
        aLimpar = true;
        try {
            limparObjetivos();
            cbOrcamento.setValue(null);
            cbOrcamento.setItems(FXCollections.observableArrayList(acessiveis));
        } finally {
            aLimpar = false;
        }
    }

    /** Apaga tudo o que pertence a sessao: objetivos, selecao, formulario e orcamentos. */
    private void limparTudo() {
        aLimpar = true;
        try {
            limparObjetivos();
            if (cbOrcamento != null) {
                cbOrcamento.getSelectionModel().clearSelection();
                cbOrcamento.setValue(null);
                cbOrcamento.setItems(FXCollections.observableArrayList());
            }
            if (lblMensagem != null) {
                lblMensagem.setText("");
            }
        } finally {
            aLimpar = false;
        }
    }

    /** Apaga a tabela de objetivos, a selecao e o formulario. */
    private void limparObjetivos() {
        boolean jaALimpar = aLimpar;
        aLimpar = true;
        try {
            limparFormulario();
            dadosObjetivos.clear();
        } finally {
            aLimpar = jaALimpar;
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