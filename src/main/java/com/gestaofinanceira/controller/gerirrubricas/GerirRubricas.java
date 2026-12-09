package com.gestaofinanceira.controller.gerirrubricas;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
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
import javafx.scene.control.TextField;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Controller JavaFX para Gerir Rubricas.
 * Ligacao direta via JDBC sem camada DAO separada e com eliminacao logica via 'ativo'.
 */
public class GerirRubricas {

    @FXML
    private TableView<Rubrica> tabelaRubricas;

    @FXML
    private TableColumn<Rubrica, Long> colId;

    @FXML
    private TableColumn<Rubrica, String> colNome;

    @FXML
    private TableColumn<Rubrica, String> colTipo;

    @FXML
    private TableColumn<Rubrica, String> colCategoria;

    @FXML
    private TableColumn<Rubrica, Boolean> colAtivo;

    @FXML
    private TextField txtNome;

    @FXML
    private ComboBox<TipoRubrica> cbTipoRubrica;

    @FXML
    private CheckBox chkMostrarInativas;

    @FXML
    private Label lblMensagem;

    private final ObservableList<Rubrica> dadosRubricas = FXCollections.observableArrayList();
    private Connection connection;
    private Rubrica rubricaSelecionada;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        tabelaRubricas.setItems(dadosRubricas);

        if (connection != null) {
            carregarDados();
        }
    }

    /**
     * Permite injetar ou atualizar a ligacao a base de dados a partir da aplicacao/cena.
     */
    public void setConnection(Connection connection) {
        this.connection = connection;
        if (cbTipoRubrica != null && connection != null) {
            carregarDados();
        }
    }

    private void configurarColunas() {
        colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        colNome.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getNome()));
        colTipo.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getTipoRubrica().getDesignacao()));
        colCategoria.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getCategoria()));
        colAtivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().isAtivo()));
    }

    private void configurarComboBox() {
        cbTipoRubrica.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(TipoRubrica item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getDesignacao());
            }
        });

        cbTipoRubrica.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(TipoRubrica item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getDesignacao());
            }
        });
    }

    private void configurarSelecaoTabela() {
        tabelaRubricas.getSelectionModel().selectedItemProperty().addListener((obs, antiga, nova) -> {
            rubricaSelecionada = nova;
            if (nova != null) {
                txtNome.setText(nova.getNome());
                cbTipoRubrica.setValue(nova.getTipoRubrica());
            }
        });
    }

    @FXML
    public void onCarregarRubricas() {
        carregarDados();
    }

    @FXML
    public void onCriarRubrica() {
        if (!validarLigacao()) {
            return;
        }

        TipoRubrica tipo = cbTipoRubrica.getValue();
        if (tipo == null || tipo.getId() == null) {
            mostrarErro("Seleciona um tipo de rubrica valido.");
            return;
        }

        try {
            Rubrica nova = new Rubrica(txtNome.getText(), tipo);

            if (existeNomeRubrica(nova.getNome(), null)) {
                mostrarErro("Ja existe uma rubrica com esse nome.");
                return;
            }

            String sql = "INSERT INTO rubrica (tipo_rubrica_id, nome, categoria, ativo) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, tipo.getId());
                ps.setString(2, nova.getNome());
                ps.setString(3, mapearCategoriaSql(tipo));
                ps.setBoolean(4, true);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        nova.setId(keys.getLong(1));
                    }
                }
            }

            nova.setAtivo(true);
            limparFormulario();
            carregarDados();
            mostrarInfo("Rubrica criada com sucesso.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro na base de dados ao criar rubrica: " + e.getMessage());
        }
    }

    @FXML
    public void onEditarRubrica() {
        if (!validarLigacao()) {
            return;
        }

        if (rubricaSelecionada == null || rubricaSelecionada.getId() == null) {
            mostrarErro("Seleciona uma rubrica na tabela para editar.");
            return;
        }

        TipoRubrica novoTipo = cbTipoRubrica.getValue();
        if (novoTipo == null || novoTipo.getId() == null) {
            mostrarErro("Seleciona um tipo de rubrica valido.");
            return;
        }

        try {
            Rubrica validacao = new Rubrica(txtNome.getText(), novoTipo);

            if (existeNomeRubrica(validacao.getNome(), rubricaSelecionada.getId())) {
                mostrarErro("Ja existe outra rubrica com esse nome.");
                return;
            }

            String sql = "UPDATE rubrica SET tipo_rubrica_id = ?, nome = ?, categoria = ? WHERE id = ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, novoTipo.getId());
                ps.setString(2, validacao.getNome());
                ps.setString(3, mapearCategoriaSql(novoTipo));
                ps.setLong(4, rubricaSelecionada.getId());
                ps.executeUpdate();
            }

            rubricaSelecionada.setNome(validacao.getNome());
            rubricaSelecionada.setTipoRubrica(novoTipo);
            carregarDados();
            mostrarInfo("Rubrica atualizada com sucesso.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro na base de dados ao atualizar rubrica: " + e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        if (!validarLigacao()) {
            return;
        }

        if (rubricaSelecionada == null || rubricaSelecionada.getId() == null) {
            mostrarErro("Seleciona uma rubrica na tabela.");
            return;
        }

        boolean novoEstado = !rubricaSelecionada.isAtivo();

        try {
            if (!novoEstado && rubricaEstaEmUso(rubricaSelecionada.getId())) {
                mostrarInfo("Aviso: esta rubrica ja esta associada a movimentos ou linhas de orcamento; sera apenas desativada.");
            }

            String sql = "UPDATE rubrica SET ativo = ? WHERE id = ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setBoolean(1, novoEstado);
                ps.setLong(2, rubricaSelecionada.getId());
                ps.executeUpdate();
            }

            rubricaSelecionada.setAtivo(novoEstado);
            carregarDados();
            mostrarInfo(novoEstado ? "Rubrica ativada." : "Rubrica desativada.");
        } catch (SQLException e) {
            mostrarErro("Erro ao alterar estado da rubrica: " + e.getMessage());
        }
    }

    @FXML
    public void onLimpar() {
        limparFormulario();
    }

    private void carregarDados() {
        if (!validarLigacao()) {
            return;
        }

        try {
            List<TipoRubrica> tipos = buscarTiposRubrica();
            cbTipoRubrica.setItems(FXCollections.observableArrayList(tipos));

            boolean mostrarInativas = chkMostrarInativas != null && chkMostrarInativas.isSelected();
            List<Rubrica> lista = buscarRubricas(!mostrarInativas);
            dadosRubricas.setAll(lista);
        } catch (SQLException e) {
            mostrarErro("Erro ao carregar rubricas: " + e.getMessage());
        }
    }

    private List<TipoRubrica> buscarTiposRubrica() throws SQLException {
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica ORDER BY id ASC";
        List<TipoRubrica> tipos = new ArrayList<>();

        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                tipos.add(new TipoRubrica(
                        rs.getLong("id"),
                        rs.getString("designacao"),
                        rs.getString("descricao")
                ));
            }
        }
        return tipos;
    }

    private List<Rubrica> buscarRubricas(boolean apenasAtivas) throws SQLException {
        String sql = "SELECT r.id, r.nome, r.ativo, "
                + "t.id AS tipo_id, t.designacao AS tipo_designacao, t.descricao AS tipo_descricao "
                + "FROM rubrica r "
                + "INNER JOIN tipo_rubrica t ON r.tipo_rubrica_id = t.id ";
        if (apenasAtivas) {
            sql += "WHERE r.ativo = TRUE ";
        }
        sql += "ORDER BY r.nome ASC";

        List<Rubrica> lista = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                TipoRubrica tipo = new TipoRubrica(
                        rs.getLong("tipo_id"),
                        rs.getString("tipo_designacao"),
                        rs.getString("tipo_descricao")
                );
                lista.add(new Rubrica(
                        rs.getLong("id"),
                        rs.getString("nome"),
                        tipo,
                        rs.getBoolean("ativo")
                ));
            }
        }
        return lista;
    }

    private boolean existeNomeRubrica(String nome, Long ignorarId) throws SQLException {
        String sql = (ignorarId == null)
                ? "SELECT 1 FROM rubrica WHERE LOWER(nome) = LOWER(?) LIMIT 1"
                : "SELECT 1 FROM rubrica WHERE LOWER(nome) = LOWER(?) AND id <> ? LIMIT 1";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, nome);
            if (ignorarId != null) {
                ps.setLong(2, ignorarId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean rubricaEstaEmUso(Long rubricaId) throws SQLException {
        String sqlMovimento = "SELECT 1 FROM movimento WHERE rubrica_id = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sqlMovimento)) {
            ps.setLong(1, rubricaId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return true;
                }
            }
        }

        String sqlLinhaOrcamento = "SELECT 1 FROM linha_orcamento WHERE rubrica_id = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sqlLinhaOrcamento)) {
            ps.setLong(1, rubricaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private String mapearCategoriaSql(TipoRubrica tipo) {
        Objects.requireNonNull(tipo, "O tipo de rubrica e obrigatorio.");
        if (TipoRubrica.RENDIMENTO.equalsIgnoreCase(tipo.getDesignacao())) {
            return "Rendimento";
        }
        return "Despesa";
    }

    private boolean validarLigacao() {
        if (connection == null) {
            mostrarErro("Ligacao a base de dados nao configurada.");
            return false;
        }
        return true;
    }

    private void limparFormulario() {
        txtNome.clear();
        cbTipoRubrica.getSelectionModel().clearSelection();
        tabelaRubricas.getSelectionModel().clearSelection();
        rubricaSelecionada = null;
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
