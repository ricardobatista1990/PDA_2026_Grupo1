package com.gestaofinanceira.controller.ajudaesuporte;

import com.gestaofinanceira.model.utilizador.TipoUtilizador;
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
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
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
 * Controller JavaFX para Ajuda e Suporte (D26 / PK9).
 *
 * Consulta e gere categorias de ajuda ('categoria_ajuda') e perguntas frequentes
 * ('pergunta_frequente') via JDBC simples, com eliminacao/reativacao logica
 * atraves da coluna 'ativo'.
 *
 * Ponto de integracao previsto: associar ao FXML de Ajuda e Suporte
 * (fx:controller="com.gestaofinanceira.controller.ajuda.AjudaESuporte")
 * e abrir/inicializar a partir do menu/ecra principal ou de ajuda da aplicacao,
 * injetando o utilizador autenticado via setUtilizadorAtual(Utilizador)
 * e a ligacao via setConnection(Connection).
 */
public class AjudaESuporte {

    public record CategoriaOpcao(Long id, String nome, Long categoriaPaiId, boolean ativo) {
        @Override
        public String toString() {
            return nome;
        }
    }

    public record FaqLinha(
            Long id,
            Long categoriaAjudaId,
            String categoriaNome,
            String pergunta,
            String resposta,
            boolean ativo
    ) {}

    @FXML
    private ComboBox<CategoriaOpcao> cbCategoria;

    @FXML
    private TextField txtPesquisa;

    @FXML
    private TextField txtPergunta;

    @FXML
    private TextArea txtResposta;

    @FXML
    private CheckBox chkMostrarInativas;

    @FXML
    private Label lblMensagem;

    @FXML
    private TableView<FaqLinha> tabelaFaqs;

    @FXML
    private TableColumn<FaqLinha, Long> colId;

    @FXML
    private TableColumn<FaqLinha, String> colCategoria;

    @FXML
    private TableColumn<FaqLinha, String> colPergunta;

    @FXML
    private TableColumn<FaqLinha, Boolean> colAtivo;

    private final ObservableList<FaqLinha> dadosFaqs = FXCollections.observableArrayList();
    private Connection connection;
    private Utilizador utilizadorAtual;
    private FaqLinha faqSelecionada;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        if (tabelaFaqs != null) {
            tabelaFaqs.setItems(dadosFaqs);
        }

        if (connection != null) {
            carregarCategorias();
            carregarFaqs();
        }
    }

    public void setConnection(Connection connection) {
        this.connection = connection;
        if (cbCategoria != null && connection != null) {
            carregarCategorias();
            carregarFaqs();
        }
    }

    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
    }

    private void configurarColunas() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().id()));
        }
        if (colCategoria != null) {
            colCategoria.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().categoriaNome()));
        }
        if (colPergunta != null) {
            colPergunta.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().pergunta()));
        }
        if (colAtivo != null) {
            colAtivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().ativo()));
        }
    }

    private void configurarComboBox() {
        if (cbCategoria == null) {
            return;
        }
        cbCategoria.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(CategoriaOpcao item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.nome());
            }
        });
        cbCategoria.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(CategoriaOpcao item, boolean empty) {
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
                    txtPergunta.setText(nova.pergunta());
                }
                if (txtResposta != null) {
                    txtResposta.setText(nova.resposta());
                }
                if (cbCategoria != null) {
                    for (CategoriaOpcao op : cbCategoria.getItems()) {
                        if (op.id() != null && op.id().equals(nova.categoriaAjudaId())) {
                            cbCategoria.setValue(op);
                            break;
                        }
                    }
                }
            }
        });
    }

    @FXML
    public void onPesquisar() {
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
    public void onCriarFaq() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador("criar perguntas frequentes");
            validarPermissaoAdministrador("criar perguntas frequentes");

            CategoriaOpcao categoria = cbCategoria != null ? cbCategoria.getValue() : null;
            if (categoria == null || categoria.id() == null) {
                throw new IllegalArgumentException("Seleciona uma categoria de ajuda valida.");
            }

            String pergunta = validarPergunta(txtPergunta != null ? txtPergunta.getText() : null);
            String resposta = validarResposta(txtResposta != null ? txtResposta.getText() : null);

            String sql = "INSERT INTO pergunta_frequente (categoria_ajuda_id, pergunta, resposta, ativo) "
                    + "VALUES (?, ?, ?, ?)";

            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, categoria.id());
                ps.setString(2, pergunta);
                ps.setString(3, resposta);
                ps.setBoolean(4, true);
                ps.executeUpdate();
            }

            limparFormulario();
            carregarFaqs();
            mostrarInfo("Pergunta frequente criada com sucesso.");
        } catch (SecurityException | IllegalArgumentException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro na base de dados ao criar pergunta frequente: " + e.getMessage());
        }
    }

    @FXML
    public void onEditarFaq() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador("editar perguntas frequentes");
            validarPermissaoAdministrador("editar perguntas frequentes");

            if (faqSelecionada == null || faqSelecionada.id() == null) {
                throw new IllegalArgumentException("Seleciona uma pergunta na tabela para editar.");
            }

            CategoriaOpcao categoria = cbCategoria != null ? cbCategoria.getValue() : null;
            if (categoria == null || categoria.id() == null) {
                throw new IllegalArgumentException("Seleciona uma categoria de ajuda valida.");
            }

            String pergunta = validarPergunta(txtPergunta != null ? txtPergunta.getText() : null);
            String resposta = validarResposta(txtResposta != null ? txtResposta.getText() : null);

            String sql = "UPDATE pergunta_frequente "
                    + "SET categoria_ajuda_id = ?, pergunta = ?, resposta = ? "
                    + "WHERE id = ?";

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, categoria.id());
                ps.setString(2, pergunta);
                ps.setString(3, resposta);
                ps.setLong(4, faqSelecionada.id());
                int afetadas = ps.executeUpdate();
                if (afetadas == 0) {
                    throw new IllegalStateException("Pergunta frequente nao encontrada com o ID " + faqSelecionada.id());
                }
            }

            carregarFaqs();
            mostrarInfo("Pergunta frequente atualizada com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro na base de dados ao atualizar pergunta frequente: " + e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        if (!validarLigacao()) {
            return;
        }

        try {
            validarSessaoUtilizador("alterar o estado de perguntas frequentes");
            validarPermissaoAdministrador("alterar o estado de perguntas frequentes");

            if (faqSelecionada == null || faqSelecionada.id() == null) {
                throw new IllegalArgumentException("Seleciona uma pergunta na tabela.");
            }

            boolean novoEstado = !faqSelecionada.ativo();
            String sql = "UPDATE pergunta_frequente SET ativo = ? WHERE id = ?";

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setBoolean(1, novoEstado);
                ps.setLong(2, faqSelecionada.id());
                int afetadas = ps.executeUpdate();
                if (afetadas == 0) {
                    throw new IllegalStateException("Pergunta frequente nao encontrada com o ID " + faqSelecionada.id());
                }
            }

            carregarFaqs();
            mostrarInfo(novoEstado ? "Pergunta frequente ativada." : "Pergunta frequente desativada.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        } catch (SQLException e) {
            mostrarErro("Erro ao alterar estado da pergunta frequente: " + e.getMessage());
        }
    }

    private void carregarCategorias() {
        if (!validarLigacao()) {
            return;
        }

        String sql = "SELECT id, nome, categoria_pai_id, ativo "
                + "FROM categoria_ajuda "
                + "WHERE ativo = TRUE "
                + "ORDER BY nome ASC";

        List<CategoriaOpcao> categorias = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long paiVal = rs.getLong("categoria_pai_id");
                Long categoriaPaiId = rs.wasNull() ? null : paiVal;

                categorias.add(new CategoriaOpcao(
                        rs.getLong("id"),
                        rs.getString("nome"),
                        categoriaPaiId,
                        rs.getBoolean("ativo")
                ));
            }
        } catch (SQLException e) {
            mostrarErro("Erro ao carregar categorias de ajuda: " + e.getMessage());
            return;
        }

        if (cbCategoria != null) {
            cbCategoria.setItems(FXCollections.observableArrayList(categorias));
        }
    }

    private void carregarFaqs() {
        if (!validarLigacao()) {
            return;
        }

        boolean mostrarInativas = chkMostrarInativas != null && chkMostrarInativas.isSelected();
        CategoriaOpcao categoriaFiltro = cbCategoria != null ? cbCategoria.getValue() : null;
        String termoPesquisa = txtPesquisa != null && txtPesquisa.getText() != null
                ? txtPesquisa.getText().trim()
                : "";

        StringBuilder sql = new StringBuilder(
                "SELECT pf.id, pf.categoria_ajuda_id, ca.nome AS categoria_nome, "
                        + "pf.pergunta, pf.resposta, pf.ativo "
                        + "FROM pergunta_frequente pf "
                        + "INNER JOIN categoria_ajuda ca ON pf.categoria_ajuda_id = ca.id "
                        + "WHERE 1=1 "
        );

        List<Object> parametros = new ArrayList<>();

        if (!mostrarInativas) {
            sql.append("AND pf.ativo = TRUE AND ca.ativo = TRUE ");
        }

        if (categoriaFiltro != null && categoriaFiltro.id() != null) {
            sql.append("AND pf.categoria_ajuda_id = ? ");
            parametros.add(categoriaFiltro.id());
        }

        if (!termoPesquisa.isEmpty()) {
            sql.append("AND (LOWER(pf.pergunta) LIKE LOWER(?) OR LOWER(pf.resposta) LIKE LOWER(?)) ");
            String padrao = "%" + termoPesquisa + "%";
            parametros.add(padrao);
            parametros.add(padrao);
        }

        sql.append("ORDER BY pf.id ASC");

        List<FaqLinha> lista = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parametros.size(); i++) {
                Object param = parametros.get(i);
                if (param instanceof Long l) {
                    ps.setLong(i + 1, l);
                } else if (param instanceof String s) {
                    ps.setString(i + 1, s);
                }
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new FaqLinha(
                            rs.getLong("id"),
                            rs.getLong("categoria_ajuda_id"),
                            rs.getString("categoria_nome"),
                            rs.getString("pergunta"),
                            rs.getString("resposta"),
                            rs.getBoolean("ativo")
                    ));
                }
            }
        } catch (SQLException e) {
            mostrarErro("Erro ao carregar perguntas frequentes: " + e.getMessage());
            return;
        }

        dadosFaqs.setAll(lista);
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

    private void validarPermissaoAdministrador(String acao) {
        TipoUtilizador tipo = utilizadorAtual.getTipoUtilizador();
        boolean ehAdmin = tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());

        if (!ehAdmin) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private String validarPergunta(String pergunta) {
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("A pergunta e obrigatoria.");
        }
        String limpa = pergunta.trim();
        if (limpa.length() > 500) {
            throw new IllegalArgumentException("A pergunta nao pode ter mais de 500 caracteres.");
        }
        return limpa;
    }

    private String validarResposta(String resposta) {
        if (resposta == null || resposta.isBlank()) {
            throw new IllegalArgumentException("A resposta e obrigatoria.");
        }
        return resposta.trim();
    }

    private boolean validarLigacao() {
        if (connection == null) {
            mostrarErro("Ligacao a base de dados nao configurada.");
            return false;
        }
        return true;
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
