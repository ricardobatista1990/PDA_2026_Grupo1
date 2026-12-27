package com.gestaofinanceira.controller.consultaralertas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.AlertaLinha;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.MembroOpcao;
import com.gestaofinanceira.service.Sessao;

import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/**
 * Controller JavaFX para Consultar Alertas (D19 / PK4).
 *
 * <p>Apresentação apenas: não decide permissões. A identidade é a {@link Sessao} recebida do login e
 * todas as validações de participação são feitas no {@link ConsultaAlertasService}.
 *
 * <p><b>Dados de outra sessão:</b> ao perder ou trocar de sessão, ou quando o serviço recusa a sessão,
 * o ecrã apaga tudo o que mostrava (participações, tabela, seleção, detalhe, limiares e resumo) antes
 * de carregar os dados da sessão nova. Nunca ficam visíveis dados de uma sessão que já não é a atual.
 */
public class ConsultarAlertas {

    @FXML
    private ComboBox<MembroOpcao> cbMembro;

    @FXML
    private ComboBox<String> cbFiltroEstado;

    @FXML
    private TextField txtAno;

    @FXML
    private Label lblLimiares;

    @FXML
    private Label lblResumo;

    @FXML
    private TextArea txtDetalheAlerta;

    @FXML
    private TableView<AlertaLinha> tabelaAlertas;

    @FXML
    private TableColumn<AlertaLinha, String> colRubrica;

    @FXML
    private TableColumn<AlertaLinha, BigDecimal> colPrevisto;

    @FXML
    private TableColumn<AlertaLinha, BigDecimal> colGasto;

    @FXML
    private TableColumn<AlertaLinha, BigDecimal> colPercentagem;

    @FXML
    private TableColumn<AlertaLinha, String> colEstado;

    private final ObservableList<AlertaLinha> dadosAlertas = FXCollections.observableArrayList();

    private ConsultaAlertasService servico;
    private Sessao sessaoAtual;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarFiltros();
        configurarDetalheSelecao();
        if (tabelaAlertas != null) {
            tabelaAlertas.setItems(dadosAlertas);
        }
        if (txtAno != null && txtAno.getText().isBlank()) {
            txtAno.setText(String.valueOf(LocalDate.now().getYear()));
        }
        sincronizarEstadoSePronto();
    }

    public void setServico(ConsultaAlertasService servico) {
        ConsultaAlertasService novo = Objects.requireNonNull(servico, "O servico de consulta de alertas e obrigatorio.");
        if (novo != this.servico) {
            limparTudo();
        }
        this.servico = novo;
        sincronizarEstadoSePronto();
    }

    /**
     * Sessão obtida no login: a que {@code AuthService.iniciarSessao} devolveu (PK1, PR #44).
     * O controller nunca constrói identidades; o serviço confirma que é a sessão ativa.
     *
     * <p>Com {@code null} (logout) ou com uma sessão diferente, o ecrã é limpo primeiro; só depois
     * são carregados os dados da sessão nova.
     */
    public void setSessao(Sessao sessao) {
        if (sessao != this.sessaoAtual) {
            limparTudo();
        }
        this.sessaoAtual = sessao;
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico == null || sessaoAtual == null) {
            limparTudo();
            return;
        }
        if (cbMembro != null && carregarMembrosDoUtilizador()) {
            consultarAlertas();
        }
    }

    private void configurarColunas() {
        if (colRubrica != null) {
            colRubrica.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().rubricaNome()));
        }
        if (colPrevisto != null) {
            colPrevisto.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().valorPrevisto()));
        }
        if (colGasto != null) {
            colGasto.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().valorGasto()));
        }
        if (colPercentagem != null) {
            colPercentagem.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().percentagem()));
        }
        if (colEstado != null) {
            colEstado.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().estado()));
        }
    }

    private void configurarFiltros() {
        if (cbFiltroEstado != null) {
            cbFiltroEstado.setItems(FXCollections.observableArrayList("Todos", "Aviso", "Excesso", "Normal"));
            cbFiltroEstado.setValue("Todos");
        }
        if (cbMembro != null) {
            cbMembro.setCellFactory(param -> new ListCell<>() {
                @Override
                protected void updateItem(MembroOpcao item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : item.rotulo());
                }
            });
            cbMembro.setButtonCell(new ListCell<>() {
                @Override
                protected void updateItem(MembroOpcao item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : item.rotulo());
                }
            });
        }
    }

    private void configurarDetalheSelecao() {
        if (tabelaAlertas == null || txtDetalheAlerta == null) {
            return;
        }
        tabelaAlertas.getSelectionModel().selectedItemProperty().addListener((obs, antiga, nova) -> {
            if (nova == null) {
                txtDetalheAlerta.clear();
            } else {
                txtDetalheAlerta.setText(nova.detalhe() != null && !nova.detalhe().isBlank()
                        ? nova.detalhe()
                        : "Categoria: " + nova.rubricaNome()
                        + " | Estado: " + nova.estado()
                        + " | Orçamentado: " + nova.valorPrevisto()
                        + " | Gasto: " + nova.valorGasto()
                        + " (" + nova.percentagem() + "%)");
            }
        });
    }

    @FXML
    public void onConsultarAlertas() {
        consultarAlertas();
    }

    @FXML
    public void onLimparFiltros() {
        if (cbFiltroEstado != null) {
            cbFiltroEstado.setValue("Todos");
        }
        if (txtAno != null) {
            txtAno.setText(String.valueOf(LocalDate.now().getYear()));
        }
        if (txtDetalheAlerta != null) {
            txtDetalheAlerta.clear();
        }
        consultarAlertas();
    }

    /** @return {@code true} se as participações foram carregadas; {@code false} se a sessão foi recusada. */
    private boolean carregarMembrosDoUtilizador() {
        try {
            exigirServico();
            List<MembroOpcao> opcoes = servico.listarParticipacoesDoUtilizador(sessaoAtual);
            if (cbMembro != null) {
                cbMembro.setItems(FXCollections.observableArrayList(opcoes));
                if (!opcoes.isEmpty() && (cbMembro.getValue() == null || !opcoes.contains(cbMembro.getValue()))) {
                    cbMembro.setValue(opcoes.get(0));
                } else if (opcoes.isEmpty()) {
                    cbMembro.setValue(null);
                }
            }
            return true;
        } catch (SecurityException | IllegalStateException e) {
            limparTudo(); // sessao recusada: nada do que estava no ecra pode ficar visivel
            mostrarErro(e.getMessage());
            return false;
        }
    }

    private void consultarAlertas() {
        try {
            exigirServico();
            MembroOpcao membro = cbMembro != null ? cbMembro.getValue() : null;
            if (membro == null || sessaoAtual == null) {
                limparAlertas();
                return;
            }

            int ano;
            try {
                String textoAno = txtAno != null ? txtAno.getText().trim() : String.valueOf(LocalDate.now().getYear());
                ano = Integer.parseInt(textoAno);
            } catch (NumberFormatException e) {
                limparAlertas(); // os dados mostrados ja nao correspondem ao pedido
                mostrarErro("Indica um ano valido entre 2000 e 2100.");
                return;
            }

            String filtro = cbFiltroEstado != null ? cbFiltroEstado.getValue() : "Todos";
            List<AlertaLinha> linhas = servico.consultarAlertas(sessaoAtual, membro, ano, filtro);
            ConsultaAlertasService.Limiares limiares = servico.obterLimiares(sessaoAtual, membro);

            int qtdAvisos = 0;
            int qtdExcessos = 0;
            for (AlertaLinha linha : linhas) {
                if ("Aviso".equalsIgnoreCase(linha.estado())) {
                    qtdAvisos++;
                } else if ("Excesso".equalsIgnoreCase(linha.estado())) {
                    qtdExcessos++;
                }
            }

            limparAlertas(); // selecao e detalhe da consulta anterior saem antes de mostrar a nova
            dadosAlertas.setAll(linhas);
            atualizarLabels(limiares, qtdAvisos, qtdExcessos);
        } catch (SecurityException e) {
            limparTudo(); // sessao ou participacao recusada: nada do que estava no ecra pode ficar visivel
            mostrarErro(e.getMessage());
        } catch (IllegalArgumentException | IllegalStateException e) {
            limparAlertas();
            mostrarErro(e.getMessage());
        }
    }

    /** Apaga tudo o que pertence à sessão: participações e alertas. */
    private void limparTudo() {
        if (cbMembro != null) {
            cbMembro.getSelectionModel().clearSelection();
            cbMembro.setValue(null);
            cbMembro.setItems(FXCollections.observableArrayList());
        }
        limparAlertas();
    }

    /** Apaga a tabela, a seleção, o detalhe, os limiares e o resumo. */
    private void limparAlertas() {
        if (tabelaAlertas != null) {
            tabelaAlertas.getSelectionModel().clearSelection();
        }
        dadosAlertas.clear();
        if (txtDetalheAlerta != null) {
            txtDetalheAlerta.clear();
        }
        atualizarLabels(null, 0, 0);
    }

    private void exigirServico() {
        if (servico == null) {
            throw new IllegalStateException("O ecra ainda nao foi ligado ao servico de consulta de alertas.");
        }
    }

    private void atualizarLabels(ConsultaAlertasService.Limiares limiares, int qtdAvisos, int qtdExcessos) {
        if (lblLimiares != null) {
            lblLimiares.setText(limiares == null ? "Limiares: -"
                    : "Limiares: Aviso " + limiares.aviso() + "% | Excesso " + limiares.excesso() + "%");
        }
        if (lblResumo != null) {
            lblResumo.setText(limiares == null ? "Avisos: - | Excessos: -"
                    : "Avisos: " + qtdAvisos + " | Excessos: " + qtdExcessos);
        }
    }

    private void mostrarErro(String mensagem) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erro");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }
}