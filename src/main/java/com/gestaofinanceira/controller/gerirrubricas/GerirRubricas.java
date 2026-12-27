package com.gestaofinanceira.controller.gerirrubricas;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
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
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.util.Objects;

/**
 * Controller JavaFX para Gerir Rubricas (D04).
 *
 * Delega as regras de negocio, autorizacao e lista de rubricas para
 * CatalogoRubricasService, que grava atraves do RubricaDao (nesta fase, RubricaDaoEmMemoria,
 * sem SQL). A tabela mostra copias: qualquer alteracao passa pelo servico.
 *
 * Ponto de integracao previsto: associar ao FXML de gestao de rubricas com
 * fx:controller="com.gestaofinanceira.controller.gerirrubricas.GerirRubricas"
 * e, ao abrir a partir do menu/ecra de Administracao, injetar:
 * <ul>
 *   <li>a sessao do login via setSessao(Sessao): a que AuthService.iniciarSessao devolveu (PK1, PR #44);</li>
 *   <li>o servico partilhado via setServico(CatalogoRubricasService), criado uma vez no arranque com
 *       new CatalogoRubricasService(authService, new RubricaDaoEmMemoria(), tiposDeRubrica),
 *       usando o mesmo authService do ecra de login.</li>
 * </ul>
 * O controller nunca constroi identidades: o servico confirma que a sessao e a sessao ativa.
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

    private final ObservableList<Rubrica> dadosVisiveis = FXCollections.observableArrayList();

    private CatalogoRubricasService servico;
    private Sessao sessao;
    private Rubrica rubricaSelecionada;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        configurarFiltroInativas();
        if (tabelaRubricas != null) {
            tabelaRubricas.setItems(dadosVisiveis);
        }
    }

    /** Sessao devolvida por AuthService.iniciarSessao (PK1, PR #44). */
    public void setSessao(Sessao sessao) {
        this.sessao = sessao;
    }

    public void setServico(CatalogoRubricasService servico) {
        this.servico = Objects.requireNonNull(servico, "O serviço de categorias é obrigatório.");
        if (cbTipoRubrica != null) {
            cbTipoRubrica.setItems(FXCollections.observableArrayList(servico.getTiposCatalogo()));
        }
        atualizarTabela();
    }

    private void configurarColunas() {
        if (colId != null) {
            colId.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getId()));
        }
        if (colNome != null) {
            colNome.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getNome()));
        }
        if (colTipo != null) {
            colTipo.setCellValueFactory(cell -> new SimpleStringProperty(
                    cell.getValue().getTipoRubrica() != null ? cell.getValue().getTipoRubrica().getDesignacao() : ""
            ));
        }
        if (colCategoria != null) {
            colCategoria.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getCategoria()));
        }
        if (colAtivo != null) {
            colAtivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().isAtivo()));
        }
    }

    private void configurarComboBox() {
        if (cbTipoRubrica == null) {
            return;
        }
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
        if (tabelaRubricas == null) {
            return;
        }
        tabelaRubricas.getSelectionModel().selectedItemProperty().addListener((obs, antiga, nova) -> {
            rubricaSelecionada = nova;
            if (nova != null) {
                if (txtNome != null) {
                    txtNome.setText(nova.getNome());
                }
                if (cbTipoRubrica != null) {
                    cbTipoRubrica.setValue(nova.getTipoRubrica());
                }
            }
        });
    }

    private void configurarFiltroInativas() {
        if (chkMostrarInativas != null) {
            chkMostrarInativas.selectedProperty().addListener((obs, antiga, nova) -> atualizarTabela());
        }
    }

    @FXML
    public void onCarregarRubricas() {
        atualizarTabela();
        if (lblMensagem != null) {
            lblMensagem.setText("Lista de categorias atualizada (" + dadosVisiveis.size() + ").");
        }
    }

    @FXML
    public void onCriarRubrica() {
        try {
            exigirServico();
            servico.validarPermissaoAdministrador(sessao, "criar categorias");

            TipoRubrica tipo = cbTipoRubrica != null ? cbTipoRubrica.getValue() : null;
            String nomeTexto = txtNome != null ? txtNome.getText() : null;

            servico.criar(sessao, nomeTexto, tipo);

            limparFormulario();
            atualizarTabela();
            mostrarInfo("Categoria criada com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException | DaoException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onEditarRubrica() {
        try {
            exigirServico();
            servico.validarPermissaoAdministrador(sessao, "editar categorias");

            if (rubricaSelecionada == null) {
                throw new IllegalArgumentException("Seleciona uma categoria na tabela para editar.");
            }

            TipoRubrica novoTipo = cbTipoRubrica != null ? cbTipoRubrica.getValue() : null;
            String nomeTexto = txtNome != null ? txtNome.getText() : null;

            servico.editar(sessao, rubricaSelecionada, nomeTexto, novoTipo);

            atualizarTabela();
            mostrarInfo("Categoria atualizada com sucesso.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException | DaoException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        try {
            exigirServico();
            servico.validarPermissaoAdministrador(sessao, "alterar o estado de categorias");

            if (rubricaSelecionada == null) {
                throw new IllegalArgumentException("Seleciona uma categoria na tabela.");
            }

            // Usa a copia devolvida: ao atualizar a tabela, a selecao (e rubricaSelecionada) pode ficar vazia.
            Rubrica atualizada = servico.alternarAtivo(sessao, rubricaSelecionada);

            atualizarTabela();
            mostrarInfo(atualizada.isAtivo() ? "Categoria ativada." : "Categoria desativada.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException | DaoException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onLimpar() {
        limparFormulario();
        if (lblMensagem != null) {
            lblMensagem.setText("");
        }
    }

    private void exigirServico() {
        if (servico == null) {
            throw new IllegalStateException("O ecrã ainda não foi ligado ao serviço de categorias.");
        }
    }

    private void atualizarTabela() {
        if (servico == null) {
            return;
        }
        boolean mostrarInativas = chkMostrarInativas != null && chkMostrarInativas.isSelected();
        try {
            dadosVisiveis.setAll(servico.listar(mostrarInativas));
        } catch (DaoException e) {
            mostrarErro("Não foi possível carregar as categorias. " + e.getMessage());
        }
    }

    private void limparFormulario() {
        if (txtNome != null) {
            txtNome.clear();
        }
        if (cbTipoRubrica != null) {
            cbTipoRubrica.getSelectionModel().clearSelection();
        }
        if (tabelaRubricas != null) {
            tabelaRubricas.getSelectionModel().clearSelection();
        }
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