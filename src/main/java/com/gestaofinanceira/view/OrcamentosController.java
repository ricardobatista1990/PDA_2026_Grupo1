package com.gestaofinanceira.view;

import com.gestaofinanceira.service.exportarorcamento.ExportarOrcamentoService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.ConsultaAno;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.OrcamentoDoAno;
import com.gestaofinanceira.controller.orcamento.OrcamentoService.OrcamentosComLinhas;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.controller.orcamento.RascunhoOrcamento;
import com.gestaofinanceira.controller.orcamento.ResumoOrcamento;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.service.AvisosFinanceiros.Evento;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

final class OrcamentosController {
    private static final Locale PORTUGAL = Locale.forLanguageTag("pt-PT");

    private final OrcamentoService orcamentos = new OrcamentoService();
    private final ExportacaoOrcamentoView exportacao;
    private final MovimentosController movimentos;
    private final List<OrcamentoAnual> planos = new ArrayList<>();
    private final List<LinhaOrcamento> linhas = new ArrayList<>();
    private YearMonth periodo = YearMonth.now();
    private Long membroDoPeriodo;
    private String avisoOrcamento;

    OrcamentosController(MovimentosController movimentos) {
        this.movimentos = movimentos;
        exportacao = new ExportacaoOrcamentoView(this, movimentos);
    }

    private OrcamentoService orcamentosPersistidos() {
        return movimentos.servicos().orcamentos;
    }

    List<OrcamentoAnual> planosPessoais() {
        if (movimentos.usaPersistencia()) {
            return orcamentosPersistidos().consultarOrcamentos(movimentos.membro().getAgregado().getId());
        }
        return orcamentos.consultarOrcamentos(movimentos.membro(), planos);
    }

    void limparPeriodo() {
        membroDoPeriodo = null;
        avisoOrcamento = null;
        periodo = YearMonth.now();
    }

    private void atualizarContexto() {
        Long membroAtual = movimentos.membro().getId();
        if (!java.util.Objects.equals(membroAtual, membroDoPeriodo)) {
            periodo = YearMonth.now();
            membroDoPeriodo = membroAtual;
        }
    }

    void selecionarMesAtual() {
        atualizarContexto();
        periodo = YearMonth.now();
    }

    void selecionarAno(int ano) {
        atualizarContexto();
        periodo = periodo.withYear(ano);
    }

    int anoSelecionado() {
        atualizarContexto();
        return periodo.getYear();
    }

    void selecionarPeriodo(YearMonth periodo) {
        this.periodo = periodo;
    }

    OrcamentoAnual planoDoAno(List<OrcamentoAnual> candidatos, int ano) {
        for (OrcamentoAnual plano : candidatos) {
            if (plano.getAno() == ano) {
                return plano;
            }
        }
        return null;
    }

    OrcamentosComLinhas linhasDosPlanos() {
        if (movimentos.usaPersistencia()) {
            return orcamentosPersistidos().consultarComLinhas(movimentos.membro().getAgregado().getId());
        }
        List<OrcamentoAnual> ativos = planosPessoais();
        List<LinhaOrcamento> resultado = new ArrayList<>();
        for (OrcamentoAnual plano : ativos) {
            resultado.addAll(consultarLinhas(plano));
        }
        return new OrcamentosComLinhas(ativos, List.copyOf(resultado));
    }

    List<LinhaOrcamento> linhasPessoais() {
        if (movimentos.usaPersistencia()) {
            return linhasDosPlanos().linhas();
        }
        Agregado agregado = movimentos.membro().getAgregado();
        List<LinhaOrcamento> resultado = new ArrayList<>();
        for (LinhaOrcamento linha : linhas) {
            OrcamentoAnual plano = linha.getOrcamentoAnual();
            if (plano.isAtivo() && plano.getAgregado() == agregado) {
                resultado.add(linha);
            }
        }
        return List.copyOf(resultado);
    }

    private record DadosAnalise(List<OrcamentoAnual> ativos, MovimentosController.DadosPainel painel) {}

    void ligarAnalise(BorderPane vista, Consumer<String> navegar) {
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), this::lerAnalise,
                dados -> prepararFiltrosAnalise(vista, navegar, dados));
    }

    private DadosAnalise lerAnalise() {
        OrcamentosComLinhas planos = linhasDosPlanos();
        return new DadosAnalise(planos.ativos(), movimentos.lerAnalise(planos.linhas()));
    }

    private void prepararFiltrosAnalise(BorderPane vista, Consumer<String> navegar, DadosAnalise dados) {
        YearMonth hoje = YearMonth.now();
        // Um ano pode aparecer tanto nos orçamentos como nos movimentos. Mostra-o uma vez.
        TreeSet<Integer> anos = new TreeSet<>(Comparator.reverseOrder());
        anos.add(hoje.getYear());
        for (OrcamentoAnual plano : dados.ativos()) {
            anos.add(plano.getAno());
        }
        for (Movimento movimento : dados.painel().lista()) {
            anos.add(movimento.getDataDocumento().getYear());
        }

        ComboBox<String> tipo = escolha(vista, "analysis-type");
        ComboBox<Integer> ano = escolha(vista, "analysis-year");
        ComboBox<String> mes = escolha(vista, "analysis-month");
        tipo.getItems().setAll("Mensal", "Anual");
        tipo.getSelectionModel().selectFirst();
        ano.getItems().setAll(anos);
        ano.setValue(hoje.getYear());
        mes.getItems().setAll("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro");
        mes.getSelectionModel().select(hoje.getMonthValue() - 1);
        Node filtros = vista.lookup("#analysis-period");
        filtros.setManaged(true);
        filtros.setVisible(true);

        Runnable atualizar = () -> {
            boolean anual = "Anual".equals(tipo.getValue());
            mes.setManaged(!anual);
            mes.setVisible(!anual);
            int numeroMes = mes.getSelectionModel().getSelectedIndex() + 1;
            YearMonth referencia = YearMonth.of(ano.getValue(), numeroMes);
            movimentos.ligarAnalise(vista, dados.painel(), navegar, referencia, anual);
            prepararFechoAnalise(vista, navegar, hoje, referencia, anual);
            if (movimentos.usaPersistencia()) {
                OrcamentoAnual plano = planoDoAno(dados.ativos(), referencia.getYear());
                exportacao.ligarExecucao(vista, plano, anual ? null : referencia);
            }
        };
        tipo.setOnAction(evento -> atualizar.run());
        ano.setOnAction(evento -> atualizar.run());
        mes.setOnAction(evento -> atualizar.run());
        atualizar.run();
    }

    private void prepararFechoAnalise(BorderPane vista, Consumer<String> navegar,
                                      YearMonth hoje, YearMonth referencia, boolean anual) {
        Button fechar = botao(vista, "go-fecho");
        fechar.setDisable(anual ? referencia.getYear() > hoje.getYear() : referencia.isAfter(hoje));
        fechar.setOnAction(evento -> {
            atualizarContexto();
            periodo = referencia;
            if (anual) {
                // Na análise anual abrimos dezembro ou o mês atual, se o ano ainda estiver a decorrer.
                int ultimoMes = referencia.getYear() == hoje.getYear() ? hoje.getMonthValue() : 12;
                periodo = referencia.withMonth(ultimoMes);
            }
            navegar.accept("fecho");
        });
    }

    private record DadosPlano(OrcamentoAnual plano, List<LinhaOrcamento> linhas, OrcamentoAnual anterior,
                              List<Rubrica> rubricasAtivas, List<Rubrica> categoriasAnteriores) {}
    private record DadosResumo(DadosPlano dados, List<OrcamentoAnual> planos, YearMonth periodo,
                                List<Integer> anosDesativados, Set<Integer> anosParaCopia) {}

    private DadosPlano lerPlano(boolean gerir) {
        if (movimentos.usaPersistencia()) {
            OrcamentoDoAno dados = orcamentosPersistidos().consultarAno(movimentos.membro().getAgregado().getId(),
                    periodo.getYear(), gerir ? ConsultaAno.GESTAO : ConsultaAno.DETALHE);
            OrcamentoAnual plano = dados.orcamento();
            OrcamentoAnual anterior = gerir && plano != null && plano.isEditavel() && !plano.isConfirmado()
                    ? planoDoAno(dados.ativos(), plano.getAno() - 1) : null;
            List<Rubrica> categorias = anterior == null ? List.of()
                    : dados.categoriasParaCopia().getOrDefault(anterior.getAno(), List.of());
            return new DadosPlano(plano, dados.linhas(), anterior, dados.rubricasAtivas(), categorias);
        }
        OrcamentoAnual plano = gerir ? planoParaGestao() : planoDoAno(planosPessoais(), periodo.getYear());
        boolean editar = gerir && plano != null && plano.isEditavel() && !plano.isConfirmado();
        List<LinhaOrcamento> linhasDoAno = List.of();
        if (plano != null && plano.isAtivo()) {
            linhasDoAno = consultarLinhas(plano);
        }
        List<Rubrica> rubricasAtivas = editar ? movimentos.catalogo().listar(false) : List.of();
        return new DadosPlano(plano, linhasDoAno, null, rubricasAtivas, List.of());
    }

    void ligarResumo(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        texto(vista, "page-subtitle", movimentos.usaPersistencia() ? "Orçamento anual por categoria" : "Orçamentos desta execução · valores anuais por categoria");
        ComboBox<Integer> ano = escolha(vista, "budget-year");
        ano.setPromptText("Sem orçamento");
        Runnable atualizar = () -> {
            YearMonth pedido = ano.getValue() == null ? periodo : periodo.withYear(ano.getValue());
            ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> lerResumo(pedido),
                    resultado -> mostrarResumo(vista, ano, navegar, resultado));
        };
        ano.setOnAction(evento -> atualizar.run());
        atualizar.run();
    }

    private DadosResumo lerResumo(YearMonth pedido) {
        List<OrcamentoAnual> planos;
        List<Integer> desativados;
        Set<Integer> anosParaCopia = Set.of();
        OrcamentoAnual plano;
        List<LinhaOrcamento> linhasDoAno;
        if (movimentos.usaPersistencia()) {
            OrcamentoDoAno ano = orcamentosPersistidos().consultarAno(movimentos.membro().getAgregado().getId(),
                    pedido.getYear(), ConsultaAno.RESUMO);
            planos = ano.ativos();
            desativados = ano.anosDesativados();
            anosParaCopia = ano.categoriasParaCopia().keySet();
            plano = ano.orcamento();
            linhasDoAno = ano.linhas();
        } else {
            planos = new ArrayList<>(planosPessoais());
            desativados = orcamentos.anosDesativados(movimentos.membro(), this.planos);
            planos.sort(Comparator.comparingInt(OrcamentoAnual::getAno).reversed());
            plano = planoDoAno(planos, pedido.getYear());
            if (plano == null && !planos.isEmpty()) {
                plano = planos.get(0);
            }
            linhasDoAno = consultarLinhas(plano);
        }
        YearMonth referencia = plano == null ? pedido : pedido.withYear(plano.getAno());
        DadosPlano dados = new DadosPlano(plano, linhasDoAno, null, List.of(), List.of());
        return new DadosResumo(dados, List.copyOf(planos), referencia, desativados, anosParaCopia);
    }

    private void mostrarResumo(BorderPane vista, ComboBox<Integer> ano, Consumer<String> navegar, DadosResumo resultado) {
        periodo = resultado.periodo();
        // A atualização da lista de anos não deve disparar uma nova consulta.
        EventHandler<ActionEvent> aoMudarAno = ano.getOnAction();
        ano.setOnAction(null);
        ano.getItems().clear();
        for (OrcamentoAnual plano : resultado.planos()) {
            ano.getItems().add(plano.getAno());
        }
        ano.setDisable(ano.getItems().isEmpty());
        ano.setValue(ano.getItems().isEmpty() ? null : periodo.getYear());
        ano.setOnAction(aoMudarAno);
        if (movimentos.gestorAtual()) {
            prepararCriacao(vista, resultado, navegar);
        }

        OrcamentoAnual plano = resultado.dados().plano();
        boolean rascunho = plano != null && plano.isEditavel() && !plano.isConfirmado() && movimentos.gestorAtual();
        Button abrir = botao(vista, "go-orcamento-detalhe");
        abrir.setText(rascunho ? "Editar rascunho" : "Ver orçamento");
        abrir.setVisible(plano != null);
        abrir.setManaged(abrir.isVisible());
        botao(vista, "go-propostas").setText(PropostasController.tituloLista(movimentos.gestorAtual()));
        atualizarAtalhoDistribuicao(vista, rascunho, navegar);
        List<LinhaOrcamento> linhasDoAno = resultado.dados().linhas();
        ResumoOrcamento resumo = orcamentos.calcularResumo(linhasDoAno);
        texto(vista, "budget-income-value", plano == null ? "—" : moeda(resumo.totalRendimentos()));
        texto(vista, "budget-expected-value", plano == null ? "—" : moeda(resumo.totalGastos()));
        VBox painel = (VBox) vista.lookup("#budget-execution");
        painel.getChildren().remove(1, painel.getChildren().size());
        if (linhasDoAno.isEmpty()) painel.getChildren().add(ControlosView.mensagem("Sem categorias orçamentadas para este ano."));
        mostrarGrupo(painel, linhasDoAno, TipoRubrica.GASTO, this::linhaResumo);
        mostrarGrupo(painel, linhasDoAno, TipoRubrica.RENDIMENTO, this::linhaResumo);
        FiltroExecucaoView.alternarFundos(painel);
        texto(vista, "budget-annual-title", "Orçamento anual · " + periodo.getYear());
        texto(vista, "budget-annual-balance", plano == null ? "—" : moeda(resumo.saldoPrevisto()));
        ObservableList<String> estilosSaldo = vista.lookup("#budget-annual-balance").getStyleClass();
        estilosSaldo.removeAll("positive", "negative");
        if (plano != null && resumo.saldoPrevisto().signum() != 0) {
            estilosSaldo.add(resumo.saldoPrevisto().signum() > 0 ? "positive" : "negative");
        }
        texto(vista, "budget-annual-status", plano == null ? "Ainda não existe orçamento para este ano."
                : estadoPlano(plano) + (resumo.isDeficitario() ? " · saldo negativo" : ""));
    }

    private void atualizarAtalhoDistribuicao(BorderPane vista, boolean editavel, Consumer<String> navegar) {
        Pane acoes = (Pane) vista.lookup("#budget-actions");
        Button atalho = botao(vista, "budget-distribute");
        if (!editavel || !movimentos.usaPersistencia() || movimentos.partilhado() == null) {
            if (atalho != null) acoes.getChildren().remove(atalho);
            return;
        }
        if (atalho != null) return;
        atalho = ControlosView.botao("Distribuir rendimento", () -> navegar.accept("proposta-criar"));
        atalho.setId("budget-distribute");
        ControlosView.detalhe(atalho, "Distribui uma parte do rendimento anual por novas categorias de gasto.");
        if (acoes instanceof VBox) atalho.setMaxWidth(Double.MAX_VALUE);
        acoes.getChildren().add(1, atalho);
    }

    static void preencherPeriodos(ComboBox<String> seletor) {
        seletor.getItems().setAll("Ano completo");
        for (Month mes : Month.values()) {
            String nome = mes.getDisplayName(TextStyle.FULL, PORTUGAL);
            seletor.getItems().add(Character.toUpperCase(nome.charAt(0)) + nome.substring(1));
        }
    }

    void mostrarCategorias(VBox painel, List<LinhaOrcamento> linhas, int mes) {
        painel.getChildren().clear();
        for (String tipo : List.of(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO)) {
            mostrarGrupo(painel, linhas, tipo, linha -> linhaCategoria(linha, mes));
        }
    }

    HBox linhaCategoria(LinhaOrcamento linha, int mes) {
        String nome = linha.getRubrica().getNome();
        BigDecimal valor = mes <= 0 ? linha.getValorPrevisto() : linha.getValorDoMes(mes);
        HBox resultado = ControlosView.linhaValores(nome, moeda(valor));
        if (linha.temPercentagemRendimento()) {
            String parte = linha.getPercentagemRendimento().stripTrailingZeros().toPlainString().replace('.', ',');
            ControlosView.detalhe(resultado, "Percentagem de referência do rendimento anual · " + parte + "%");
        }
        return resultado;
    }

    private HBox linhaResumo(LinhaOrcamento linha) {
        return ControlosView.linhaValores(linha.getRubrica().getNome(), moeda(linha.getValorPrevisto()));
    }

    private void mostrarGrupo(VBox painel, List<LinhaOrcamento> linhasDoAno, String tipo,
                              Function<LinhaOrcamento, HBox> criarLinha) {
        List<LinhaOrcamento> grupo = new ArrayList<>();
        for (LinhaOrcamento linha : linhasDoAno) {
            if (tipo.equals(linha.getRubrica().getTipoRubrica().getDesignacao())) {
                grupo.add(linha);
            }
        }
        if (grupo.isEmpty()) {
            return;
        }
        boolean gasto = tipo.equals(TipoRubrica.GASTO);
        Label cabecalho = new Label(gasto ? "↘  Gastos" : "↗  Rendimentos");
        cabecalho.getStyleClass().addAll("budget-section", gasto ? "outgoing" : "incoming");
        cabecalho.setMaxWidth(Double.MAX_VALUE);
        VBox.setMargin(cabecalho, new Insets(painel.getChildren().size() > 1 ? 16 : 8, 0, 8, 0));
        painel.getChildren().add(cabecalho);
        for (LinhaOrcamento linha : grupo) {
            HBox item = criarLinha.apply(linha);
            item.getStyleClass().add("budget-row");
            painel.getChildren().add(item);
        }
    }

    private List<Integer> anosDisponiveis(List<OrcamentoAnual> planos, int atual) {
        int primeiro = Math.max(atual - 5, OrcamentoAnual.ANO_MINIMO);
        int ultimo = Math.min(atual + 5, OrcamentoAnual.ANO_MAXIMO);
        List<Integer> anos = new ArrayList<>();
        for (int ano = primeiro; ano <= ultimo; ano++) {
            if (planoDoAno(planos, ano) == null) {
                anos.add(ano);
            }
        }
        return anos;
    }

    private int sugerirAno(List<Integer> anos, int atual, boolean temPlanos) {
        int seguinte = periodo.getYear() + 1;
        if (temPlanos && anos.contains(seguinte)) {
            return seguinte;
        }
        for (int ano : anos) {
            if (ano >= atual) {
                return ano;
            }
        }
        return anos.get(0);
    }

    private void prepararCriacao(BorderPane vista, DadosResumo dados, Consumer<String> navegar) {
        List<OrcamentoAnual> planos = dados.planos();
        Button abrir = botao(vista, "budget-new");
        VBox painel = (VBox) vista.lookup("#budget-creation");
        Button gerar = botao(vista, "budget-generate");
        Button manual = botao(vista, "budget-manual");
        Label estado = (Label) vista.lookup("#budget-new-status");
        ComboBox<Integer> destino = escolha(vista, "budget-new-year");
        int atual = YearMonth.now().getYear();
        destino.setOnAction(null);
        destino.getItems().setAll(anosDisponiveis(planos, atual));
        abrir.setVisible(!destino.getItems().isEmpty());
        abrir.setManaged(abrir.isVisible());
        painel.setManaged(false);
        painel.setVisible(false);
        if (!abrir.isVisible()) return;
        abrir.setText("Novo orçamento");
        String estiloNovo = planos.isEmpty() ? "action-button" : "outline-button";
        abrir.getStyleClass().setAll("button", estiloNovo);
        ControlosView.acao(abrir, () -> {
            boolean mostrar = !painel.isVisible();
            painel.setVisible(mostrar);
            painel.setManaged(mostrar);
            abrir.setText(mostrar ? "Cancelar" : "Novo orçamento");
            abrir.getStyleClass().setAll("button", mostrar ? "text-link" : estiloNovo);
        });
        destino.setValue(sugerirAno(destino.getItems(), atual, !planos.isEmpty()));
        Runnable atualizar = () -> {
            if (destino.getValue() == null) {
                return;
            }
            int ano = destino.getValue();
            boolean desativado = dados.anosDesativados().contains(ano);
            OrcamentoAnual base = planoDoAno(planos, ano - 1);
            boolean copiar = !desativado && base != null && dados.anosParaCopia().contains(base.getAno());
            manual.setText(desativado ? "Abrir rascunho de " + ano : "Preparar manualmente");
            gerar.setVisible(copiar);
            gerar.setManaged(copiar);
            gerar.setOnAction(null);
            estado.getStyleClass().remove("feedback-error");
            if (desativado) {
                estado.setText("O rascunho de " + ano + " está desativado. Abre-o para o reativar com os valores guardados.");
            } else if (copiar) {
                estado.setText("Revê as categorias e os valores anuais antes de guardar o rascunho.");
                gerar.setText("Gerar a partir de " + base.getAno());
                ControlosView.acao(gerar, () -> reverProposta(vista, gerar, estado, base, navegar));
            } else {
                estado.setText("Escolhe as categorias e os valores anuais no rascunho.");
            }
        };
        destino.setOnAction(evento -> atualizar.run());
        atualizar.run();
        ControlosView.acao(manual, () -> {
            selecionarAno(destino.getValue());
            navegar.accept("orcamento-detalhe");
        });
    }

    void ligarDetalhe(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        texto(vista, "page-subtitle", "Orçamento anual · " + periodo.getYear() + (movimentos.usaPersistencia() ? " · " + movimentos.nomeContexto(movimentos.membro()) : " · dados desta execução"));
        boolean gerir = movimentos.gestorAtual();
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> lerPlano(gerir),
                dados -> mostrarDetalhe(vista, navegar, gerir, dados));
    }

    private void mostrarDetalhe(BorderPane vista, Consumer<String> navegar, boolean gerir, DadosPlano dados) {
        VBox resumo = (VBox) vista.lookup("#budget-detail-summary");
        VBox tabela = (VBox) vista.lookup("#budget-detail-table");
        OrcamentoAnual plano = dados.plano();
        boolean ativo = plano != null && plano.isAtivo();
        boolean editar = ativo && gerir && !plano.isConfirmado() && plano.isEditavel();
        atualizarAtalhoDistribuicao(vista, editar, navegar);
        Button exportar = botao(vista, "go-orcamento-exportar");
        exportar.setDisable(!ativo || dados.linhas().isEmpty());
        VBox painel = (VBox) tabela.lookup("#budget-execution");
        painel.getChildren().clear();
        tabela.setVisible(ativo);
        tabela.setManaged(ativo);
        if (ativo) {
            preencherResumo(resumo, dados.linhas(), "Resumo anual · " + plano.getAno(), estadoPlano(plano),
                    "Saldo orçamentado");
            if (!editar) {
                mostrarTabela(painel, dados.linhas(), null);
                if (!gerir && plano.isEditavel() && !plano.isConfirmado()) {
                    resumo.getChildren().add(ControlosView.mensagem("Só o gestor pode editar este rascunho."));
                }
                return;
            }
        }

        // O resumo ocupa toda a largura quando o orçamento é apenas para consulta.
        GridPane paineis = (GridPane) resumo.getParent();
        Label estado = ControlosView.mensagem("");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        VBox editor = new VBox(12, titulo(ativo ? "Categorias e valores anuais" : "Categorias"), estado);
        editor.setId("budget-detail-lines");
        editor.getStyleClass().add("card");
        paineis.getChildren().add(editor);
        LayoutResponsivo.organizarGrelhaSimples(paineis, vista.getStyleClass().contains("narrow") ? 1 : 2);
        exportar.getStyleClass().setAll("button", "text-link");
        if (!gerir) estado.setText("Só o gestor do agregado pode alterar o orçamento.");
        if (plano == null) {
            resumo.getChildren().setAll(titulo("Orçamento anual"), ControlosView.mensagem("Sem orçamento para este ano."));
            if (gerir) {
                editor.getChildren().add(botao("Criar orçamento para " + periodo.getYear(), "action-button",
                        () -> guardar(estado, () -> criarOrcamento(vista, estado, navegar))));
            }
            return;
        }
        if (!plano.isAtivo()) {
            resumo.getChildren().setAll(titulo("Orçamento anual · " + plano.getAno()),
                    ControlosView.mensagem("O rascunho está desativado. Ao reativar, recuperas as categorias e os valores guardados."));
            if (gerir && !plano.isConfirmado()) {
                editor.getChildren().add(reativarRascunho(vista, plano, estado, navegar));
            }
            return;
        }
        EditorOrcamento edicao = new EditorOrcamento(vista, dados, estado, navegar);
        edicao.montar(editor);
        mostrarTabela(painel, dados.linhas(), edicao);
    }

    private void criarOrcamento(BorderPane vista, Label estado, Consumer<String> navegar) {
        Agregado agregado = movimentos.membro().getAgregado();
        int ano = periodo.getYear();
        if (movimentos.usaPersistencia()) {
            Long agregadoId = agregado.getId();
            ControlosView.executarConta(vista, null, estado,
                    () -> orcamentosPersistidos().criarOrcamento(agregadoId, ano),
                    novo -> navegar.accept("orcamento-detalhe"));
            return;
        }
        OrcamentoAnual novo = orcamentos.criarOrcamento(agregado, ano, planosPessoais());
        planos.add(novo);
        navegar.accept("orcamento-detalhe");
    }

    private void mostrarTabela(VBox painel, List<LinhaOrcamento> linhasDoAno, EditorOrcamento editor) {
        if (linhasDoAno.isEmpty()) {
            painel.getChildren().add(ControlosView.mensagem(editor != null
                    ? "Adiciona uma categoria para veres o valor anual e a média mensal."
                    : "Sem categorias orçamentadas para este ano."));
            return;
        }
        mostrarGrupo(painel, linhasDoAno, TipoRubrica.GASTO, linha -> linhaDetalhe(linha, editor));
        mostrarGrupo(painel, linhasDoAno, TipoRubrica.RENDIMENTO, linha -> linhaDetalhe(linha, editor));
        FiltroExecucaoView.alternarFundos(painel);
    }

    private HBox linhaDetalhe(LinhaOrcamento linha, EditorOrcamento editor) {
        Rubrica rubrica = linha.getRubrica();
        if (editor != null && editor.valoresTabela.containsKey(rubrica)) {
            return editor.valoresTabela.get(rubrica).linha();
        }
        Label tipo = new Label(rubrica.getTipoRubrica().getDesignacao());
        tipo.getStyleClass().add("budget-type");
        Label categoria = new Label(rubrica.getNome());
        categoria.setWrapText(true);
        categoria.setMinWidth(72);
        categoria.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(categoria, Priority.ALWAYS);
        HBox item = new HBox(tipo, categoria);
        Label media = new Label(moeda(linha.getValorMensal()));
        String montante = moeda(linha.getValorPrevisto());
        Node anual = editor == null ? new Label(montante) : editor.botaoValor(rubrica, montante, item, media);
        anual.getStyleClass().add("budget-amount");
        media.getStyleClass().add("budget-amount");
        item.getChildren().addAll(anual, media);
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }

    private OrcamentoAnual planoParaGestao() {
        Agregado agregado = movimentos.membro().getAgregado();
        for (OrcamentoAnual plano : planos) {
            if (plano.getAgregado() == agregado && plano.getAno() == periodo.getYear()) {
                return plano;
            }
        }
        return null;
    }

    private Button reativarRascunho(BorderPane vista, OrcamentoAnual plano, Label estado, Consumer<String> navegar) {
        String pergunta = "Reativar o orçamento de " + plano.getAno() + " com as linhas guardadas?";
        Button botao = ControlosView.confirmar(vista, estado, "Reativar rascunho", pergunta, () -> {
            if (movimentos.usaPersistencia()) {
                orcamentosPersistidos().reativarOrcamentoGuardado(plano.getId());
                avisoOrcamento = AvisosFinanceiros.orcamento(plano, Evento.EDICAO);
            } else {
                orcamentos.reativarRascunho(plano);
            }
        }, () -> navegar.accept("orcamento-detalhe"));
        botao.setId("budget-reactivate");
        return botao;
    }

    void indicarDistribuicao(int ano) {
        avisoOrcamento = "Distribuição guardada no rascunho de " + ano + ". Podes rever os valores na tabela.";
    }

    void mostrarAviso(VBox painel) {
        if (avisoOrcamento == null) return;
        Label aviso = ControlosView.mensagem(avisoOrcamento);
        aviso.setId("budget-mail-status");
        painel.getChildren().add(aviso);
        avisoOrcamento = null;
    }

    /** O editor pertence à vista que o criou. Não atravessa uma mudança de conta ou agregado. */
    void antesDeSair(BorderPane vista, Runnable destino) {
        if (vista != null && vista.getProperties().get(EditorOrcamento.class) instanceof EditorOrcamento editor) {
            if (!vista.isDisabled() && editor.campos.aplicar()) editor.guardarEdicao(Evento.EDICAO, destino);
        } else {
            destino.run();
        }
    }

    private final class EditorOrcamento {
        private record Valores(HBox linha, Button anual, Label media) {}
        private final Map<Rubrica, Valores> valoresTabela = new HashMap<>();
        private final BorderPane vista;
        private final Label estado;
        private final Consumer<String> navegar;
        private final OrcamentoAnual plano;
        private final OrcamentoAnual anterior;
        private final List<Rubrica> categoriasAnteriores;
        private final RascunhoOrcamento rascunho;
        private final CamposOrcamento campos;
        private final Button confirmar;
        private Button importar;
        private final Label situacao = ControlosView.mensagem("");

        EditorOrcamento(BorderPane vista, DadosPlano dados, Label estado, Consumer<String> navegar) {
            this.vista = vista;
            this.estado = estado;
            this.navegar = navegar;
            plano = dados.plano();
            anterior = dados.anterior();
            categoriasAnteriores = dados.categoriasAnteriores();
            rascunho = new RascunhoOrcamento(plano, dados.linhas());
            campos = new CamposOrcamento(rascunho, dados.rubricasAtivas(), estado, this::atualizar, this::situacao);
            confirmar = botao("Confirmar orçamento", "action-button", this::confirmarPlano);
        }

        void montar(VBox editor) {
            vista.getProperties().put(EditorOrcamento.class, this);
            estado.setId("budget-draft-error");
            situacao.setId("budget-draft-status");
            editor.getChildren().add(situacao);
            if (anterior != null) {
                importar = ControlosView.botao("Importar de " + anterior.getAno(), this::importar);
                importar.setId("budget-import");
                importar.managedProperty().bind(importar.visibleProperty());
                atualizarImportacao();
                ControlosView.detalhe(importar, "Acrescenta apenas as categorias em falta. Mantém os valores que já definiste.");
                editor.getChildren().add(importar);
            }
            campos.montar(vista, editor);
            confirmar.setId("budget-confirm");
            Button apagar = botao("Apagar rascunho", "danger-button", this::apagar);
            apagar.setId("budget-delete");
            ControlosView.detalhe(apagar, "Apaga definitivamente o rascunho e os seus valores. Podes criar outro para o mesmo ano.");
            Button descartar = botao("Descartar alterações locais", "danger-button", this::descartar);
            descartar.setId("budget-discard");
            ControlosView.detalhe(descartar, "Perdes as alterações desta janela e voltas à versão guardada.");
            descartar.visibleProperty().bind(estado.textProperty().isNotEmpty().and(vista.disabledProperty().not()));
            descartar.managedProperty().bind(descartar.visibleProperty());
            VBox risco = new VBox(6, apagar, descartar);
            risco.getStyleClass().add("settings-risk");
            editor.getChildren().addAll(new Separator(),
                    ControlosView.mensagem("Ao sair, guardas o rascunho. Confirmar bloqueia a edição."),
                    confirmar, risco);
            situacao();
        }

        private void situacao() {
            boolean pendente = campos.pendente() || rascunho.alterado();
            String estilo = pendente ? "warning" : "muted";
            if (!situacao.getStyleClass().contains(estilo)) situacao.getStyleClass().setAll("label", "small", estilo);
            situacao.setText(pendente ? "Alterações por guardar · só nesta janela" : "Rascunho sem alterações pendentes");
            boolean vazio = rascunho.linhas().isEmpty() && !campos.temValor();
            confirmar.setDisable(vazio);
            botao(vista, "go-orcamento-exportar").setDisable(vazio);
        }

        private Button botaoValor(Rubrica categoria, String montante, HBox linha, Label media) {
            Button botao = new Button(montante);
            SVGPath lapis = new SVGPath();
            lapis.setContent("M0 14 L1 10 L9 2 L12 5 L4 13 Z M10 1 L11 0 Q12 -1 13 0 L14 1 Q15 2 14 3 L13 4 Z");
            lapis.getStyleClass().add("budget-pencil");
            botao.setGraphic(lapis);
            botao.setContentDisplay(ContentDisplay.RIGHT);
            botao.getStyleClass().addAll("text-link", "budget-edit-value");
            botao.accessibleTextProperty().bind(botao.textProperty().concat(" · Editar valor anual de " + categoria.getNome()));
            ControlosView.detalhe(botao, "Editar valor anual. Enter aplica e Esc cancela.");
            botao.setOnAction(e -> campos.editarNaTabela(categoria, linha, botao));
            valoresTabela.put(categoria, new Valores(linha, botao, media));
            return botao;
        }

        private void atualizar(Rubrica categoria) {
            List<LinhaOrcamento> atuais = rascunho.linhas();
            atualizarImportacao();
            preencherResumo((VBox) vista.lookup("#budget-detail-summary"), atuais,
                    "Resumo anual · " + plano.getAno(), estadoPlano(plano), "Saldo orçamentado");
            // Conservar os botões evita perder o clique ao passar diretamente para outra linha.
            Valores valores = valoresTabela.get(categoria);
            LinhaOrcamento linha = rascunho.linha(categoria);
            if (linha == null || valores == null) {
                VBox tabela = (VBox) vista.lookup("#budget-detail-table #budget-execution");
                tabela.getChildren().clear();
                valoresTabela.remove(categoria);
                mostrarTabela(tabela, atuais, this);
            } else {
                valores.anual().setText(moeda(linha.getValorPrevisto()));
                valores.media().setText(moeda(linha.getValorMensal()));
            }
            situacao();
        }

        private void atualizarImportacao() {
            if (importar != null) {
                importar.setVisible(categoriasAnteriores.stream().anyMatch(r -> rascunho.linha(r) == null));
            }
        }

        private void importar() {
            if (!campos.aplicar() || !importar.isVisible()) return;
            if (!confirmar(vista, "Importar categorias", "Adicionar ao rascunho as categorias em falta de "
                    + anterior.getAno() + "? Os valores já definidos serão mantidos.", false)) return;
            List<LinhaOrcamento> existentes = rascunho.linhas();
            ControlosView.executarConta(vista, null, estado, () ->
                    movimentos.servicos().propostas.gerarPeloAnoAnterior(plano, existentes, consultarLinhas(anterior)),
                    novas -> {
                        rascunho.importar(novas);
                        campos.mostrarValor();
                        atualizar(null);
                    });
        }

        private void confirmarPlano() {
            if (!campos.aplicar()) return;
            ResumoOrcamento totais = orcamentos.calcularResumo(rascunho.linhas());
            if (confirmar(vista, "Confirmar orçamento", "Confirmar o orçamento de " + plano.getAno() + " e bloquear a edição?\n\n"
                    + "Rendimentos  " + moeda(totais.totalRendimentos()) + "\nGastos  " + moeda(totais.totalGastos())
                    + "\nSaldo orçamentado  " + moeda(totais.saldoPrevisto()), false)) {
                guardarEdicao(Evento.DEFINICAO, this::reabrirDetalhe);
            }
        }

        private void apagar() {
            if (!confirmar(vista, "Apagar rascunho", movimentos.nomeContexto(movimentos.membro())
                    + "\nApagar o rascunho de " + plano.getAno() + "?\n\n"
                    + "Vais perder todos os valores e as alterações por guardar. Esta ação é irreversível.",
                    true)) return;
            // Retirar o editor antes de navegar evita voltar a guardar as alterações locais.
            Runnable voltar = () -> navegar.accept("budget");
            if (!movimentos.usaPersistencia()) {
                guardar(estado, () -> {
                    orcamentos.eliminarOrcamento(plano);
                    linhas.removeIf(linha -> linha.getOrcamentoAnual() == plano);
                    planos.remove(plano);
                    concluir(voltar);
                });
                return;
            }
            ControlosView.executarConta(vista, null, estado, () -> {
                orcamentosPersistidos().apagarRascunho(plano.getAgregado().getId(), plano.getId(), rascunho.originais());
                return AvisosFinanceiros.orcamento(plano, Evento.ELIMINACAO);
            }, aviso -> {
                avisoOrcamento = aviso;
                concluir(voltar);
            });
        }

        private void descartar() {
            if (confirmar(vista, "Descartar alterações", "Descartar as alterações locais e voltar à versão guardada?", true)) {
                concluir(this::reabrirDetalhe);
            }
        }

        private void reabrirDetalhe() {
            navegar.accept("orcamento-detalhe");
        }

        private void guardarEdicao(Evento evento, Runnable destino) {
            if (evento == Evento.EDICAO && !rascunho.alterado()) {
                destino.run();
                return;
            }
            List<LinhaOrcamento> atuais = rascunho.linhas();
            if (!movimentos.usaPersistencia()) {
                guardar(estado, () -> {
                    if (evento == Evento.DEFINICAO) orcamentos.confirmarOrcamento(plano, atuais);
                    linhas.removeIf(linha -> linha.getOrcamentoAnual() == plano);
                    linhas.addAll(atuais);
                    concluir(destino);
                });
                return;
            }

            var finais = OrcamentoService.valores(atuais);
            Long grupo = plano.getAgregado().getId();
            OrcamentoService servico = orcamentosPersistidos();
            ControlosView.executarConta(vista, null, estado, () -> {
                OrcamentoAnual guardado = servico.guardarEdicao(grupo, plano.getId(), rascunho.originais(),
                        finais, evento == Evento.DEFINICAO);
                return AvisosFinanceiros.orcamento(guardado, evento);
            }, aviso -> {
                avisoOrcamento = aviso;
                concluir(destino);
            });
        }

        private void concluir(Runnable destino) {
            vista.getProperties().remove(EditorOrcamento.class);
            destino.run();
        }
    }

    void preencherResumo(VBox painel, List<LinhaOrcamento> linhas, String cabecalho, String descricao,
                         String rotuloSaldo) {
        ResumoOrcamento totais = orcamentos.calcularResumo(linhas);
        painel.getChildren().setAll(titulo(cabecalho),
                ControlosView.linhaValores("Rendimentos", moeda(totais.totalRendimentos())),
                ControlosView.linhaValores("Gastos", moeda(totais.totalGastos())),
                ControlosView.linhaValores(rotuloSaldo, moeda(totais.saldoPrevisto())),
                ControlosView.mensagem(descricao + (totais.isDeficitario() ? " · saldo negativo" : "")));
    }

    void ligarFechos(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        new FechosView(this, movimentos, vista, navegar).ligar(periodo);
    }

    void reverProposta(BorderPane vista, Button botao, Label estado, OrcamentoAnual base,
                               Consumer<String> navegar) {
        Agregado agregado = base.getAgregado();
        int ano = base.getAno() + 1;
        PropostaOrcamentoService propostas = movimentos.servicos().propostas;
        ControlosView.executarConta(vista, botao, estado, () -> {
            // O ano pode ter sido ocupado noutra sessão desde a abertura do resumo.
            if (orcamentosPersistidos().consultarParaGestao(agregado.getId(), ano).isPresent()) {
                return List.<LinhaOrcamento>of();
            }
            OrcamentoAnual destino = orcamentos.criarOrcamento(agregado, ano, List.of());
            return propostas.gerarPeloAnoAnterior(destino, List.of(), consultarLinhas(base));
        }, revistas -> {
            if (revistas.isEmpty()) {
                selecionarAno(ano);
                navegar.accept("orcamento-detalhe");
                return;
            }
            if (!confirmarProposta(vista, base, ano, revistas)) {
                return;
            }
            ControlosView.executarConta(vista, botao, estado,
                    () -> propostas.criarRascunhoPeloAnoAnterior(agregado.getId(), ano, revistas), novo -> {
                        selecionarAno(novo.getAno());
                        navegar.accept("orcamento-detalhe");
                    });
        });
    }

    private boolean confirmarProposta(BorderPane vista, OrcamentoAnual base, int ano, List<LinhaOrcamento> revistas) {
        VBox linhas = new VBox(4);
        for (LinhaOrcamento linha : revistas) {
            BigDecimal valor = linha.getValorPrevisto();
            BigDecimal media = linha.getValorMensal();
            linhas.getChildren().add(ControlosView.linhaValores(linha.getRubrica().getNome(),
                    moeda(valor) + "  ·  " + moeda(media) + "/mês"));
        }
        ScrollPane lista = new ScrollPane(linhas);
        lista.setFitToWidth(true);
        lista.setPrefViewportHeight(Math.min(260, 48 * revistas.size()));
        lista.getStyleClass().add("page-scroll");
        ResumoOrcamento totais = orcamentos.calcularResumo(revistas);
        Alert aviso = new Alert(Alert.AlertType.CONFIRMATION);
        ControlosView.prepararConfirmacao(vista, aviso, "Criar rascunho");
        aviso.setTitle("Proposta de " + ano);
        aviso.setHeaderText("Orçamento de " + ano + " a partir de " + base.getAno());
        aviso.getDialogPane().setPrefWidth(530);
        aviso.getDialogPane().setContent(new VBox(12,
                ControlosView.mensagem("Valor anual e média mensal por categoria"), lista,
                ControlosView.linhaValores("Rendimentos", moeda(totais.totalRendimentos())),
                ControlosView.linhaValores("Gastos", moeda(totais.totalGastos())),
                ControlosView.linhaValores("Saldo proposto", moeda(totais.saldoPrevisto())),
                ControlosView.mensagem("Podes ajustar os valores no rascunho antes de confirmar o orçamento.")));
        return aviso.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    void ligarExportacao(BorderPane vista) {
        atualizarContexto();
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> lerPlano(false),
                dados -> exportacao.mostrar(vista, dados.plano(), dados.linhas(), periodo));
    }

    List<LinhaOrcamento> consultarLinhas(OrcamentoAnual plano) {
        if (plano == null) {
            return List.of();
        }
        if (movimentos.usaPersistencia()) {
            return orcamentosPersistidos().consultarDetalhe(plano.getId());
        }
        List<LinhaOrcamento> linhasDoPlano = new ArrayList<>();
        for (LinhaOrcamento linha : linhas) {
            if (linha.getOrcamentoAnual() == plano) {
                linhasDoPlano.add(linha);
            }
        }
        return orcamentos.consultarDetalhe(movimentos.membro(), plano, List.copyOf(linhasDoPlano));
    }

    void guardar(Label estado, Runnable operacao) {
        try {
            operacao.run();
        } catch (NumberFormatException erro) {
            estado.setText("Indica um valor anual válido.");
        } catch (DaoException erro) {
            estado.setText("Não foi possível concluir. Verifica a ligação e tenta novamente.");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException erro) {
            estado.setText(erro.getMessage());
        }
    }

    String estadoPlano(OrcamentoAnual plano) {
        return ExportarOrcamentoService.estadoApresentacao(plano);
    }

    boolean confirmar(BorderPane vista, String acao, String mensagem, boolean perigo) {
        Alert aviso = new Alert(Alert.AlertType.CONFIRMATION, mensagem, ButtonType.CANCEL, ButtonType.OK);
        ControlosView.prepararConfirmacao(vista, aviso, acao);
        aviso.setHeaderText(acao);
        if (perigo) ControlosView.destacarPerigo(aviso, acao);
        return aviso.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    Label titulo(String mensagem) {
        Label titulo = new Label(mensagem);
        titulo.setWrapText(true);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    void texto(BorderPane vista, String id, String mensagem) {
        ((Label) vista.lookup("#" + id)).setText(mensagem);
    }

    String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PORTUGAL).format(valor);
    }

    @SuppressWarnings("unchecked")
    <T> ComboBox<T> escolha(BorderPane vista, String id) {
        return (ComboBox<T>) vista.lookup("#" + id);
    }

    Button botao(BorderPane vista, String id) {
        return (Button) vista.lookup("#" + id);
    }

    private Button botao(String texto, String estilo, Runnable acao) {
        Button botao = new Button(texto);
        botao.getStyleClass().add(estilo);
        ControlosView.acao(botao, acao);
        return botao;
    }
}
