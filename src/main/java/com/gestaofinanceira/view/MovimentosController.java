package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.alertas.CorSemaforo;
import com.gestaofinanceira.controller.alertas.JustificacaoService;
import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.analise.IndicadorRubrica;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.AlertaLinha;
import com.gestaofinanceira.controller.gerirobjetivospoupanca.ObjetivosPoupancaService;
import com.gestaofinanceira.controller.gerirrubricas.CatalogoRubricasService;
import com.gestaofinanceira.dao.AvisoDao.Aviso;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.ConsultaMovimentoService.InformacaoMovimento;
import com.gestaofinanceira.service.ConsultaMovimentoService.ParcelaPessoal;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.Sessao;
import com.gestaofinanceira.service.exportarmovimentos.ExportarMovimentosService;
import com.gestaofinanceira.service.exportarmovimentos.FiltroMovimentos;
import com.gestaofinanceira.service.lerpdf.LeituraFatura;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;
import com.gestaofinanceira.service.validarnif.NifPt;
import com.gestaofinanceira.service.validarnif.NifService;

import java.io.File;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.function.Consumer;

import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.chart.XYChart.Data;
import javafx.scene.chart.XYChart.Series;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SingleSelectionModel;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

final class MovimentosController {
    private static final Locale PORTUGAL = Locale.forLanguageTag("pt-PT");
    private static final DateTimeFormatter PERIODO = DateTimeFormatter.ofPattern("MMMM uuuu", PORTUGAL);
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

    void selecionarAgregado(Membro membro) {
        limparSelecao();
        partilhado = membro;
    }

    boolean gestorAtual() {
        if (conta.usaPersistencia() && partilhado == null && !conta.temPessoal()) return false;
        Membro atual = membro();
        return atual.isAtivo() && PapelAgregado.GESTOR.equalsIgnoreCase(atual.getPapelAgregado().getDesignacao());
    }

    Membro partilhado() {
        return partilhado;
    }

    static final String SEM_REPETICAO = "Não se repete";
    private String avisoRegisto;
    private Movimento selecionado;
    private String notaSelecionada = "";
    private boolean selecionadoDividido;
    private boolean editar;
    private Rascunho rascunho;
    private Rascunho antesDaTroca;
    private Rascunho antesDoPrimeiroPdf;
    private LeituraFatura leitura;

    // Ao sair para a pré-visualização do PDF guardamos os campos, incluindo os ainda por validar.
    record Rascunho(Movimento original, Membro destino, String tipo, Rubrica rubrica,
                    String descricao, String valor, String nomeComercial, String data,
                    boolean necessaria, boolean dividir, String metodo, String frequencia,
                    String fim, FornecedorView.Dados fornecedor, LeituraFatura.Anexo pdf,
                    ReferenciaPdf pdfOriginal, String nota, boolean faturaAplicada, boolean consultarNif,
                    String indicioRubrica) {

        Rascunho aplicarFatura(String descricaoLida, String valorLido, String diaLido,
                               boolean usarNif, String nif, String indicioLido) {
            // Só os dados revistos neste PDF podem preencher os campos da fatura.
            String tipoFatura = usarNif && NifPt.empresa(nif) ? TipoRubrica.GASTO : tipo;
            FornecedorView.Dados dados = new FornecedorView.Dados(usarNif ? nif : "", "", "");
            return new Rascunho(original, destino, tipoFatura, null, descricaoLida,
                    valorLido, "", diaLido, necessaria, dividir, metodo, frequencia,
                    fim, dados, pdf, pdfOriginal, nota, true, usarNif, indicioLido);
        }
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
        antesDaTroca = null;
        antesDoPrimeiroPdf = null;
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
        Utilizador utilizador = conta.sessao().orElseThrow().getUtilizador();
        for (Membro membro : conta.autenticacao().listarMembros()) {
            if (membro.getUtilizador() == utilizador && membro.isAtivo()) return membro;
        }
        throw new IllegalStateException("A conta não tem participação ativa.");
    }

    List<Movimento> movimentosPessoais() {
        Agregado agregado = membro().getAgregado();
        if (conta.usaPersistencia()) {
            return servicos().movimentoDao.listarPorAgregado(agregado.getId());
        }
        List<Movimento> pessoais = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            if (movimento.getAgregado() == agregado) pessoais.add(movimento);
        }
        return List.copyOf(pessoais);
    }

    List<FechoMensal> fechosPessoais() {
        Agregado agregado = membro().getAgregado();
        if (conta.usaPersistencia()) {
            return servicos().fechoDao.listarPorAgregado(agregado.getId());
        }
        List<FechoMensal> pessoais = new ArrayList<>();
        for (FechoMensal fecho : fechos) {
            if (fecho.getAgregado() == agregado) pessoais.add(fecho);
        }
        return List.copyOf(pessoais);
    }

    void acrescentarFecho(FechoMensal fecho) {
        fechos.add(fecho);
    }

    MovimentoService prepararRegisto() {
        MovimentoService atual = servico();
        avisoRegisto = null;
        return atual;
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
        Membro participacao = membro();
        List<Membro> participacoes = participacoesLocais();
        ControlosView.carregarPagina(vista, () -> consultar(participacao, participacoes, new FiltroMovimentos()),
                lista -> mostrarHistorico(vista, navegar, participacao, participacoes, lista));
    }

    private void mostrarHistorico(BorderPane vista, Consumer<String> navegar, Membro participacao,
                                  List<Membro> participacoes, List<Movimento> disponiveis) {
        texto(vista, "page-subtitle", conta.usaPersistencia() ? "Histórico de movimentos · " + nomeContexto(participacao) : "Movimentos introduzidos nesta execução");
        TextField pesquisa = (TextField) vista.lookup("#movement-search");
        ComboBox<String> periodo = escolha(vista, "movement-period-filter");
        ComboBox<Rubrica> categoria = escolha(vista, "movement-category-filter");
        Label estado = (Label) vista.lookup("#movement-history-status");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        periodo.getItems().setAll(TODOS, MES, TRIMESTRE, ANO, FiltrosHistorico.INTERVALO);
        periodo.setValue(TODOS);
        prepararRubricas(categoria, "Todas as categorias");
        categoria.getItems().add(null);
        categoria.getItems().addAll(disponiveis.stream().map(Movimento::getRubrica).distinct().toList());
        FiltrosHistorico extras = new FiltrosHistorico((VBox) vista.lookup(".filter-panel"), periodo, disponiveis);
        Runnable filtrar = () -> {
            try {
                FiltroMovimentos filtro = filtro(periodo.getValue(), categoria.getValue(), pesquisa.getText(), extras);
                ControlosView.executarConta(vista, null, estado, () -> consultar(participacao, participacoes, filtro),
                        lista -> apresentarHistorico(vista, lista, navegar));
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
                apresentarHistorico(vista, ordenarHistorico(resultado.getMovimentos()), navegar);
                estado.setText("");
                if (resultado.isVazio()) {
                    estado.setText("O filtro atual não tem movimentos para exportar.");
                    return;
                }
                FileChooser seletor = new FileChooser();
                seletor.setTitle("Exportar movimentos filtrados");
                seletor.setInitialFileName("movimentos.csv");
                seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Ficheiro CSV", "*.csv"));
                File destino = seletor.showSaveDialog(vista.getScene().getWindow());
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
        YearMonth inicio = YearMonth.from(lista.get(lista.size() - 1).getDataDocumento());
        YearMonth fim = YearMonth.from(lista.get(0).getDataDocumento());
        boolean dias = inicio.equals(fim);
        boolean anos = fim.isAfter(inicio.plusMonths(11));
        String unidade = "mês";
        String padrao = "MMM yy";
        if (anos) {
            unidade = "ano";
            padrao = "uuuu";
        } else if (dias) {
            unidade = "dia";
            padrao = "dd MMM";
        }
        DateTimeFormatter formato = DateTimeFormatter.ofPattern(padrao, PORTUGAL);
        TreeMap<LocalDate, BigDecimal[]> totais = new java.util.TreeMap<LocalDate, BigDecimal[]>();
        for (Movimento movimento : lista) {
            LocalDate data = movimento.getDataDocumento();
            if (anos) data = data.withDayOfYear(1);
            else if (!dias) data = data.withDayOfMonth(1);
            BigDecimal[] totaisDoPeriodo = totais.get(data);
            if (totaisDoPeriodo == null) {
                totaisDoPeriodo = new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
                totais.put(data, totaisDoPeriodo);
            }
            int indice = TipoRubrica.RENDIMENTO.equals(tipo(movimento)) ? 0 : 1;
            totaisDoPeriodo[indice] = totaisDoPeriodo[indice].add(movimento.getValor());
        }

        NumberAxis eixo = new NumberAxis();
        eixo.setMinorTickVisible(false);
        BarChart<String, Number> grafico = new BarChart<String, Number>(new CategoryAxis(), eixo);
        grafico.setAnimated(false);
        grafico.setPrefHeight(196);
        grafico.setMaxWidth(Math.max(320, totais.size() * 120));
        painel.setAlignment(Pos.CENTER);
        grafico.setMinSize(0, 180);
        grafico.setCategoryGap(totais.size() > 12 ? 4 : 12);
        grafico.setBarGap(2);
        grafico.getStyleClass().add("margem-chart");
        grafico.setAccessibleText("Rendimentos e gastos filtrados por " + unidade);
        for (int i = 0; i < 2; i++) {
            Series<String, Number> serie = new XYChart.Series<String, Number>();
            serie.setName(i == 0 ? "Rendimentos" : "Gastos");
            for (Entry<LocalDate, BigDecimal[]> total : totais.entrySet()) {
                serie.getData().add(new XYChart.Data<>(total.getKey().format(formato), total.getValue()[i]));
            }
            grafico.getData().add(serie);
            for (Data<String, Number> ponto : serie.getData()) {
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

        Button anterior = new Button("Anterior");
        Button seguinte = new Button("Seguinte");
        ComboBox<String> pagina = new ComboBox<String>();
        pagina.setAccessibleText("Página do histórico");
        pagina.getStyleClass().add("soft-field");
        anterior.getStyleClass().add("outline-button");
        seguinte.getStyleClass().add("outline-button");
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("MMM uuuu", PORTUGAL);
        for (int i = 0; i < lista.size(); i += MOVIMENTOS_POR_PAGINA) {
            int numero = pagina.getItems().size() + 1;
            pagina.getItems().add("Pág. " + numero + " · " + lista.get(i).getDataDocumento().format(formato));
        }
        barra.getChildren().addAll(anterior, pagina, seguinte);
        SingleSelectionModel<String> selecao = pagina.getSelectionModel();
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
        FiltroMovimentos filtro = extras.ler(FiltrosHistorico.INTERVALO.equals(periodo)).rubrica(categoria).pesquisa(pesquisa);
        return switch (periodo) {
            case MES -> filtro.periodo(mes.atDay(1), mes.atEndOfMonth());
            case TRIMESTRE -> filtro.periodo(mes.minusMonths(2).atDay(1), mes.atEndOfMonth());
            case ANO -> filtro.periodo(mes.withMonth(1).atDay(1), mes.withMonth(12).atEndOfMonth());
            default -> filtro;
        };
    }

    private List<Movimento> consultar(Membro participacao, List<Membro> participacoes, FiltroMovimentos filtro) {
        List<Movimento> resultado = conta.usaPersistencia()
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

    record Revisao(String grupo, String tipo, String rubrica, String descricao, String valor,
                           LocalDate dia, String divisao, boolean recorrente, boolean podeRepetir,
                           String nomeComercial, String nif, boolean semAtividade, String anexo) {}

    static boolean reverMovimento(BorderPane vista, Revisao dados, CheckBox necessaria,
                                  ComboBox<String> frequencia, DatePicker fim) {
        Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
        ControlosView.prepararConfirmacao(vista, aviso, dados.divisao() == null ? "Confirmar e guardar" : "Continuar para divisão");
        aviso.setTitle("Rever movimento");
        aviso.setHeaderText(null);
        DialogPane painel = aviso.getDialogPane();
        painel.setPrefWidth(480);
        ((Button) painel.lookupButton(ButtonType.CANCEL)).setText("Voltar a editar");
        Label titulo = new Label(dados.tipo() + " · " + dados.valor());
        titulo.getStyleClass().add("section-title");
        String data = dados.dia().format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        VBox corpo = new VBox(12, titulo, ControlosView.mensagem(dados.grupo() + " · " + data),
                ControlosView.mensagem(dados.descricao().strip() + " · " + dados.rubrica()));
        if (dados.nomeComercial() != null && !dados.nomeComercial().isBlank()) {
            corpo.getChildren().add(ControlosView.mensagem("Nome comercial · " + dados.nomeComercial().strip()));
        }
        if (dados.nif() != null && !dados.nif().isBlank()) {
            String nota = dados.semAtividade() ? " (sem CAE, o fornecedor não será associado)" : "";
            corpo.getChildren().add(ControlosView.mensagem("NIF · " + dados.nif().strip() + nota));
        }
        if (dados.anexo() != null) corpo.getChildren().add(ControlosView.mensagem(dados.anexo()));
        CheckBox marca = new CheckBox("Gasto necessário");
        ComboBox<String> repetir = new ComboBox<String>();
        DatePicker limite = new DatePicker();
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
                Label erro = ControlosView.mensagem("");
                erro.managedProperty().bind(erro.textProperty().isNotEmpty());
                corpo.getChildren().addAll(new Label("Recorrência"), new HBox(8, repetir, limite), erro);
                painel.lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
                    if (SEM_REPETICAO.equals(repetir.getValue())) return;
                    LocalDate ate = limite.getConverter().fromString(limite.getEditor().getText());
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
            Label classificacao = ControlosView.mensagem("");
            classificacao.textProperty().bind(javafx.beans.binding.Bindings.when(marca.selectedProperty())
                    .then("Será registado como necessário.").otherwise("Será registado como não necessário."));
            corpo.getChildren().addAll(marca, classificacao);
        }
        if (dados.divisao() != null) corpo.getChildren().add(ControlosView.mensagem("Partilha · " + dados.divisao()));
        ScrollPane resumo = new ScrollPane(corpo);
        resumo.setFitToWidth(true);
        resumo.setMaxHeight(380);
        resumo.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        painel.setContent(resumo);
        if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return false;
        if (dados.podeRepetir()) {
            frequencia.setValue(repetir.getValue());
            fim.setValue(limite.getValue());
            fim.getEditor().setText(limite.getConverter().toString(limite.getValue()));
        }
        necessaria.setSelected(marca.isSelected());
        return true;
    }

    List<Membro> destinosDespesa() {
        if (conta.usaPersistencia()) return servicos().agregados().destinosDeDespesa();

        Utilizador utilizador = conta.sessao().orElseThrow().getUtilizador();
        List<Membro> destinos = new ArrayList<>();
        for (Membro membro : participacoesLocais()) {
            if (membro.getUtilizador() == utilizador && membro.isAtivo() && membro.getAgregado().isAtivo()) {
                destinos.add(membro);
            }
        }
        return List.copyOf(destinos);
    }

    boolean pessoal(Membro destino) {
        if (!conta.usaPersistencia()) return true;
        if (!conta.temPessoal()) return false;
        Long pessoalId = conta.membroPersistido().getAgregado().getId();
        return pessoalId.equals(destino.getAgregado().getId());
    }

    void ligarFormulario(BorderPane vista, Consumer<String> navegar) {
        Movimento original = null;
        if (rascunho != null) {
            original = rascunho.original();
        } else if (editar) {
            original = selecionado;
        }
        FormularioMovimento formulario = new FormularioMovimento(
                this, conta, vista, navegar, original, rascunho, notaSelecionada);
        if (rascunho == null || rascunho.pdf() == null) antesDoPrimeiroPdf = null;
        rascunho = null;
        antesDaTroca = null;
        leitura = null;
        editar = false;
        formulario.ligar(selecionadoDividido, antesDoPrimeiroPdf);
    }

    void prepararLeitura(Rascunho anterior, LeituraFatura resultado, Rascunho restaurar) {
        rascunho = anterior;
        // Cancelar volta ao último rascunho. Manter original desfaz todas as trocas de PDF.
        if (restaurar == null || restaurar.pdf() == null) antesDoPrimeiroPdf = restaurar;
        antesDaTroca = restaurar;
        leitura = resultado;
    }

    // Só passamos ao agregado escolhido depois de guardar a despesa com sucesso.
    void concluirRegisto(GravacaoMovimento pedido, Movimento guardado, boolean novo) {
        if (novo && conta.usaPersistencia()) {
            Membro destino = pedido.getParticipante();
            partilhado = pessoal(destino) ? null : destino;
        } else if (novo) {
            movimentos.add(guardado);
        }
        selecionado = guardado;
        avisoRegisto = pedido.getAviso();
    }

    boolean temFaturaParaRever() {
        return leitura != null && rascunho != null;
    }

    void ligarLeitura(BorderPane vista, Consumer<String> navegar) {
        DatePicker data = (DatePicker) vista.lookup("#ocr-date");
        TextField descricao = (TextField) vista.lookup("#ocr-description");
        TextField valor = (TextField) vista.lookup("#ocr-amount");
        VBox painelNif = (VBox) vista.lookup("#ocr-nif-panel");
        Label estado = (Label) vista.lookup("#ocr-status");
        texto(vista, "page-subtitle", "Ao aplicar, os dados deste PDF substituem os anteriores. Preenche o que faltar.");
        data.setValue(leitura.getData());
        data.getEditor().setText(data.getConverter().toString(leitura.getData()));
        descricao.clear();
        valor.setText(leitura.getTotal() == null ? "" : leitura.getTotal().toPlainString().replace('.', ','));
        if (rascunho.original() != null && selecionadoDividido) {
            valor.setText(rascunho.valor());
            valor.setEditable(false);
            texto(vista, "page-subtitle", "O total do gasto dividido mantém-se após a leitura.");
        }
        estado.setText(leitura.isManual() ? "Sem QR fiscal válido. Preenche os dados manualmente."
                : "Confirma a data e o total em euros lidos do QR fiscal.");
        TextField campoNif = new TextField(leitura.getNif() == null ? "" : leitura.getNif());
        CheckBox usarNif = new CheckBox();
        prepararConsultaNif(painelNif, estado, campoNif, usarNif);
        if (antesDaTroca != null) {
            Button cancelar = botao(vista, "go-registar-movimento");
            cancelar.setText(antesDaTroca.pdfOriginal() == null && antesDaTroca.pdf() == null
                    ? "Cancelar leitura" : "Cancelar substituição");
            ControlosView.acao(cancelar, () -> {
                rascunho = antesDaTroca;
                leitura = null;
                navegar.accept("registar-movimento");
            });
        }

        ControlosView.acao(botao(vista, "ocr-apply"), () -> {
            String dia = data.getEditor().getText();
            if (!dia.isBlank() && data.getConverter().fromString(dia) == null) {
                estado.setText("Indica uma data válida.");
                return;
            }
            String nif = NifService.limpar(campoNif.getText());
            if (usarNif.isSelected() && !NifService.isNifPortuguesValido(nif)) {
                estado.setText("Confirma os nove algarismos do NIF do fornecedor.");
                return;
            }
            rascunho = rascunho.aplicarFatura(descricao.getText(), valor.getText(), dia,
                    usarNif.isSelected(), nif, leitura.getIndicioRubrica());
            leitura = null;
            navegar.accept("registar-movimento");
        });
    }

    private void prepararConsultaNif(VBox painelNif, Label estado, TextField campoNif, CheckBox usarNif) {
        if (!conta.usaPersistencia()) return;

        FornecedorView.Dados dados = rascunho.fornecedor();
        if (!dados.vazio() && !campoNif.getText().isBlank() && !campoNif.getText().equals(dados.nif())) {
            estado.setText("O NIF desta fatura é diferente. Confirma o fornecedor antes de guardar.");
        }
        campoNif.setId("ocr-nif");
        campoNif.setPromptText("NIF do fornecedor");
        campoNif.getStyleClass().add("soft-field");
        usarNif.setId("ocr-use-nif");
        usarNif.setWrapText(true);
        atualizarConsultaNif(campoNif.getText(), usarNif);
        campoNif.textProperty().addListener((campo, antes, agora) -> atualizarConsultaNif(agora, usarNif));
        Label rotulo = new Label("NIF do fornecedor");
        rotulo.getStyleClass().addAll("caption", "muted");
        painelNif.getChildren().addAll(rotulo, campoNif, usarNif);
        painelNif.setManaged(true);
        painelNif.setVisible(true);
    }

    private void atualizarConsultaNif(String nif, CheckBox usarNif) {
        boolean empresa = NifPt.empresa(nif);
        usarNif.setSelected(empresa);
        if (empresa) {
            usarNif.setText("Consultar no nif.pt e classificar o gasto ao aplicar");
        } else {
            usarNif.setText("Procurar nos fornecedores ao aplicar");
        }
    }

    void ligarDetalhe(BorderPane vista, Consumer<String> navegar) {
        if (conta.usaPersistencia()) {
            ConsultaMovimentoService consultaMySql = servicos().consultas;
            Long grupo = membro().getAgregado().getId();
            Long id = selecionado.getId();
            ControlosView.carregarPagina(vista, () -> consultaMySql.consultarInformacao(grupo, id),
                    dados -> mostrarDetalhe(vista, navegar, dados));
        } else {
            consulta.consultarJustificacoes(membro(), participacoesLocais(), selecionado, List.of());
            mostrarDetalhe(vista, navegar, null);
        }
    }

    private void mostrarDetalhe(BorderPane vista, Consumer<String> navegar, InformacaoMovimento informacao) {
        if (informacao != null) {
            atualizarMovimentoSelecionado(vista, informacao);
            mostrarNotasEParcela(vista, informacao);
        }
        mostrarDadosMovimento(vista);
        avisoRegisto = null;
        if (conta.usaPersistencia()) {
            ligarJustificacao(vista, navegar);
        }
        if (podeEditarMovimento(vista)) {
            ligarEdicaoMovimento(vista, navegar);
        }
    }

    private void atualizarMovimentoSelecionado(BorderPane vista, InformacaoMovimento informacao) {
        selecionado = informacao.movimento();
        selecionadoDividido = informacao.dividida();
        notaSelecionada = informacao.nota();
        texto(vista, "movement-detail-sharing", informacao.dividida() ? "Partilhada" : "Não partilhada");
        String anexo = informacao.documento();
        texto(vista, "movement-detail-document", anexo);
        if (!"Sem anexo".equals(anexo)) {
            DocumentoView.ligarAbertura(vista, servicos().faturas, selecionado);
        }
    }

    private void mostrarNotasEParcela(BorderPane vista, InformacaoMovimento informacao) {
        VBox notas = (VBox) vista.lookup("#movement-detail-alerts");
        Label titulo = new Label("Alertas e justificações");
        titulo.getStyleClass().add("section-title");
        notas.getChildren().setAll(titulo);
        if (notaSelecionada != null && !notaSelecionada.isBlank()) {
            notas.getChildren().add(ControlosView.mensagem("Nota · " + notaSelecionada));
        }
        if (avisoRegisto != null && !avisoRegisto.isBlank()) {
            String data = selecionado.getDataRegisto().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"));
            notas.getChildren().add(ControlosView.mensagem(data + " · " + avisoRegisto));
        }
        for (Justificacao nota : informacao.justificacoes()) {
            String data = nota.getData() == null ? "Data indisponível"
                    : nota.getData().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"));
            notas.getChildren().add(ControlosView.mensagem(data + " · " + nota.getMotivoJustificacao().getDesignacao()
                    + (nota.getNota() == null ? "" : " · " + nota.getNota())));
        }
        if (notas.getChildren().size() == 1) {
            notas.getChildren().add(ControlosView.mensagem(
                    "Sem justificações registadas. Os alertas são apresentados no registo."));
        }
        ParcelaPessoal parcela = informacao.parcela().orElse(null);
        if (parcela != null) {
            Label resumo = ControlosView.mensagem("A minha parcela · " + moeda(parcela.valor()) + " · "
                    + parcela.percentagem().stripTrailingZeros().toPlainString().replace('.', ',')
                    + "% · " + parcela.estado());
            resumo.setId("movement-detail-parcel");
            notas.getChildren().add(resumo);
        }
    }

    private void mostrarDadosMovimento(BorderPane vista) {
        texto(vista, "page-subtitle", nomeContexto(selecionado.getAgregado()));
        texto(vista, "movement-detail-name", selecionado.getDescricao());
        texto(vista, "movement-detail-author", "Autor · " + selecionado.getUtilizador().getNome());
        String comercial = selecionado.getNomeComercial();
        if (comercial != null && !comercial.isBlank()) {
            mostrarDado(vista, "movement-detail-commercial", "Nome comercial · " + comercial);
        }
        Fornecedor fornecedor = selecionado.getFornecedor();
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
        mostrarMontante(montante, selecionado);
        Label estadoDocumento = (Label) vista.lookup("#movement-document-status");
        estadoDocumento.managedProperty().bind(estadoDocumento.textProperty().isNotEmpty());
        texto(vista, "movement-detail-status", conta.usaPersistencia() ? "" : "As alterações ficam em memória.");
        Label estadoMovimento = (Label) vista.lookup("#movement-detail-status");
        estadoMovimento.managedProperty().bind(estadoMovimento.textProperty().isNotEmpty());
    }

    private boolean podeEditarMovimento(BorderPane vista) {
        String motivo;
        if (conta.usaPersistencia() && !MovimentoService.autorOuGestor(membro(), selecionado)) {
            motivo = "Só o autor ou o gestor pode editar ou desativar este movimento.";
        } else if (selecionado.getFechoMensal() != null && selecionado.getFechoMensal().isBloqueado()) {
            motivo = "O mês está fechado. O movimento não pode ser alterado.";
        } else {
            return true;
        }
        botao(vista, "movement-edit").setDisable(true);
        botao(vista, "movement-remove").setDisable(true);
        vista.lookup("#movement-risk").setVisible(false);
        vista.lookup("#movement-risk").setManaged(false);
        texto(vista, "movement-detail-status", motivo);
        return false;
    }

    private void ligarEdicaoMovimento(BorderPane vista, Consumer<String> navegar) {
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
        Button remover = botao(vista, "movement-remove");
        ControlosView.acao(remover, () -> {
            if (!confirmarDesativacao(vista)) {
                return;
            }
            Movimento movimento = selecionado;
            Label estado = (Label) vista.lookup("#movement-detail-status");
            ControlosView.executarConta(vista, remover, estado, () -> {
                servico().eliminarMovimento(movimento);
                return true;
            }, resultado -> navegar.accept("movements"));
        });
    }

    private boolean confirmarDesativacao(BorderPane vista) {
        boolean recorrente = selecionado.getDespesaRecorrente() != null;
        String acao = recorrente ? "Desativar ocorrência" : "Desativar movimento";
        Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
        ControlosView.prepararConfirmacao(vista, aviso, acao);
        ControlosView.destacarPerigo(aviso, acao);
        aviso.setHeaderText("Desativar «" + selecionado.getDescricao() + "»?");
        aviso.setContentText("O registo deixa de aparecer no histórico e nos totais."
                + (recorrente ? " As restantes ocorrências mantêm-se." : ""));
        return aviso.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void mostrarDado(BorderPane vista, String id, String conteudo) {
        Label campo = (Label) vista.lookup("#" + id);
        campo.setText(conteudo);
        campo.setVisible(true);
        campo.setManaged(true);
    }

    private void ligarJustificacao(BorderPane vista, Consumer<String> navegar) {
        VBox painel = (VBox) vista.lookup("#movement-detail-alerts");
        Label estado = (Label) vista.lookup("#movement-detail-status");
        Button adicionar = new Button("Justificar movimento");
        adicionar.getStyleClass().add("outline-button");
        painel.getChildren().add(adicionar);
        Movimento movimento = selecionado;
        ControlosView.acao(adicionar, () -> ControlosView.executar(vista, adicionar, estado,
                () -> servicos().motivoDao.listarTodos(),
                motivos -> mostrarJustificacao(vista, adicionar, movimento, motivos, navegar)));
    }

    private void mostrarJustificacao(BorderPane vista, Button adicionar, Movimento movimento,
            List<com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao> motivos, Consumer<String> navegar) {
        VBox painel = (VBox) vista.lookup("#movement-detail-alerts");
        Label estado = (Label) vista.lookup("#movement-detail-status");
        if (motivos.isEmpty()) {
            estado.setText("Não há motivos de justificação no catálogo.");
            return;
        }
        ComboBox<String> escolha = new ComboBox<String>();
        escolha.setId("justification-reason");
        escolha.setPromptText("Escolher motivo");
        escolha.getStyleClass().add("soft-field");
        motivos.forEach(motivoJustificacao -> escolha.getItems().add(motivoJustificacao.getDesignacao()));
        TextField nota = new TextField();
        nota.setId("justification-note");
        nota.setPromptText("Nota (opcional)");
        nota.getStyleClass().add("soft-field");
        Button guardar = new Button("Guardar justificação");
        guardar.getStyleClass().add("action-button");
        VBox formulario = new VBox(8, ControlosView.mensagem("Motivo da justificação"), escolha, nota);
        Button cancelar = ControlosView.botao("Cancelar", () -> {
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
            String texto = nota.getText();
            MotivoJustificacao motivo = motivos.get(indice);
            JustificacaoService servico = new com.gestaofinanceira.controller.alertas.JustificacaoService(alertas, autenticacao());
            ControlosView.executarConta(vista, guardar, estado, () ->
                    servico.justificar(movimento.getAgregado().getId(), movimento.getId(),
                            motivo.getId(), texto), gravada -> navegar.accept("movimento-detalhe"));
        });
    }

    private void ligarSerie(BorderPane vista, Consumer<String> navegar) {
        Movimento movimento = selecionado;
        DespesaRecorrente serie = movimento.getDespesaRecorrente();
        VBox painel = (VBox) vista.lookup("#movement-detail-alerts");
        Label estado = (Label) vista.lookup("#movement-detail-status");
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("dd/MM/uuuu");
        painel.getChildren().add(ControlosView.mensagem(serie.getPeriodicidade().getDesignacao()
                + " · " + serie.getDataInicio().format(formato) + " a " + serie.getDataFim().format(formato)));
        botao(vista, "movement-edit").setText("Editar ocorrência");
        botao(vista, "movement-remove").setText("Desativar ocorrência");
        texto(vista, "movement-risk-help", "Desativar esta ocorrência retira apenas este registo do histórico e dos totais.");
        if (!serie.isAtiva()) return;
        TextField nome = new TextField(movimento.getDescricao());
        TextField valor = new TextField(movimento.getValor().toPlainString().replace('.', ','));
        nome.setAccessibleText("Descrição desta ocorrência e das seguintes");
        valor.setAccessibleText("Valor desta ocorrência e das seguintes");
        nome.getStyleClass().add("soft-field");
        valor.getStyleClass().add("soft-field");
        Button guardar = new Button("Alterar esta e as seguintes");
        guardar.getStyleClass().add("outline-button");
        ControlosView.acao(guardar, () -> {
            try {
                BigDecimal novoValor = new BigDecimal(valor.getText().strip().replace(',', '.'));
                String descricao = nome.getText();
                ControlosView.executarConta(vista, guardar, estado,
                        () -> servico().alterarEsteESeguintes(movimento, novoValor, descricao),
                        alteradas -> navegar.accept("movements"));
            } catch (NumberFormatException erro) {
                estado.setText("Indica um valor válido em euros.");
            }
        });
        Button terminar = ControlosView.confirmarPerigo(vista, estado, "Terminar série",
                "Desativar esta ocorrência e as seguintes a partir de " + movimento.getDataDocumento().format(formato) + "?",
                () -> servico().terminarSerie(movimento, movimento.getDataDocumento(), servicos().recorrencias),
                () -> navegar.accept("movements"));
        painel.getChildren().addAll(ControlosView.mensagem("Descrição e valor desta ocorrência e das seguintes"),
                nome, valor, guardar);
        ((VBox) vista.lookup("#movement-risk")).getChildren().addAll(
                ControlosView.mensagem("Terminar a série desativa esta ocorrência e todas as seguintes."), terminar);
    }

    Indicadores indicadores(YearMonth periodo, List<LinhaOrcamento> linhas) {
        Membro participacao = membro();
        FiltroMovimentos filtro = new FiltroMovimentos().periodo(periodo.atDay(1), periodo.atEndOfMonth());
        List<Movimento> lista = consultar(participacao, participacoesLocais(), filtro);
        return analise.doMes(participacao.getAgregado(), periodo, lista, linhas);
    }

    record DadosPainel(List<Movimento> lista, List<LinhaOrcamento> linhas, ConfiguracaoAlertas alertas) {}

    DadosPainel lerPainel(List<LinhaOrcamento> linhas, FiltroMovimentos filtro) {
        Membro atual = membro();
        return new DadosPainel(consultar(atual, participacoesLocais(), filtro), linhas, configuracaoAlertas(atual));
    }

    void ligarPainel(BorderPane vista, Consumer<String> navegar, OrcamentosController orcamentos) {
        ControlosView.carregarPagina(vista, conta.usaPersistencia(),
                () -> lerPainel(orcamentos.linhasPessoais(), new FiltroMovimentos()),
                dados -> mostrarPainel(vista, navegar, dados, totais -> {
                    botao(vista, "go-budget").setOnAction(e -> {
                        orcamentos.selecionarAno(totais.inicio().getYear());
                        navegar.accept("budget");
                    });
                }));
    }

    void mostrarPainel(BorderPane vista, Consumer<String> navegar, DadosPainel dados,
                       Consumer<Indicadores> aoAlterarPeriodo) {
        Membro participacao = membro();
        boolean agregado = partilhado != null;
        Label avatar = (Label) vista.lookup(".avatar");
        avatar.setText(participacao.getUtilizador().getNome().substring(0, 1).toUpperCase(PORTUGAL));
        VBox atividade = (VBox) vista.lookup("#recent-activity");
        atividade.getChildren().removeIf(node -> node.getId() != null && node.getId().startsWith("dashboard-transaction-"));
        VBox linhas = new VBox(2);
        atividade.getChildren().add(1, linhas);

        ComboBox<String> periodo = escolha(vista, "dashboard-period");
        int atual = LocalDate.now().getYear();
        ComboBox<Integer> anos = escolha(vista, "dashboard-calendar-year");
        anos.getItems().setAll(anosPainel(dados, atual));
        anos.setValue(atual);
        boolean anoSeparado = !agregado || anos.getItems().size() > 1;
        mostrarSecao(anos, anoSeparado);
        ControlosView.acao(botao(vista, "dashboard-year"), () -> periodo.getSelectionModel().selectFirst());
        periodo.getItems().add(anoSeparado ? "Ano completo" : "Ano de " + atual);
        DateTimeFormatter formato = DateTimeFormatter.ofPattern(anoSeparado ? "MMMM" : "MMMM uuuu", PORTUGAL);
        for (int mes = 1; mes <= 12; mes++) {
            String nome = YearMonth.of(atual, mes).format(formato);
            periodo.getItems().add(Character.toUpperCase(nome.charAt(0)) + nome.substring(1));
        }
        periodo.getSelectionModel().selectFirst();
        Runnable atualizar = () -> {
            int mes = periodo.getSelectionModel().getSelectedIndex();
            if (mes < 0 || anos.getValue() == null) return;
            int ano = anos.getValue();
            Indicadores totais = atualizarPeriodo(vista, dados, ano, mes);
            List<Movimento> recentes = dados.lista().stream()
                    .filter(m -> m.getDataDocumento().getYear() == ano)
                    .filter(m -> mes == 0 || m.getDataDocumento().getMonthValue() == mes)
                    .limit(5).toList();
            preencherLinhas(linhas, recentes, navegar, "transaction", agregado);
            aoAlterarPeriodo.accept(totais);
        };
        periodo.setOnAction(e -> atualizar.run());
        anos.setOnAction(e -> atualizar.run());
        atualizar.run();
    }

    private List<Integer> anosPainel(DadosPainel dados, int atual) {
        var disponiveis = new java.util.TreeSet<Integer>(Comparator.reverseOrder());
        for (Movimento movimento : dados.lista()) disponiveis.add(movimento.getDataDocumento().getYear());
        for (LinhaOrcamento linha : dados.linhas()) disponiveis.add(linha.getOrcamentoAnual().getAno());
        disponiveis.add(atual);
        return List.copyOf(disponiveis);
    }

    static final List<String> MESES_PAINEL = List.of("Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez");

    // A primeira opção é o ano inteiro. As restantes correspondem aos meses de 1 a 12.
    private Indicadores atualizarPeriodo(BorderPane vista, DadosPainel dados, int ano, int mes) {
        Agregado casa = membro().getAgregado();
        List<Movimento> lista = new ArrayList<>();
        boolean temMovimentos = false;
        for (Movimento movimento : dados.lista()) {
            LocalDate data = movimento.getDataDocumento();
            if (data.getYear() != ano) continue;
            lista.add(movimento);
            if (mes == 0 || data.getMonthValue() == mes) temMovimentos = true;
        }
        List<LinhaOrcamento> linhasOrcamento = dados.linhas();
        Indicadores totais = mes == 0 ? analise.doAno(casa, ano, lista, linhasOrcamento)
                : analise.doMes(casa, YearMonth.of(ano, mes), lista, linhasOrcamento);
        boolean temOrcamento = false;
        for (LinhaOrcamento linha : linhasOrcamento) {
            if (linha.getOrcamentoAnual().getAno() == ano) {
                temOrcamento = true;
                break;
            }
        }
        mostrarIndicadores(vista, mes, totais, temOrcamento);
        mostrarSemaforo(vista, dados, totais);

        LocalDate hoje = LocalDate.now();
        Series<String, Number> serie = new XYChart.Series<String, Number>();
        BigDecimal previsao = analise.previsaoFimDeMes(casa, null, hoje, lista);
        boolean emCurso = ano == hoje.getYear() && (mes == 0 || mes == hoje.getMonthValue());
        texto(vista, "dashboard-forecast-title", emCurso ? "Gasto previsto" : "Gasto orçamentado");
        if (mes == 0) {
            // Ao mês em curso juntar os gastos anteriores e o orçamento dos meses seguintes.
            for (int i = 1; i <= 12; i++) {
                Indicadores mensal = analise.doMes(casa, YearMonth.of(ano, i), lista, linhasOrcamento);
                serie.getData().add(new XYChart.Data<>(MESES_PAINEL.get(i - 1), mensal.saldo()));
                if (i < hoje.getMonthValue()) previsao = previsao.add(mensal.gastos());
                if (i > hoje.getMonthValue()) previsao = previsao.add(mensal.gastosOrcamentados());
            }
        } else {
            YearMonth periodo = YearMonth.of(ano, mes);
            for (int inicio = 1; inicio <= periodo.lengthOfMonth(); inicio += 7) {
                int ultimo = Math.min(inicio + 6, periodo.lengthOfMonth());
                List<Movimento> semana = new ArrayList<>();
                for (Movimento movimento : lista) {
                    LocalDate dia = movimento.getDataDocumento();
                    if (dia.getMonthValue() != mes) continue;
                    if (dia.getDayOfMonth() >= inicio && dia.getDayOfMonth() <= ultimo) semana.add(movimento);
                }
                BigDecimal saldo = analise.doMes(casa, periodo, semana, List.of()).saldo();
                String dias = inicio == ultimo ? String.valueOf(inicio) : inicio + "–" + ultimo;
                serie.getData().add(new XYChart.Data<>(dias, saldo));
            }
        }
        mostrarPrevisao(vista, mes, totais, temOrcamento, temMovimentos, emCurso, previsao);
        mostrarGraficoPeriodo(vista, mes, temMovimentos, serie);
        return totais;
    }

    private void mostrarIndicadores(BorderPane vista, int mes, Indicadores totais, boolean temOrcamento) {
        texto(vista, "dashboard-balance-title", mes == 0 ? "Saldo do ano" : "Saldo do mês");
        mostrarSecao(vista.lookup("#dashboard-year"), mes != 0);
        texto(vista, "dashboard-budget-title", mes == 0 ? "Saldo real por mês" : "Saldo real por semana");
        texto(vista, "dashboard-difference-title", "Desvio orçamental");
        texto(vista, "dashboard-difference", temOrcamento ? comSinal(totais.desvioTotal()) : "—");
        texto(vista, "dashboard-difference-help", !temOrcamento ? "Sem orçamento" :
                switch (totais.desvioTotal().signum()) {
                    case 1 -> "Saldo acima do orçamentado";
                    case -1 -> "Saldo abaixo do orçamentado";
                    default -> "Saldo igual ao orçamentado";
                });
        texto(vista, "dashboard-balance", moeda(totais.saldo()));
        texto(vista, "dashboard-savings", percentagem(totais.taxaPoupanca()));
        texto(vista, "dashboard-income", moeda(totais.ganhos()));
        texto(vista, "dashboard-expenses", moeda(totais.gastos()));
        ControlosView.detalhe(vista.lookup("#dashboard-balance").getParent(),
                "Rendimentos " + moeda(totais.ganhos()) + "\nGastos " + moeda(totais.gastos()));
        ControlosView.detalhe(vista.lookup("#savings-metric"), "Percentagem dos rendimentos que sobra após os gastos.");
        ControlosView.detalhe(vista.lookup("#dashboard-difference").getParent(), temOrcamento
                ? "Saldo real " + moeda(totais.saldo()) + "\nMenos saldo orçamentado " + moeda(totais.saldoOrcamentado())
                : "Ainda não há orçamento para este ano.");
    }

    private void mostrarSemaforo(BorderPane vista, DadosPainel dados, Indicadores totais) {
        Label semaforo = (Label) vista.lookup("#traffic-light-value");
        semaforo.getParent().getStyleClass().removeAll("positive", "warning", "negative");
        if (totais.gastosOrcamentados().signum() > 0) {
            CorSemaforo cor = alertas.corDoGasto(totais.gastos(), totais.gastosOrcamentados(), dados.alertas());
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
    }

    private void mostrarPrevisao(BorderPane vista, int mes, Indicadores totais, boolean temOrcamento,
                                 boolean temMovimentos, boolean emCurso, BigDecimal previsao) {
        String valorPrevisto = temOrcamento ? moeda(totais.gastosOrcamentados()) : "—";
        if (emCurso) valorPrevisto = temMovimentos ? moeda(previsao) : "—";
        texto(vista, "dashboard-forecast", valorPrevisto);
        ControlosView.detalhe(vista.lookup("#dashboard-forecast"), mes == 0
                ? emCurso ? "Gastos dos meses anteriores, previsão do mês atual e orçamento dos meses seguintes."
                          : "Gastos orçamentados para o ano."
                : emCurso ? "Gastos estimados até ao fim do mês." : "Gastos orçamentados para o mês.");
        texto(vista, "dashboard-totals", "Rendimentos menos gastos · euros" + (mes == 0 ? "" : " · dias do mês"));
    }

    private void mostrarGraficoPeriodo(BorderPane vista, int mes, boolean temMovimentos, Series<String, Number> serie) {
        if (!temMovimentos) {
            ((VBox) vista.lookup("#dashboard-plot")).getChildren().setAll(
                    ControlosView.mensagem("Sem movimentos neste período. Usa «Registar movimento» para começar."));
        } else {
            colunasPainel(vista, serie);
            if (mes == 0) {
                ComboBox<String> periodo = escolha(vista, "dashboard-period");
                for (Data<String, Number> ponto : serie.getData()) {
                    int numero = MESES_PAINEL.indexOf(ponto.getXValue()) + 1;
                    ponto.getNode().setCursor(javafx.scene.Cursor.HAND);
                    ponto.getNode().setOnMouseClicked(e -> periodo.getSelectionModel().select(numero));
                }
            }
        }
    }

    static void colunasPainel(BorderPane vista, XYChart.Series<String, Number> serie) {
        NumberAxis eixo = new NumberAxis();
        eixo.setMinorTickVisible(false);
        // A posição de cada valor acompanha a barra quando a janela muda de tamanho.
        var grafico = new BarChart<String, Number>(new CategoryAxis(), eixo) {
            private final List<Label> valores = new ArrayList<>();

            @Override
            protected void updateAxisRange() {
                super.updateAxisRange();
                // Reservar espaço para os rótulos, incluindo séries só com saldos negativos.
                double minimo = 0;
                double maximo = 0;
                for (Data<String, Number> ponto : serie.getData()) {
                    double valor = ponto.getYValue().doubleValue();
                    minimo = Math.min(minimo, valor);
                    maximo = Math.max(maximo, valor);
                }
                if (maximo > minimo) {
                    eixo.invalidateRange(List.of(minimo, maximo + (maximo - minimo) * 0.18));
                }
            }

            @Override
            protected void layoutPlotChildren() {
                super.layoutPlotChildren();
                double largura = getXAxis().getWidth() / serie.getData().size();
                for (int i = 0; i < serie.getData().size(); i++) {
                    Data<String, Number> ponto = serie.getData().get(i);
                    if (i == valores.size()) {
                        double saldo = ponto.getYValue().doubleValue();
                        Label valor = new Label(String.format(PORTUGAL, Math.abs(saldo) < 100 ? "%,.2f" : "%,.0f", saldo));
                        valor.getStyleClass().add("bar-value");
                        valor.setManaged(false);
                        valor.setMouseTransparent(true);
                        valores.add(valor);
                        getPlotChildren().add(valor);
                    }
                    Label valor = valores.get(i);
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
        for (Data<String, Number> ponto : serie.getData()) {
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
        Label data = new Label(aviso.data().format(DateTimeFormatter.ofPattern("dd MMM uuuu · HH:mm", PORTUGAL)));
        data.getStyleClass().addAll("caption", "muted");
        String[] partes = aviso.mensagem().split(" · ", 3);
        Label titulo = new Label(partes.length == 3 ? partes[0] + " · " + partes[1] : partes[0]);
        titulo.setWrapText(true);
        titulo.getStyleClass().addAll("small", "strong");
        VBox linha = new VBox(4, data, titulo);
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
        Label estado = ControlosView.mensagem("Sem notificações.");
        VBox lista = new VBox(8, estado);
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
        VBox lista = (VBox) vista.lookup("#notification-list");
        LocalDate hoje = LocalDate.now();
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
        for (Aviso aviso : pagina.avisos()) {
            String periodo = grupoAviso(aviso.data().toLocalDate(), hoje);
            if (!periodo.equals(grupo)) {
                Label titulo = new Label(periodo);
                titulo.getStyleClass().addAll("section-title", "notification-period");
                lista.getChildren().add(titulo);
                grupo = periodo;
            }
            lista.getChildren().add(linhaAviso(aviso, false));
        }
        if (lista.getChildren().isEmpty()) lista.getChildren().add(ControlosView.mensagem("Sem notificações."));
        if (!pagina.temMais()) return;

        String ultimoGrupo = grupo;
        long ultimo = pagina.avisos().get(pagina.avisos().size() - 1).id();
        Button mais = new Button("Ver mais");
        mais.setId("more-notifications");
        mais.getStyleClass().add("outline-button");
        Label estado = ControlosView.mensagem("");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        lista.getChildren().addAll(mais, estado);
        ControlosView.acao(mais, () -> ControlosView.executar(vista, mais, estado,
                () -> AvisosFinanceiros.historico(autenticacao(), ultimo), seguinte -> {
                    ScrollPane scroll = vista.getCenter() instanceof javafx.scene.control.ScrollPane painel ? painel : null;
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
        Membro participacao = membro();
        Agregado agregado = participacao.getAgregado();
        LocalDate hoje = LocalDate.now();
        YearMonth mes = anual ? referencia.withMonth(12) : referencia;
        YearMonth janeiro = mes.withMonth(1);
        YearMonth inicioGrafico = anual ? janeiro : mes.minusMonths(5);
        // O gráfico mensal mostra seis meses. O desvio acumulado também precisa de janeiro em diante.
        YearMonth inicio = inicioGrafico.isBefore(janeiro) ? inicioGrafico : janeiro;
        List<Movimento> lista = movimentosEntre(dados.lista(), inicio.atDay(1), mes.atEndOfMonth());
        Indicadores totais = anual ? analise.doAno(agregado, mes.getYear(), lista, dados.linhas())
                : analise.doMes(agregado, mes, lista, dados.linhas());
        boolean temOrcamento = temOrcamentoNoAno(dados.linhas(), mes.getYear());
        String periodo = anual ? "Ano " + mes.getYear() : mes.format(PERIODO);
        texto(vista, "page-subtitle", periodo + " · " + nomeContexto(participacao));
        mostrarDesvioGastos(vista, totais, temOrcamento);
        GraficosAnalise.totais(vista, periodo, totais.ganhos(), totais.gastos());

        VBox categorias = (VBox) vista.lookup("#category-execution");
        VBox painel = (VBox) vista.lookup("#forecast-alerts");
        categorias.getChildren().remove(1, categorias.getChildren().size());
        painel.getChildren().remove(1, painel.getChildren().size());
        ConfiguracaoAlertas configuracao = dados.alertas();
        LinkedHashMap<VBox, AlertaLinha> estados = mostrarGastosPorRubrica(
                categorias, painel, totais, lista, configuracao, participacao, navegar);
        mostrarAvisosSemDados(categorias, painel, temOrcamento);
        mostrarPrevisao(painel, agregado, totais, lista, hoje, anual);
        if (temOrcamento) {
            mostrarDesvios(painel, agregado, totais, lista, dados.linhas(), anual);
        }
        mostrarLimites(painel, configuracao);
        Runnable atualizarResumo = FiltroExecucaoView.prepararResumo(categorias, painel, botao(vista, "analysis-expand"));
        if (conta.usaPersistencia()) {
            FiltroExecucaoView.ligar(categorias, estados, participacao, autenticacao(), configuracao,
                    mes.getYear(), atualizarResumo);
        }

        List<Indicadores> meses = new ArrayList<>();
        for (YearMonth periodoGrafico = inicioGrafico; !periodoGrafico.isAfter(mes);
             periodoGrafico = periodoGrafico.plusMonths(1)) {
            meses.add(analise.doMes(agregado, periodoGrafico, lista, List.of()));
        }
        ligarGraficoAnalise(vista, participacao, dados.linhas(), referencia, anual, meses);
        mostrarBarras(vista, meses, inicioGrafico, mes);
    }

    private List<Movimento> movimentosEntre(List<Movimento> lista, LocalDate inicio, LocalDate fim) {
        List<Movimento> resultado = new ArrayList<>();
        for (Movimento movimento : lista) {
            LocalDate data = movimento.getDataDocumento();
            if (!data.isBefore(inicio) && !data.isAfter(fim)) {
                resultado.add(movimento);
            }
        }
        return List.copyOf(resultado);
    }

    private boolean temOrcamentoNoAno(List<LinhaOrcamento> linhas, int ano) {
        for (LinhaOrcamento linha : linhas) {
            if (linha.getOrcamentoAnual().getAno() == ano) {
                return true;
            }
        }
        return false;
    }

    private void mostrarDesvioGastos(BorderPane vista, Indicadores totais, boolean temOrcamento) {
        texto(vista, "analysis-expenses", moeda(totais.gastos()));
        texto(vista, "analysis-budget", temOrcamento ? moeda(totais.gastosOrcamentados()) : "—");
        texto(vista, "analysis-difference-title", "Desvio dos gastos");
        texto(vista, "analysis-difference", temOrcamento ? comSinal(totais.desvioGastos()) : "—");
        Parent cartaoDesvio = vista.lookup("#analysis-difference").getParent();
        ControlosView.detalhe(cartaoDesvio, temOrcamento
                ? "Gasto orçamentado menos gasto real. Um valor negativo indica que excedeste o orçamento."
                : "Ainda não há orçamento de gastos para este período.");
        cartaoDesvio.getStyleClass().removeAll("negative", "deviation-card");
        if (temOrcamento && totais.desvioGastos().signum() != 0) {
            cartaoDesvio.getStyleClass().add("deviation-card");
            if (totais.desvioGastos().signum() < 0) {
                cartaoDesvio.getStyleClass().add("negative");
            }
        }
    }

    private LinkedHashMap<VBox, AlertaLinha> mostrarGastosPorRubrica(
            VBox categorias, VBox painel, Indicadores totais, List<Movimento> lista, ConfiguracaoAlertas configuracao,
            Membro participacao, Consumer<String> navegar) {
        Agregado agregado = participacao.getAgregado();
        LinkedHashMap<VBox, AlertaLinha> estados = new LinkedHashMap<VBox, AlertaLinha>();
        for (IndicadorRubrica rubrica : totais.rubricas()) {
            if (rubrica.rendimento()) {
                continue;
            }
            String nome = rubrica.rubrica().getNome();
            VBox linha = new VBox(6);
            linha.getStyleClass().add("budget-row");
            categorias.getChildren().add(linha);
            if (rubrica.orcamentado().signum() <= 0) {
                estados.put(linha, null);
                linha.getChildren().add(ControlosView.mensagem(nome + " · " + moeda(rubrica.real()) + " · Sem orçamento"));
                List<Movimento> itens = alertas.movimentosDaRubrica(agregado, rubrica.rubrica(), totais.inicio(), totais.fim(), lista);
                if (!itens.isEmpty()) {
                    adicionarAlerta(painel, nome, "Sem orçamento · " + moeda(rubrica.real()), itens, navegar)
                            .getStyleClass().add("warning");
                }
                continue;
            }
            CorSemaforo cor = alertas.corDoGasto(rubrica.real(), rubrica.orcamentado(), configuracao);
            if (conta.usaPersistencia()) {
                estados.put(linha, new AlertaLinha(participacao.getId(), agregado.getId(), totais.fim().getYear(), nome,
                        rubrica.orcamentado(), rubrica.real(), rubrica.taxaExecucao(), estadoAlerta(cor), detalheAlerta(cor)));
            }
            String taxa = percentagem(rubrica.taxaExecucao());
            String valores = moeda(rubrica.real()) + " de " + moeda(rubrica.orcamentado());
            preencherExecucao(linha, rubrica, cor);
            if (cor != CorSemaforo.VERDE) {
                adicionarAlerta(painel, nome + " · " + taxa, estadoAlerta(cor) + " · " + valores,
                        alertas.movimentosDaRubrica(agregado, rubrica.rubrica(), totais.inicio(), totais.fim(), lista), navegar)
                        .getStyleClass().add(estiloAlerta(cor));
            }
        }
        return estados;
    }

    private void mostrarAvisosSemDados(VBox categorias, VBox painel, boolean temOrcamento) {
        if (categorias.getChildren().size() == 1) {
            categorias.getChildren().add(ControlosView.mensagem("Sem gastos registados neste período."));
        }
        if (painel.getChildren().size() == 1) {
            painel.getChildren().add(ControlosView.mensagem(temOrcamento ? "Sem alertas de execução neste período."
                    : "Sem orçamento anual associado ao período em análise."));
        }
    }

    private void mostrarLimites(VBox painel, ConfiguracaoAlertas configuracao) {
        Label limites = ControlosView.mensagem("Aviso ≥ " + configuracao.getLimiarAviso()
                + "%   ·   Excesso ≥ " + configuracao.getLimiarExcesso() + "%");
        limites.setId("analysis-thresholds");
        painel.getChildren().add(limites);
    }

    private void mostrarPrevisao(VBox painel, Agregado agregado, Indicadores totais,
                                 List<Movimento> lista, LocalDate hoje, boolean anual) {
        YearMonth mes = totais.fim();
        boolean atual = anual ? mes.getYear() == hoje.getYear() : mes.equals(YearMonth.from(hoje));
        String unidade = anual ? "ano" : "mês";
        String tituloPrevisao = atual ? "Previsão de gastos para o fim do " + unidade : "Gastos reais do " + unidade;
        BigDecimal valorPrevisto = totais.gastos();
        if (atual) {
            valorPrevisto = anual ? analise.previsaoFimDeAno(agregado, hoje, lista)
                    : analise.previsaoFimDeMes(agregado, null, hoje, lista);
        }
        Label totalPrevisto = new Label(moeda(valorPrevisto));
        totalPrevisto.getStyleClass().add("section-title");
        VBox previsao = new VBox(6, ControlosView.mensagem(tituloPrevisao), totalPrevisto);
        previsao.getStyleClass().add("soft-summary");
        painel.getChildren().add(1, previsao);
    }

    private void mostrarDesvios(VBox painel, Agregado agregado, Indicadores totais,
                               List<Movimento> lista, List<LinhaOrcamento> linhasOrcamento, boolean anual) {
        YearMonth mes = totais.fim();
        VBox desvios = new VBox(8, ControlosView.linhaValores("Desvio orçamental", comSinal(totais.desvioTotal())));
        if (!anual) {
            Indicadores acumulado = analise.calcular(agregado, mes.withMonth(1), mes, lista, linhasOrcamento);
            desvios.getChildren().add(ControlosView.linhaValores("Desvio desde janeiro", comSinal(acumulado.desvioTotal())));
        }
        desvios.setId("analysis-deviations");
        ControlosView.detalhe(desvios, "Saldo real menos saldo orçamentado. Um desvio positivo indica que o saldo ficou acima do orçamentado.");
        painel.getChildren().add(2, desvios);
    }

    private void ligarGraficoAnalise(BorderPane vista, Membro participacao, List<LinhaOrcamento> linhasOrcamento,
                                     YearMonth referencia, boolean anual, List<Indicadores> meses) {
        LineChart<String, Number> grafico = GraficosAnalise.graficoMensal(vista);
        ((NumberAxis) grafico.getYAxis()).setAutoRanging(true);
        VBox cartao = (VBox) vista.lookup("#monthly-summary");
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
        ComboBox<String> seletor = medida;
        medida.setOnAction(evento -> atualizarGrafico(grafico, seletor.getValue(), meses));
        atualizarGrafico(grafico, medida.getValue(), meses);
    }

    private boolean temMovimentosNoGrafico(List<Indicadores> meses) {
        for (Indicadores mes : meses) {
            if (mes.ganhos().signum() != 0 || mes.gastos().signum() != 0) {
                return true;
            }
        }
        return false;
    }

    private void mostrarBarras(BorderPane vista, List<Indicadores> meses, YearMonth inicioGrafico, YearMonth mes) {
        VBox comparacao = (VBox) vista.lookup("#analysis-flows");
        comparacao.getChildren().remove(2, comparacao.getChildren().size());
        ((Label) comparacao.getChildren().get(1)).setText("Movimentos reais · " + inicioGrafico.format(PERIODO)
                + " a " + mes.format(PERIODO) + " · euros");
        if (!temMovimentosNoGrafico(meses)) {
            comparacao.getChildren().add(ControlosView.mensagem("Ainda não há movimentos no intervalo apresentado."));
            return;
        }
        BarChart<String, Number> barras = GraficosAnalise.comparacaoMensal(comparacao);
        for (String nome : List.of("Rendimentos", "Gastos")) {
            Series<String, Number> serie = new XYChart.Series<String, Number>();
            serie.setName(nome);
            for (Indicadores periodo : meses) {
                String data = periodo.inicio().format(DateTimeFormatter.ofPattern("MMM uu", PORTUGAL));
                BigDecimal valor = nome.equals("Gastos") ? periodo.gastos() : periodo.ganhos();
                serie.getData().add(new XYChart.Data<>(data, valor));
            }
            barras.getData().add(serie);
            ControlosView.detalhesGrafico(serie);
        }
    }

    String comSinal(BigDecimal valor) {
        return (valor.signum() > 0 ? "+" : "") + moeda(valor);
    }

    private void atualizarGrafico(LineChart<String, Number> grafico,
                                  String medida, List<Indicadores> meses) {
        Series<String, Number> serie = new XYChart.Series<String, Number>();
        serie.setName(medida);
        StringJoiner resumo = new java.util.StringJoiner(" · ");
        for (Indicadores indicador : meses) {
            BigDecimal valor = switch (medida) {
                case "Saldo" -> indicador.saldo();
                case "Rendimentos" -> indicador.ganhos();
                default -> indicador.gastos();
            };
            String mes = indicador.inicio().format(DateTimeFormatter.ofPattern("MMM uu", PORTUGAL));
            serie.getData().add(new XYChart.Data<>(mes, valor));
            resumo.add(mes + " " + ("Saldo".equals(medida) ? comSinal(valor) : moeda(valor)));
        }
        grafico.getYAxis().setLabel(medida + " (€)");
        GraficosAnalise.resumoMensal(grafico, serie);
        grafico.setAccessibleText(medida + " no intervalo apresentado · " + resumo);
    }

    private void ligarComparacao(BorderPane vista, VBox painel, Membro membro, List<LinhaOrcamento> linhas) {
        ComboBox<String> periodo = new ComboBox<String>();
        periodo.setId("comparison-period");
        periodo.getItems().addAll("Mês", "Trimestre", "Semestre", "Ano");
        periodo.setValue("Mês");
        periodo.setAccessibleText("Período que inclui a data escolhida");
        periodo.getStyleClass().add("soft-field");
        DatePicker data = new DatePicker(LocalDate.now());
        data.setId("comparison-date");
        data.setEditable(false);
        data.getStyleClass().add("soft-field");
        data.setPrefWidth(168);
        data.setAccessibleText("Data de referência da comparação");
        Button comparar = new Button("Comparar com o ano anterior");
        comparar.setId("comparison-run");
        comparar.getStyleClass().add("outline-button");
        FlowPane acoes = new FlowPane(10, 8, periodo, data, comparar);
        acoes.getStyleClass().add("responsive-actions");
        Label resultado = ControlosView.mensagem("");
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
            YearMonth referencia = YearMonth.from(data.getValue());
            String intervalo = periodo.getValue();
            ControlosView.executar(vista, comparar, resultado,
                    () -> compararPeriodos(membro, referencia, intervalo, linhas), resultado::setText);
        });
    }

    private String compararPeriodos(Membro membro, YearMonth referencia, String intervalo,
                                    List<LinhaOrcamento> linhas) {
        Agregado agregado = membro.getAgregado();
        int ano = referencia.getYear();
        int mes = referencia.getMonthValue();
        FiltroMovimentos filtro = new FiltroMovimentos().periodo(LocalDate.of(ano - 1, 1, 1), LocalDate.of(ano, 12, 31));
        List<Movimento> lista = consultar(membro, participacoesLocais(), filtro);
        Indicadores atual = switch (intervalo) {
            case "Trimestre" -> analise.doTrimestre(agregado, ano, (mes - 1) / 3 + 1, lista, linhas);
            case "Semestre" -> analise.doSemestre(agregado, ano, mes <= 6 ? 1 : 2, lista, linhas);
            case "Ano" -> analise.doAno(agregado, ano, lista, linhas);
            default -> analise.doMes(agregado, referencia, lista, linhas);
        };
        Indicadores anterior = analise.doAnoAnterior(atual, agregado, lista, linhas);
        return resumoPeriodo(atual) + "\n" + resumoPeriodo(anterior);
    }

    private String resumoPeriodo(Indicadores valores) {
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("MMM uuuu", PORTUGAL);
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
        VBox detalhe = new VBox(6);
        detalhe.setVisible(false);
        detalhe.managedProperty().bind(detalhe.visibleProperty());
        Button abrir = new Button(titulo);
        abrir.getStyleClass().add("text-link");
        abrir.setText("▸  " + titulo);
        abrir.setOnAction(evento -> {
            abrir.setText((detalhe.isVisible() ? "▸  " : "▾  ") + titulo);
            if (detalhe.getChildren().isEmpty()) preencherLinhas(detalhe, itens, navegar, "transaction");
            detalhe.setVisible(!detalhe.isVisible());
        });
        abrir.setWrapText(true);
        abrir.setAccessibleText("Consultar movimentos de " + titulo);
        ControlosView.detalhe(abrir, "Mostrar ou ocultar movimentos (" + itens.size() + ")");
        VBox alerta = new VBox(4, abrir, ControlosView.mensagem(resumo));
        LocalDate ultimoDia = null;
        for (Movimento movimento : itens) {
            LocalDate dia = movimento.getDataDocumento();
            if (dia != null && (ultimoDia == null || dia.isAfter(ultimoDia))) ultimoDia = dia;
        }
        if (ultimoDia != null) {
            Label data = new Label("Último movimento · " + ultimoDia.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")));
            data.getStyleClass().addAll("caption", "muted");
            alerta.getChildren().add(data);
        }
        alerta.getChildren().add(detalhe);
        alerta.getStyleClass().add("alert-entry");
        painel.getChildren().add(alerta);
        return abrir;
    }

    ConfiguracaoAlertas configuracaoAlertas(Membro membro) {
        List<ConfiguracaoAlertas> configuracoes = conta.usaPersistencia()
                ? servicos().configuracaoDao
                    .lerParaPainel(membro).stream().toList()
                : List.<ConfiguracaoAlertas>of();
        return alertas.configuracaoDoMembro(membro, configuracoes);
    }

    /** A mesma rubrica tem a mesma legenda no orçamento, no agregado e na análise. */
    VBox linhaExecucao(IndicadorRubrica rubrica, ConfiguracaoAlertas configuracao) {
        VBox linha = new VBox(4);
        linha.getStyleClass().add("budget-row");
        CorSemaforo cor = rubrica.rendimento() || rubrica.orcamentado().signum() <= 0 ? null
                : alertas.corDoGasto(rubrica.real(), rubrica.orcamentado(), configuracao);
        preencherExecucao(linha, rubrica, cor);
        return linha;
    }

    private void preencherExecucao(VBox linha, IndicadorRubrica rubrica, CorSemaforo cor) {
        String nome = rubrica.rubrica().getNome();
        String realizado = moeda(rubrica.real());
        BigDecimal taxa = rubrica.taxaExecucao();
        if (taxa == null) {
            linha.getChildren().add(ControlosView.linhaValores(nome + " · Sem orçamento", realizado));
            return;
        }
        String valores = realizado + " de " + moeda(rubrica.orcamentado());
        ProgressBar barra = new ProgressBar(Math.min(1, taxa.movePointLeft(2).doubleValue()));
        barra.setMaxWidth(Double.MAX_VALUE);
        String situacao = cor == null ? "Rendimento" : estadoAlerta(cor);
        if (!rubrica.rendimento() && rubrica.desvio().signum() < 0) {
            situacao += " · " + moeda(rubrica.desvio().abs()) + " acima do orçamentado";
        }
        Label legenda = ControlosView.mensagem(percentagem(taxa) + " · " + situacao);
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
            case VERDE -> "Normal";
            case LARANJA -> "Aviso";
            case VERMELHO -> "Excesso";
        };
    }

    private String detalheAlerta(CorSemaforo cor) {
        return switch (cor) {
            case VERDE -> "Dentro do limite";
            case LARANJA -> "Atenção";
            case VERMELHO -> "Limite atingido";
        };
    }

    private record DadosMetas(List<ObjetivoPoupanca> objetivos, OrcamentoAnual plano) {}

    void ligarPoupanca(BorderPane vista) {
        ObjetivosPoupancaService servico = conta.usaPersistencia() ? new ObjetivosPoupancaService(conta.autenticacao()) : null;
        ControlosView.carregarPagina(vista, conta.usaPersistencia(), () -> lerMetas(servico),
                dados -> mostrarMetas(vista, servico, dados));
    }

    private DadosMetas lerMetas(ObjetivosPoupancaService servico) {
        Sessao sessao = conta.sessao().orElseThrow();
        Long agregadoId = membro().getAgregado().getId();
        List<ObjetivoPoupanca> objetivos = conta.usaPersistencia()
                ? servico.listarObjetivos(sessao, agregadoId, true) : List.<ObjetivoPoupanca>of();
        boolean gerir = conta.usaPersistencia() && gestorAtual();
        OrcamentoAnual orcamentoDoAno = null;
        if (gerir) {
            int anoAtual = YearMonth.now().getYear();
            for (OrcamentoAnual plano : servico.listarOrcamentosAcessiveis(sessao)) {
                if (agregadoId.equals(plano.getAgregado().getId()) && plano.getAno() == anoAtual) {
                    orcamentoDoAno = plano;
                    break;
                }
            }
        }
        return new DadosMetas(objetivos, orcamentoDoAno);
    }

    private void mostrarMetas(BorderPane vista, ObjetivosPoupancaService servico, DadosMetas dados) {
        List<ObjetivoPoupanca> objetivos = new ArrayList<>(dados.objetivos());
        objetivos.sort(Comparator.comparingInt(this::anoDaMeta).reversed());
        Sessao sessao = conta.sessao().orElseThrow();
        boolean gerir = conta.usaPersistencia() && gestorAtual();
        texto(vista, "page-subtitle", "Metas de poupança e histórico");
        VBox ativas = (VBox) vista.lookup("#goal-cards");
        VBox inativas = (VBox) vista.lookup("#goal-inactive");
        VBox historico = (VBox) vista.lookup("#goal-history");
        ativas.getChildren().clear();
        inativas.getChildren().setAll(tituloMetas("Metas inativas"));
        VBox arquivo = new VBox(linhaHistorico("Ano", "Meta", "Prazo", "Valor da meta", true));
        arquivo.getStyleClass().add("goal-archive");
        historico.getChildren().setAll(tituloMetas("Histórico de anos fechados"), arquivo);

        prepararCriacaoMeta(vista, dados.plano(), gerir);
        Runnable atualizar = () -> ligarPoupanca(vista);
        for (ObjetivoPoupanca objetivo : objetivos) {
            OrcamentoAnual plano = objetivo.getOrcamentoAnual();
            String data = objetivo.getPrazo() == null ? "Sem prazo"
                    : objetivo.getPrazo().format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
            if (plano.isFechado()) {
                mostrarMetaNoHistorico(arquivo, objetivo, data);
                continue;
            }

            HBox linha = linhaMeta(objetivo, data);
            VBox cartao = new VBox(8, linha);
            cartao.getStyleClass().addAll("card", "goal-entry");
            if (objetivo.isAtivo()) {
                cartao.getStyleClass().add("goal-current");
                ativas.getChildren().add(cartao);
            } else {
                inativas.getChildren().add(cartao);
            }
            if (gerir && plano.isEditavel()) {
                Runnable alterar = () -> servico.alternarAtivo(sessao, objetivo);
                ligarAcoesMeta(vista, objetivo, linha, cartao, alterar, atualizar);
            }
        }
        texto(vista, "savings-goals", Integer.toString(ativas.getChildren().size()));
        if (ativas.getChildren().isEmpty()) {
            ativas.getChildren().add(ControlosView.mensagem("Ainda não há metas em curso."));
        }
        mostrarSecao(inativas, inativas.getChildren().size() > 1);
        mostrarSecao(historico, arquivo.getChildren().size() > 1);
        if (gerir) {
            ControlosView.acao(botao(vista, "goal-save"),
                    () -> guardarMeta(vista, servico, sessao, dados.plano(), atualizar));
        }
    }

    private int anoDaMeta(ObjetivoPoupanca objetivo) {
        return objetivo.getOrcamentoAnual().getAno();
    }

    private void prepararCriacaoMeta(BorderPane vista, OrcamentoAnual orcamentoDoAno, boolean gerir) {
        VBox formulario = (VBox) vista.lookup("#create-goal");
        Button nova = botao(vista, "goal-new");
        Label aviso = (Label) vista.lookup("#goal-notice");
        boolean podeCriar = gerir && orcamentoDoAno != null && orcamentoDoAno.isEditavel();
        if (!conta.usaPersistencia()) {
            aviso.setText("Inicia sessão com uma conta permanente para guardar metas.");
        } else if (!gerir) {
            aviso.setText("Só o gestor do agregado pode alterar as metas.");
        } else {
            aviso.setText("É necessário um orçamento editável para este ano para criar metas.");
        }
        mostrarSecao(aviso, !podeCriar);
        mostrarSecao(formulario, false);
        mostrarSecao(nova, podeCriar);
        ControlosView.acao(botao(vista, "goal-cancel"), () -> {
            mostrarSecao(formulario, false);
            mostrarSecao(nova, podeCriar);
        });
        ControlosView.acao(nova, () -> abrirFormularioMeta(vista, orcamentoDoAno, null));
    }

    private ValidacaoFormulario camposMeta(VBox formulario) {
        // A mesma vista é reutilizada ao criar, editar e voltar à lista.
        if (formulario.getUserData() instanceof ValidacaoFormulario campos) return campos;
        TextField nome = (TextField) formulario.lookup("#goal-description");
        TextField valor = (TextField) formulario.lookup("#goal-target");
        DatePicker prazo = (DatePicker) formulario.lookup("#goal-deadline");
        ValidacaoFormulario campos = new ValidacaoFormulario();
        campos.adicionar(nome, () -> {
            if (nome.getText().isBlank()) return "Indica o nome da meta.";
            return nome.getText().trim().length() > 255 ? "Usa até 255 caracteres." : null;
        });
        campos.adicionar(valor, () -> ValidacaoCampos.erroMontante(valor.getText(),
                ValidacaoCampos.CENTIMO, ObjetivosPoupancaService.VALOR_MAXIMO, true));
        campos.adicionar(prazo, () -> lerPrazoMeta(prazo) == null
                ? "Indica um prazo válido no formato dd/mm/aaaa." : null);
        formulario.setUserData(campos);
        return campos;
    }

    private LocalDate lerPrazoMeta(DatePicker prazo) {
        // A data escrita à mão pode ainda não ter sido confirmada com Enter.
        if (!prazo.isEditable() || prazo.getConverter() == null) return prazo.getValue();
        try {
            return prazo.getConverter().fromString(prazo.getEditor().getText());
        } catch (java.time.DateTimeException erro) {
            return null;
        }
    }

    private void abrirFormularioMeta(BorderPane vista, OrcamentoAnual plano, ObjetivoPoupanca objetivo) {
        VBox formulario = (VBox) vista.lookup("#create-goal");
        Button nova = botao(vista, "goal-new");
        Button guardar = botao(vista, "goal-save");
        TextField descricao = (TextField) vista.lookup("#goal-description");
        TextField alvo = (TextField) vista.lookup("#goal-target");
        DatePicker prazo = (DatePicker) vista.lookup("#goal-deadline");
        Label cabecalho = (Label) formulario.lookup(".section-title");
        Label mensagem = (Label) vista.lookup("#goal-status");
        // A ausência de uma meta no botão indica uma criação.
        guardar.setUserData(objetivo);
        if (objetivo == null) {
            descricao.clear();
            alvo.clear();
            prazo.setValue(null);
            prazo.getEditor().clear();
            cabecalho.setText("Nova meta");
            guardar.setText("Criar meta");
        } else {
            descricao.setText(objetivo.getDescricao());
            alvo.setText(objetivo.getValorAlvo().toPlainString().replace('.', ','));
            prazo.setValue(objetivo.getPrazo());
            cabecalho.setText("Editar meta");
            guardar.setText("Guardar alterações");
        }
        camposMeta(formulario).limpar();
        mensagem.getStyleClass().remove("feedback-error");
        mensagem.setText("Orçamento de " + plano.getAno());
        mostrarSecao(nova, false);
        mostrarSecao(formulario, true);
        if (vista.getCenter() instanceof javafx.scene.control.ScrollPane pagina) {
            pagina.setVvalue(0);
        }
        descricao.requestFocus();
    }

    private void mostrarMetaNoHistorico(VBox arquivo, ObjetivoPoupanca objetivo, String data) {
        HBox linha = linhaHistorico(String.valueOf(anoDaMeta(objetivo)), objetivo.getDescricao(), data,
                moeda(objetivo.getValorAlvo()), false);
        ControlosView.detalhe(linha, objetivo.getDescricao() + " · Valor da meta " + moeda(objetivo.getValorAlvo())
                + " · " + data + " · Ano fechado");
        arquivo.getChildren().add(linha);
    }

    private HBox linhaMeta(ObjetivoPoupanca objetivo, String data) {
        Label titulo = new Label(objetivo.getDescricao());
        titulo.setWrapText(true);
        titulo.setMinWidth(0);
        titulo.setMaxWidth(Double.MAX_VALUE);
        Label valor = new Label(moeda(objetivo.getValorAlvo()));
        valor.setMinWidth(Region.USE_PREF_SIZE);
        titulo.getStyleClass().add("section-title");
        String prazo = "Sem prazo".equals(data) ? data : "Prazo " + data;
        VBox nome = new VBox(4, titulo, ControlosView.mensagem("Orçamento de " + anoDaMeta(objetivo) + " · " + prazo));
        nome.setMinWidth(0);
        HBox.setHgrow(nome, Priority.ALWAYS);
        VBox montante = new VBox(4, ControlosView.mensagem("Valor da meta"), valor);
        montante.setAlignment(Pos.CENTER_RIGHT);
        valor.getStyleClass().add("section-title");
        HBox linha = new HBox(16, nome, montante);
        linha.setAlignment(Pos.CENTER_LEFT);
        return linha;
    }

    private void ligarAcoesMeta(BorderPane vista, ObjetivoPoupanca objetivo, HBox linha, VBox cartao,
                                 Runnable alterar, Runnable atualizar) {
        Label estado = ControlosView.mensagem("");
        estado.visibleProperty().bind(estado.textProperty().isNotEmpty());
        estado.managedProperty().bind(estado.visibleProperty());
        Button editar = ControlosView.botao("Editar",
                () -> abrirFormularioMeta(vista, objetivo.getOrcamentoAnual(), objetivo));
        Button alternar;
        if (objetivo.isAtivo()) {
            alternar = ControlosView.confirmarPerigo(vista, estado, "Desativar",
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
        ControlosView.detalhe(editar, "Alterar os dados de " + objetivo.getDescricao());
        ControlosView.detalhe(alternar, alternar.getText() + " a meta " + objetivo.getDescricao());
        HBox acoes = new HBox(8, editar, alternar);
        acoes.setAlignment(Pos.CENTER_RIGHT);
        acoes.setMinWidth(Region.USE_PREF_SIZE);
        linha.getChildren().add(acoes);
        cartao.getChildren().add(estado);
    }

    private void guardarMeta(BorderPane vista, ObjetivosPoupancaService servico, Sessao sessao,
                             OrcamentoAnual orcamentoDoAno, Runnable atualizar) {
        Button guardar = botao(vista, "goal-save");
        Label mensagem = (Label) vista.lookup("#goal-status");
        TextField descricao = (TextField) vista.lookup("#goal-description");
        TextField alvo = (TextField) vista.lookup("#goal-target");
        DatePicker prazo = (DatePicker) vista.lookup("#goal-deadline");
        if (!camposMeta((VBox) vista.lookup("#create-goal")).validar()) return;
        BigDecimal valor = new BigDecimal(alvo.getText().replace(',', '.'));
        Object edicao = guardar.getUserData();
        String nome = descricao.getText();
        LocalDate data = lerPrazoMeta(prazo);
        ControlosView.executarConta(vista, guardar, mensagem, () -> {
            if (edicao instanceof ObjetivoPoupanca objetivo) {
                servico.editar(sessao, objetivo, objetivo.getOrcamentoAnual(), nome, valor, data);
            } else {
                servico.criar(sessao, orcamentoDoAno, nome, valor, data);
            }
            return true;
        }, sucesso -> atualizar.run());
    }

    private static HBox linhaHistorico(String ano, String nome, String data, String valor, boolean cabecalho) {
        Label periodo = new Label(ano);
        periodo.getStyleClass().add("goal-year");
        Label titulo = new Label(nome);
        titulo.setWrapText(true);
        titulo.setMinWidth(0);
        titulo.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titulo, Priority.ALWAYS);
        Label prazo = new Label(data);
        prazo.getStyleClass().add("goal-date");
        Label alvo = new Label(valor);
        alvo.getStyleClass().add("goal-amount");
        HBox linha = new HBox(16, periodo, titulo, prazo, alvo);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add(cabecalho ? "goal-columns" : "goal-record");
        return linha;
    }

    private static Label tituloMetas(String texto) {
        Label titulo = new Label(texto);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    private static void mostrarSecao(javafx.scene.Node secao, boolean mostrar) {
        secao.setVisible(mostrar);
        secao.setManaged(mostrar);
    }

    void ligarCatalogo(BorderPane vista) {
        VBox lista = (VBox) vista.lookup("#rubric-list");
        VBox formulario = (VBox) vista.lookup("#rubric-create");
        boolean gerir = conta.usaPersistencia() && conta.administrador();
        texto(vista, "page-subtitle", gerir ? "Gestão de categorias" : "Consulta das categorias ativas");
        if (!gerir) {
            formulario.getChildren().setAll(ControlosView.mensagem("Inicia sessão como administrador para gerir as categorias."));
        }
        ControlosView.carregarPagina(vista, () -> catalogo().listar(gerir), rubricas -> {
            if (gerir && formulario.lookup("#rubric-save") == null) prepararRubrica(vista, formulario);
            lista.getChildren().removeIf(node -> node.getStyleClass().contains("data-row"));
            if (rubricas.isEmpty()) {
                Label vazio = ControlosView.mensagem("Nenhuma categoria ativa encontrada.");
                vazio.getStyleClass().add("data-row");
                lista.getChildren().add(vazio);
            }
            for (Rubrica rubrica : rubricas) {
                FlowPane linha = new javafx.scene.layout.FlowPane(10, 6);
                Label situacao = new Label(rubrica.isAtivo() ? "Ativa" : "Inativa");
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
        TextField nome = (TextField) formulario.lookup(".text-field");
        nome.setText(editar ? rubrica.getNome() : "");
        ComboBox<?> tipo = (ComboBox<?>) formulario.lookup("#rubric-type");
        tipo.setDisable(editar);
        if (editar) tipo.getSelectionModel().select(tipo.getItems().indexOf(rubrica.getTipoRubrica().getDesignacao()));
        else tipo.getSelectionModel().clearSelection();
        CheckBox ativa = (CheckBox) formulario.lookup(".check-box");
        ativa.setSelected(!editar || rubrica.isAtivo());
        ativa.setDisable(!editar);
        ((Label) formulario.lookup(".section-title")).setText(editar ? "Editar categoria" : "Nova categoria");
        ((Button) formulario.lookup("#rubric-save")).setText(editar ? "Guardar alterações" : "Guardar categoria");
        formulario.lookup("#rubric-cancel").setVisible(editar);
        ((Label) formulario.lookup("#rubric-status")).setText("");
        if (editar) nome.requestFocus();
    }

    private void prepararRubrica(BorderPane vista, VBox formulario) {
        CatalogoRubricasService servico = catalogo();
        Sessao sessao = conta.sessao().orElseThrow();
        TextField nome = (TextField) formulario.lookup(".text-field");
        ComboBox<String> tipo = escolha(vista, "rubric-type");
        tipo.getItems().setAll(servico.getTiposCatalogo().stream().map(TipoRubrica::getDesignacao).toList());
        tipo.getSelectionModel().clearSelection();
        tipo.setValue(null);
        tipo.setPromptText("Escolher tipo");
        CheckBox ativa = (CheckBox) formulario.lookup(".check-box");
        Button guardar = (Button) formulario.lookup(".button");
        guardar.setId("rubric-save");
        Button cancelar = ControlosView.botao("Cancelar", () -> selecionarRubrica(formulario, null));
        cancelar.setId("rubric-cancel");
        cancelar.managedProperty().bind(cancelar.visibleProperty());
        Label estado = ControlosView.mensagem("");
        estado.setId("rubric-status");
        formulario.getChildren().addAll(cancelar, estado);
        selecionarRubrica(formulario, null);
        ControlosView.acao(guardar, () -> {
            Optional<TipoRubrica> escolhido = servico.getTiposCatalogo().stream()
                    .filter(tipoRubrica -> tipoRubrica.getDesignacao().equals(tipo.getValue())).findFirst();
            if (escolhido.isEmpty()) {
                estado.setText("Seleciona o tipo da categoria.");
                return;
            }
            String texto = nome.getText();
            boolean ativo = ativa.isSelected();
            Rubrica original = (Rubrica) formulario.getUserData();
            ControlosView.executarConta(vista, guardar, estado, () -> original == null
                    ? servico.criar(sessao, texto, escolhido.get())
                    : servico.editarNomeEEstado(sessao, original, texto, ativo), nova -> {
                selecionarRubrica(formulario, null);
                estado.setText("Categoria guardada · " + nova.getNome());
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
        preencherLinhas(lista, itens, navegar, estilo, false);
    }

    private void preencherLinhas(VBox lista, List<Movimento> itens, Consumer<String> navegar, String estilo,
                                  boolean mostrarAutor) {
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
            Label titulo = new Label(descricao);
            titulo.getStyleClass().add("small");
            String data = movimento.getDataDocumento().format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
            String contexto = data + " · " + movimento.getRubrica().getNome();
            Label legenda = new Label(contexto);
            if (mostrarAutor) {
                String autor = movimento.getUtilizador().getNome();
                String dia = movimento.getDataDocumento().format(DateTimeFormatter.ofPattern("dd MMM", PORTUGAL));
                legenda.setText(dia + " · " + autor);
                contexto += "\nAutor · " + autor;
            }
            legenda.getStyleClass().addAll("caption", "muted");
            Region espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            Label montante = new Label();
            mostrarMontante(montante, movimento);
            montante.setMinWidth(Region.USE_PREF_SIZE);
            VBox detalhe = new VBox(4, titulo, legenda);
            detalhe.setMinWidth(0);
            HBox conteudo = new HBox(8, detalhe, espaco, montante);
            conteudo.setAlignment(Pos.CENTER_LEFT);
            conteudo.setFillHeight(false);
            conteudo.setMinWidth(0);
            Button linha = new Button();
            linha.setGraphic(conteudo);
            conteudo.prefWidthProperty().bind(linha.widthProperty().subtract(36));
            linha.getStyleClass().add(estilo);
            linha.setMaxHeight(Region.USE_PREF_SIZE);
            linha.setMaxWidth(Double.MAX_VALUE);
            String info = descricao + " · " + montante.getText() + "\n" + contexto;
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
        return new ListCell<>() {
            @Override
            protected void updateItem(Rubrica item, boolean empty) {
                super.updateItem(item, empty);
                if (item != null) {
                    setText(item.getNome());
                } else if (empty && getIndex() >= 0) {
                    setText(null);
                } else {
                    setText(vazio);
                }
            }
        };
    }

    private void mostrarMontante(Label montante, Movimento movimento) {
        boolean rendimento = TipoRubrica.RENDIMENTO.equals(tipo(movimento));
        montante.setText((rendimento ? "+" : "−") + moeda(movimento.getValor()));
        montante.getStyleClass().removeAll("negative", "positive");
        montante.getStyleClass().add(rendimento ? "positive" : "negative");
    }

    private String tipo(Movimento movimento) {
        return movimento.getRubrica().getTipoRubrica().getDesignacao();
    }

    String moeda(BigDecimal valor) {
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
