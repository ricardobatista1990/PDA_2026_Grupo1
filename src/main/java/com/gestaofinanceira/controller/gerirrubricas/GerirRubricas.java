package com.gestaofinanceira.controller.gerirrubricas;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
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
import javafx.scene.control.TextField;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Controller JavaFX para Gerir Rubricas (D04).
 *
 * Estado atual: implementacao em memoria (sem SQL/JDBC nesta fase),
 * com verificacao de permissao administrativa e sem FXML/ligacao a app principal
 * ainda integrada neste PR (entrega parcial enquanto o FXML e a navegacao nao
 * estiverem ligados).
 *
 * Ponto de integracao previsto: associar ao FXML de gestao de rubricas
 * (fx:controller="com.gestaofinanceira.controller.gerirrubrica.GerirRubricas")
 * e abrir/inicializar a partir do menu/ecra de Administracao da aplicacao,
 * injetando o utilizador autenticado via setUtilizadorAtual(Utilizador)
 * (e, numa fase posterior, ligar a camada de servico/persistencia).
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
    private final List<Rubrica> repositorioMemoria = new ArrayList<>();
    private final List<TipoRubrica> tiposDisponiveis = new ArrayList<>();

    private Utilizador utilizadorAtual;
    private Rubrica rubricaSelecionada;
    private long proximoIdTemporario = 1L;

    @FXML
    public void initialize() {
        configurarColunas();
        configurarComboBox();
        configurarSelecaoTabela();
        if (tabelaRubricas != null) {
            tabelaRubricas.setItems(dadosVisiveis);
        }

        inicializarDadosBaseMemoria();
        atualizarTabela();
    }

    /**
     * Ponto de injecao do utilizador autenticado a partir da aplicacao/menu principal.
     */
    public void setUtilizadorAtual(Utilizador utilizadorAtual) {
        this.utilizadorAtual = utilizadorAtual;
    }

    /**
     * Permite injetar ou substituir a lista de tipos de rubrica disponiveis.
     */
    public void setTiposRubrica(List<TipoRubrica> tipos) {
        tiposDisponiveis.clear();
        if (tipos != null) {
            tiposDisponiveis.addAll(tipos);
        }
        if (cbTipoRubrica != null) {
            cbTipoRubrica.setItems(FXCollections.observableArrayList(tiposDisponiveis));
        }
    }

    private void inicializarDadosBaseMemoria() {
        if (tiposDisponiveis.isEmpty()) {
            tiposDisponiveis.add(new TipoRubrica(1L, TipoRubrica.GASTO, "Rubrica de despesas"));
            tiposDisponiveis.add(new TipoRubrica(2L, TipoRubrica.RENDIMENTO, "Rubrica de ganhos"));
        }
        if (cbTipoRubrica != null) {
            cbTipoRubrica.setItems(FXCollections.observableArrayList(tiposDisponiveis));
        }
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

    @FXML
    public void onCarregarRubricas() {
        atualizarTabela();
    }

    @FXML
    public void onCriarRubrica() {
        try {
            validarPermissaoAdministracao("criar rubricas");

            TipoRubrica tipo = cbTipoRubrica != null ? cbTipoRubrica.getValue() : null;
            if (tipo == null) {
                throw new IllegalArgumentException("Seleciona um tipo de rubrica.");
            }

            String nomeTexto = txtNome != null ? txtNome.getText() : null;
            Rubrica nova = new Rubrica(nomeTexto, tipo);

            if (existeNomeDuplicado(nova.getNome(), null)) {
                throw new IllegalArgumentException("Ja existe uma rubrica com esse nome.");
            }

            nova.setId(proximoIdTemporario++);
            nova.setAtivo(true);
            repositorioMemoria.add(nova);

            limparFormulario();
            atualizarTabela();
            mostrarInfo("Rubrica criada com sucesso (em memoria).");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onEditarRubrica() {
        try {
            validarPermissaoAdministracao("editar rubricas");

            if (rubricaSelecionada == null) {
                throw new IllegalArgumentException("Seleciona uma rubrica na tabela para editar.");
            }

            TipoRubrica novoTipo = cbTipoRubrica != null ? cbTipoRubrica.getValue() : null;
            if (novoTipo == null) {
                throw new IllegalArgumentException("Seleciona um tipo de rubrica.");
            }

            String nomeTexto = txtNome != null ? txtNome.getText() : null;
            Rubrica validacao = new Rubrica(nomeTexto, novoTipo);

            if (existeNomeDuplicado(validacao.getNome(), rubricaSelecionada.getId())) {
                throw new IllegalArgumentException("Ja existe outra rubrica com esse nome.");
            }

            rubricaSelecionada.setNome(validacao.getNome());
            rubricaSelecionada.setTipoRubrica(novoTipo);

            atualizarTabela();
            mostrarInfo("Rubrica atualizada com sucesso (em memoria).");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onAlternarAtivo() {
        try {
            validarPermissaoAdministracao("alterar o estado de rubricas");

            if (rubricaSelecionada == null) {
                throw new IllegalArgumentException("Seleciona uma rubrica na tabela.");
            }

            boolean novoEstado = !rubricaSelecionada.isAtivo();
            rubricaSelecionada.setAtivo(novoEstado);

            atualizarTabela();
            mostrarInfo(novoEstado ? "Rubrica ativada (em memoria)." : "Rubrica desativada (em memoria).");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            mostrarErro(e.getMessage());
        }
    }

    @FXML
    public void onLimpar() {
        limparFormulario();
    }

    /**
     * Regra de autorizacao: apenas utilizador autenticado, ativo, nao bloqueado
     * e com tipo de utilizador Administrador pode gerir rubricas.
     */
    private void validarPermissaoAdministracao(String acao) {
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

        TipoUtilizador tipo = utilizadorAtual.getTipoUtilizador();
        boolean ehAdmin = tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());

        if (!ehAdmin) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private boolean existeNomeDuplicado(String nome, Long ignorarId) {
        for (Rubrica r : repositorioMemoria) {
            if (ignorarId != null && ignorarId.equals(r.getId())) {
                continue;
            }
            if (r.getNome().equalsIgnoreCase(nome)) {
                return true;
            }
        }
        return false;
    }

    private void atualizarTabela() {
        boolean mostrarInativas = chkMostrarInativas != null && chkMostrarInativas.isSelected();
        List<Rubrica> filtradas = new ArrayList<>();
        for (Rubrica r : repositorioMemoria) {
            if (mostrarInativas || r.isAtivo()) {
                filtradas.add(r);
            }
        }
        dadosVisiveis.setAll(filtradas);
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
