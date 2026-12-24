package com.gestaofinanceira.view;

import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.AlertaLinha;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.controller.analise.IndicadorRubrica;
import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.alertas.CorSemaforo;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.controller.gerirobjetivospoupanca.ObjetivosPoupancaService;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.controller.gerirrubricas.CatalogoRubricasService;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.lerpdf.LeituraFatura;
import com.gestaofinanceira.service.exportarmovimentos.ExportarMovimentosService;
import com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.TextArea;
import com.gestaofinanceira.service.RegistoMovimento;
import com.gestaofinanceira.service.validarnif.NifPt;
import com.gestaofinanceira.service.validarnif.NifService;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class MovimentosController {
    private static final Locale PORTUGAL = Locale.forLanguageTag("pt-PT");
    private static final int MOVIMENTOS_POR_PAGINA = 50;
    private static final String TODOS = "Todos os períodos";
    private static final String MES = "Este mês";
    private static final String TRIMESTRE = "Últimos 3 meses";
    private static final String ANO = "Este ano";

    private final ContaController conta;
    private final List<Movimento> movimentos = new ArrayList<>();
    private final List<FechoMensal> fechos = new ArrayList<>();
    private final ConsultaMovimentoService consulta = new ConsultaMovimentoService();
    private final ExportarMovimentosService exportacao = new ExportarMovimentosService(consulta);
    private final AnaliseService analise = new AnaliseService();
    private final AlertaService alertas = new AlertaService();
    private Membro partilhado;

    private long contexto;

    void selecionarAgregado(Membro membro) {
        contexto++;
        limparSelecao();
        partilhado = membro;
    }

    boolean gestorAtual() {
        if (conta.usaPersistencia() && partilhado == null && !conta.temPessoal()) return false;
        var atual = membro();
        return atual.isAtivo() && PapelAgregado.GESTOR.equalsIgnoreCase(atual.getPapelAgregado().getDesignacao());
    }

    Membro partilhado() {
        return partilhado;
    }

    private record Catalogos(List<Rubrica> rubricas, List<Periodicidade> periodos, List<Membro> destinos,
                             Periodos bloqueios) {}

    private record Periodos(Agregado grupo, List<FechoMensal> fechos, List<OrcamentoAnual> planos) {}

    private Periodos lerPeriodos(Agregado grupo) {
        return new Periodos(grupo, servicos().fechoDao.listarPorAgregado(grupo.getId()),
                servicos().orcamentos.consultarOrcamentos(grupo.getId()));
    }

    private static final String SEM_REPETICAO = "Não se repete";
    private String avisoRegisto;
    private Movimento selecionado;
    private String notaSelecionada = "";
    private boolean selecionadoDividido;
    private boolean editar;
    private Rascunho rascunho;
    private LeituraFatura leitura;

    private record Rascunho(Movimento original, Membro destino, String tipo, Rubrica rubrica, String descricao, String valor,
                            String nomeComercial, String data, boolean necessaria, boolean dividir, String metodo,
                            String frequencia, String fim, FornecedorView.Dados fornecedor, java.nio.file.Path pdf, String nota, boolean faturaAplicada,
                            boolean consultarNif, String indicioRubrica, boolean rubricaAutomatica) {
    }

    MovimentosController(ContaController conta) {
        this.conta = conta;
    }

    boolean temSelecao() {
        return selecionado != null;
    }

    void limparSelecao() {
        avisoRegisto = null;
        selecionado = null;
        notaSelecionada = "";
        selecionadoDividido = false;
        editar = false;
        rascunho = null;
        leitura = null;
    }

    boolean usaPersistencia() {
        return conta.usaPersistencia();
    }

    com.gestaofinanceira.service.AuthService autenticacao() {
        return conta.autenticacao();
    }

    ServicosMySql servicos() {
        return conta.servicos();
    }

    Membro membro() {
        if (conta.usaPersistencia()) {
            return partilhado == null ? conta.membroPersistido() : partilhado;
        }
        var utilizador = conta.sessao().orElseThrow().getUtilizador();
        return conta.autenticacao().listarMembros().stream()
                .filter(m -> m.getUtilizador() == utilizador && m.isAtivo())
                .findFirst().orElseThrow(() -> new IllegalStateException("A conta não tem participação ativa."));
    }

    List<Movimento> movimentosPessoais() {
        var agregado = membro().getAgregado();
        if (conta.usaPersistencia()) {
            return servicos().movimentoDao.listarPorAgregado(agregado.getId());
        }
        return movimentos.stream().filter(movimento -> movimento.getAgregado() == agregado).toList();
    }

    List<FechoMensal> fechosPessoais() {
        var agregado = membro().getAgregado();
        if (conta.usaPersistencia()) {
            return servicos().fechoDao.listarPorAgregado(agregado.getId());
        }
        return fechos.stream().filter(fecho -> fecho.getAgregado() == agregado).toList();
    }

    void acrescentarFecho(FechoMensal fecho) {
        fechos.add(fecho);
    }

    private MovimentoService servico() {
        if (conta.usaPersistencia()) {
            return servicos().movimentos;
        }
        return new MovimentoService(conta.autenticacao(), conta.autenticacao().listarMembros(), fechosPessoais());
    }

    private List<Membro> participacoesLocais() {
        return conta.usaPersistencia() ? List.of() : conta.autenticacao().listarMembros();
    }

    String nomeContexto(Membro destino) {
        return nomeContexto(destino.getAgregado());
    }

    String nomeContexto(Agregado agregado) {
        if (conta.usaPersistencia() && conta.temPessoal()
                && conta.membroPersistido().getAgregado().getId().equals(agregado.getId())) {
            return "Pessoal · " + conta.sessao().orElseThrow().getUtilizador().getNome();
        }
        return agregado.getNome();
    }

    void ligarHistorico(BorderPane vista, Consumer<String> navegar) {
        limparSelecao();
        long pedido = contexto;
        var participacao = membro();
        var participacoes = participacoesLocais();
        ControlosView.carregarPagina(vista, () -> consultar(participacao, participacoes, new FiltroMovimentos()),
                lista -> {
                    if (pedido == contexto) mostrarHistorico(vista, navegar, participacao, participacoes, lista);
                });
    }

    private void mostrarHistorico(BorderPane vista, Consumer<String> navegar, Membro participacao,
                                  List<Membro> participacoes, List<Movimento> disponiveis) {
        texto(vista, "page-subtitle", conta.usaPersistencia() ? "Histórico de movimentos · " + nomeContexto(participacao) : "Movimentos introduzidos nesta execução");
        long pedido = contexto;
        TextField pesquisa = (TextField) vista.lookup("#movement-search");
        ComboBox<String> periodo = escolha(vista, "movement-period-filter");
        ComboBox<Rubrica> categoria = escolha(vista, "movement-category-filter");
        Label estado = (Label) vista.lookup("#movement-history-status");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        periodo.getItems().setAll(TODOS, MES, TRIMESTRE, ANO, FiltrosHistorico.INTERVALO);
        periodo.setValue(TODOS);
        prepararRubricas(categoria, "Todas as rubricas");
        categoria.getItems().add(null);
        categoria.getItems().addAll(disponiveis.stream().map(Movimento::getRubrica).distinct().toList());
        var extras = new FiltrosHistorico((VBox) vista.lookup(".filter-panel"), periodo, disponiveis);
        Runnable filtrar = () -> {
            try {
                var filtro = filtro(periodo.getValue(), categoria.getValue(), pesquisa.getText(), extras);
                ControlosView.executarConta(vista, null, estado, () -> consultar(participacao, participacoes, filtro),
                        lista -> { if (pedido == contexto) apresentarHistorico(vista, lista, navegar); });
            } catch (IllegalArgumentException erro) {
                estado.setText(erro.getMessage());
            }
        };
        extras.ligar(pesquisa, periodo, categoria, filtrar);
        ControlosView.acao(botao(vista, "movement-filter"), filtrar);
        Button exportar = botao(vista, "movement-export");
        exportar.setText("Exportar CSV");
        ControlosView.acao(exportar, () -> {
            FiltroMovimentos filtro;
            try {
                filtro = filtro(periodo.getValue(), categoria.getValue(), pesquisa.getText(), extras);
            } catch (IllegalArgumentException erro) {
                estado.setText(erro.getMessage());
                return;
            }
            ControlosView.executarConta(vista, exportar, estado, () -> conta.usaPersistencia()
                    ? servicos().exportarMovimentos
                        .exportar(participacao.getAgregado().getId(), filtro)
                    : exportacao.exportar(participacao, participacoes, movimentos, filtro), resultado -> {
                if (pedido != contexto) return;
                apresentarHistorico(vista, ordenarHistorico(resultado.getMovimentos()), navegar);
                estado.setText("");
                if (resultado.isVazio()) {
                    estado.setText("O filtro atual não tem movimentos para exportar.");
                    return;
                }
                var seletor = new FileChooser();
                seletor.setTitle("Exportar movimentos filtrados");
                seletor.setInitialFileName("movimentos.csv");
                seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Ficheiro CSV", "*.csv"));
                var destino = seletor.showSaveDialog(vista.getScene().getWindow());
                if (destino != null) {
                    ControlosView.executar(vista, exportar, estado,
                            () -> exportacao.guardar(resultado, destino.toPath()),
                            ficheiro -> estado.setText("Exportação guardada em " + ficheiro.getFileName() + "."));
                }
            });
        });
        apresentarHistorico(vista, disponiveis, navegar);
    }

    /** Agrupa o resultado completo do filtro antes da paginação. */
    private void graficoHistorico(VBox painel, List<Movimento> lista) {
        painel.getChildren().clear();
        painel.setManaged(!lista.isEmpty());
        painel.setVisible(!lista.isEmpty());
        if (lista.isEmpty()) return;

        // O histórico chega ordenado do movimento mais recente para o mais antigo.
        var inicio = YearMonth.from(lista.get(lista.size() - 1).getDataDocumento());
        var fim = YearMonth.from(lista.get(0).getDataDocumento());
        boolean dias = inicio.equals(fim);
        boolean anos = fim.isAfter(inicio.plusMonths(11));
        var formato = DateTimeFormatter.ofPattern(anos ? "uuuu" : dias ? "dd MMM" : "MMM yy", PORTUGAL);
        var totais = new java.util.TreeMap<LocalDate, BigDecimal[]>();
        for (var movimento : lista) {
            var data = movimento.getDataDocumento();
            if (anos) data = data.withDayOfYear(1);
            else if (!dias) data = data.withDayOfMonth(1);
            var par = totais.computeIfAbsent(data, d -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            int indice = TipoRubrica.RENDIMENTO.equals(tipo(movimento)) ? 0 : 1;
            par[indice] = par[indice].add(movimento.getValor());
        }

        var eixo = new NumberAxis();
        eixo.setMinorTickVisible(false);
        var grafico = new BarChart<String, Number>(new CategoryAxis(), eixo);
        grafico.setAnimated(false);
        grafico.setPrefHeight(196);
        grafico.setMaxWidth(Math.max(320, totais.size() * 120));
        painel.setAlignment(Pos.CENTER);
        grafico.setMinSize(0, 180);
        grafico.setCategoryGap(totais.size() > 12 ? 4 : 12);
        grafico.setBarGap(2);
        grafico.getStyleClass().add("margem-chart");
        grafico.setAccessibleText("Rendimentos e gastos filtrados por " + (anos ? "ano" : dias ? "dia" : "mês"));
        for (int i = 0; i < 2; i++) {
            var serie = new XYChart.Series<String, Number>();
            serie.setName(i == 0 ? "Rendimentos" : "Gastos");
            for (var total : totais.entrySet()) {
                serie.getData().add(new XYChart.Data<>(total.getKey().format(formato), total.getValue()[i]));
            }
            grafico.getData().add(serie);
            for (var ponto : serie.getData()) {
                ControlosView.detalhe(ponto.getNode(), serie.getName() + " · " + ponto.getXValue()
                        + " · " + moeda((BigDecimal) ponto.getYValue()));
            }
        }
        painel.getChildren().add(grafico);
    }

    /** O contador e o CSV usam a lista inteira. Só desenhamos as linhas da página escolhida. */
    private void apresentarHistorico(BorderPane vista, List<Movimento> lista, Consumer<String> navegar) {
        texto(vista, "movement-count", String.valueOf(lista.size()));
        graficoHistorico((VBox) vista.lookup("#movement-plot"), lista);
        VBox linhas = (VBox) vista.lookup("#movement-rows");
        HBox barra = (HBox) vista.lookup("#movement-pages");
        barra.getChildren().clear();
        barra.setVisible(lista.size() > MOVIMENTOS_POR_PAGINA);
        barra.setManaged(barra.isVisible());
        if (!barra.isVisible()) {
            preencherLinhas(linhas, lista, navegar, "history-row");
            return;
        }

        var anterior = new Button("Anterior");
        var seguinte = new Button("Seguinte");
        var pagina = new ComboBox<String>();
        pagina.setAccessibleText("Página do histórico");
        pagina.getStyleClass().add("soft-field");
        anterior.getStyleClass().add("outline-button");
        seguinte.getStyleClass().add("outline-button");
        var formato = DateTimeFormatter.ofPattern("MMM uuuu", PORTUGAL);
        for (int i = 0; i < lista.size(); i += MOVIMENTOS_POR_PAGINA) {
            int numero = pagina.getItems().size() + 1;
            pagina.getItems().add("Pág. " + numero + " · " + lista.get(i).getDataDocumento().format(formato));
        }
        barra.getChildren().addAll(anterior, pagina, seguinte);
        var selecao = pagina.getSelectionModel();
        anterior.setOnAction(e -> selecao.selectPrevious());
        seguinte.setOnAction(e -> selecao.selectNext());
        selecao.selectedIndexProperty().addListener((obs, antigo, atual) -> {
            if (atual.intValue() < 0) return;
            int inicio = atual.intValue() * MOVIMENTOS_POR_PAGINA;
            int fim = Math.min(inicio + MOVIMENTOS_POR_PAGINA, lista.size());
            anterior.setDisable(inicio == 0);
            seguinte.setDisable(fim == lista.size());
            preencherLinhas(linhas, lista.subList(inicio, fim), navegar, "history-row");
        });
        selecao.selectFirst();
    }

    private FiltroMovimentos filtro(String periodo, Rubrica categoria, String pesquisa, FiltrosHistorico extras) {
        YearMonth mes = YearMonth.now();
        var filtro = extras.ler(FiltrosHistorico.INTERVALO.equals(periodo)).rubrica(categoria).pesquisa(pesquisa);
        return switch (periodo) {
            case MES -> filtro.periodo(mes.atDay(1), mes.atEndOfMonth());
            case TRIMESTRE -> filtro.periodo(mes.minusMonths(2).atDay(1), mes.atEndOfMonth());
            case ANO -> filtro.periodo(mes.withMonth(1).atDay(1), mes.withMonth(12).atEndOfMonth());
            default -> filtro;
        };
    }

    private List<Movimento> consultar(Membro participacao, List<Membro> participacoes, FiltroMovimentos filtro) {
        var resultado = conta.usaPersistencia()
                ? servicos().consultas.consultar(participacao.getAgregado().getId(),
                    filtro.getInicio(), filtro.getFim(), filtro.getRubrica(), filtro.getFornecedor(), filtro.getAutor(),
                    filtro.getTipo(), filtro.getNecessario(), filtro.getPesquisa())
                : consulta.consultar(participacao, participacoes, movimentos, filtro.getInicio(), filtro.getFim(),
                    filtro.getRubrica(), filtro.getFornecedor(), filtro.getAutor(),
                    filtro.getTipo(), filtro.getNecessario(), filtro.getPesquisa());
        return ordenarHistorico(resultado);
    }

    private List<Movimento> ordenarHistorico(List<Movimento> resultado) {
        return resultado.stream().sorted(Comparator.comparing(Movimento::getDataDocumento)
                        .thenComparing(Movimento::getDataRegisto).reversed()).toList();
    }

    // O formulário aceita apenas datas representáveis numa coluna DATE do MySQL.
    static boolean dataValida(LocalDate dia) {
        return dia != null && dia.getYear() >= 1000 && dia.getYear() <= 9999;
    }

    private static boolean excedeLimite(String campo) {
        String texto = campo == null ? "" : campo.trim();
        return texto.codePointCount(0, texto.length()) > 255;
    }

    record Revisao(String grupo, String tipo, String rubrica, String descricao, String valor,
                           LocalDate dia, String divisao, boolean recorrente, boolean podeRepetir) {}

    static boolean reverMovimento(BorderPane vista, Revisao dados, CheckBox necessaria,
                                  ComboBox<String> frequencia, DatePicker fim) {
        var aviso = new Alert(Alert.AlertType.CONFIRMATION);
        ControlosView.prepararConfirmacao(vista, aviso, dados.divisao() == null ? "Confirmar e guardar" : "Continuar para divisão");
        aviso.setTitle("Rever movimento");
        aviso.setHeaderText(null);
        var painel = aviso.getDialogPane();
        painel.setPrefWidth(480);
        ((Button) painel.lookupButton(ButtonType.CANCEL)).setText("Voltar a editar");
        var titulo = new Label(dados.tipo() + " · " + dados.valor());
        titulo.getStyleClass().add("section-title");
        var data = dados.dia().format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        var corpo = new VBox(12, titulo, ControlosView.linhaValores(dados.grupo(), data),
                ControlosView.mensagem(dados.descricao().strip() + " · " + dados.rubrica()));
        var marca = new CheckBox("Despesa necessária");
        var repetir = new ComboBox<String>();
        var limite = new DatePicker();
        if (TipoRubrica.GASTO.equals(dados.tipo())) {
            if (dados.podeRepetir()) {
                repetir.getItems().setAll(frequencia.getItems());
                repetir.setValue(frequencia.getValue());
                repetir.setAccessibleText("Recorrência");
                repetir.getStyleClass().add("soft-field");
                limite.setConverter(fim.getConverter());
                limite.setValue(fim.getConverter().fromString(fim.getEditor().getText()));
                limite.setPromptText("Data de fim");
                limite.setAccessibleText("Data de fim da série");
                limite.getStyleClass().add("soft-field");
                limite.setMinWidth(0);
                limite.visibleProperty().bind(repetir.valueProperty().isNotEqualTo(SEM_REPETICAO));
                limite.managedProperty().bind(limite.visibleProperty());
                var erro = ControlosView.mensagem("");
                erro.managedProperty().bind(erro.textProperty().isNotEmpty());
                corpo.getChildren().addAll(new Label("Recorrência"), new HBox(8, repetir, limite), erro);
                painel.lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
                    if (SEM_REPETICAO.equals(repetir.getValue())) return;
                    var ate = limite.getConverter().fromString(limite.getEditor().getText());
                    if (!dataValida(ate) || ate.isBefore(dados.dia())) {
                        ControlosView.erro(erro, "Indica uma data de fim igual ou posterior à do movimento.");
                        e.consume();
                    } else limite.setValue(ate);
                });
            } else {
                corpo.getChildren().add(ControlosView.linhaValores("Recorrência",
                        dados.recorrente() ? "Ocorrência de uma série" : SEM_REPETICAO));
            }
            marca.setSelected(necessaria.isSelected());
            var classificacao = ControlosView.mensagem("");
            classificacao.textProperty().bind(javafx.beans.binding.Bindings.when(marca.selectedProperty())
                    .then("Será registada como necessária.").otherwise("Será registada como supérflua."));
            corpo.getChildren().addAll(marca, classificacao);
        }
        if (dados.divisao() != null) corpo.getChildren().add(ControlosView.mensagem("Partilha · " + dados.divisao()));
        painel.setContent(corpo);
        if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return false;
        if (dados.podeRepetir()) {
            frequencia.setValue(repetir.getValue());
            fim.setValue(limite.getValue());
            fim.getEditor().setText(limite.getConverter().toString(limite.getValue()));
        }
        necessaria.setSelected(marca.isSelected());
        return true;
    }

    private List<Membro> destinosDespesa() {
        if (conta.usaPersistencia()) return servicos().agregados().destinosDeDespesa();
        var utilizador = conta.sessao().orElseThrow().getUtilizador();
        return participacoesLocais().stream().filter(m -> m.getUtilizador() == utilizador
                && m.isAtivo() && m.getAgregado().isAtivo()).toList();
    }

    private boolean pessoal(Membro destino) {
        return !conta.usaPersistencia() || conta.temPessoal()
                && conta.membroPersistido().getAgregado().getId().equals(destino.getAgregado().getId());
    }

    void ligarFormulario(BorderPane vista, Consumer<String> navegar) {
        ligarFormulario(vista, navegar, documento -> documento.escolherParaLeitura(vista));
    }

    void ligarFormulario(BorderPane vista, Consumer<String> navegar,
                         java.util.function.Function<DocumentoView, java.nio.file.Path> escolher) {
        long pedido = contexto;
        var ativo = membro();
        Rascunho anterior = rascunho;
        var inicial = anterior != null && anterior.destino() != null ? anterior.destino() : ativo;
        Movimento original = anterior != null ? anterior.original() : editar ? selecionado : null;
        rascunho = null;
        leitura = null;
        editar = false;
        texto(vista, "page-title", original == null ? "Registar movimento" : "Editar movimento");
        texto(vista, "page-subtitle", conta.usaPersistencia() ? nomeContexto(inicial) + " · Confirma a data do documento."
                : "Os movimentos são mantidos em memória até fechares a aplicação.");
        var documento = new DocumentoView(vista, conta, original, anterior == null ? null : anterior.pdf());

        var opcoes = (javafx.scene.control.TitledPane) vista.lookup("#movement-options");
        var conteudo = opcoes.getContent();
        var dividir = (CheckBox) conteudo.lookup("#movement-share-toggle");
        @SuppressWarnings("unchecked")
        var metodo = (ComboBox<String>) conteudo.lookup("#movement-split");
        dividir.setSelected(false);
        metodo.disableProperty().bind(dividir.selectedProperty().not());
        opcoes.setDisable(!conta.usaPersistencia() || original != null);

        metodo.getItems().setAll("Divisão igual", "Por percentagem");
        metodo.setValue("Divisão igual");
        conteudo.lookup("#movement-visible").setDisable(true);
        var nota = (TextArea) vista.lookup("#movement-note");
        nota.setDisable(!conta.usaPersistencia());
        nota.setText(anterior != null ? anterior.nota() : original != null ? notaSelecionada : "");

        @SuppressWarnings("unchecked")
        var frequencia = (ComboBox<String>) conteudo.lookup("#movement-recurrence");
        var fim = (DatePicker) conteudo.lookup("#movement-end-date");
        ValidacaoCampos.configurarData(conteudo, "movement-end-date", null);
        for (var no : fim.getParent().getChildrenUnmodifiable()) {
            if (no instanceof Label rotulo && rotulo.getText().startsWith("Data de fim")) {
                rotulo.setText("Data de fim da série");
            }
        }
        var periodos = new ArrayList<Periodicidade>();
        frequencia.getItems().setAll(SEM_REPETICAO);
        frequencia.setValue(SEM_REPETICAO);
        fim.setDisable(true);
        frequencia.valueProperty().addListener((obs, antes, agora) -> {
            boolean repetir = !SEM_REPETICAO.equals(agora);
            fim.setDisable(!repetir);
            dividir.setDisable(repetir);
        });
        dividir.selectedProperty().addListener((obs, antes, agora) -> frequencia.setDisable(agora));
        var data = (DatePicker) vista.lookup("#movement-date");
        data.setValue(original == null ? null : original.getDataDocumento());
        data.setPromptText("Selecionar data");
        data.setAccessibleText("Data do documento, dia, mês e ano");
        ControlosView.acao(botao(vista, "movement-today"), () -> {
            var hoje = LocalDate.now();
            data.setValue(hoje);
            data.getEditor().setText(data.getConverter().toString(hoje));
            data.getStyleClass().remove("input-invalid");
        });
        var descricao = (TextField) vista.lookup("#movement-description");
        var valor = (TextField) vista.lookup("#movement-amount");
        var comercial = (TextField) vista.lookup("#movement-commercial-name");
        var necessario = (CheckBox) vista.lookup("#movement-necessary");
        ComboBox<String> tipo = escolha(vista, "movement-type");
        ComboBox<Membro> destino = escolha(vista, "movement-destination");
        var linhaDestino = vista.lookup("#movement-destination-row");
        var novaDespesa = tipo.valueProperty().isEqualTo(TipoRubrica.GASTO)
                .and(javafx.beans.binding.Bindings.createBooleanBinding(() -> original == null));
        linhaDestino.visibleProperty().bind(novaDespesa);
        linhaDestino.managedProperty().bind(novaDespesa);
        destino.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Membro m) {
                if (m == null) return "";
                return nomeContexto(m);
            }
            public Membro fromString(String nome) { return null; }
        });
        if (anterior != null) destino.setValue(anterior.destino());
        var faltaDestino = novaDespesa.and(destino.valueProperty().isNull());
        dividir.getParent().disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                () -> !novaDespesa.get() || destino.getValue() == null || pessoal(destino.getValue())
                        || !conta.adulto(), novaDespesa, destino.valueProperty()));
        dividir.getParent().disabledProperty().addListener((o, antes, agora) -> {
            if (agora && dividir.getParent().isDisable()) dividir.setSelected(false);
        });
        ComboBox<Rubrica> rubrica = escolha(vista, "movement-rubric");
        prepararRubricas(rubrica, "Selecionar rubrica");
        rubrica.disableProperty().bind(tipo.valueProperty().isNull());
        necessario.visibleProperty().bind(tipo.valueProperty().isEqualTo(TipoRubrica.GASTO));
        necessario.managedProperty().bind(necessario.visibleProperty());
        var guardar = botao(vista, "movement-save");
        var estado = (Label) vista.lookup("#movement-form-status");
        var bloqueio = (Label) vista.lookup("#movement-locked");
        bloqueio.managedProperty().bind(bloqueio.visibleProperty());
        var periodosLidos = new javafx.beans.property.SimpleObjectProperty<Periodos>();
        Runnable mostrarBloqueio = () -> {
            var texto = data.getEditor().getText();
            var periodosAtuais = periodosLidos.get();
            if (periodosAtuais == null) {
                bloqueio.setVisible(false);
                return;
            }
            var grupo = periodosAtuais.grupo();
            LocalDate indicada;
            try {
                indicada = data.getConverter().fromString(texto);
            } catch (java.time.DateTimeException invalida) {
                indicada = null;
            }
            boolean origem = original != null && !servicos().fechos.podeAlterar(grupo, original.getDataDocumento(),
                    periodosAtuais.fechos(), periodosAtuais.planos());
            boolean fechado = indicada != null && !servicos().fechos.podeAlterar(grupo, indicada,
                    periodosAtuais.fechos(), periodosAtuais.planos());
            bloqueio.setText((origem ? "O período de origem está fechado." : "O período da data indicada está fechado.")
                    + " Confirma a data do documento ou consulta o gestor. Os dados ficam no formulário.");
            bloqueio.setVisible(origem || fechado);
        };
        if (conta.usaPersistencia()) data.getEditor().textProperty().addListener((o, antes, texto) -> mostrarBloqueio.run());
        var categorias = new ArrayList<Rubrica>();
        Runnable filtrar = () -> {
            String designacao = tipo.getValue();
            rubrica.getItems().setAll(categorias.stream()
                    .filter(r -> r.getTipoRubrica().getDesignacao().equals(designacao)).toList());
            rubrica.setValue(null);
        };
        opcoes.setDisable(tipo.getValue() == null || !conta.usaPersistencia() || original != null);
        tipo.setOnAction(e -> {
            filtrar.run();
            boolean rendimento = TipoRubrica.RENDIMENTO.equals(tipo.getValue());
            if (rendimento) {
                dividir.setSelected(false);
                frequencia.setValue(SEM_REPETICAO);
            }
            opcoes.setDisable(rendimento || !conta.usaPersistencia() || original != null);
        });
        if (original != null) {
            tipo.setValue(tipo(original));
            descricao.setText(original.getDescricao());
            valor.setText(original.getValor().toPlainString().replace('.', ','));
            comercial.setText(original.getNomeComercial());
            necessario.setSelected(original.isNecessario());
            guardar.setText("Rever alterações");
        }
        if (anterior != null) {
            tipo.setValue(anterior.tipo());
            descricao.setText(anterior.descricao());
            valor.setText(anterior.valor());
            comercial.setText(anterior.nomeComercial());
            if (!anterior.data().isBlank()) data.setValue(data.getConverter().fromString(anterior.data()));
            data.getEditor().setText(anterior.data());
            necessario.setSelected(anterior.necessaria());
            dividir.setSelected(anterior.dividir());
            metodo.setValue(anterior.metodo());
        }
        if (original != null && selecionadoDividido) {
            valor.setText(original.getValor().toPlainString().replace('.', ','));
            valor.setEditable(false);
            tipo.setDisable(true);
            texto(vista, "page-subtitle", nomeContexto(ativo) + " · Uma despesa dividida mantém o tipo e o valor total.");
        }
        var fornecedor = new FornecedorView(vista, conta, inicial, original, rubrica);
        destino.valueProperty().addListener((obs, antes, agora) ->
                fornecedor.mudarDestino(agora == null ? ativo : agora));
        tipo.valueProperty().addListener((obs, antes, agora) -> {
            if (!TipoRubrica.GASTO.equals(agora)) destino.setValue(null);
        });
        if (anterior != null) fornecedor.preencher(anterior.fornecedor());
        var ler = botao(vista, "movement-pdf");
        ler.setOnAction(evento -> {
            var ficheiro = escolher.apply(documento);
            if (ficheiro != null) {
                var antesDaLeitura = new Rascunho(original, destino.getValue(), tipo.getValue(), rubrica.getValue(),
                        descricao.getText(), valor.getText(), comercial.getText(),
                        data.getEditor().getText(), necessario.isSelected(), dividir.isSelected(), metodo.getValue(),
                        frequencia.getValue(), fim.getEditor().getText(), fornecedor.dados(), documento.ficheiro(), nota.getText(), false, false, null, fornecedor.temRubricaAutomatica());
                // O rascunho tem de continuar a corresponder ao formulário durante a leitura.
                ControlosView.executarConta(vista, ler, estado, () -> LeituraFatura.lerFatura(ficheiro), resultado -> {
                    if (pedido != contexto) return;
                    rascunho = antesDaLeitura;
                    leitura = resultado;
                    navegar.accept("ocr-preview");
                });
            }
        });
        ControlosView.acao(guardar, () -> {
            try {
                if (tipo.getValue() == null) {
                    tipo.requestFocus();
                    throw new IllegalArgumentException("Seleciona o tipo de movimento.");
                }
                if (faltaDestino.get()) {
                    destino.requestFocus();
                    throw new IllegalArgumentException("Escolhe o agregado da despesa antes de continuar.");
                }
                BigDecimal montante = new BigDecimal(valor.getText().replace(',', '.'));
                // O DatePicker pode ter texto ainda por confirmar quando o botão é premido.
                LocalDate dia = data.isEditable() ? data.getConverter().fromString(data.getEditor().getText()) : data.getValue();
                if (!dataValida(dia)) {
                    data.requestFocus();
                    throw new IllegalArgumentException("Indica uma data válida entre os anos 1000 e 9999 ou usa Hoje.");
                }
                if (rubrica.getValue() == null) {
                    rubrica.requestFocus();
                    throw new IllegalArgumentException("Seleciona a rubrica.");
                }
                if (montante.signum() <= 0 || montante.scale() > 2 || descricao.getText().isBlank()) {
                    throw new IllegalArgumentException("Indica uma descrição e um valor positivo com até duas casas decimais.");
                }
                if (montante.compareTo(new BigDecimal("9999999999.99")) > 0) {
                    throw new IllegalArgumentException("O valor máximo é 9 999 999 999,99 €.");
                }
                if (excedeLimite(descricao.getText()) || excedeLimite(comercial.getText())) {
                    throw new IllegalArgumentException("A descrição e o nome comercial podem ter até 255 caracteres cada.");
                }
                var servico = servico();
                avisoRegisto = null;
                var dados = fornecedor.dados();
                if (pedido != contexto) throw new IllegalStateException("O agregado mudou. Abre o formulário no agregado pretendido.");
                var participante = novaDespesa.get() ? destino.getValue() : ativo;
                var grupo = participante.getAgregado();
                Runnable assumirDestino = () -> {
                    if (original == null && conta.usaPersistencia()) {
                        partilhado = pessoal(participante) ? null : participante;
                    }
                };
                var categoria = rubrica.getValue();
                var nome = descricao.getText();
                var estabelecimento = comercial.getText();
                String textoNota = nota.getText().strip();
                String alteracaoNota = textoNota.equals(original == null ? "" : notaSelecionada) ? null : textoNota;
                boolean partilha = novaDespesa.get() && !pessoal(participante) && dividir.isSelected();
                boolean gasto = TipoRubrica.GASTO.equals(tipo.getValue());
                boolean permiteSerie = gasto && original == null && !opcoes.isDisabled() && !partilha;
                if (permiteSerie && documento.ficheiro() != null && !SEM_REPETICAO.equals(frequencia.getValue())) {
                    throw new IllegalArgumentException("Retira o PDF e anexa-o ao editar a ocorrência a que pertence.");
                }
                var revisao = new Revisao(nomeContexto(participante), tipo.getValue(), categoria.getNome(), nome,
                        moeda(montante), dia, partilha ? metodo.getValue() : null,
                        original != null && original.getDespesaRecorrente() != null, permiteSerie && documento.ficheiro() == null);
                if (!reverMovimento(vista, revisao, necessario, frequencia, fim)) return;
                boolean essencial = gasto && necessario.isSelected();
                if (revisao.podeRepetir() && !SEM_REPETICAO.equals(frequencia.getValue())) {
                    LocalDate ate = fim.getValue();
                    var periodo = periodos.stream().filter(p -> p.getDesignacao().equals(frequencia.getValue()))
                            .findFirst().orElseThrow(() -> new IllegalArgumentException("Escolhe uma periodicidade disponível."));
                    ControlosView.executarConta(vista, guardar, estado, () ->
                            RegistoMovimento.serieComNota(textoNota, () -> dados.registar(servicos().faturas, grupo.getId(), associado ->
                                    servico.registarSerie(grupo, categoria, montante, nome, estabelecimento,
                                            essencial, periodo.getId(), dia, ate, LocalDate.now(), servicos().recorrencias, associado))), serie -> {
                        if (pedido != contexto) return;
                        assumirDestino.run();
                        selecionado = serie.get(0);
                        if (selecionado.isVisivel()) {
                            navegar.accept("movimento-detalhe");
                        } else {
                            var aviso = new Alert(Alert.AlertType.INFORMATION,
                                    "Série guardada. A primeira ocorrência ficará visível em " + dia + ".");
                            aviso.initOwner(vista.getScene().getWindow());
                            aviso.showAndWait();
                            navegar.accept("movements");
                        }
                    });
                    return;
                }
                Consumer<Movimento> abrirDetalhe = guardado -> {
                    if (pedido != contexto) return;
                    assumirDestino.run();
                    selecionado = guardado;
                    navegar.accept("movimento-detalhe");
                };
                if (partilha) {
                    boolean igual = "Divisão igual".equals(metodo.getValue());
                    ControlosView.executarConta(vista, guardar, estado, () ->
                            servicos().agregados()
                                    .consultarAgregadoPersistido(grupo.getId()), detalhe -> {
                        if (pedido != contexto) return;
                        var escolha = DivisaoView.escolher(vista, detalhe.getMembrosAtivos(), igual);
                        if (escolha == null) return;
                        ControlosView.executarConta(vista, guardar, estado, () -> {
                            var movimento = RegistoMovimento.comNota(alteracaoNota, () -> documento.guardar(() ->
                                dados.registar(servicos().faturas, grupo.getId(), associado -> igual
                                        ? servico.registarDespesaDivididaPorIgual(grupo, categoria, montante, dia, nome,
                                                estabelecimento, essencial, associado, escolha.pessoas())
                                        : servico.registarDespesaDividida(grupo, categoria, montante, dia, nome,
                                                estabelecimento, essencial, associado, escolha.percentagens())).movimento()));
                            avisoRegisto = AvisosFinanceiros.divisao(movimento);
                            return movimento;
                        }, abrirDetalhe);
                    });
                } else if (original == null && conta.usaPersistencia()) {
                    ControlosView.executarConta(vista, guardar, estado, () -> RegistoMovimento.comNota(alteracaoNota, () -> documento.guardar(() -> {
                        var resultado = dados.registar(servicos().faturas, grupo.getId(), associado ->
                                servico.registarMovimentoComAlerta(grupo, categoria, montante, dia, nome,
                                        estabelecimento, essencial, associado));
                        avisoRegisto = resultado.mensagem();
                        return resultado.movimento();
                    })), abrirDetalhe);
                } else if (original == null) {
                    var novo = servico.registarMovimento(grupo, categoria, montante, dia, nome, estabelecimento, essencial);
                    movimentos.add(novo);
                    abrirDetalhe.accept(novo);
                } else if (!conta.usaPersistencia()) {
                    abrirDetalhe.accept(servico.alterarMovimento(original, categoria, montante, dia, nome, estabelecimento, essencial));
                } else {
                    String notaOriginal = notaSelecionada;
                    ControlosView.executarConta(vista, guardar, estado, () -> RegistoMovimento.comNota(alteracaoNota, notaOriginal, () -> documento.guardar(() ->
                            servico.alterarMovimento(original, categoria, montante, dia, nome, estabelecimento, essencial))),
                            abrirDetalhe);
                }
            } catch (com.gestaofinanceira.dao.DaoException erro) {
                estado.setText("Não foi possível guardar. Confirma a ligação e tenta novamente.");
            } catch (NumberFormatException erro) {
                estado.setText("Indica um valor válido em euros.");
                valor.requestFocus();
            } catch (java.time.DateTimeException erro) {
                estado.setText("Indica uma data válida.");
            } catch (IllegalArgumentException | IllegalStateException | SecurityException erro) {
                estado.setText(erro.getMessage());
            }
        });
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        guardar.setDisable(true);
        boolean carregarPeriodos = conta.usaPersistencia() && original == null;
        var escolhido = destino.getValue();
        ControlosView.carregarPagina(vista, () -> new Catalogos(catalogo().listar(false),
                carregarPeriodos ? servicos().periodicidadeDao.listarTodos() : List.of(),
                original == null ? destinosDespesa() : List.of(),
                conta.usaPersistencia() ? lerPeriodos(inicial.getAgregado()) : null), catalogos -> {
            if (pedido != contexto) return;
            destino.getItems().setAll(catalogos.destinos());
            destino.setValue(catalogos.destinos().stream().filter(m -> escolhido != null &&
                    (m == escolhido || m.getId() != null && m.getId().equals(escolhido.getId())))
                    .findFirst().orElse(null));
            if (conta.usaPersistencia()) {
                periodosLidos.set(catalogos.bloqueios());
                mostrarBloqueio.run();
                destino.valueProperty().addListener((obs, antes, agora) -> {
                    var alvo = agora == null ? ativo : agora;
                    texto(vista, "page-subtitle", nomeContexto(alvo) + " · Confirma a data do documento.");
                    if (periodosLidos.get() != null && periodosLidos.get().grupo().getId().equals(alvo.getAgregado().getId())) return;
                    periodosLidos.set(null);
                    mostrarBloqueio.run();
                    ControlosView.carregar(vista, estado, () -> lerPeriodos(alvo.getAgregado()), lidos -> {
                        if (pedido != contexto || destino.getValue() != agora) return;
                        periodosLidos.set(lidos);
                        mostrarBloqueio.run();
                    });
                });
            }
            periodos.addAll(catalogos.periodos());
            frequencia.getItems().addAll(periodos.stream().map(Periodicidade::getDesignacao).toList());
            if (anterior != null) {
                if (frequencia.getItems().contains(anterior.frequencia())) frequencia.setValue(anterior.frequencia());
                fim.getEditor().setText(anterior.fim());
            }
            categorias.addAll(catalogos.rubricas());
            filtrar.run();
            var anteriorRubrica = anterior != null ? anterior.rubrica() : original != null ? original.getRubrica() : null;
            if (anteriorRubrica != null) {
                rubrica.getItems().stream().filter(anteriorRubrica::equals).findFirst().ifPresent(rubrica::setValue);
            }
            if (categorias.isEmpty()) estado.setText("O catálogo não tem rubricas ativas.");
            guardar.setDisable(categorias.isEmpty());
            if (anterior != null && original == null && conta.usaPersistencia()
                    && (anterior.consultarNif() || (anterior.faturaAplicada() && TipoRubrica.GASTO.equals(tipo.getValue())))) {
                fornecedor.consultarFatura(anterior.consultarNif(), anterior.indicioRubrica());
            }
        });
    }

    boolean temFaturaParaRever() {
        return leitura != null && rascunho != null;
    }

    void ligarLeitura(BorderPane vista, Consumer<String> navegar) {
        var data = (DatePicker) vista.lookup("#ocr-date");
        var descricao = (TextField) vista.lookup("#ocr-description");
        var valor = (TextField) vista.lookup("#ocr-amount");
        var fornecedor = (TextField) vista.lookup("#ocr-supplier");
        var estado = (Label) vista.lookup("#ocr-status");
        var participante = rascunho.destino() == null ? membro() : rascunho.destino();
        texto(vista, "page-subtitle", nomeContexto(participante) + " · Revê a fatura antes de aplicar.");
        texto(vista, "ocr-source", leitura.isManual() ? "Sem QR fiscal válido. Preenche os campos manualmente."
                : "Confere o documento. Podes corrigir os dados antes de aplicar.");
        var dataAnterior = rascunho.data().isBlank() ? null : data.getConverter().fromString(rascunho.data());
        data.setValue(dataAnterior == null ? leitura.getData() : dataAnterior);
        if (dataAnterior != null || !rascunho.valor().isBlank() || !rascunho.nomeComercial().isBlank()) {
            var aplicar = new Button("Usar a data e o valor do QR fiscal");
            aplicar.setWrapText(true);
            aplicar.getStyleClass().add("text-link");
            aplicar.setOnAction(e -> {
                if (leitura.getData() != null) data.setValue(leitura.getData());
                if (leitura.getTotal() != null && valor.isEditable())
                    valor.setText(leitura.getTotal().toPlainString().replace('.', ','));
                if (leitura.getNomeComercial() != null) fornecedor.setText(leitura.getNomeComercial());
            });
            if (!leitura.isManual()) {
                var painel = (VBox) estado.getParent();
                painel.getChildren().add(2, aplicar);
                texto(vista, "ocr-source", "Mantivemos os campos já preenchidos. Confirma se correspondem a esta fatura.");
            }
        }
        descricao.setText(rascunho.descricao());
        valor.setText(rascunho.valor());
        if (rascunho.valor().isBlank() && leitura.getTotal() != null)
            valor.setText(leitura.getTotal().toPlainString().replace('.', ','));
        if (rascunho.original() != null && selecionadoDividido) {
            valor.setText(rascunho.valor());
            valor.setEditable(false);
            texto(vista, "page-subtitle", nomeContexto(membro()) + " · O total da despesa dividida mantém-se após a leitura.");
        }
        fornecedor.setText(!rascunho.nomeComercial().isBlank() || leitura.getNomeComercial() == null ? rascunho.nomeComercial() : leitura.getNomeComercial());
        estado.setText(leitura.isManual() ? "" : "Confirma a data e o total em euros lidos do QR fiscal.");
        var campoNif = new TextField(leitura.getNif() == null ? "" : leitura.getNif());
        var usarNif = new CheckBox();
        if (conta.usaPersistencia() && rascunho.original() == null) {
            if (rascunho.fornecedor().vazio() || campoNif.getText().equals(rascunho.fornecedor().nif())) {
                campoNif.setId("ocr-nif");
                campoNif.setPromptText("NIF do fornecedor");
                campoNif.getStyleClass().add("soft-field");
                usarNif.setId("ocr-use-nif");
                usarNif.setWrapText(true);
                Runnable atualizar = () -> {
                    boolean empresa = NifPt.empresa(campoNif.getText());
                    usarNif.setSelected(empresa);
                    usarNif.setText(empresa ? "Consultar no nif.pt e classificar o gasto ao aplicar"
                            : "Procurar nos fornecedores ao aplicar");
                };
                atualizar.run();
                campoNif.textProperty().addListener((obs, antigo, novo) -> atualizar.run());
                var rotulo = new Label("NIF do fornecedor");
                rotulo.getStyleClass().addAll("caption", "muted");
                var painelNif = (VBox) fornecedor.getParent();
                painelNif.getChildren().addAll(rotulo, campoNif, usarNif);
            } else {
                estado.setText("Mantêm-se os dados do fornecedor já preenchidos no formulário.");
            }
        }
        ControlosView.acao(botao(vista, "ocr-apply"), () -> {
            String dia = data.getEditor().getText();
            if (!dia.isBlank() && data.getConverter().fromString(dia) == null) {
                estado.setText("Indica uma data válida.");
                return;
            }
            String nif = java.util.Objects.toString(NifService.limpar(campoNif.getText()), "");
            boolean editavel = campoNif.getId() != null && (usarNif.isSelected() || !nif.equals(leitura.getNif()));
            if (editavel && !nif.isBlank() && !NifService.isNifPortuguesValido(nif)) {
                estado.setText("Confirma os nove algarismos do NIF do fornecedor.");
                return;
            }
            var dados = editavel && !nif.equals(rascunho.fornecedor().nif())
                    ? new FornecedorView.Dados(nif, "", "") : rascunho.fornecedor();
            String tipoFatura = rascunho.tipo() == null && usarNif.isSelected() && NifPt.empresa(nif) ? TipoRubrica.GASTO : rascunho.tipo();
            rascunho = new Rascunho(rascunho.original(), rascunho.destino(), tipoFatura, rascunho.rubricaAutomatica() ? null : rascunho.rubrica(),
                    descricao.getText(), valor.getText().isBlank() ? rascunho.valor() : valor.getText(),
                    fornecedor.getText().isBlank() ? rascunho.nomeComercial() : fornecedor.getText(),
                    dia.isBlank() ? rascunho.data() : dia, rascunho.necessaria(), rascunho.dividir(), rascunho.metodo(),
                    rascunho.frequencia(), rascunho.fim(), dados, rascunho.pdf(), rascunho.nota(), true, usarNif.isSelected(), null, false);
            leitura = null;
            navegar.accept("registar-movimento");
        });
    }

    void ligarDetalhe(BorderPane vista, Consumer<String> navegar) {
        if (conta.usaPersistencia()) {
            var consultaMySql = servicos().consultas;
            Long grupo = membro().getAgregado().getId();
            Long id = selecionado.getId();
            ControlosView.carregarPagina(vista, () -> consultaMySql.consultarInformacao(grupo, id),
                    dados -> mostrarDetalhe(vista, navegar, dados));
        } else {
            consulta.consultarJustificacoes(membro(), participacoesLocais(), selecionado, List.of());
            mostrarDetalhe(vista, navegar, null);
        }
    }

    private void mostrarDetalhe(BorderPane vista, Consumer<String> navegar, ConsultaMovimentoService.InformacaoMovimento informacao) {
        if (informacao != null) {
            selecionado = informacao.movimento();
            selecionadoDividido = informacao.dividida();
            notaSelecionada = informacao.nota();
            texto(vista, "movement-detail-sharing", informacao.dividida() ? "Partilhada" : "Não partilhada");
            String anexo = informacao.documento();
            texto(vista, "movement-detail-document", anexo);
            if (!"Sem anexo".equals(anexo)) DocumentoView.ligarAbertura(vista, servicos().faturas, selecionado);
            var notas = (VBox) vista.lookup("#movement-detail-alerts");
            var titulo = new Label("Alertas e justificações");
            titulo.getStyleClass().add("section-title");
            notas.getChildren().setAll(titulo);
            if (notaSelecionada != null && !notaSelecionada.isBlank()) notas.getChildren().add(ControlosView.mensagem("Nota · " + notaSelecionada));
            if (avisoRegisto != null && !avisoRegisto.isBlank()) {
                var data = selecionado.getDataRegisto().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"));
                notas.getChildren().add(ControlosView.mensagem(data + " · " + avisoRegisto));
            }
            for (var nota : informacao.justificacoes()) {
                String data = nota.getData() == null ? "Data indisponível"
                        : nota.getData().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"));
                notas.getChildren().add(ControlosView.mensagem(data + " · " + nota.getMotivoJustificacao().getDesignacao()
                        + (nota.getNota() == null ? "" : " · " + nota.getNota())));
            }
            if (notas.getChildren().size() == 1) notas.getChildren().add(
                    ControlosView.mensagem("Sem justificações registadas. Os alertas são apresentados no registo."));
            informacao.parcela().ifPresent(parcela -> {
                var resumo = ControlosView.mensagem("A minha parcela · " + moeda(parcela.valor()) + " · "
                        + parcela.percentagem().stripTrailingZeros().toPlainString().replace('.', ',')
                        + "% · " + parcela.estado());
                resumo.setId("movement-detail-parcel");
                notas.getChildren().add(resumo);
            });
        }
        texto(vista, "page-subtitle", nomeContexto(selecionado.getAgregado()));
        texto(vista, "movement-detail-name", selecionado.getDescricao());
        texto(vista, "movement-detail-author", "Autor · " + selecionado.getUtilizador().getNome());
        var comercial = selecionado.getNomeComercial();
        if (comercial != null && !comercial.isBlank()) {
            mostrarDado(vista, "movement-detail-commercial", "Nome comercial · " + comercial);
        }
        var fornecedor = selecionado.getFornecedor();
        if (fornecedor != null) {
            if (comercial == null || comercial.isBlank()) {
                mostrarDado(vista, "movement-detail-commercial", "Fornecedor · " + fornecedor.getDenominacao());
            }
            mostrarDado(vista, "movement-detail-supplier", "NIF · " + fornecedor.getNif());
        }
        texto(vista, "movement-detail-type", tipo(selecionado));
        texto(vista, "movement-detail-date", selecionado.getDataDocumento().format(DateTimeFormatter.ofPattern("dd/MM/uuuu")));
        texto(vista, "movement-detail-category", selecionado.getRubrica().getNome());
        Label montante = (Label) vista.lookup("#movement-detail-amount");
        montante.setText(moeda(selecionado.getValor()));
        montante.getStyleClass().removeAll("negative", "positive");
        montante.getStyleClass().add(TipoRubrica.RENDIMENTO.equals(tipo(selecionado)) ? "positive" : "negative");
        var estadoDocumento = (Label) vista.lookup("#movement-document-status");
        estadoDocumento.managedProperty().bind(estadoDocumento.textProperty().isNotEmpty());
        texto(vista, "movement-detail-status", conta.usaPersistencia() ? "" : "As alterações ficam em memória.");
        var estadoMovimento = (Label) vista.lookup("#movement-detail-status");
        estadoMovimento.managedProperty().bind(estadoMovimento.textProperty().isNotEmpty());
        avisoRegisto = null;
        if (conta.usaPersistencia()) ligarJustificacao(vista, navegar);
        if (conta.usaPersistencia() && !MovimentoService.autorOuGestor(membro(), selecionado)) {
            botao(vista, "movement-edit").setDisable(true);
            botao(vista, "movement-remove").setDisable(true);
            texto(vista, "movement-detail-status", "Só o autor ou o gestor pode editar ou eliminar este movimento.");
            return;
        }
        if (selecionado.getFechoMensal() != null && selecionado.getFechoMensal().isBloqueado()) {
            botao(vista, "movement-edit").setDisable(true);
            botao(vista, "movement-remove").setDisable(true);
            texto(vista, "movement-detail-status", "O mês está fechado. O movimento não pode ser alterado.");
            return;
        }
        if (conta.usaPersistencia() && selecionado.getDespesaRecorrente() != null) {
            ligarSerie(vista, navegar);
        }
        if (!conta.usaPersistencia()) {
            ((VBox) vista.lookup("#movement-detail-alerts")).getChildren().setAll(
                    ControlosView.mensagem("Alertas indisponíveis para os movimentos desta execução."));
        }
        ControlosView.acao(botao(vista, "movement-edit"), () -> {
            editar = true;
            navegar.accept("registar-movimento");
        });
        var remover = botao(vista, "movement-remove");
        ControlosView.acao(remover, () -> {
            var eliminar = new ButtonType("Eliminar movimento");
            var aviso = new Alert(Alert.AlertType.CONFIRMATION,
                    "Este movimento deixa de aparecer no histórico e nos totais. O registo fica inativo.",
                    ButtonType.CANCEL, eliminar);
            aviso.initOwner(vista.getScene().getWindow());
            aviso.setHeaderText("Eliminar «" + selecionado.getDescricao() + "»?");
            var cancelar = (Button) aviso.getDialogPane().lookupButton(ButtonType.CANCEL);
            cancelar.setText("Cancelar");
            cancelar.setDefaultButton(true);
            ((Button) aviso.getDialogPane().lookupButton(eliminar)).setDefaultButton(false);
            if (aviso.showAndWait().orElse(ButtonType.CANCEL) == eliminar) {
                var movimento = selecionado;
                var estado = (Label) vista.lookup("#movement-detail-status");
                ControlosView.executarConta(vista, remover, estado, () -> {
                    servico().eliminarMovimento(movimento);
                    return true;
                }, resultado -> navegar.accept("movements"));
            }
        });
    }

    private void mostrarDado(BorderPane vista, String id, String conteudo) {
        var campo = (Label) vista.lookup("#" + id);
        campo.setText(conteudo);
        campo.setVisible(true);
        campo.setManaged(true);
    }

    private void ligarJustificacao(BorderPane vista, Consumer<String> navegar) {
        var painel = (VBox) vista.lookup("#movement-detail-alerts");
        var estado = (Label) vista.lookup("#movement-detail-status");
        var adicionar = new Button("Justificar movimento");
        adicionar.getStyleClass().add("outline-button");
        painel.getChildren().add(adicionar);
        var movimento = selecionado;
        ControlosView.acao(adicionar, () -> ControlosView.executar(vista, adicionar, estado,
                () -> servicos().motivoDao.listarTodos(),
                motivos -> mostrarJustificacao(vista, adicionar, movimento, motivos, navegar)));
    }

    private void mostrarJustificacao(BorderPane vista, Button adicionar, Movimento movimento,
            List<com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao> motivos, Consumer<String> navegar) {
        var painel = (VBox) vista.lookup("#movement-detail-alerts");
        var estado = (Label) vista.lookup("#movement-detail-status");
        if (motivos.isEmpty()) {
            estado.setText("Não há motivos de justificação no catálogo.");
            return;
        }
        var escolha = new ComboBox<String>();
        escolha.setId("justification-reason");
        escolha.setPromptText("Escolher motivo");
        escolha.getStyleClass().add("soft-field");
        motivos.forEach(m -> escolha.getItems().add(m.getDesignacao()));
        var nota = new TextField();
        nota.setId("justification-note");
        nota.setPromptText("Nota (opcional)");
        nota.getStyleClass().add("soft-field");
        var guardar = new Button("Guardar justificação");
        guardar.getStyleClass().add("action-button");
        var formulario = new VBox(8, ControlosView.mensagem("Motivo da justificação"), escolha, nota);
        var cancelar = ControlosView.botao("Cancelar", () -> {
            painel.getChildren().remove(formulario);
            adicionar.setDisable(false);
            adicionar.requestFocus();
        });
        formulario.getChildren().add(new FlowPane(8, 8, cancelar, guardar));
        painel.getChildren().add(formulario);
        adicionar.setDisable(true);
        escolha.requestFocus();
        ControlosView.acao(guardar, () -> {
            int indice = escolha.getSelectionModel().getSelectedIndex();
            if (indice < 0) {
                estado.setText("Escolhe um motivo.");
                return;
            }
            var texto = nota.getText();
            var motivo = motivos.get(indice);
            var servico = new com.gestaofinanceira.controller.alertas.JustificacaoService(alertas, autenticacao());
            ControlosView.executarConta(vista, guardar, estado, () ->
                    servico.justificar(movimento.getAgregado().getId(), movimento.getId(),
                            motivo.getId(), texto), gravada -> navegar.accept("movimento-detalhe"));
        });
    }

    private void ligarSerie(BorderPane vista, Consumer<String> navegar) {
        var movimento = selecionado;
        var serie = movimento.getDespesaRecorrente();
        var painel = (VBox) vista.lookup("#movement-detail-alerts");
        var estado = (Label) vista.lookup("#movement-detail-status");
        var formato = DateTimeFormatter.ofPattern("dd/MM/uuuu");
        painel.getChildren().add(ControlosView.mensagem(serie.getPeriodicidade().getDesignacao()
                + " · " + serie.getDataInicio().format(formato) + " a " + serie.getDataFim().format(formato)));
        botao(vista, "movement-edit").setText("Editar ocorrência");
        botao(vista, "movement-remove").setText("Desativar ocorrência");
        if (!serie.isAtiva()) return;
        var nome = new TextField(movimento.getDescricao());
        var valor = new TextField(movimento.getValor().toPlainString().replace('.', ','));
        nome.setAccessibleText("Descrição desta ocorrência e das seguintes");
        valor.setAccessibleText("Valor desta ocorrência e das seguintes");
        nome.getStyleClass().add("soft-field");
        valor.getStyleClass().add("soft-field");
        var guardar = new Button("Alterar esta e as seguintes");
        guardar.getStyleClass().add("outline-button");
        ControlosView.acao(guardar, () -> {
            try {
                var novoValor = new BigDecimal(valor.getText().strip().replace(',', '.'));
                var descricao = nome.getText();
                ControlosView.executarConta(vista, guardar, estado,
                        () -> servico().alterarEsteESeguintes(movimento, novoValor, descricao),
                        alteradas -> navegar.accept("movements"));
            } catch (NumberFormatException erro) {
                estado.setText("Indica um valor válido em euros.");
            }
        });
        var terminar = ControlosView.confirmar(vista, estado, "Terminar série",
                "Desativar esta ocorrência e as seguintes a partir de " + movimento.getDataDocumento().format(formato) + "?",
                () -> servico().terminarSerie(movimento, movimento.getDataDocumento(), servicos().recorrencias),
                () -> navegar.accept("movements"));
        painel.getChildren().addAll(ControlosView.mensagem("Descrição e valor desta ocorrência e das seguintes"),
                nome, valor, guardar, terminar);
    }

    Indicadores indicadores(YearMonth periodo, List<LinhaOrcamento> linhas) {
        Membro participacao = membro();
        var filtro = new FiltroMovimentos().periodo(periodo.atDay(1), periodo.atEndOfMonth());
        var lista = consultar(participacao, participacoesLocais(), filtro);
        return analise.doMes(participacao.getAgregado(), periodo, lista, linhas);
    }

    record DadosPainel(List<Movimento> lista, List<LinhaOrcamento> linhas, ConfiguracaoAlertas alertas) {}

    DadosPainel lerPainel(List<LinhaOrcamento> linhas, FiltroMovimentos filtro) {
        var atual = membro();
        return new DadosPainel(consultar(atual, participacoesLocais(), filtro), linhas, configuracaoAlertas(atual));
    }

    void ligarPainel(BorderPane vista, Consumer<String> navegar, Supplier<List<LinhaOrcamento>> linhas) {
        ControlosView.carregarPagina(vista, conta.usaPersistencia(), () -> lerPainel(linhas.get(), new FiltroMovimentos()),
                dados -> mostrarPainel(vista, navegar, dados));
    }

    private void mostrarPainel(BorderPane vista, Consumer<String> navegar, DadosPainel dados) {
        var participacao = membro();
        var lista = dados.lista();
        var avatar = (Label) vista.lookup(".avatar");
        avatar.setText(participacao.getUtilizador().getNome().substring(0, 1).toUpperCase(PORTUGAL));
        ComboBox<String> periodo = escolha(vista, "dashboard-period");
        int ano = LocalDate.now().getYear();
        ControlosView.acao(botao(vista, "dashboard-year"), () -> periodo.getSelectionModel().selectFirst());
        periodo.getItems().add("Ano de " + ano);
        for (int mes = 1; mes <= 12; mes++) {
            var nome = YearMonth.of(ano, mes).format(DateTimeFormatter.ofPattern("MMMM uuuu", PORTUGAL));
            periodo.getItems().add(Character.toUpperCase(nome.charAt(0)) + nome.substring(1));
        }
        periodo.getSelectionModel().selectFirst();
        periodo.setOnAction(e -> atualizarPeriodo(vista, dados, ano, periodo.getSelectionModel().getSelectedIndex()));
        atualizarPeriodo(vista, dados, ano, 0);
        var atividade = (VBox) vista.lookup("#recent-activity");
        atividade.getChildren().removeIf(node -> node.getId() != null && node.getId().startsWith("dashboard-transaction-"));
        var linhas = new VBox(2);
        atividade.getChildren().add(1, linhas);
        preencherLinhas(linhas, lista.stream().limit(5).toList(), navegar, "transaction");
    }

    static final List<String> MESES_PAINEL = List.of("Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez");

    // A primeira opção é o ano inteiro. As restantes correspondem aos meses de 1 a 12.
    private void atualizarPeriodo(BorderPane vista, DadosPainel dados, int ano, int mes) {
        if (mes < 0) return;
        var casa = membro().getAgregado();
        var lista = dados.lista().stream().filter(m -> m.getDataDocumento().getYear() == ano).toList();
        var linhasOrcamento = dados.linhas();
        var totais = mes == 0 ? analise.doAno(casa, ano, lista, linhasOrcamento)
                : analise.doMes(casa, YearMonth.of(ano, mes), lista, linhasOrcamento);
        boolean temOrcamento = linhasOrcamento.stream().anyMatch(l -> l.getOrcamentoAnual().getAno() == ano);
        texto(vista, "dashboard-balance-title", mes == 0 ? "Saldo do ano" : "Saldo do mês");
        mostrarSecao(vista.lookup("#dashboard-year"), mes != 0);
        texto(vista, "dashboard-budget-title", mes == 0 ? "Saldo real por mês" : "Saldo real por semana");
        texto(vista, "dashboard-difference-title", "Desvio orçamental");
        texto(vista, "dashboard-difference", temOrcamento ? comSinal(totais.desvioTotal()) : "—");
        texto(vista, "dashboard-difference-help", !temOrcamento ? "Sem orçamento" :
                switch (totais.desvioTotal().signum()) {
                    case 1 -> "Saldo abaixo do previsto";
                    case -1 -> "Saldo acima do previsto";
                    default -> "Saldo igual ao previsto";
                });
        texto(vista, "dashboard-balance", moeda(totais.saldo()));
        texto(vista, "dashboard-savings", percentagem(totais.taxaPoupanca()));
        texto(vista, "dashboard-income", moeda(totais.ganhos()));
        texto(vista, "dashboard-expenses", moeda(totais.gastos()));
        ControlosView.detalhe(vista.lookup("#dashboard-balance").getParent(),
                "Rendimentos " + moeda(totais.ganhos()) + "\nGastos " + moeda(totais.gastos()));
        ControlosView.detalhe(vista.lookup("#savings-metric"), "Percentagem dos rendimentos que sobra após os gastos.");
        ControlosView.detalhe(vista.lookup("#dashboard-difference").getParent(), temOrcamento
                ? "Saldo previsto " + moeda(totais.saldoOrcamentado()) + "\nMenos saldo real " + moeda(totais.saldo())
                : "Ainda não há orçamento para este ano.");
        var semaforo = (Label) vista.lookup("#traffic-light-value");
        semaforo.getParent().getStyleClass().removeAll("positive", "warning", "negative");
        if (totais.gastosOrcamentados().signum() > 0) {
            var cor = alertas.corDoGasto(totais.gastos(), totais.gastosOrcamentados(), dados.alertas());
            semaforo.setText(percentagem(totais.taxaExecucaoGastos()));
            semaforo.getParent().getStyleClass().add(estiloAlerta(cor));
        } else {
            semaforo.setText("—");
        }
        semaforo.setWrapText(false);
        semaforo.setAccessibleText("Execução dos gastos · " + semaforo.getText());
        ControlosView.detalhe(semaforo.getParent(), totais.gastosOrcamentados().signum() > 0
                ? semaforo.getAccessibleText() + "\n" + moeda(totais.gastos()) + " de " + moeda(totais.gastosOrcamentados())
                : "Sem orçamento de gastos neste período.");
        var hoje = LocalDate.now();
        var serie = new XYChart.Series<String, Number>();
        var previsao = analise.previsaoFimDeMes(casa, null, hoje, lista);
        boolean emCurso = mes == 0 || mes == hoje.getMonthValue();
        texto(vista, "dashboard-forecast-title", emCurso ? "Previsão" : "Previsto");
        if (mes == 0) {
            // Ao mês em curso juntar os gastos anteriores e o orçamento dos meses seguintes.
            for (int i = 1; i <= 12; i++) {
                var mensal = analise.doMes(casa, YearMonth.of(ano, i), lista, linhasOrcamento);
                serie.getData().add(new XYChart.Data<>(MESES_PAINEL.get(i - 1), mensal.saldo()));
                if (i < hoje.getMonthValue()) previsao = previsao.add(mensal.gastos());
                if (i > hoje.getMonthValue()) previsao = previsao.add(mensal.gastosOrcamentados());
            }
        } else {
            var periodo = YearMonth.of(ano, mes);
            for (int inicio = 1; inicio <= periodo.lengthOfMonth(); inicio += 7) {
                int primeiro = inicio;
                int ultimo = Math.min(inicio + 6, periodo.lengthOfMonth());
                var semana = lista.stream().filter(m -> {
                    var dia = m.getDataDocumento();
                    return dia.getMonthValue() == mes && dia.getDayOfMonth() >= primeiro && dia.getDayOfMonth() <= ultimo;
                }).toList();
                var saldo = analise.doMes(casa, periodo, semana, List.of()).saldo();
                serie.getData().add(new XYChart.Data<>(primeiro == ultimo ? "" + primeiro : primeiro + "–" + ultimo, saldo));
            }
        }
        boolean temMovimentos = lista.stream().anyMatch(m -> mes == 0 || m.getDataDocumento().getMonthValue() == mes);
        String valorPrevisto = temOrcamento ? moeda(totais.gastosOrcamentados()) : "—";
        if (emCurso) valorPrevisto = temMovimentos ? moeda(previsao) : "—";
        texto(vista, "dashboard-forecast", valorPrevisto);
        ControlosView.detalhe(vista.lookup("#dashboard-forecast"), mes == 0
                ? "Gastos dos meses anteriores, previsão do mês atual e orçamento dos meses seguintes."
                : emCurso ? "Gastos estimados até ao fim do mês." : "Gastos previstos no orçamento do mês.");
        texto(vista, "dashboard-totals", "Rendimentos menos gastos · euros" + (mes == 0 ? "" : " · dias do mês"));
        if (!temMovimentos) {
            ((VBox) vista.lookup("#dashboard-plot")).getChildren().setAll(
                    ControlosView.mensagem("Sem movimentos neste período. Usa Registar movimento para começar."));
        } else {
            colunasPainel(vista, serie);
            if (mes == 0) {
                ComboBox<String> periodo = escolha(vista, "dashboard-period");
                for (var ponto : serie.getData()) {
                    int numero = MESES_PAINEL.indexOf(ponto.getXValue()) + 1;
                    ponto.getNode().setCursor(javafx.scene.Cursor.HAND);
                    ponto.getNode().setOnMouseClicked(e -> periodo.getSelectionModel().select(numero));
                }
            }
        }
    }

    static void colunasPainel(BorderPane vista, XYChart.Series<String, Number> serie) {
        var eixo = new NumberAxis();
        eixo.setMinorTickVisible(false);
        // A posição de cada valor acompanha a barra quando a janela muda de tamanho.
        var grafico = new BarChart<String, Number>(new CategoryAxis(), eixo) {
            private final List<Label> valores = new ArrayList<>();

            @Override
            protected void updateAxisRange() {
                super.updateAxisRange();
                // Reservar espaço para os rótulos, incluindo séries só com saldos negativos.
                var extremos = serie.getData().stream().mapToDouble(p -> p.getYValue().doubleValue()).summaryStatistics();
                double minimo = Math.min(0, extremos.getMin());
                double maximo = Math.max(0, extremos.getMax());
                if (maximo > minimo) {
                    eixo.invalidateRange(List.of(minimo, maximo + (maximo - minimo) * 0.18));
                }
            }

            @Override
            protected void layoutPlotChildren() {
                super.layoutPlotChildren();
                double largura = getXAxis().getWidth() / serie.getData().size();
                for (int i = 0; i < serie.getData().size(); i++) {
                    var ponto = serie.getData().get(i);
                    if (i == valores.size()) {
                        double saldo = ponto.getYValue().doubleValue();
                        var valor = new Label(String.format(PORTUGAL, Math.abs(saldo) < 100 ? "%.2f" : "%.0f", saldo));
                        valor.getStyleClass().add("bar-value");
                        valor.setManaged(false);
                        valor.setMouseTransparent(true);
                        valores.add(valor);
                        getPlotChildren().add(valor);
                    }
                    var valor = valores.get(i);
                    valor.autosize();
                    double saldo = ponto.getYValue().doubleValue();
                    double y = eixo.getDisplayPosition(Math.max(0, saldo)) - valor.getHeight() - 3;
                    valor.setVisible(saldo != 0 && y >= 0 && valor.getWidth() + 2 < largura);
                    valor.relocate(getXAxis().getDisplayPosition(ponto.getXValue()) - valor.getWidth() / 2, y);
                }
            }
        };
        grafico.setAccessibleText("Saldo real dos movimentos em euros. Valores exatos em cada barra.");
        grafico.setAnimated(false);
        grafico.setLegendVisible(false);
        grafico.setCategoryGap(10);
        grafico.setBarGap(0);
        grafico.setMinSize(0, 160);
        grafico.setPrefHeight(204);
        grafico.getStyleClass().add("margem-chart");
        grafico.getData().add(serie);
        for (var ponto : serie.getData()) {
            if (ponto.getYValue().doubleValue() < 0) ponto.getNode().getStyleClass().add("saldo-negativo");
        }
        ControlosView.detalhesGrafico(serie);
        VBox.setVgrow(grafico, Priority.ALWAYS);
        ((VBox) vista.lookup("#dashboard-plot")).getChildren().setAll(grafico);
    }

    DadosPainel lerAnalise(List<LinhaOrcamento> linhas) {
        return lerPainel(linhas, new FiltroMovimentos());
    }

    private VBox linhaAviso(com.gestaofinanceira.dao.AvisoDao.Aviso aviso, boolean compacto) {
        var data = new Label(aviso.data().format(DateTimeFormatter.ofPattern("dd MMM uuuu · HH:mm", PORTUGAL)));
        data.getStyleClass().addAll("caption", "muted");
        String[] partes = aviso.mensagem().split(" · ", 3);
        var titulo = new Label(partes.length == 3 ? partes[0] + " · " + partes[1] : partes[0]);
        titulo.setWrapText(true);
        titulo.getStyleClass().addAll("small", "strong");
        var linha = new VBox(4, data, titulo);
        if (partes.length > 1) linha.getChildren().add(ControlosView.mensagem(partes[partes.length - 1]));
        linha.getStyleClass().add("notification-row");
        if (compacto) {
            linha.setPrefWidth(280);
            linha.setMaxWidth(280);
            linha.getChildren().forEach(no -> ((Label) no).setMaxHeight(40));
        }
        return linha;
    }

    void mostrarRecentes(BorderPane vista, javafx.scene.control.ContextMenu menu, javafx.scene.control.MenuItem mais) {
        var estado = ControlosView.mensagem("Sem notificações.");
        var lista = new VBox(8, estado);
        lista.setPrefWidth(280);
        menu.getItems().setAll(new javafx.scene.control.CustomMenuItem(lista, false),
                new javafx.scene.control.SeparatorMenuItem(), mais);
        if (!conta.usaPersistencia()) return;
        ControlosView.executar(vista, null, estado, () -> AvisosFinanceiros.recentes(autenticacao()), avisos -> {
            if (avisos.isEmpty()) {
                estado.setText("Sem notificações.");
                return;
            }
            lista.getChildren().clear();
            avisos.forEach(aviso -> lista.getChildren().add(linhaAviso(aviso, true)));
        });
    }

    void ligarNotificacoes(BorderPane vista) {
        if (!conta.usaPersistencia()) return;
        var lista = (VBox) vista.lookup("#notification-list");
        var hoje = LocalDate.now();
        ControlosView.carregarPagina(vista, () -> AvisosFinanceiros.historico(autenticacao(), null), pagina -> {
            lista.getChildren().clear();
            acrescentarAvisos(vista, lista, pagina, hoje, null);
        });
    }

    static String grupoAviso(LocalDate data, LocalDate hoje) {
        if (data.equals(hoje)) return "Hoje";
        if (!data.isBefore(hoje.with(java.time.DayOfWeek.MONDAY))) return "Esta semana";
        if (YearMonth.from(data).equals(YearMonth.from(hoje))) return "Este mês";
        if (data.getYear() == hoje.getYear()) return "Este ano";
        return String.valueOf(data.getYear());
    }

    private void acrescentarAvisos(BorderPane vista, VBox lista, com.gestaofinanceira.dao.AvisoDao.Pagina pagina,
                                   LocalDate hoje, String grupoAnterior) {
        String grupo = grupoAnterior;
        for (var aviso : pagina.avisos()) {
            String periodo = grupoAviso(aviso.data().toLocalDate(), hoje);
            if (!periodo.equals(grupo)) {
                var titulo = new Label(periodo);
                titulo.getStyleClass().addAll("section-title", "notification-period");
                lista.getChildren().add(titulo);
                grupo = periodo;
            }
            lista.getChildren().add(linhaAviso(aviso, false));
        }
        if (lista.getChildren().isEmpty()) lista.getChildren().add(ControlosView.mensagem("Sem notificações."));
        if (!pagina.temMais()) return;

        var ultimoGrupo = grupo;
        long ultimo = pagina.avisos().get(pagina.avisos().size() - 1).id();
        var mais = new Button("Ver mais");
        mais.setId("more-notifications");
        mais.getStyleClass().add("outline-button");
        var estado = ControlosView.mensagem("");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        lista.getChildren().addAll(mais, estado);
        ControlosView.acao(mais, () -> ControlosView.executar(vista, mais, estado,
                () -> AvisosFinanceiros.historico(autenticacao(), ultimo), seguinte -> {
                    var scroll = vista.getCenter() instanceof javafx.scene.control.ScrollPane painel ? painel : null;
                    double posicao = scroll == null ? 0 : scroll.getVvalue() * alturaDeslocavel(scroll);
                    lista.getChildren().removeAll(mais, estado);
                    acrescentarAvisos(vista, lista, seguinte, hoje, ultimoGrupo);
                    if (scroll != null) {
                        scroll.applyCss();
                        scroll.layout();
                        scroll.setVvalue(posicao / alturaDeslocavel(scroll));
                    }
                }));
    }

    private double alturaDeslocavel(javafx.scene.control.ScrollPane scroll) {
        return Math.max(1, scroll.getContent().getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight());
    }

    void ligarAnalise(BorderPane vista, DadosPainel dados, Consumer<String> navegar, YearMonth referencia, boolean anual) {
        var participacao = membro();
        var agregado = participacao.getAgregado();
        LocalDate hoje = LocalDate.now();
        YearMonth mes = anual ? referencia.withMonth(12) : referencia;
        var inicioGrafico = anual ? mes.withMonth(1) : mes.minusMonths(5);
        var inicio = inicioGrafico.isBefore(mes.withMonth(1)) ? inicioGrafico : mes.withMonth(1);
        var lista = dados.lista().stream().filter(m -> !m.getDataDocumento().isBefore(inicio.atDay(1))
                && !m.getDataDocumento().isAfter(mes.atEndOfMonth())).toList();
        var linhasOrcamento = dados.linhas();
        var totais = anual ? analise.doAno(agregado, mes.getYear(), lista, linhasOrcamento)
                : analise.doMes(agregado, mes, lista, linhasOrcamento);
        boolean temOrcamento = linhasOrcamento.stream().anyMatch(linha -> linha.getOrcamentoAnual().getAno() == mes.getYear());
        texto(vista, "page-subtitle", (anual ? "Ano " + mes.getYear() : mes.format(DateTimeFormatter.ofPattern("MMMM uuuu", PORTUGAL))) + " · " + nomeContexto(participacao));
        texto(vista, "analysis-expenses", moeda(totais.gastos()));
        texto(vista, "analysis-budget", temOrcamento ? moeda(totais.gastosOrcamentados()) : "—");
        texto(vista, "analysis-difference-title", "Desvio dos gastos");
        texto(vista, "analysis-difference", temOrcamento ? comSinal(totais.desvioGastos()) : "—");
        var cartaoDesvio = vista.lookup("#analysis-difference").getParent();
        ControlosView.detalhe(cartaoDesvio, temOrcamento
                ? "Gasto previsto menos gasto realizado. Um valor negativo indica que gastaste mais do que o previsto."
                : "Ainda não há previsão de gastos para este período.");
        cartaoDesvio.getStyleClass().removeAll("negative", "deviation-card");
        if (temOrcamento && totais.desvioGastos().signum() != 0) {
            cartaoDesvio.getStyleClass().add("deviation-card");
            if (totais.desvioGastos().signum() < 0) cartaoDesvio.getStyleClass().add("negative");
        }
        VBox categorias = (VBox) vista.lookup("#category-execution");
        var painel = (VBox) vista.lookup("#forecast-alerts");
        categorias.getChildren().remove(1, categorias.getChildren().size());
        painel.getChildren().remove(1, painel.getChildren().size());
        var configuracao = dados.alertas();
        var estados = new LinkedHashMap<VBox, AlertaLinha>();
        for (var rubrica : totais.rubricas()) {
            if (rubrica.rendimento()) continue;
            String nome = rubrica.rubrica().getNome();
            var linha = new VBox(6);
            linha.getStyleClass().add("budget-row");
            var categoria = rubrica.rubrica().getCategoriaCatalogo();
            if (!categoria.isBlank() && !categoria.equalsIgnoreCase(TipoRubrica.GASTO)) {
                var rotulo = ControlosView.mensagem(categoria);
                rotulo.getStyleClass().add("caption");
                linha.getChildren().add(rotulo);
            }
            categorias.getChildren().add(linha);
            if (rubrica.orcamentado().signum() <= 0) {
                estados.put(linha, null);
                linha.getChildren().addAll(ControlosView.linhaValores(nome, moeda(rubrica.real())),
                        ControlosView.mensagem("Sem orçamento"));
                var itens = alertas.movimentosDaRubrica(agregado, rubrica.rubrica(), totais.inicio(), totais.fim(), lista);
                if (!itens.isEmpty()) {
                    adicionarAlerta(painel, nome, "Sem orçamento · " + moeda(rubrica.real()), itens, navegar)
                            .getStyleClass().add("warning");
                }
                continue;
            }
            var cor = alertas.corDoGasto(rubrica.real(), rubrica.orcamentado(), configuracao);
            if (conta.usaPersistencia()) {
                String estado = switch (cor) {
                    case VERDE -> "Normal";
                    case LARANJA -> "Aviso";
                    case VERMELHO -> "Excesso";
                };
                estados.put(linha, new AlertaLinha(participacao.getId(), agregado.getId(), mes.getYear(), nome,
                        rubrica.orcamentado(), rubrica.real(), rubrica.taxaExecucao(), estado, estadoAlerta(cor)));
            }
            String taxa = percentagem(rubrica.taxaExecucao());
            preencherExecucao(linha, rubrica, cor);
            if (cor != CorSemaforo.VERDE) {
                adicionarAlerta(painel, nome, estadoAlerta(cor) + " · " + taxa + "\nGasto " + moeda(rubrica.real())
                                + " · Limite " + moeda(rubrica.orcamentado())
                                + (rubrica.desvio().signum() < 0 ? "\nExcesso " + moeda(rubrica.desvio().abs()) : ""),
                        alertas.movimentosDaRubrica(agregado, rubrica.rubrica(), totais.inicio(), totais.fim(), lista), navegar)
                        .getStyleClass().add(estiloAlerta(cor));
            }
        }
        if (categorias.getChildren().size() == 1) {
            categorias.getChildren().add(ControlosView.mensagem("Sem gastos registados neste período."));
        }
        if (painel.getChildren().size() == 1) {
            painel.getChildren().add(ControlosView.mensagem(temOrcamento ? "Sem alertas de execução neste período."
                    : "Sem orçamento anual associado ao período em análise."));
        }
        var limites = ControlosView.mensagem("Aviso ≥ " + configuracao.getLimiarAviso()
                + "%   ·   Excesso ≥ " + configuracao.getLimiarExcesso() + "%");
        limites.setId("analysis-thresholds");
        boolean atual = anual ? mes.getYear() == hoje.getYear() : mes.equals(YearMonth.from(hoje));
        String unidade = anual ? "ano" : "mês";
        String tituloPrevisao = atual ? "Previsão de gastos para o fim do " + unidade : "Total executado no " + unidade;
        var valorPrevisto = totais.gastos();
        if (atual) {
            valorPrevisto = anual ? analise.previsaoFimDeAno(agregado, hoje, lista)
                    : analise.previsaoFimDeMes(agregado, null, hoje, lista);
        }
        var totalPrevisto = new Label(moeda(valorPrevisto));
        totalPrevisto.getStyleClass().add("section-title");
        var previsao = new VBox(6, ControlosView.mensagem(tituloPrevisao), totalPrevisto);
        previsao.getStyleClass().add("soft-summary");
        painel.getChildren().add(1, previsao);
        if (temOrcamento) {
            var desvios = new VBox(8, ControlosView.linhaValores("Desvio orçamental", comSinal(totais.desvioTotal())));
            if (!anual) {
                var acumulado = analise.calcular(agregado, mes.withMonth(1), mes, lista, linhasOrcamento);
                desvios.getChildren().add(ControlosView.linhaValores("Desvio desde janeiro", comSinal(acumulado.desvioTotal())));
            }
            desvios.setId("analysis-deviations");
            ControlosView.detalhe(desvios, "Saldo previsto menos saldo real. Um desvio positivo significa que o saldo ficou abaixo do previsto.");
            painel.getChildren().add(2, desvios);
        }
        painel.getChildren().add(limites);
        var atualizarResumo = FiltroExecucaoView.prepararResumo(categorias, painel, botao(vista, "analysis-expand"));
        if (conta.usaPersistencia()) {
            FiltroExecucaoView.ligar(categorias, estados, participacao, autenticacao(), configuracao,
                    mes.getYear(), atualizarResumo);
        }

        @SuppressWarnings("unchecked")
        LineChart<String, Number> grafico = (LineChart<String, Number>) vista.lookup("#monthly-expenses-chart");
        ((NumberAxis) grafico.getYAxis()).setAutoRanging(true);
        var cartao = (VBox) grafico.getParent();
        ComboBox<String> medida = escolha(vista, "analysis-measure");
        if (medida == null) {
            medida = new ComboBox<String>();
            medida.setId("analysis-measure");
            medida.getItems().addAll("Gastos", "Rendimentos", "Saldo");
            medida.getSelectionModel().selectFirst();
            medida.setAccessibleText("Indicador mensal");
            medida.getStyleClass().add("soft-field");
            cartao.getChildren().add(1, medida);
            ligarComparacao(vista, cartao, participacao, linhasOrcamento);
        }
        escolha(vista, "comparison-period").setValue(anual ? "Ano" : "Mês");
        ((DatePicker) vista.lookup("#comparison-date")).setValue(referencia.atDay(1));
        var meses = new ArrayList<Indicadores>();
        for (YearMonth periodo = inicioGrafico; !periodo.isAfter(mes); periodo = periodo.plusMonths(1)) {
            meses.add(analise.doMes(agregado, periodo, lista, List.of()));
        }
        var seletor = medida;
        medida.setOnAction(e -> atualizarGrafico(vista, grafico, seletor.getValue(), meses));
        atualizarGrafico(vista, grafico, medida.getValue(), meses);
        var comparacao = (VBox) vista.lookup("#analysis-flows");
        comparacao.getChildren().remove(2, comparacao.getChildren().size());
        ((Label) comparacao.getChildren().get(1)).setText("Movimentos reais · " + inicioGrafico + " a " + mes + " · euros");
        if (meses.stream().allMatch(m -> m.ganhos().signum() == 0 && m.gastos().signum() == 0)) {
            comparacao.getChildren().add(ControlosView.mensagem("Ainda não há movimentos no intervalo apresentado."));
        } else {
            var barras = new BarChart<String, Number>(new CategoryAxis(), new NumberAxis());
            barras.setAnimated(false);
            barras.setMinWidth(0);
            barras.setPrefHeight(230);
            barras.setAccessibleText("Rendimentos e gastos reais do intervalo apresentado");
            barras.getStyleClass().add("margem-chart");
            for (String nome : List.of("Rendimentos", "Gastos")) {
                var serie = new XYChart.Series<String, Number>();
                serie.setName(nome);
                for (var periodo : meses) {
                    var data = periodo.inicio().format(DateTimeFormatter.ofPattern("MMM uu", PORTUGAL));
                    var valor = nome.equals("Gastos") ? periodo.gastos() : periodo.ganhos();
                    serie.getData().add(new XYChart.Data<>(data, valor));
                }
                barras.getData().add(serie);
                ControlosView.detalhesGrafico(serie);
            }
            comparacao.getChildren().add(barras);
        }
    }

    private String comSinal(BigDecimal valor) {
        return (valor.signum() > 0 ? "+" : "") + moeda(valor);
    }

    private void atualizarGrafico(BorderPane vista, LineChart<String, Number> grafico,
                                  String medida, List<Indicadores> meses) {
        var serie = new XYChart.Series<String, Number>();
        serie.setName(medida);
        var resumo = new java.util.StringJoiner(" · ");
        for (var indicador : meses) {
            var valor = switch (medida) {
                case "Saldo" -> indicador.saldo();
                case "Rendimentos" -> indicador.ganhos();
                default -> indicador.gastos();
            };
            String mes = indicador.inicio().format(DateTimeFormatter.ofPattern("MMM uu", PORTUGAL));
            serie.getData().add(new XYChart.Data<>(mes, valor));
            resumo.add(mes + " " + ("Saldo".equals(medida) ? comSinal(valor) : moeda(valor)));
        }
        grafico.getStyleClass().removeAll("chart-income", "chart-expense");
        if (!"Saldo".equals(medida)) grafico.getStyleClass().add("Gastos".equals(medida) ? "chart-expense" : "chart-income");
        grafico.getYAxis().setLabel(medida + " (€)");
        grafico.getData().setAll(List.of(serie));
        ControlosView.detalhesGrafico(serie);
        grafico.setAccessibleText(medida + " no intervalo apresentado · " + resumo);
        var legenda = (Label) vista.lookup("#analysis-chart-caption");
        legenda.setWrapText(true);
        String categoria = switch (medida) {
            case "Gastos" -> "↘ Gastos";
            case "Rendimentos" -> "↗ Rendimentos";
            default -> "Saldo";
        };
        legenda.setText(categoria + " · " + resumo);
    }

    private void ligarComparacao(BorderPane vista, VBox painel, Membro membro, List<LinhaOrcamento> linhas) {
        var periodo = new ComboBox<String>();
        periodo.setId("comparison-period");
        periodo.getItems().addAll("Mês", "Trimestre", "Semestre", "Ano");
        periodo.setValue("Mês");
        periodo.setAccessibleText("Período que inclui a data escolhida");
        periodo.getStyleClass().add("soft-field");
        var data = new DatePicker(LocalDate.now());
        data.setId("comparison-date");
        data.setEditable(false);
        data.getStyleClass().add("soft-field");
        data.setPrefWidth(168);
        data.setAccessibleText("Data de referência da comparação");
        var comparar = new Button("Comparar com o ano anterior");
        comparar.setId("comparison-run");
        comparar.getStyleClass().add("outline-button");
        var acoes = new FlowPane(10, 8, periodo, data, comparar);
        acoes.getStyleClass().add("responsive-actions");
        var resultado = ControlosView.mensagem("");
        resultado.setId("comparison-result");
        resultado.managedProperty().bind(resultado.textProperty().isNotEmpty());
        painel.getChildren().addAll(acoes, resultado);

        periodo.disableProperty().bind(comparar.disableProperty());
        data.disableProperty().bind(comparar.disableProperty());
        periodo.setOnAction(e -> resultado.setText(""));
        data.setOnAction(e -> resultado.setText(""));
        ControlosView.acao(comparar, () -> {
            if (data.getValue() == null) {
                resultado.setText("Escolhe uma data de referência.");
                return;
            }
            var referencia = YearMonth.from(data.getValue());
            String intervalo = periodo.getValue();
            ControlosView.executar(vista, comparar, resultado,
                    () -> compararPeriodos(membro, referencia, intervalo, linhas), resultado::setText);
        });
    }

    private String compararPeriodos(Membro membro, YearMonth referencia, String intervalo,
                                    List<LinhaOrcamento> linhas) {
        var agregado = membro.getAgregado();
        int ano = referencia.getYear();
        int mes = referencia.getMonthValue();
        var filtro = new FiltroMovimentos().periodo(LocalDate.of(ano - 1, 1, 1), LocalDate.of(ano, 12, 31));
        var lista = consultar(membro, participacoesLocais(), filtro);
        var atual = switch (intervalo) {
            case "Trimestre" -> analise.doTrimestre(agregado, ano, (mes - 1) / 3 + 1, lista, linhas);
            case "Semestre" -> analise.doSemestre(agregado, ano, mes <= 6 ? 1 : 2, lista, linhas);
            case "Ano" -> analise.doAno(agregado, ano, lista, linhas);
            default -> analise.doMes(agregado, referencia, lista, linhas);
        };
        var anterior = analise.doAnoAnterior(atual, agregado, lista, linhas);
        return resumoPeriodo(atual) + "\n" + resumoPeriodo(anterior);
    }

    private String resumoPeriodo(Indicadores valores) {
        var formato = DateTimeFormatter.ofPattern("MMM uuuu", PORTUGAL);
        String periodo = valores.inicio().format(formato);
        if (!valores.inicio().equals(valores.fim())) periodo += " – " + valores.fim().format(formato);
        return periodo + " · Rendimentos " + moeda(valores.ganhos()) + " · Gastos " + moeda(valores.gastos())
                + " · Saldo " + moeda(valores.saldo())
                + " · Taxa de poupança " + percentagem(valores.taxaPoupanca())
                + " · Execução dos gastos " + percentagem(valores.taxaExecucaoGastos());
    }

    private String percentagem(BigDecimal valor) {
        return valor == null ? "—" : NumberFormat.getNumberInstance(PORTUGAL).format(valor) + "%";
    }

    private Button adicionarAlerta(VBox painel, String titulo, String resumo,
                                 List<Movimento> itens, Consumer<String> navegar) {
        var detalhe = new VBox(6);
        detalhe.setVisible(false);
        detalhe.managedProperty().bind(detalhe.visibleProperty());
        var abrir = new Button(titulo);
        abrir.getStyleClass().add("text-link");
        abrir.setText("▸  " + titulo);
        abrir.setOnAction(evento -> {
            abrir.setText((detalhe.isVisible() ? "▸  " : "▾  ") + titulo);
            if (detalhe.getChildren().isEmpty()) preencherLinhas(detalhe, itens, navegar, "transaction");
            detalhe.setVisible(!detalhe.isVisible());
        });
        abrir.setWrapText(true);
        abrir.setMinWidth(0);
        abrir.setMaxWidth(Double.MAX_VALUE);
        abrir.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        abrir.setAccessibleText("Consultar movimentos de " + titulo);
        ControlosView.detalhe(abrir, "Mostrar ou ocultar movimentos (" + itens.size() + ")");
        var alerta = new VBox(4, abrir, ControlosView.mensagem(resumo));
        itens.stream().map(Movimento::getDataDocumento).filter(java.util.Objects::nonNull)
                .max(LocalDate::compareTo).ifPresent(dia -> {
                    var data = new Label("Último movimento · " + dia.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")));
                    data.setWrapText(true);
                    data.getStyleClass().addAll("caption", "muted");
                    alerta.getChildren().add(data);
                });
        alerta.getChildren().add(detalhe);
        alerta.getStyleClass().add("alert-entry");
        painel.getChildren().add(alerta);
        return abrir;
    }

    ConfiguracaoAlertas configuracaoAlertas(Membro membro) {
        var configuracoes = conta.usaPersistencia()
                ? servicos().configuracaoDao
                    .procurarPorMembro(membro.getId()).stream().toList()
                : List.<ConfiguracaoAlertas>of();
        return alertas.configuracaoDoMembro(membro, configuracoes);
    }

    /** A mesma rubrica tem a mesma legenda no orçamento, no agregado e na análise. */
    VBox linhaExecucao(IndicadorRubrica rubrica, ConfiguracaoAlertas configuracao) {
        var linha = new VBox(4);
        linha.getStyleClass().add("budget-row");
        var cor = rubrica.rendimento() || rubrica.orcamentado().signum() <= 0 ? null
                : alertas.corDoGasto(rubrica.real(), rubrica.orcamentado(), configuracao);
        preencherExecucao(linha, rubrica, cor);
        return linha;
    }

    private void preencherExecucao(VBox linha, IndicadorRubrica rubrica, CorSemaforo cor) {
        String nome = rubrica.rubrica().getNome();
        String realizado = moeda(rubrica.real());
        BigDecimal taxa = rubrica.taxaExecucao();
        if (taxa == null) {
            linha.getChildren().add(ControlosView.linhaValores(nome + " · Sem previsão", realizado));
            return;
        }
        String valores = realizado + " de " + moeda(rubrica.orcamentado());
        var barra = new ProgressBar(Math.min(1, taxa.movePointLeft(2).doubleValue()));
        barra.setMaxWidth(Double.MAX_VALUE);
        String situacao = cor == null ? "Rendimento" : estadoAlerta(cor);
        if (!rubrica.rendimento() && rubrica.desvio().signum() < 0) {
            situacao += " · " + moeda(rubrica.desvio().abs()) + " acima do previsto";
        }
        var legenda = ControlosView.mensagem(percentagem(taxa) + " · " + situacao);
        legenda.getStyleClass().add("caption");
        if (cor != null) {
            barra.getStyleClass().add(estiloAlerta(cor));
            legenda.getStyleClass().add(estiloAlerta(cor));
        }
        String detalhe = nome + " · " + valores + "\n" + legenda.getText();
        barra.setAccessibleText(detalhe);
        ControlosView.detalhe(linha, detalhe);
        linha.getChildren().addAll(ControlosView.linhaValores(nome, valores), barra, legenda);
    }

    private String estiloAlerta(CorSemaforo cor) {
        return switch (cor) {
            case VERDE -> "positive";
            case LARANJA -> "warning";
            case VERMELHO -> "negative";
        };
    }

    private String estadoAlerta(CorSemaforo cor) {
        return switch (cor) {
            case VERDE -> "Dentro do limite";
            case LARANJA -> "Atenção";
            case VERMELHO -> "Limite atingido";
        };
    }

    private record DadosMetas(Indicadores indicadores, List<ObjetivoPoupanca> objetivos, OrcamentoAnual plano) {}

    void ligarPoupanca(BorderPane vista, Supplier<List<LinhaOrcamento>> linhas) {
        var servico = conta.usaPersistencia() ? new ObjetivosPoupancaService(conta.autenticacao()) : null;
        ControlosView.carregarPagina(vista, conta.usaPersistencia(), () -> lerMetas(linhas.get(), servico),
                dados -> mostrarMetas(vista, linhas, servico, dados));
    }

    private DadosMetas lerMetas(List<LinhaOrcamento> linhas, ObjetivosPoupancaService servico) {
        var numeros = indicadores(YearMonth.now(), linhas);
        var sessao = conta.sessao().orElseThrow();
        var agregadoId = membro().getAgregado().getId();
        var objetivos = conta.usaPersistencia()
                ? servico.listarObjetivos(sessao, agregadoId, true) : List.<ObjetivoPoupanca>of();
        boolean gerir = conta.usaPersistencia() && gestorAtual();
        var orcamentoDoAno = gerir ? servico.listarOrcamentosAcessiveis(sessao).stream()
                .filter(o -> agregadoId.equals(o.getAgregado().getId()))
                .filter(o -> o.getAno() == YearMonth.now().getYear()).findFirst().orElse(null) : null;
        return new DadosMetas(numeros, objetivos, orcamentoDoAno);
    }

    private void mostrarMetas(BorderPane vista, Supplier<List<LinhaOrcamento>> linhas,
                              ObjetivosPoupancaService servico, DadosMetas dados) {
        var numeros = dados.indicadores();
        var objetivos = dados.objetivos().stream()
                .sorted(Comparator.comparingInt((ObjetivoPoupanca o) -> o.getOrcamentoAnual().getAno()).reversed())
                .toList();
        var orcamentoDoAno = dados.plano();
        var sessao = conta.sessao().orElseThrow();
        boolean gerir = conta.usaPersistencia() && gestorAtual();
        texto(vista, "page-subtitle", conta.usaPersistencia()
                ? "Indicadores do mês e metas de poupança" : "Indicadores do mês desta execução");
        texto(vista, "savings-rate", percentagem(numeros.taxaPoupanca()));
        texto(vista, "savings-balance", moeda(numeros.saldo()));
        texto(vista, "savings-goals", Long.toString(objetivos.stream()
                .filter(o -> o.isAtivo() && !o.getOrcamentoAnual().isFechado()).count()));
        var ativas = (VBox) vista.lookup("#goal-cards");
        var inativas = (VBox) vista.lookup("#goal-inactive");
        var historico = (VBox) vista.lookup("#goal-history");
        ativas.getChildren().clear();
        inativas.getChildren().setAll(tituloMetas("Metas inativas"));
        var arquivo = new VBox(linhaHistorico("Ano", "Meta", "Prazo", "Valor alvo", true));
        arquivo.getStyleClass().add("goal-archive");
        historico.getChildren().setAll(tituloMetas("Histórico de anos fechados"), arquivo);

        var formulario = (VBox) vista.lookup("#create-goal");
        var nova = botao(vista, "goal-new");
        var guardar = botao(vista, "goal-save");
        var descricao = (TextField) vista.lookup("#goal-description");
        var alvo = (TextField) vista.lookup("#goal-target");
        var prazo = (DatePicker) vista.lookup("#goal-deadline");
        var cabecalho = (Label) formulario.lookup(".section-title");
        var mensagem = (Label) vista.lookup("#goal-status");
        var aviso = (Label) vista.lookup("#goal-notice");
        boolean podeCriar = gerir && orcamentoDoAno != null && orcamentoDoAno.isEditavel();
        aviso.setText(!conta.usaPersistencia() ? "Inicia sessão com uma conta permanente para guardar metas."
                : !gerir ? "Só o gestor do agregado pode alterar as metas."
                : "É necessário um orçamento editável para este ano para criar metas.");
        mostrarSecao(aviso, !podeCriar);
        mostrarSecao(formulario, false);
        mostrarSecao(nova, podeCriar);
        ControlosView.acao(botao(vista, "goal-cancel"), () -> {
            mostrarSecao(formulario, false);
            mostrarSecao(nova, podeCriar);
        });
        Runnable abrir = () -> {
            mostrarSecao(nova, false);
            mostrarSecao(formulario, true);
            if (vista.getCenter() instanceof javafx.scene.control.ScrollPane scroll) scroll.setVvalue(0);
            descricao.requestFocus();
        };
        ControlosView.acao(nova, () -> {
            guardar.setUserData(null);
            descricao.clear();
            alvo.clear();
            prazo.setValue(null);
            cabecalho.setText("Nova meta");
            guardar.setText("Criar meta");
            mensagem.setText("Orçamento de " + orcamentoDoAno.getAno());
            abrir.run();
        });

        for (var objetivo : objetivos) {
            var plano = objetivo.getOrcamentoAnual();
            var data = objetivo.getPrazo() == null ? "Sem prazo"
                    : objetivo.getPrazo().format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
            if (plano.isFechado()) {
                var linha = linhaHistorico(String.valueOf(plano.getAno()), objetivo.getDescricao(), data,
                        moeda(objetivo.getValorAlvo()), false);
                ControlosView.detalhe(linha, objetivo.getDescricao() + " · Valor alvo " + moeda(objetivo.getValorAlvo())
                        + " · " + data + " · Ano fechado");
                arquivo.getChildren().add(linha);
                continue;
            }
            var titulo = new Label(objetivo.getDescricao());
            titulo.setWrapText(true);
            titulo.setMinWidth(0);
            titulo.setMaxWidth(Double.MAX_VALUE);
            var valor = new Label(moeda(objetivo.getValorAlvo()));
            valor.setMinWidth(Region.USE_PREF_SIZE);
            var ano = new Label(String.valueOf(plano.getAno()));
            ano.getStyleClass().add("goal-year");
            titulo.getStyleClass().add("section-title");
            boolean passado = objetivo.getPrazo() != null && objetivo.getPrazo().isBefore(LocalDate.now());
            var prazoMeta = ControlosView.mensagem(objetivo.getPrazo() == null ? data
                    : (passado ? "Prazo ultrapassado · " : "Prazo · ") + data);
            if (passado) prazoMeta.getStyleClass().add("warning");
            var nome = new VBox(4, titulo, prazoMeta);
            nome.setMinWidth(0);
            HBox.setHgrow(nome, Priority.ALWAYS);
            var montante = new VBox(4, ControlosView.mensagem("Valor alvo"), valor);
            montante.setAlignment(Pos.CENTER_RIGHT);
            valor.getStyleClass().add("section-title");
            var linha = new HBox(16, ano, nome, montante);
            linha.setAlignment(Pos.CENTER_LEFT);
            var cartao = new VBox(8, linha);
            cartao.getStyleClass().addAll("card", "goal-entry");
            if (objetivo.isAtivo()) cartao.getStyleClass().add("goal-current");
            (objetivo.isAtivo() ? ativas : inativas).getChildren().add(cartao);
            if (!gerir || !plano.isEditavel()) continue;
            var estado = ControlosView.mensagem("");
            estado.visibleProperty().bind(estado.textProperty().isNotEmpty());
            estado.managedProperty().bind(estado.visibleProperty());
            var editar = ControlosView.botao("Editar", () -> {
                guardar.setUserData(objetivo);
                descricao.setText(objetivo.getDescricao());
                alvo.setText(objetivo.getValorAlvo().toPlainString().replace('.', ','));
                prazo.setValue(objetivo.getPrazo());
                cabecalho.setText("Editar meta");
                mensagem.setText("Orçamento de " + objetivo.getOrcamentoAnual().getAno());
                guardar.setText("Guardar alterações");
                abrir.run();
            });
            Runnable alterar = () -> servico.alternarAtivo(sessao, objetivo);
            Runnable atualizar = () -> ligarPoupanca(vista, linhas);
            Button alternar;
            if (objetivo.isAtivo()) {
                alternar = ControlosView.confirmar(vista, estado, "Desativar",
                        "Desativar a meta «" + objetivo.getDescricao() + "»? Podes voltar a ativá-la.",
                        alterar, atualizar);
            } else {
                alternar = new Button("Ativar");
                alternar.getStyleClass().add("outline-button");
                alternar.setOnAction(evento -> ControlosView.executarConta(vista, alternar, estado, () -> {
                    alterar.run();
                    return true;
                }, sucesso -> atualizar.run()));
            }
            alternar.getStyleClass().remove("outline-button");
            alternar.getStyleClass().add("text-link");
            ControlosView.detalhe(editar, "Alterar os dados de " + objetivo.getDescricao());
            ControlosView.detalhe(alternar, alternar.getText() + " a meta " + objetivo.getDescricao());
            var acoes = new HBox(8, editar, alternar);
            acoes.setAlignment(Pos.CENTER_RIGHT);
            linha.getChildren().add(acoes);
            cartao.getChildren().add(estado);
        }
        if (ativas.getChildren().isEmpty()) {
            ativas.getChildren().add(ControlosView.mensagem("Ainda não há metas em curso."));
        }
        mostrarSecao(inativas, inativas.getChildren().size() > 1);
        mostrarSecao(historico, arquivo.getChildren().size() > 1);
        if (!gerir) return;
        ControlosView.acao(guardar, () -> {
            try {
                BigDecimal valor = new BigDecimal(alvo.getText().replace(',', '.'));
                var edicao = guardar.getUserData();
                String nome = descricao.getText();
                var data = prazo.getValue();
                ControlosView.executarConta(vista, guardar, mensagem, () -> {
                    if (edicao instanceof ObjetivoPoupanca objetivo) {
                        servico.editar(sessao, objetivo, objetivo.getOrcamentoAnual(), nome, valor, data);
                    } else {
                        servico.criar(sessao, orcamentoDoAno, nome, valor, data);
                    }
                    return true;
                }, sucesso -> ligarPoupanca(vista, linhas));
            } catch (NumberFormatException erro) {
                mensagem.setText("Indica um valor alvo válido.");
            } catch (RuntimeException erro) {
                mensagem.setText(erro.getMessage());
            }
        });
    }

    private static HBox linhaHistorico(String ano, String nome, String data, String valor, boolean cabecalho) {
        var periodo = new Label(ano);
        periodo.getStyleClass().add("goal-year");
        var titulo = new Label(nome);
        titulo.setWrapText(true);
        titulo.setMinWidth(0);
        titulo.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titulo, Priority.ALWAYS);
        var prazo = new Label(data);
        prazo.getStyleClass().add("goal-date");
        var alvo = new Label(valor);
        alvo.getStyleClass().add("goal-amount");
        var linha = new HBox(16, periodo, titulo, prazo, alvo);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add(cabecalho ? "goal-columns" : "goal-record");
        return linha;
    }

    private static Label tituloMetas(String texto) {
        var titulo = new Label(texto);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    private static void mostrarSecao(javafx.scene.Node secao, boolean mostrar) {
        secao.setVisible(mostrar);
        secao.setManaged(mostrar);
    }

    void ligarCatalogo(BorderPane vista) {
        var lista = (VBox) vista.lookup("#rubric-list");
        var formulario = (VBox) vista.lookup("#rubric-create");
        boolean gerir = conta.usaPersistencia() && conta.administrador();
        texto(vista, "page-subtitle", gerir ? "Gestão de rubricas" : "Consulta das rubricas ativas");
        if (!gerir) {
            formulario.getChildren().setAll(ControlosView.mensagem("Gerir o catálogo requer uma conta persistida de Administrador."));
        }
        ControlosView.carregarPagina(vista, () -> catalogo().listar(gerir), rubricas -> {
            if (gerir && formulario.lookup("#rubric-save") == null) prepararRubrica(vista, formulario);
            lista.getChildren().removeIf(node -> node.getStyleClass().contains("data-row"));
            if (rubricas.isEmpty()) {
                var vazio = ControlosView.mensagem("Nenhuma rubrica ativa encontrada.");
                vazio.getStyleClass().add("data-row");
                lista.getChildren().add(vazio);
            }
            for (Rubrica rubrica : rubricas) {
                var linha = new javafx.scene.layout.FlowPane(10, 6);
                var situacao = new Label(rubrica.isAtivo() ? "Ativa" : "Inativa");
                situacao.getStyleClass().add(rubrica.isAtivo() ? "positive" : "muted");
                linha.getChildren().addAll(new Label(rubrica.getNome()),
                        ControlosView.mensagem(rubrica.getTipoRubrica().getDesignacao()), situacao);
                if (gerir) {
                    linha.getChildren().add(ControlosView.botao("Editar", () ->
                            selecionarRubrica(formulario, rubrica)));
                }
                linha.getStyleClass().add("data-row");
                lista.getChildren().add(linha);
            }
        });
    }

    private void selecionarRubrica(VBox formulario, Rubrica rubrica) {
        boolean editar = rubrica != null;
        formulario.setUserData(rubrica);
        var nome = (TextField) formulario.lookup(".text-field");
        nome.setText(editar ? rubrica.getNome() : "");
        var tipo = (ComboBox<?>) formulario.lookup("#rubric-type");
        tipo.setDisable(editar);
        if (editar) tipo.getSelectionModel().select(tipo.getItems().indexOf(rubrica.getTipoRubrica().getDesignacao()));
        else tipo.getSelectionModel().clearSelection();
        var ativa = (CheckBox) formulario.lookup(".check-box");
        ativa.setSelected(!editar || rubrica.isAtivo());
        ativa.setDisable(!editar);
        ((Label) formulario.lookup(".section-title")).setText(editar ? "Editar rubrica" : "Nova rubrica");
        ((Button) formulario.lookup("#rubric-save")).setText(editar ? "Guardar alterações" : "Guardar rubrica");
        formulario.lookup("#rubric-cancel").setVisible(editar);
        ((Label) formulario.lookup("#rubric-status")).setText("");
        if (editar) nome.requestFocus();
    }

    private void prepararRubrica(BorderPane vista, VBox formulario) {
        var servico = catalogo();
        var sessao = conta.sessao().orElseThrow();
        var nome = (TextField) formulario.lookup(".text-field");
        ComboBox<String> tipo = escolha(vista, "rubric-type");
        tipo.getItems().setAll(servico.getTiposCatalogo().stream().map(TipoRubrica::getDesignacao).toList());
        tipo.getSelectionModel().clearSelection();
        tipo.setValue(null);
        tipo.setPromptText("Escolher tipo");
        var ativa = (CheckBox) formulario.lookup(".check-box");
        var guardar = (Button) formulario.lookup(".button");
        guardar.setId("rubric-save");
        var cancelar = ControlosView.botao("Cancelar", () -> selecionarRubrica(formulario, null));
        cancelar.setId("rubric-cancel");
        cancelar.managedProperty().bind(cancelar.visibleProperty());
        var estado = ControlosView.mensagem("");
        estado.setId("rubric-status");
        formulario.getChildren().addAll(cancelar, estado);
        selecionarRubrica(formulario, null);
        ControlosView.acao(guardar, () -> {
            var escolhido = servico.getTiposCatalogo().stream()
                    .filter(t -> t.getDesignacao().equals(tipo.getValue())).findFirst();
            if (escolhido.isEmpty()) {
                estado.setText("Seleciona o tipo da rubrica.");
                return;
            }
            String texto = nome.getText();
            boolean ativo = ativa.isSelected();
            var original = (Rubrica) formulario.getUserData();
            ControlosView.executarConta(vista, guardar, estado, () -> original == null
                    ? servico.criar(sessao, texto, escolhido.get())
                    : servico.editarNomeEEstado(sessao, original, texto, ativo), nova -> {
                selecionarRubrica(formulario, null);
                estado.setText("Rubrica guardada · " + nova.getNome());
                ligarCatalogo(vista);
            });
        });
    }

    CatalogoRubricasService catalogo() {
        return conta.usaPersistencia() ? servicos().rubricas() : new CatalogoRubricasService(conta.autenticacao());
    }

    void mostrarExcessos(VBox lista, List<Movimento> excessos, Consumer<String> navegar) {
        preencherLinhas(lista, excessos, navegar, "transaction");
    }

    private void preencherLinhas(VBox lista, List<Movimento> itens, Consumer<String> navegar, String estilo) {
        lista.getChildren().clear();
        if (itens.isEmpty()) {
            String dica = estilo.equals("history-row")
                    ? "Sem movimentos. Limpa os filtros ou regista um novo movimento."
                    : "Ainda não há movimentos neste período.";
            lista.getChildren().add(ControlosView.mensagem(dica));
            return;
        }
        for (Movimento movimento : itens) {
            String descricao = movimento.getDescricao();
            var titulo = new Label(descricao);
            titulo.getStyleClass().add("small");
            String data = movimento.getDataDocumento().format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
            var legenda = new Label(data + " · " + movimento.getRubrica().getNome());
            legenda.getStyleClass().addAll("caption", "muted");
            var espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            boolean rendimento = TipoRubrica.RENDIMENTO.equals(tipo(movimento));
            var montante = new Label((rendimento ? "+" : "−") + moeda(movimento.getValor()));
            montante.getStyleClass().add(rendimento ? "positive" : "negative");
            montante.setMinWidth(Region.USE_PREF_SIZE);
            var detalhe = new VBox(4, titulo, legenda);
            detalhe.setMinWidth(0);
            var conteudo = new HBox(8, detalhe, espaco, montante);
            conteudo.setAlignment(Pos.CENTER_LEFT);
            conteudo.setFillHeight(false);
            conteudo.setMinWidth(0);
            var linha = new Button();
            linha.setGraphic(conteudo);
            conteudo.prefWidthProperty().bind(linha.widthProperty().subtract(36));
            linha.getStyleClass().add(estilo);
            linha.setMaxHeight(Region.USE_PREF_SIZE);
            linha.setMaxWidth(Double.MAX_VALUE);
            String info = descricao + " · " + montante.getText() + "\n" + legenda.getText();
            if (movimento.getNomeComercial() != null && !movimento.getNomeComercial().isBlank()) {
                info += "\n" + movimento.getNomeComercial();
            }
            linha.setAccessibleText("Abrir detalhe de " + info.replace("\n", " · "));
            ControlosView.detalhe(linha, info);
            linha.setOnAction(evento -> {
                selecionado = movimento;
                navegar.accept("movimento-detalhe");
            });
            lista.getChildren().add(linha);
        }
    }

    static void prepararRubricas(ComboBox<Rubrica> caixa, String vazio) {
        caixa.getItems().clear();
        caixa.setValue(null);
        caixa.setPromptText(vazio);
        caixa.setCellFactory(ignored -> celulaRubrica(vazio));
        caixa.setButtonCell(celulaRubrica(vazio));
    }

    private static ListCell<Rubrica> celulaRubrica(String vazio) {
        return celulaRubrica(vazio, Rubrica::getNome);
    }

    static ListCell<Rubrica> celulaRubrica(String vazio, java.util.function.Function<Rubrica, String> texto) {
        return new ListCell<>() {
            @Override
            protected void updateItem(Rubrica item, boolean empty) {
                super.updateItem(item, empty);
                setText(item != null ? texto.apply(item) : empty && getIndex() >= 0 ? null : vazio);
            }
        };
    }

    private String tipo(Movimento movimento) {
        return movimento.getRubrica().getTipoRubrica().getDesignacao();
    }

    private String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PORTUGAL).format(valor);
    }

    @SuppressWarnings("unchecked")
    private <T> ComboBox<T> escolha(BorderPane vista, String id) {
        return (ComboBox<T>) vista.lookup("#" + id);
    }

    private Button botao(BorderPane vista, String id) {
        return (Button) vista.lookup("#" + id);
    }

    private void texto(BorderPane vista, String id, String mensagem) {
        ((Label) vista.lookup("#" + id)).setText(mensagem);
    }
}
