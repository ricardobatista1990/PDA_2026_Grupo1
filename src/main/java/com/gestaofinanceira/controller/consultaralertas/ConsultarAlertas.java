package com.gestaofinanceira.controller.consultaralertas;

import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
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
import javafx.scene.control.TextField;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Controller JavaFX para Consultar Alertas (D19 / PK4).
 *
 * Consulta os limiares configurados em 'configuracao_alertas' (por membro/agregado)
 * e compara o gasto real ('movimento') com o previsto ('linha_orcamento' / 'orcamento_anual').
 *
 * Ponto de integracao previsto: associar ao FXML de consulta de alertas
 * (fx:controller="com.gestaofinanceira.controller.alerta.ConsultarAlertas")
 * e abrir/inicializar a partir do menu/ecra principal da aplicacao,
 * injetando o utilizador autenticado via setUtilizadorAtual(Utilizador)
 * e a ligacao via setConnection(Connection).
 */
public class ConsultarAlertas {

    public record MembroOpcao(Long membroId, Long agregadoId, Long utilizadorId, String rotulo) {
        @Override
        public String toString() {
            return rotulo;
        }
    }

    public record AlertaLinha(
            String rubricaNome,
            double valorPrevisto,
            double valorGasto,
            double percentagem,
            String estado
    ) {}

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
    private Connection connection;
    private Utilizador utilizadorAtual;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarFiltros();
        if (tabelaAlertas != null) {
            tabelaAlertas.setItems(dadosAlertas);
        }

        if (txtAno != null && txtAno.getText().isBlank()) {
            txtAno.setText(String.valueOf(LocalDate.now().getYear()));
        }

        if (connection != null && utilizadorAtual != null) {
            carregarMembros();
            consultarAlertas();
        }
    }

    public void setConnection(Connection connection) {
        this.connection = connection;
        if (cbMembro != null && connection != null && utilizadorAtual != null) {
            carregarMembros();
            consultarAlertas();
        }
    }

    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
        if (cbMembro != null && connection != null && utilizadorAtual != null) {
            carregarMembros();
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
        consultarAlertas();
    }

    private void validarSessaoUtilizador() {
        if (utilizadorAtual == null) {
            throw new SecurityException("Sessao invalida: e necessario um utilizador autenticado para consultar alertas.");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para consultar alertas.");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para consultar alertas.");
        }
    }

    private void carregarMembros() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador();
        } catch (SecurityException e) {
            mostrarErro(e.getMessage());
            return;
        }

        String sql = "SELECT m.id AS membro_id, m.agregado_id, m.utilizador_id, "
                + "CONCAT(u.nome, ' (', a.nome, ')') AS rotulo "
                + "FROM membro m "
                + "INNER JOIN utilizador u ON m.utilizador_id = u.id "
                + "INNER JOIN agregado a ON m.agregado_id = a.id "
                + "WHERE u.ativo = TRUE AND a.ativo = TRUE AND m.data_saida IS NULL "
                + "ORDER BY u.nome ASC";

        List<MembroOpcao> opcoes = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                opcoes.add(new MembroOpcao(
                        rs.getLong("membro_id"),
                        rs.getLong("agregado_id"),
                        rs.getLong("utilizador_id"),
                        rs.getString("rotulo")
                ));
            }
        } catch (SQLException e) {
            mostrarErro("Erro ao carregar membros: " + e.getMessage());
            return;
        }

        if (cbMembro != null) {
            cbMembro.setItems(FXCollections.observableArrayList(opcoes));
            if (!opcoes.isEmpty() && cbMembro.getValue() == null) {
                cbMembro.setValue(opcoes.get(0));
            }
        }
    }

    private void consultarAlertas() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador();
        } catch (SecurityException e) {
            mostrarErro(e.getMessage());
            return;
        }

        MembroOpcao membro = cbMembro != null ? cbMembro.getValue() : null;
        if (membro == null) {
            dadosAlertas.clear();
            atualizarLabels(
                    ConfiguracaoAlertas.LIMIAR_AVISO_PREDEFINIDO,
                    ConfiguracaoAlertas.LIMIAR_EXCESSO_PREDEFINIDO,
                    0,
                    0
            );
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

        if (ano < 2000 || ano > 2100) {
            mostrarErro("O ano deve estar entre 2000 e 2100.");
            return;
        }

        try {
            int[] limiares = obterLimiares(membro.membroId());
            int limiarAviso = limiares[0];
            int limiarExcesso = limiares[1];

            List<AlertaLinha> calculadas = calcularAlertasPorRubrica(
                    membro.agregadoId(),
                    ano,
                    limiarAviso,
                    limiarExcesso
            );

            String filtro = cbFiltroEstado != null ? cbFiltroEstado.getValue() : "Todos";
            List<AlertaLinha> filtradas = new ArrayList<>();
            int qtdAvisos = 0;
            int qtdExcessos = 0;

            for (AlertaLinha linha : calculadas) {
                if ("Aviso".equalsIgnoreCase(linha.estado())) {
                    qtdAvisos++;
                } else if ("Excesso".equalsIgnoreCase(linha.estado())) {
                    qtdExcessos++;
                }

                if (filtro == null || "Todos".equalsIgnoreCase(filtro) || filtro.equalsIgnoreCase(linha.estado())) {
                    filtradas.add(linha);
                }
            }

            dadosAlertas.setAll(filtradas);
            atualizarLabels(limiarAviso, limiarExcesso, qtdAvisos, qtdExcessos);
        } catch (SQLException e) {
            mostrarErro("Erro ao consultar alertas: " + e.getMessage());
        }
    }

    private int[] obterLimiares(Long membroId) throws SQLException {
        Objects.requireNonNull(membroId, "O identificador do membro e obrigatorio.");
        String sql = "SELECT limiar_aviso, limiar_excesso "
                + "FROM configuracao_alertas "
                + "WHERE membro_id = ? AND ativo = TRUE "
                + "LIMIT 1";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, membroId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new int[]{
                            rs.getInt("limiar_aviso"),
                            rs.getInt("limiar_excesso")
                    };
                }
            }
        }
        return new int[]{
                ConfiguracaoAlertas.LIMIAR_AVISO_PREDEFINIDO,
                ConfiguracaoAlertas.LIMIAR_EXCESSO_PREDEFINIDO
        };
    }

    private List<AlertaLinha> calcularAlertasPorRubrica(
            Long agregadoId,
            int ano,
            int limiarAviso,
            int limiarExcesso
    ) throws SQLException {
        String sql = "SELECT r.nome AS rubrica_nome, "
                + "COALESCE(lo.valor_previsto, 0) AS valor_previsto, "
                + "COALESCE(( "
                + "    SELECT SUM(m.valor) "
                + "    FROM movimento m "
                + "    WHERE m.agregado_id = oa.agregado_id "
                + "      AND m.rubrica_id = lo.rubrica_id "
                + "      AND m.ativo = TRUE "
                + "      AND YEAR(m.data_documento) = oa.ano "
                + "), 0) AS valor_gasto "
                + "FROM orcamento_anual oa "
                + "INNER JOIN linha_orcamento lo ON lo.orcamento_anual_id = oa.id "
                + "INNER JOIN rubrica r ON r.id = lo.rubrica_id "
                + "WHERE oa.agregado_id = ? AND oa.ano = ? AND oa.ativo = TRUE AND r.ativo = TRUE "
                + "ORDER BY r.nome ASC";

        List<AlertaLinha> resultados = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, agregadoId);
            ps.setInt(2, ano);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String rubricaNome = rs.getString("rubrica_nome");
                    double previsto = rs.getDouble("valor_previsto");
                    double gasto = rs.getDouble("valor_gasto");

                    double pct = 0.0;
                    if (previsto > 0) {
                        pct = (gasto / previsto) * 100.0;
                    } else if (gasto > 0) {
                        pct = 100.0;
                    }

                    String estado;
                    if (pct >= limiarExcesso) {
                        estado = "Excesso";
                    } else if (pct >= limiarAviso) {
                        estado = "Aviso";
                    } else {
                        estado = "Normal";
                    }

                    resultados.add(new AlertaLinha(
                            rubricaNome,
                            previsto,
                            gasto,
                            Math.round(pct * 100.0) / 100.0,
                            estado
                    ));
                }
            }
        }
        return resultados;
    }

    private void atualizarLabels(int aviso, int excesso, int qtdAvisos, int qtdExcessos) {
        if (lblLimiares != null) {
            lblLimiares.setText("Limiares: Aviso " + aviso + "% | Excesso " + excesso + "%");
        }
        if (lblResumo != null) {
            lblResumo.setText("Avisos: " + qtdAvisos + " | Excessos: " + qtdExcessos);
        }
    }

    private boolean validarLigacao() {
        if (connection == null) {
            mostrarErro("Ligacao a base de dados nao configurada.");
            return false;
        }
        return true;
    }

    private void mostrarErro(String mensagem) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erro");
        alert.setHeaderText(null);
        alert.setContentText(mensagem);
        alert.showAndWait();
    }
}