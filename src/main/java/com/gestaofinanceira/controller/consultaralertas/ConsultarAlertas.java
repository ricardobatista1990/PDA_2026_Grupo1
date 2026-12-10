package com.gestaofinanceira.controller.consultaralertas;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.AlertaLinha;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.MembroOpcao;
import com.gestaofinanceira.model.utilizador.Utilizador;

import javafx.beans.property.SimpleDoubleProperty;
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
 * Camada de apresentacao sem SQL/JDBC: delega a consulta e o detalhe dos
 * alertas em ConsultaAlertasService e restringe as participacoes/agregados
 * ao utilizador autenticado.
 *
 * Ponto de integracao previsto: associar ao FXML de consulta de alertas
 * (fx:controller="com.gestaofinanceira.controller.consultaralertas.ConsultarAlertas")
 * e abrir/inicializar a partir do menu/ecra principal da aplicacao,
 * injetando o utilizador autenticado via setUtilizadorAtual(Utilizador)
 * e o servico via setServico(ConsultaAlertasService).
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
    private TableColumn<AlertaLinha, Double> colPrevisto;

    @FXML
    private TableColumn<AlertaLinha, Double> colGasto;

    @FXML
    private TableColumn<AlertaLinha, Double> colPercentagem;

    @FXML
    private TableColumn<AlertaLinha, String> colEstado;

    private final ObservableList<AlertaLinha> dadosAlertas = FXCollections.observableArrayList();

    private ConsultaAlertasService servico;
    private Utilizador utilizadorAtual;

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
        this.servico = Objects.requireNonNull(servico, "O servico de consulta de alertas e obrigatorio.");
        sincronizarEstadoSePronto();
    }

    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico != null && utilizadorAtual != null && cbMembro != null) {
            carregarMembrosDoUtilizador();
            consultarAlertas();
        }
    }

    private void configurarColunas() {
        if (colRubrica != null) {
            colRubrica.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().rubricaNome()));
        }
        if (colPrevisto != null) {
            colPrevisto.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().valorPrevisto()).asObject());
        }
        if (colGasto != null) {
            colGasto.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().valorGasto()).asObject());
        }
        if (colPercentagem != null) {
            colPercentagem.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().percentagem()).asObject());
        }
        if (colEstado != null) {
            colEstado.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().estado()));
        }
    }

    private void configurarFiltros() {
        if (cbFiltroEstado != null) {
            cbFiltroEstado.setItems(FXCollections.observableArrayList(
                    "Todos",
                    "Aviso",
                    "Excesso",
                    "Normal"
            ));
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
                String texto = nova.detalhe() != null && !nova.detalhe().isBlank()
                        ? nova.detalhe()
                        : "Rubrica: " + nova.rubricaNome()
                        + " | Estado: " + nova.estado()
                        + " | Previsto: " + nova.valorPrevisto()
                        + " | Gasto: " + nova.valorGasto()
                        + " (" + nova.percentagem() + "%)";
                txtDetalheAlerta.setText(texto);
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

    private void carregarMembrosDoUtilizador() {
        try {
            exigirServico();
            List<MembroOpcao> opcoes = servico.listarParticipacoesDoUtilizador(utilizadorAtual);

            if (cbMembro != null) {
                cbMembro.setItems(FXCollections.observableArrayList(opcoes));
                if (!opcoes.isEmpty() && (cbMembro.getValue() == null || !opcoes.contains(cbMembro.getValue()))) {
                    cbMembro.setValue(opcoes.get(0));
                } else if (opcoes.isEmpty()) {
                    cbMembro.setValue(null);
                }
            }
        } catch (SecurityException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private void consultarAlertas() {
        try {
            exigirServico();
            servico.validarSessaoUtilizador(utilizadorAtual);

            MembroOpcao membro = cbMembro != null ? cbMembro.getValue() : null;
            if (membro == null) {
                dadosAlertas.clear();
                if (txtDetalheAlerta != null) {
                    txtDetalheAlerta.clear();
                }
                atualizarLabels(
                        servico.getLimiarAvisoPredefinido(),
                        servico.getLimiarExcessoPredefinido(),
                        0,
                        0
                );
                return;
            }

            servico.validarPertencaAgregado(utilizadorAtual, membro);

            int ano;
            try {
                String textoAno = txtAno != null ? txtAno.getText().trim() : String.valueOf(LocalDate.now().getYear());
                ano = Integer.parseInt(textoAno);
            } catch (NumberFormatException e) {
                mostrarErro("Indica um ano valido entre 2000 e 2100.");
                return;
            }

            String filtro = cbFiltroEstado != null ? cbFiltroEstado.getValue() : "Todos";
            List<AlertaLinha> linhas = servico.consultarAlertas(utilizadorAtual, membro, ano, filtro);

            int qtdAvisos = 0;
            int qtdExcessos = 0;
            for (AlertaLinha linha : linhas) {
                if ("Aviso".equalsIgnoreCase(linha.estado())) {
                    qtdAvisos++;
                } else if ("Excesso".equalsIgnoreCase(linha.estado())) {
                    qtdExcessos++;
                }
            }

            dadosAlertas.setAll(linhas);
            if (txtDetalheAlerta != null && linhas.isEmpty()) {
                txtDetalheAlerta.clear();
            }
            atualizarLabels(
                    servico.getLimiarAvisoPredefinido(),
                    servico.getLimiarExcessoPredefinido(),
                    qtdAvisos,
                    qtdExcessos
            );
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private void exigirServico() {
        if (servico == null) {
            throw new IllegalStateException("O ecra ainda nao foi ligado ao servico de consulta de alertas.");
        }
    }

    private void atualizarLabels(int aviso, int excesso, int qtdAvisos, int qtdExcessos) {
        if (lblLimiares != null) {
            lblLimiares.setText("Limiares: Aviso " + aviso + "% | Excesso " + excesso + "%");
        }
        if (lblResumo != null) {
            lblResumo.setText("Avisos: " + qtdAvisos + " | Excessos: " + qtdExcessos);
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