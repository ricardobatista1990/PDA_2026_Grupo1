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
        this.servico = Objects.requireNonNull(servico, "O servico de consulta de alertas e obrigatorio.");
        sincronizarEstadoSePronto();
    }

    /**
     * Sessão obtida no login: a que {@code AuthService.iniciarSessao} devolveu (PK1, PR #44).
     * O controller nunca constrói identidades; o serviço confirma que é a sessão ativa.
     */
    public void setSessao(Sessao sessao) {
        this.sessaoAtual = sessao;
        sincronizarEstadoSePronto();
    }

    private void sincronizarEstadoSePronto() {
        if (servico != null && sessaoAtual != null && cbMembro != null) {
            carregarMembrosDoUtilizador();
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
                        : "Rubrica: " + nova.rubricaNome()
                        + " | Estado: " + nova.estado()
                        + " | Previsto: " + nova.valorPrevisto()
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

    private void carregarMembrosDoUtilizador() {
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
        } catch (SecurityException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    private void consultarAlertas() {
        try {
            exigirServico();
            MembroOpcao membro = cbMembro != null ? cbMembro.getValue() : null;
            if (membro == null) {
                dadosAlertas.clear();
                if (txtDetalheAlerta != null) {
                    txtDetalheAlerta.clear();
                }
                atualizarLabels(null, 0, 0);
                return;
            }

            int ano;
            try {
                String textoAno = txtAno != null ? txtAno.getText().trim() : String.valueOf(LocalDate.now().getYear());
                ano = Integer.parseInt(textoAno);
            } catch (NumberFormatException e) {
                mostrarErro("Indica um ano valido entre 2000 e 2100.");
                return;
            }

            String filtro = cbFiltroEstado != null ? cbFiltroEstado.getValue() : "Todos";
            List<AlertaLinha> linhas = servico.consultarAlertas(sessaoAtual, membro, ano, filtro);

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
            atualizarLabels(servico.obterLimiares(sessaoAtual, membro), qtdAvisos, qtdExcessos);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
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