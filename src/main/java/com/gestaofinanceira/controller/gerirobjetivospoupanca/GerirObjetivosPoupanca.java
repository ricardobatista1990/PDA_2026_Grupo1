package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import com.gestaofinanceira.model.utilizador.Utilizador;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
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

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Controller JavaFX para Gerir Objetivos de Poupanca (D22 / PK5).
 *
 * Trabalha sobre 'objetivo_poupanca' e 'orcamento_anual' via JDBC simples,
 * com eliminacao/reativacao logica atraves da coluna 'ativo' (sem DAO separado).
 *
 * Ponto de integracao previsto: associar ao FXML de gestao de objetivos de poupanca
 * (fx:controller="com.gestaofinanceira.controller.objetivo.GerirObjetivosPoupanca")
 * e abrir/inicializar a partir do menu/ecra de Planeamento ou Orcamentos da aplicacao,
 * injetando o utilizador autenticado via setUtilizadorAtual(Utilizador)
 * e a ligacao via setConnection(Connection).
 */
public class GerirObjetivosPoupanca {

    public record OrcamentoOpcao(Long orcamentoId, Long agregadoId, int ano, String rotulo) {
        @Override
        public String toString() {
            return rotulo;
        }
    }

    public record ObjetivoLinha(
            Long id,
            Long orcamentoAnualId,
            String orcamentoRotulo,
            String descricao,
            double valorAlvo,
            LocalDate prazo,
            boolean ativo
    ) {}

    @FXML
    private ComboBox<OrcamentoOpcao> cbOrcamento;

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
    private TableView<ObjetivoLinha> tabelaObjetivos;

    @FXML
    private TableColumn<ObjetivoLinha, Long> colId;

    @FXML
    private TableColumn<ObjetivoLinha, String> colOrcamento;

    @FXML
    private TableColumn<ObjetivoLinha, String> colDescricao;

    @FXML
    private TableColumn<ObjetivoLinha, Double> colValorAlvo;

    @FXML
    private TableColumn<ObjetivoLinha, LocalDate> colPrazo;

    @FXML
    private TableColumn<ObjetivoLinha, Boolean> colAtivo;

    private final ObservableList<ObjetivoLinha> dadosObjetivos = FXCollections.observableArrayList();
    private Connection connection;
    private Utilizador utilizadorAtual;
    private ObjetivoLinha objetivoSelecionado;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        if (tabelaObjetivos != null) {
            tabelaObjetivos.setItems(dadosObjetivos);
        }

        if (connection != null) {
            carregarOrcamentos();
            carregarObjetivos();
        }
    }

    public void setConnection(Connection connection) {
        this.connection = connection;
        if (cbOrcamento != null && connection != null) {
            carregarOrcamentos();
            carregarObjetivos();
        }
    }

    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
    }

    private void configurarColunas() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().id()));
        }
        if (colOrcamento != null) {
            colOrcamento.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().orcamentoRotulo()));
        }
        if (colDescricao != null) {
            colDescricao.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().descricao()));
        }
        if (colValorAlvo != null) {
            colValorAlvo.setCellValueFactory(cell -> new SimpleDoubleProperty(cell.getValue().valorAlvo()).asObject());
        }
        if (colPrazo != null) {
            colPrazo.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().prazo()));
        }
        if (colAtivo != null) {
            colAtivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().ativo()));
        }
    }

    private void configurarComboBox() {
        if (cbOrcamento == null) {
            return;
        }
        cbOrcamento.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(OrcamentoOpcao item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.rotulo());
            }
        });
        cbOrcamento.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(OrcamentoOpcao item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.rotulo());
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
                    txtDescricao.setText(nova.descricao());
                }
                if (txtValorAlvo != null) {
                    txtValorAlvo.setText(String.valueOf(nova.valorAlvo()));
                }
                if (dpPrazo != null) {
                    dpPrazo.setValue(nova.prazo());
                }
                if (cbOrcamento != null) {
                    for (OrcamentoOpcao op : cbOrcamento.getItems()) {
                        if (op.orcamentoId().equals(nova.orcamentoAnualId())) {
                            cbOrcamento.setValue(op);
                            break;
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
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador("criar objetivos de poupanca");

            OrcamentoOpcao orcamento = cbOrcamento != null ? cbOrcamento.getValue() : null;
            if (orcamento == null || orcamento.orcamentoId() == null) {
                throw new IllegalArgumentException("Seleciona um orcamento anual valido.");
            }

            String descricao = validarDescricao(txtDescricao != null ? txtDescricao.getText() : null);
            BigDecimal valorAlvo = validarValorAlvo(txtValorAlvo != null ? txtValorAlvo.getText() : null);
            LocalDate prazo = validarPrazo(dpPrazo != null ? dpPrazo.getValue() : null);

            String sql = "INSERT INTO objetivo_poupanca (orcamento_anual_id, descricao, valor_alvo, prazo, ativo) "
                    + "VALUES (?, ?, ?, ?, ?)";

            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, orcamento.orcamentoId());
                ps.setString(2, descricao);
                ps.setBigDecimal(3, valorAlvo);
                ps.setDate(4, Date.valueOf(prazo));
                ps.setBoolean(5, true);
                ps.executeUpdate();
            }

            limparFormulario();
            carregarObjetivos();
            mostrarInfo("Objetivo de poupanca criado com sucesso.");
        } catch (SecurityException | IllegalArgumentException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro na base de dados ao criar objetivo: " + e.getMessage());
        }
    }

    @FXML
    public void onEditarObjetivo() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador("editar objetivos de poupanca");

            if (objetivoSelecionado == null || objetivoSelecionado.id() == null) {
                throw new IllegalArgumentException("Seleciona um objetivo na tabela para editar.");
            }

            OrcamentoOpcao orcamento = cbOrcamento != null ? cbOrcamento.getValue() : null;
            if (orcamento == null || orcamento.orcamentoId() == null) {
                throw new IllegalArgumentException("Seleciona um orcamento anual valido.");
            }

            String descricao = validarDescricao(txtDescricao != null ? txtDescricao.getText() : null);
            BigDecimal valorAlvo = validarValorAlvo(txtValorAlvo != null ? txtValorAlvo.getText() : null);
            LocalDate prazo = validarPrazo(dpPrazo != null ? dpPrazo.getValue() : null);

            String sql = "UPDATE objetivo_poupanca "
                    + "SET orcamento_anual_id = ?, descricao = ?, valor_alvo = ?, prazo = ? "
                    + "WHERE id = ?";

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, orcamento.orcamentoId());
                ps.setString(2, descricao);
                ps.setBigDecimal(3, valorAlvo);
                ps.setDate(4, Date.valueOf(prazo));
                ps.setLong(5, objetivoSelecionado.id());
                int afetadas = ps.executeUpdate();
                if (afetadas == 0) {
                    throw new IllegalStateException("Objetivo nao encontrado com o ID " + objetivoSelecionado.id());
                }
            }

            carregarObjetivos();
            mostrarInfo("Objetivo de poupanca atualizado com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro na base de dados ao atualizar objetivo: " + e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador("alterar o estado de objetivos de poupanca");

            if (objetivoSelecionado == null || objetivoSelecionado.id() == null) {
                throw new IllegalArgumentException("Seleciona um objetivo na tabela.");
            }

            boolean novoEstado = !objetivoSelecionado.ativo();
            String sql = "UPDATE objetivo_poupanca SET ativo = ? WHERE id = ?";

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setBoolean(1, novoEstado);
                ps.setLong(2, objetivoSelecionado.id());
                int afetadas = ps.executeUpdate();
                if (afetadas == 0) {
                    throw new IllegalStateException("Objetivo nao encontrado com o ID " + objetivoSelecionado.id());
                }
            }

            carregarObjetivos();
            mostrarInfo(novoEstado ? "Objetivo ativado." : "Objetivo desativado.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro ao alterar estado do objetivo: " + e.getMessage());
        }
    }

    @FXML
    public void onLimpar() {
        limparFormulario();
    }

    private void carregarOrcamentos() {
        if (!validarLigacao()) {
            return;
        }

        String sql = "SELECT oa.id AS orcamento_id, oa.agregado_id, oa.ano, "
                + "CONCAT(a.nome, ' - ', oa.ano) AS rotulo "
                + "FROM orcamento_anual oa "
                + "INNER JOIN agregado a ON oa.agregado_id = a.id "
                + "WHERE oa.ativo = TRUE AND a.ativo = TRUE "
                + "ORDER BY oa.ano DESC, a.nome ASC";

        List<OrcamentoOpcao> opcoes = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                opcoes.add(new OrcamentoOpcao(
                        rs.getLong("orcamento_id"),
                        rs.getLong("agregado_id"),
                        rs.getInt("ano"),
                        rs.getString("rotulo")
                ));
            }
        } catch (SQLException e) {
            mostrarErro("Erro ao carregar orcamentos anuais: " + e.getMessage());
            return;
        }

        if (cbOrcamento != null) {
            cbOrcamento.setItems(FXCollections.observableArrayList(opcoes));
            if (!opcoes.isEmpty() && cbOrcamento.getValue() == null) {
                cbOrcamento.setValue(opcoes.get(0));
            }
        }
    }

    private void carregarObjetivos() {
        if (!validarLigacao()) {
            return;
        }

        boolean mostrarInativos = chkMostrarInativos != null && chkMostrarInativos.isSelected();

        String sql = "SELECT op.id, op.orcamento_anual_id, "
                + "CONCAT(a.nome, ' - ', oa.ano) AS orcamento_rotulo, "
                + "op.descricao, op.valor_alvo, op.prazo, op.ativo "
                + "FROM objetivo_poupanca op "
                + "INNER JOIN orcamento_anual oa ON op.orcamento_anual_id = oa.id "
                + "INNER JOIN agregado a ON oa.agregado_id = a.id ";
        if (!mostrarInativos) {
            sql += "WHERE op.ativo = TRUE ";
        }
        sql += "ORDER BY op.prazo ASC, op.id DESC";

        List<ObjetivoLinha> lista = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Date dataSql = rs.getDate("prazo");
                LocalDate prazo = dataSql != null ? dataSql.toLocalDate() : null;

                lista.add(new ObjetivoLinha(
                        rs.getLong("id"),
                        rs.getLong("orcamento_anual_id"),
                        rs.getString("orcamento_rotulo"),
                        rs.getString("descricao"),
                        rs.getDouble("valor_alvo"),
                        prazo,
                        rs.getBoolean("ativo")
                ));
            }
        } catch (SQLException e) {
            mostrarErro("Erro ao carregar objetivos de poupanca: " + e.getMessage());
            return;
        }

        dadosObjetivos.setAll(lista);
    }

    private void validarSessaoUtilizador(String acao) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        if (utilizadorAtual == null) {
            throw new SecurityException("Sessao invalida: e necessario um utilizador autenticado para " + acao + ".");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }
    }

    private String validarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do objetivo e obrigatoria.");
        }
        String limpa = descricao.trim();
        if (limpa.length() > 255) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de 255 caracteres.");
        }
        return limpa;
    }

    private BigDecimal validarValorAlvo(String textoValor) {
        if (textoValor == null || textoValor.isBlank()) {
            throw new IllegalArgumentException("O valor alvo e obrigatorio.");
        }
        BigDecimal valor;
        try {
            valor = new BigDecimal(textoValor.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("O valor alvo tem de ser um numero valido.");
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }
        return valor;
    }

    private LocalDate validarPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo do objetivo e obrigatorio.");
        }
        return prazo;
    }

    private boolean validarLigacao() {
        if (connection == null) {
            mostrarErro("Ligacao a base de dados nao configurada.");
            return false;
        }
        return true;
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