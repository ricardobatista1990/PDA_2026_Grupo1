package com.gestaofinanceira.view;

import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.service.AvisosFinanceiros.Evento;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.controller.fecho.FechoService;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.exportarorcamento.ExportarOrcamentoService;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.IntStream;

final class OrcamentosController {
    private static final Locale PORTUGAL = Locale.forLanguageTag("pt-PT");

    private final OrcamentoService orcamentos = new OrcamentoService();
    private final ExportarOrcamentoService exportacao = new ExportarOrcamentoService();
    private final FechoService fecho = new FechoService(new DespesaRecorrenteService(true));
    private final AlertaService alertas = new AlertaService();
    private final MovimentosController movimentos;
    private final List<OrcamentoAnual> planos = new ArrayList<>();
    private final List<LinhaOrcamento> linhas = new ArrayList<>();
    private YearMonth periodo = YearMonth.now();
    private Long membroDoPeriodo;
    private Long linhaAtiva;
    private Long planoAtivo;

    private LinhaOrcamento restaurar(OrcamentoAnual plano, List<LinhaOrcamento> linhas) {
        if (!java.util.Objects.equals(planoAtivo, plano.getId())) linhaAtiva = null;
        planoAtivo = plano.getId();
        return linhas.stream().filter(l -> linhaAtiva != null && linhaAtiva.equals(l.getId()))
                .findFirst().orElse(linhas.isEmpty() ? null : linhas.get(0));
    }
    private String avisoOrcamento;

    OrcamentosController(MovimentosController movimentos) {
        this.movimentos = movimentos;
    }

    private OrcamentoService orcamentosPersistidos() {
        return movimentos.servicos().orcamentos;
    }

    private FechoService fechoPersistido() {
        return movimentos.servicos().fechos;
    }

    List<OrcamentoAnual> planosPessoais() {
        if (movimentos.usaPersistencia()) {
            return orcamentosPersistidos().consultarOrcamentos(movimentos.membro().getAgregado().getId());
        }
        return orcamentos.consultarOrcamentos(movimentos.membro(), planos);
    }

    void limparPeriodo() {
        linhaAtiva = null;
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

    private OrcamentoAnual planoSelecionado() {
        return planosPessoais().stream().filter(p -> p.getAno() == periodo.getYear()).findFirst().orElse(null);
    }

    List<LinhaOrcamento> linhasPessoais() {
        if (movimentos.usaPersistencia()) {
            return planosPessoais().stream().filter(OrcamentoAnual::isAtivo)
                    .flatMap(plano -> consultarLinhas(plano).stream()).toList();
        }
        var agregado = movimentos.membro().getAgregado();
        return linhas.stream().filter(l -> l.getOrcamentoAnual().isAtivo()
                && l.getOrcamentoAnual().getAgregado() == agregado).toList();
    }

    private record DadosAnalise(List<OrcamentoAnual> ativos, MovimentosController.DadosPainel painel) {}

    @SuppressWarnings("unchecked")
    void ligarAnalise(BorderPane vista, Consumer<String> navegar) {
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> {
            var ativos = planosPessoais().stream().filter(OrcamentoAnual::isAtivo).toList();
            var detalhes = ativos.stream().flatMap(plano -> consultarLinhas(plano).stream()).toList();
            return new DadosAnalise(ativos, movimentos.lerAnalise(detalhes));
        }, dados -> {
            var hoje = YearMonth.now();
            var anos = new java.util.TreeSet<Integer>(java.util.Comparator.reverseOrder());
            anos.add(hoje.getYear());
            dados.ativos().forEach(p -> anos.add(p.getAno()));
            dados.painel().lista().forEach(m -> anos.add(m.getDataDocumento().getYear()));
            var tipo = (ComboBox<String>) vista.lookup("#analysis-type");
            var ano = (ComboBox<Integer>) vista.lookup("#analysis-year");
            var mes = (ComboBox<String>) vista.lookup("#analysis-month");
            tipo.getItems().setAll("Mensal", "Anual");
            tipo.getSelectionModel().selectFirst();
            ano.getItems().setAll(anos);
            ano.setValue(hoje.getYear());
            mes.getItems().setAll("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro");
            mes.getSelectionModel().select(hoje.getMonthValue() - 1);
            var filtros = vista.lookup("#analysis-period");
            filtros.setManaged(true);
            filtros.setVisible(true);
            Runnable atualizar = () -> {
                boolean anual = "Anual".equals(tipo.getValue());
                mes.setManaged(!anual);
                mes.setVisible(!anual);
                var referencia = YearMonth.of(ano.getValue(), mes.getSelectionModel().getSelectedIndex() + 1);
                movimentos.ligarAnalise(vista, dados.painel(), navegar, referencia, anual);
                var fechar = (Button) vista.lookup("#go-fecho");
                fechar.setDisable(anual ? referencia.getYear() > hoje.getYear() : referencia.isAfter(hoje));
                fechar.setOnAction(e -> {
                    atualizarContexto();
                    periodo = anual ? referencia.withMonth(referencia.getYear() == hoje.getYear()
                            ? hoje.getMonthValue() : 12) : referencia;
                    navegar.accept("fecho");
                });
                if (movimentos.usaPersistencia()) {
                    var plano = dados.ativos().stream().filter(p -> p.getAno() == referencia.getYear()).findFirst();
                    ligarExportacaoExecucao(vista, plano.orElse(null), anual ? null : referencia);
                }
            };
            tipo.setOnAction(e -> atualizar.run());
            ano.setOnAction(e -> atualizar.run());
            mes.setOnAction(e -> atualizar.run());
            atualizar.run();
        });
    }

    private void ligarExportacaoExecucao(BorderPane vista, OrcamentoAnual plano, YearMonth mes) {
        var abrir = (Button) vista.lookup("#show-export");
        var painel = (VBox) vista.lookup("#analysis-export");
        painel.setManaged(false);
        painel.setVisible(false);
        abrir.setText("Exportar execução");
        abrir.getStyleClass().setAll("button", "action-button");
        abrir.setVisible(plano != null);
        abrir.setManaged(plano != null);
        if (plano == null) return;
        var periodoExportado = new Label(mes == null ? "Ano " + plano.getAno() : mes.toString());
        periodoExportado.setId("execution-year");
        var estado = ControlosView.mensagem("");
        estado.setId("execution-status");
        var formato = new ComboBox<String>();
        formato.setId("execution-format");
        formato.setAccessibleText("Formato de exportação");
        formato.getItems().addAll("CSV", "Excel");
        formato.setValue("CSV");
        formato.getStyleClass().add("soft-field");
        var exportar = new Button("Guardar ficheiro");
        exportar.setId("execution-export");
        exportar.getStyleClass().add("action-button");
        ControlosView.acao(exportar, () -> {
            exportarExecucao(vista, exportar, estado, plano, mes, formato.getValue());
        });
        var opcoes = new FlowPane(12, 8, periodoExportado, new Label("Formato"), formato, exportar);
        opcoes.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        painel.getChildren().setAll(opcoes, estado);
        ControlosView.acao(abrir, () -> {
            boolean mostrar = !painel.isVisible();
            painel.setManaged(mostrar);
            painel.setVisible(mostrar);
            abrir.setText(mostrar ? "Cancelar" : "Exportar execução");
            abrir.getStyleClass().setAll("button", mostrar ? "text-link" : "action-button");
        });
    }

    private void exportarExecucao(BorderPane vista, Button botao, Label estado,
                                  OrcamentoAnual plano, YearMonth mes, String formato) {
        var servico = movimentos.servicos().exportarExecucao;
        ControlosView.executar(vista, botao, estado, () -> mes == null
                ? servico.exportar(plano.getId(), false) : servico.exportarMes(plano.getId(), mes), resultado -> {
            if (resultado.getLinhas() == 0) {
                estado.setText("Sem rubricas para exportar em " + resultado.getAno() + ".");
                return;
            }
            var seletor = new FileChooser();
            String referencia = mes == null ? String.valueOf(resultado.getAno()) : mes.toString();
            seletor.setTitle("Exportar execução de " + referencia);
            String extensao = "Excel".equals(formato) ? ".xlsx" : ".csv";
            seletor.setInitialFileName("execucao_" + referencia + extensao);
            seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter(formato, "*" + extensao));
            var destino = seletor.showSaveDialog(vista.getScene().getWindow());
            if (destino != null) {
                String nome = destino.getName().toLowerCase(Locale.ROOT);
                if (!nome.endsWith(extensao)) {
                    estado.setText("Escolhe um nome terminado em " + extensao);
                    return;
                }
                ControlosView.executar(vista, botao, estado,
                        () -> servico.guardar(resultado, destino.toPath()),
                        ficheiro -> estado.setText("Exportação guardada em " + ficheiro.getFileName() + "."));
            }
        });
    }

    private record DadosPlano(OrcamentoAnual plano, List<LinhaOrcamento> linhas, boolean podeImportar) {}
    private record DadosResumo(DadosPlano dados, List<OrcamentoAnual> planos, YearMonth periodo) {}

    private DadosPlano lerPlano(boolean gerir) {
        var plano = gerir ? planoParaGestao() : planoSelecionado();
        boolean podeImportar = gerir && movimentos.usaPersistencia() && plano != null
                && plano.isEditavel() && !plano.isConfirmado()
                && planosPessoais().stream().anyMatch(p -> p.getAno() == plano.getAno() - 1);
        return new DadosPlano(plano, plano == null || !plano.isAtivo() ? List.of() : consultarLinhas(plano), podeImportar);
    }

    void ligarResumo(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        texto(vista, "page-subtitle", movimentos.usaPersistencia() ? "Previsão anual por rubrica" : "Orçamentos desta execução · valores anuais por rubrica");
        ComboBox<Integer> ano = escolha(vista, "budget-year");
        ano.setPromptText("Sem orçamento");
        Runnable atualizar = () -> {
            var pedido = ano.getValue() == null ? periodo : periodo.withYear(ano.getValue());
            ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> {
                var planos = planosPessoais().stream().sorted(java.util.Comparator.comparingInt(OrcamentoAnual::getAno).reversed()).toList();
                var plano = planos.stream().filter(p -> p.getAno() == pedido.getYear()).findFirst()
                        .orElse(planos.isEmpty() ? null : planos.get(0));
                var referencia = plano == null ? pedido : pedido.withYear(plano.getAno());
                var dados = new DadosPlano(plano, plano == null ? List.of() : consultarLinhas(plano), false);
                return new DadosResumo(dados, planos, referencia);
            }, resultado -> {
                periodo = resultado.periodo();
                var aoMudarAno = ano.getOnAction();
                ano.setOnAction(null);
                ano.getItems().setAll(resultado.planos().stream().map(OrcamentoAnual::getAno).toList());
                ano.setDisable(ano.getItems().isEmpty());
                ano.setValue(ano.getItems().isEmpty() ? null : periodo.getYear());
                ano.setOnAction(aoMudarAno);
                if (movimentos.gestorAtual()) prepararCriacao(vista, resultado.planos(), navegar);
                var plano = resultado.dados().plano();
                var doAno = resultado.dados().linhas();
                var resumo = orcamentos.calcularResumo(doAno);
                texto(vista, "budget-income-value", plano == null ? "—" : moeda(resumo.totalRendimentos()));
                texto(vista, "budget-expected-value", plano == null ? "—" : moeda(resumo.totalGastos()));
                var painel = (VBox) vista.lookup("#budget-execution");
                painel.getChildren().remove(1, painel.getChildren().size());
                if (doAno.isEmpty()) painel.getChildren().add(ControlosView.mensagem("Sem rubricas previstas para este ano."));
                for (String tipo : List.of(TipoRubrica.RENDIMENTO, TipoRubrica.GASTO)) {
                    var grupo = doAno.stream().filter(l -> tipo.equals(l.getRubrica().getTipoRubrica().getDesignacao())).toList();
                    if (grupo.isEmpty()) continue;
                    boolean gasto = tipo.equals(TipoRubrica.GASTO);
                    var cabecalho = new Label(gasto ? "↘  Gastos" : "↗  Rendimentos");
                    cabecalho.getStyleClass().addAll("budget-section", gasto ? "outgoing" : "incoming");
                    cabecalho.setMaxWidth(Double.MAX_VALUE);
                    VBox.setMargin(cabecalho, new javafx.geometry.Insets(gasto ? 20 : 8, 0, 8, 0));
                    painel.getChildren().add(cabecalho);
                    for (var linha : grupo) {
                        var item = ControlosView.linhaValores(linha.getRubrica().getNome(), moeda(linha.getValorPrevisto()));
                        item.getStyleClass().add("budget-row");
                        painel.getChildren().add(item);
                    }
                }
                FiltroExecucaoView.alternarFundos(painel);
                texto(vista, "budget-annual-title", "Previsão anual · " + periodo.getYear());
                texto(vista, "budget-annual-balance", plano == null ? "—" : moeda(resumo.saldoPrevisto()));
                var estilosSaldo = vista.lookup("#budget-annual-balance").getStyleClass();
                estilosSaldo.removeAll("positive", "negative");
                if (plano != null && resumo.saldoPrevisto().signum() != 0) {
                    estilosSaldo.add(resumo.saldoPrevisto().signum() > 0 ? "positive" : "negative");
                }
                texto(vista, "budget-annual-status", plano == null ? "Ainda não existe orçamento para este ano."
                        : estadoPlano(plano) + (resumo.isDeficitario() ? " · previsão deficitária" : ""));
            });
        };
        ano.setOnAction(e -> atualizar.run());
        atualizar.run();
    }

    private void prepararCriacao(BorderPane vista, List<OrcamentoAnual> planos, Consumer<String> navegar) {
        var abrir = botao(vista, "budget-new");
        var painel = (VBox) vista.lookup("#budget-creation");
        var gerar = botao(vista, "budget-generate");
        var estado = (Label) vista.lookup("#budget-new-status");
        ComboBox<Integer> destino = escolha(vista, "budget-new-year");
        int atual = YearMonth.now().getYear();
        destino.setOnAction(null);
        destino.getItems().setAll(IntStream.rangeClosed(Math.max(atual - 5, OrcamentoAnual.ANO_MINIMO),
                Math.min(atual + 5, OrcamentoAnual.ANO_MAXIMO)).boxed()
                .filter(ano -> planos.stream().noneMatch(p -> p.getAno() == ano)).toList());
        abrir.setVisible(!destino.getItems().isEmpty());
        abrir.setManaged(abrir.isVisible());
        painel.setManaged(false);
        painel.setVisible(false);
        if (!abrir.isVisible()) return;
        abrir.setText("Novo orçamento");
        abrir.getStyleClass().setAll("button", "action-button");
        ControlosView.acao(abrir, () -> {
            boolean mostrar = !painel.isVisible();
            painel.setVisible(mostrar);
            painel.setManaged(mostrar);
            abrir.setText(mostrar ? "Cancelar" : "Novo orçamento");
            abrir.getStyleClass().setAll("button", mostrar ? "text-link" : "action-button");
        });
        int seguinte = periodo.getYear() + 1;
        destino.setValue(destino.getItems().contains(seguinte) && !planos.isEmpty() ? seguinte :
                destino.getItems().stream().filter(a -> a >= atual).findFirst().orElse(destino.getItems().get(0)));
        Runnable atualizar = () -> {
            if (destino.getValue() == null) return;
            var base = planos.stream().filter(p -> p.getAno() == destino.getValue() - 1).findFirst().orElse(null);
            boolean copiar = base != null && movimentos.usaPersistencia();
            gerar.setVisible(copiar);
            gerar.setManaged(copiar);
            estado.setText(copiar ? "Revê as rubricas e os valores anuais antes de guardar o rascunho."
                    : "Sem orçamento disponível para copiar do ano anterior. Podes começar manualmente.");
            if (copiar) {
                gerar.setText("Gerar a partir de " + base.getAno());
                ControlosView.acao(gerar, () -> reverProposta(vista, gerar, estado, base, navegar));
            }
        };
        destino.setOnAction(e -> atualizar.run());
        atualizar.run();
        ControlosView.acao(botao(vista, "budget-manual"), () -> {
            selecionarAno(destino.getValue());
            navegar.accept("orcamento-detalhe");
        });
    }

    void ligarDetalhe(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        texto(vista, "page-subtitle", "Previsão anual · " + periodo.getYear() + " · "
                + (movimentos.usaPersistencia() ? movimentos.membro().getAgregado().getNome() : "dados desta execução"));
        var resumo = (VBox) vista.lookup("#budget-detail-summary");
        var editor = (VBox) vista.lookup("#budget-detail-lines");
        var projecao = (GridPane) vista.lookup("#annual-month-projection");
        var estado = ControlosView.mensagem("");
        boolean gerir = movimentos.gestorAtual();
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> lerPlano(gerir),
                dados -> mostrarDetalhe(vista, navegar, resumo, editor, projecao, estado, gerir, dados));
    }

    private void mostrarDetalhe(BorderPane vista, Consumer<String> navegar, VBox resumo, VBox editor,
                                GridPane projecao, Label estado, boolean gerir, DadosPlano dados) {
        var plano = dados.plano();
        var exportar = botao(vista, "go-orcamento-exportar");
        exportar.setDisable(true);
        if (!gerir) estado.setText("Só o gestor do agregado pode alterar o orçamento.");
        if (plano != null && !plano.isAtivo()) {
            resumo.getChildren().setAll(titulo("Orçamento anual · " + plano.getAno()),
                    ControlosView.mensagem("Este orçamento está desativado."));
            editor.getChildren().setAll(titulo("Rubricas"), estado);
            mostrarAviso(editor);
            if (gerir && !plano.isConfirmado()) {
                editor.getChildren().add(acaoRascunho(vista, plano, estado, navegar));
            }
            atualizarProjecao(vista, projecao, null);
            return;
        }
        if (plano == null) {
            var criar = botao("Criar orçamento para " + periodo.getYear(), "action-button", () -> guardar(estado, () -> {
                if (movimentos.usaPersistencia()) {
                    Long agregadoId = movimentos.membro().getAgregado().getId();
                    int ano = periodo.getYear();
                    ControlosView.executarConta(vista, null, estado,
                            () -> orcamentosPersistidos().criarOrcamento(agregadoId, ano),
                            novo -> navegar.accept("orcamento-detalhe"));
                    return;
                } else {
                    OrcamentoAnual novo = orcamentos.criarOrcamento(movimentos.membro().getAgregado(),
                            periodo.getYear(), planosPessoais());
                    planos.add(novo);
                }
                navegar.accept("orcamento-detalhe");
            }));
            resumo.getChildren().setAll(titulo("Orçamento anual"), ControlosView.mensagem("Sem orçamento para este ano."));
            editor.getChildren().setAll(titulo("Rubricas"), estado);
            if (gerir) editor.getChildren().add(criar);
            atualizarProjecao(vista, projecao, null);
            return;
        }

        var doAno = dados.linhas();
        exportar.setDisable(doAno.isEmpty());
        preencherResumo(resumo, doAno, "Resumo anual · " + plano.getAno(), estadoPlano(plano));
        editor.getChildren().setAll(titulo("Rubricas e valores anuais"), estado);
        mostrarAviso(editor);
        if (gerir && !plano.isConfirmado() && plano.isEditavel()) {
            if (dados.podeImportar()) {
                var copiar = ControlosView.confirmar(vista, estado, "Importar de " + (plano.getAno() - 1),
                        "Adicionar as rubricas em falta do ano anterior? Os valores existentes serão mantidos.",
                        () -> movimentos.servicos().propostas.guardarPropostaPeloAnoAnterior(plano.getId()),
                        () -> navegar.accept("orcamento-detalhe"));
                copiar.setId("budget-import");
                editor.getChildren().add(new FlowPane(copiar));
            }
            montarEditor(vista, resumo, editor, plano, doAno, projecao, estado, navegar);
            return;
        }
        ComboBox<LinhaOrcamento> selecionada = new ComboBox<>();
        selecionada.setId("budget-selected-line");
        selecionada.setPromptText("Selecionar linha");
        selecionada.getStyleClass().add("soft-field");
        selecionada.setMaxWidth(Double.MAX_VALUE);
        selecionada.setCellFactory(ignored -> celulaLinha());
        selecionada.setButtonCell(celulaLinha());
        selecionada.getItems().setAll(doAno);
        if (gerir) estado.setText(plano.isFechado() ? "Ano fechado. Os valores estão disponíveis para consulta."
                : "Orçamento confirmado. A edição de valores está disponível apenas em rascunho.");
        var tabela = new TabelaAnual(doAno, false, selecionada::setValue, (ignorado, aviso) -> {});
        if (!doAno.isEmpty()) ((VBox) vista.lookup("#budget-table-slot")).getChildren().setAll(tabela);
        selecionada.valueProperty().addListener((o, antes, linha) -> {
            linhaAtiva = linha == null ? null : linha.getId();
            tabela.selecionar(linha);
        });
        selecionada.setValue(restaurar(plano, doAno));
        selecionada.setOnAction(e -> atualizarProjecao(vista, projecao, selecionada.getValue()));
        atualizarProjecao(vista, projecao, selecionada.getValue());
        editor.getChildren().add(selecionada);
    }

    private OrcamentoAnual planoParaGestao() {
        var agregado = movimentos.membro().getAgregado();
        if (movimentos.usaPersistencia()) {
            return orcamentosPersistidos().consultarParaGestao(agregado.getId(), periodo.getYear()).orElse(null);
        }
        return planos.stream().filter(p -> p.getAgregado() == agregado && p.getAno() == periodo.getYear())
                .findFirst().orElse(null);
    }

    private Button acaoRascunho(BorderPane vista, OrcamentoAnual plano, Label estado, Consumer<String> navegar) {
        boolean desativar = plano.isAtivo();
        String texto = desativar ? "Desativar rascunho" : "Reativar rascunho";
        String pergunta = desativar ? "Desativar o orçamento de " + plano.getAno()
                + "? As linhas ficam guardadas e podes reativar o rascunho neste ecrã."
                : "Reativar o orçamento de " + plano.getAno() + " com as linhas guardadas?";
        var botao = ControlosView.confirmar(vista, estado, texto, pergunta, () -> {
            if (movimentos.usaPersistencia()) {
                if (desativar) orcamentosPersistidos().eliminarOrcamentoGuardado(plano.getId());
                else orcamentosPersistidos().reativarOrcamentoGuardado(plano.getId());
                avisoOrcamento = AvisosFinanceiros.orcamento(plano, desativar ? Evento.ELIMINACAO : Evento.EDICAO);
            } else {
                if (desativar) orcamentos.eliminarOrcamento(plano);
                else orcamentos.reativarRascunho(plano);
            }
        }, () -> navegar.accept("orcamento-detalhe"));
        botao.setId(desativar ? "budget-deactivate" : "budget-reactivate");
        return botao;
    }

    private void mostrarAviso(VBox editor) {
        if (avisoOrcamento == null) return;
        var aviso = ControlosView.mensagem(avisoOrcamento);
        aviso.setId("budget-mail-status");
        editor.getChildren().add(aviso);
        avisoOrcamento = null;
    }

    private void gravarPlano(BorderPane vista, Label estado, OrcamentoAnual plano, Evento evento,
                             Runnable gravar, Runnable atualizar) {
        ControlosView.executarConta(vista, null, estado, () -> {
            gravar.run();
            return AvisosFinanceiros.orcamento(plano, evento);
        }, aviso -> {
            avisoOrcamento = aviso;
            atualizar.run();
        }, erro -> {
            if (erro instanceof OrcamentoService.LinhaInvalida rejeitada
                    && vista.lookup("#budget-table") instanceof TabelaAnual tabela) {
                tabela.assinalar(rejeitada);
            }
        });
    }

    private LinhaOrcamento linhaDaRubrica(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        if (rubrica == null) return null;
        for (var linha : linhas) {
            if (linha.getRubrica() == rubrica || rubrica.getId() != null
                    && rubrica.getId().equals(linha.getRubrica().getId())) {
                return linha;
            }
        }
        return null;
    }

    private void montarEditor(BorderPane vista, VBox resumo, VBox editor, OrcamentoAnual plano, List<LinhaOrcamento> doAno,
                              GridPane projecao, Label estado, Consumer<String> navegar) {
        var tipo = new ComboBox<String>();
        tipo.setId("budget-line-type");
        tipo.setPromptText("Selecionar tipo");
        tipo.getItems().addAll(TipoRubrica.GASTO, TipoRubrica.RENDIMENTO);
        tipo.getStyleClass().add("soft-field");
        tipo.setMaxWidth(Double.MAX_VALUE);
        var valores = new TextField();
        valores.setId("budget-line-value");
        valores.setPromptText("Valor anual (€)");
        valores.getStyleClass().add("soft-field");
        var rubricas = new ComboBox<Rubrica>();
        rubricas.setId("budget-line-rubric");
        rubricas.getStyleClass().add("soft-field");
        rubricas.setMaxWidth(Double.MAX_VALUE);
        MovimentosController.prepararRubricas(rubricas, "Selecionar rubrica");
        Runnable atualizar = () -> {
            if (vista.lookup("#budget-table") instanceof TabelaAnual tabela) tabela.gravada();
            navegar.accept("orcamento-detalhe");
        };
        var adicionar = botao("Adicionar rubrica", "outline-button", () -> guardar(estado, () -> {
            Rubrica rubrica = rubricas.getValue();
            if (rubrica == null) {
                throw new IllegalArgumentException("Seleciona uma rubrica.");
            }
            if (movimentos.usaPersistencia()) {
                var valor = valorAnual(valores);
                gravarPlano(vista, estado, plano, Evento.EDICAO,
                        () -> orcamentosPersistidos().adicionarLinha(plano.getId(), rubrica.getId(), valor), atualizar);
                return;
            } else {
                linhas.add(orcamentos.adicionarLinha(plano, doAno, rubrica, valorAnual(valores)));
            }
            atualizar.run();
        }));
        var inicial = restaurar(plano, doAno);
        Consumer<LinhaOrcamento> selecionar = linha -> {
            tipo.setValue(linha.getRubrica().getTipoRubrica().getDesignacao());
            rubricas.setValue(linha.getRubrica());
        };
        var tabela = new TabelaAnual(doAno, true, selecionar, (alteradas, aviso) -> {
            if (movimentos.usaPersistencia()) {
                var lote = new java.util.LinkedHashMap<Long, BigDecimal>();
                alteradas.forEach((linha, valor) -> lote.put(linha.getId(), valor));
                gravarPlano(vista, aviso, plano, Evento.EDICAO,
                        () -> orcamentosPersistidos().alterarValores(plano.getId(), lote), atualizar);
            } else {
                guardar(aviso, () -> {
                    if (alteradas.size() != 1) throw new IllegalStateException("Nesta sessão local guarda uma linha de cada vez.");
                    var entrada = alteradas.entrySet().iterator().next();
                    orcamentos.alterarValor(plano, doAno, entrada.getKey(), entrada.getValue());
                    atualizar.run();
                });
            }
        });
        if (!doAno.isEmpty()) ((VBox) vista.lookup("#budget-table-slot")).getChildren().setAll(tabela);
        var retirar = botao("Retirar rubrica", "outline-button", () -> guardar(estado, () -> {
            var linha = linhaDaRubrica(doAno, rubricas.getValue());
            if (linha == null) {
                throw new IllegalArgumentException("Seleciona uma linha de orçamento.");
            }
            if (movimentos.usaPersistencia()) {
                gravarPlano(vista, estado, plano, Evento.EDICAO,
                        () -> orcamentosPersistidos().removerLinha(plano.getId(), linha.getId()), atualizar);
                return;
            } else {
                orcamentos.removerLinha(plano, doAno, linha);
                linhas.removeIf(existente -> existente == linha);
            }
            atualizar.run();
        }));
        var confirmar = botao("Confirmar orçamento", "action-button", () -> guardar(estado, () -> {
            if (confirmar(vista, "Confirmar os valores anuais deste orçamento?")) {
                if (movimentos.usaPersistencia()) {
                    gravarPlano(vista, estado, plano, Evento.DEFINICAO,
                            () -> orcamentosPersistidos().confirmarOrcamento(plano.getId()), atualizar);
                    return;
                } else {
                    orcamentos.confirmarOrcamento(plano, doAno);
                }
                atualizar.run();
            }
        }));
        confirmar.setId("budget-confirm");
        confirmar.setDisable(doAno.isEmpty());
        adicionar.setDisable(true);
        var rotulo = new Label("Valor anual (€)");
        rotulo.visibleProperty().bind(valores.visibleProperty());
        rotulo.managedProperty().bind(rotulo.visibleProperty());
        valores.managedProperty().bind(valores.visibleProperty());
        retirar.setDisable(true);
        rubricas.setDisable(true);
        atualizarProjecao(vista, projecao, null);
        rubricas.valueProperty().addListener((obs, anterior, rubrica) -> {
            var linha = linhaDaRubrica(doAno, rubrica);
            adicionar.setDisable(rubrica == null || linha != null);
            valores.setVisible(linha == null);
            tabela.selecionar(linha);
            if (linha != null) linhaAtiva = linha.getId();
            retirar.setDisable(linha == null);
            valores.setText(linha == null ? "" : linha.getValorPrevisto().toPlainString().replace('.', ','));
            atualizarProjecao(vista, projecao, linha);
        });

        // Mantém acessíveis as linhas guardadas mesmo se a rubrica foi entretanto desativada.
        var catalogo = new ArrayList<Rubrica>();
        Runnable filtrar = () -> {
            rubricas.setValue(null);
            valores.clear();
            rubricas.getItems().setAll(catalogo.stream()
                    .filter(r -> r.getTipoRubrica().getDesignacao().equals(tipo.getValue())).toList());
            rubricas.setDisable(rubricas.getItems().isEmpty());
        };
        tipo.valueProperty().addListener((obs, anterior, atual) -> filtrar.run());
        var carregar = botao("Carregar catálogo", "outline-button", () -> { });
        ControlosView.acao(carregar, () -> ControlosView.executar(vista, carregar, estado,
                () -> movimentos.catalogo().listar(false), lista -> {
                    var escolhida = linhaDaRubrica(doAno, rubricas.getValue());
                    boolean devolverFoco = linhaAtiva != null;
                    catalogo.clear();
                    for (var linha : doAno) catalogo.add(linha.getRubrica());
                    for (var rubrica : lista) {
                        if (linhaDaRubrica(doAno, rubrica) == null) catalogo.add(rubrica);
                    }
                    filtrar.run();
                    if (inicial != null) {
                        selecionar.accept(escolhida == null ? inicial : escolhida);
                        if (devolverFoco) javafx.application.Platform.runLater(tabela::focar);
                    }
                    if (lista.isEmpty()) estado.setText("O catálogo não tem rubricas ativas.");
                }));
        for (var botao : List.of(adicionar, retirar)) {
            botao.visibleProperty().bind(botao.disableProperty().not());
            botao.managedProperty().bind(botao.visibleProperty());
        }
        carregar.setText("Atualizar catálogo");
        carregar.getStyleClass().setAll("button", "text-link");
        var desativar = acaoRascunho(vista, plano, estado, navegar);
        desativar.getStyleClass().setAll("button", "text-link", "danger-title");
        var edicao = new FlowPane(8, 8, adicionar, retirar, carregar);
        resumo.getChildren().addAll(ControlosView.mensagem("Revê os valores guardados antes de confirmar. A confirmação termina a edição."), confirmar);
        if (!doAno.isEmpty()) {
            confirmar.disableProperty().bind(tabela.pendenteProperty());
            vista.lookup("#go-orcamento-exportar").disableProperty().bind(tabela.pendenteProperty());
        } else resumo.getChildren().add(ControlosView.mensagem("Adiciona uma rubrica para poderes confirmar o orçamento."));
        var gestao = new FlowPane(desativar);
        gestao.disableProperty().bind(tabela.pendenteProperty());
        if (vista.lookup("#budget-import") instanceof Button importar) {
            importar.getParent().disableProperty().bind(tabela.pendenteProperty());
        }
        edicao.disableProperty().bind(tabela.pendenteProperty());

        editor.getChildren().addAll(ControlosView.mensagem("Adiciona ou retira rubricas aqui. Edita os valores na tabela abaixo."),
                tipo, rubricas, rotulo, valores, edicao, gestao);
        ValidacaoCampos.configurarCampoNumerico(vista, "budget-line-value", true, 12, null, BigDecimal.ZERO, true);
        carregar.fire();
    }

    void preencherResumo(VBox painel, List<LinhaOrcamento> linhas, String cabecalho, String descricao) {
        var totais = orcamentos.calcularResumo(linhas);
        painel.getChildren().setAll(titulo(cabecalho),
                ControlosView.linhaValores("Rendimentos previstos", moeda(totais.totalRendimentos())),
                ControlosView.linhaValores("Gastos previstos", moeda(totais.totalGastos())),
                ControlosView.linhaValores("Saldo previsto", moeda(totais.saldoPrevisto())),
                ControlosView.mensagem(descricao + (totais.isDeficitario() ? " · previsão deficitária" : "")));
    }

    private void atualizarProjecao(BorderPane vista, GridPane projecao, LinhaOrcamento selecionada) {
        texto(vista, "budget-projection-info", selecionada == null
                ? "Seleciona uma rubrica com valor anual para ver os 12 meses."
                : "Valor anual de " + moeda(selecionada.getValorPrevisto()) + " distribuído pelos 12 meses.");
        projecao.setVisible(selecionada != null);
        projecao.setManaged(selecionada != null);
        texto(vista, "budget-projection-title", selecionada == null ? "Previsão mensal"
                : "Previsão mensal · " + selecionada.getRubrica().getNome());
        for (int indice = 0; indice < projecao.getChildren().size(); indice++) {
            HBox mes = (HBox) projecao.getChildren().get(indice);
            ((Label) mes.getChildren().get(2)).setText(selecionada == null ? "—"
                    : moeda(selecionada.getValorDoMes(indice + 1)));
        }
    }

    private record DadosFecho(List<YearMonth> faltam, OrcamentoAnual plano, boolean propor, Indicadores mes) {}

    void ligarFechos(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        texto(vista, "page-subtitle", movimentos.usaPersistencia()
                ? "O período selecionado aplica-se às três ações."
                : "Fechos desta execução · o período selecionado aplica-se às três ações");
        var fecharMes = (VBox) vista.lookup("#close-month-card");
        var reabrirMes = (VBox) vista.lookup("#reopen-month-card");
        var fecharAno = (VBox) vista.lookup("#close-year-card");
        var estado = (Label) vista.lookup("#close-status");
        var excessos = new VBox(6);
        excessos.setId("close-excesses");
        ((VBox) estado.getParent()).getChildren().add(excessos);
        estado.setText("O fecho impede alterações aos movimentos do mês. Podes reabrir um mês enquanto o ano estiver aberto.");
        var membro = movimentos.membro();
        var agregado = membro.getAgregado();

        boolean gerir = movimentos.gestorAtual();
        if (!gerir) estado.setText("Só o gestor pode fechar ou reabrir períodos.");
        var meses = new ComboBox<YearMonth>();
        meses.setId("close-period");
        var atual = YearMonth.now();
        int anoInicial = Math.max(OrcamentoAnual.ANO_MINIMO, atual.getYear() - 5);
        for (YearMonth selecao = atual; !selecao.isBefore(YearMonth.of(anoInicial, 1));
             selecao = selecao.minusMonths(1)) {
            meses.getItems().add(selecao);
        }
        if (periodo.getYear() < anoInicial) {
            for (int i = 12; i >= 1; i--) meses.getItems().add(periodo.withMonth(i));
        }
        meses.setValue(periodo.isAfter(atual) ? atual : periodo);
        periodo = meses.getValue();
        meses.getStyleClass().add("soft-field");
        meses.setAccessibleText("Ano e mês do fecho");
        var mensal = ControlosView.mensagem("");
        var anual = ControlosView.mensagem("");
        anual.setId("close-year-status");
        var proximo = new Button();
        proximo.setId("close-next-month");
        proximo.getStyleClass().add("outline-button");
        proximo.managedProperty().bind(proximo.visibleProperty());
        var fechar = new Button("Fechar mês");
        fechar.setId("close-month");
        fechar.getStyleClass().add("action-button");
        var reabrir = new Button("Reabrir mês");
        reabrir.setId("reopen-month");
        reabrir.getStyleClass().add("outline-button");
        var anualBotao = new Button("Fechar ano");
        anualBotao.setId("close-year");
        anualBotao.getStyleClass().add("action-button");
        var proposta = new Button();
        proposta.setId("close-year-proposal");
        proposta.getStyleClass().add("outline-button");
        proposta.managedProperty().bind(proposta.visibleProperty());
        Button rever = botao(vista, "go-orcamento-detalhe");
        fecharMes.getChildren().setAll(titulo("Fecho mensal"), meses, mensal, fechar);
        reabrirMes.getChildren().setAll(titulo("Reabrir período"), ControlosView.mensagem("Usa o mês selecionado."), reabrir);
        fecharAno.getChildren().setAll(titulo("Fecho anual"), anual, proximo, rever, anualBotao, proposta);
        Runnable atualizar = () -> {
            excessos.getChildren().clear();
            periodo = meses.getValue();
            ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> {
                var faltam = fecho.mesesPorFecharNoAno(agregado, periodo.getYear(), movimentos.fechosPessoais());
                var plano = planoSelecionado();
                int seguinte = periodo.getYear() + 1;
                boolean propor = gerir && plano != null && plano.isFechado() && movimentos.usaPersistencia()
                        && seguinte <= OrcamentoAnual.ANO_MAXIMO
                        && orcamentosPersistidos().consultarParaGestao(agregado.getId(), seguinte).isEmpty();
                return new DadosFecho(faltam, plano, propor, movimentos.indicadores(periodo, consultarLinhas(plano)));
            }, dados -> {
                var faltam = dados.faltam();
                var plano = dados.plano();
                int seguinte = periodo.getYear() + 1;
                boolean bloqueado = !faltam.contains(periodo);
                boolean anoFechado = plano != null && plano.isFechado();
                proposta.setVisible(dados.propor());
                if (proposta.isVisible()) {
                    proposta.setText("Planear " + seguinte + " a partir de " + periodo.getYear());
                    proposta.setOnAction(e -> reverProposta(vista, proposta, estado, plano, navegar));
                }
                var mes = dados.mes();
                mensal.setText((bloqueado ? "Fechado" : "Aberto") + " · rendimentos " + moeda(mes.ganhos())
                        + " · gastos " + moeda(mes.gastos()) + " · saldo " + moeda(mes.saldo()));
                String situacao = plano == null ? "Sem orçamento anual" : estadoPlano(plano);
                anual.setText(periodo.getYear() + " · " + situacao + " · " + (12 - faltam.size()) + "/12 meses fechados");
                if (!dados.propor()) {
                    String motivo = !gerir ? "Só o gestor pode copiar o plano anual."
                            : !movimentos.usaPersistencia() ? "A cópia requer um orçamento guardado."
                            : seguinte > OrcamentoAnual.ANO_MAXIMO ? "Último ano disponível."
                            : !anoFechado ? "Fecha o ano para rever a cópia do plano para " + seguinte + "."
                            : "Já existe um plano para " + seguinte + ".";
                    anual.setText(anual.getText() + "\n" + motivo);
                }
                proximo.setVisible(false);
                if (gerir && !anoFechado && !faltam.isEmpty()) {
                    var primeiro = faltam.get(0);
                    if (!primeiro.isAfter(atual) && !primeiro.equals(periodo)) {
                        proximo.setText("Ir para " + primeiro.getMonth().getDisplayName(TextStyle.FULL, PORTUGAL));
                        proximo.setOnAction(e -> meses.setValue(primeiro));
                        proximo.setVisible(true);
                    }
                }
                fechar.setDisable(!gerir || bloqueado || anoFechado);
                reabrir.setDisable(!gerir || !bloqueado || anoFechado);
                anualBotao.setDisable(!gerir || plano == null || !plano.isConfirmado() || anoFechado || !faltam.isEmpty());
            });
        };
        ControlosView.acao(fechar, () -> guardar(estado, () -> {
            if (confirmar(vista, "Fechar o mês " + periodo + "?")) {
                if (movimentos.usaPersistencia()) {
                    ControlosView.executarConta(vista, fechar, estado,
                            () -> fechoPersistido().fecharMes(agregado.getId(), periodo, LocalDateTime.now()), resultado -> {
                        atualizar.run();
                        var pendentes = resultado.excessosPorJustificar();
                        estado.setText("Mês fechado · " + periodo
                                + " · Movimentos associados " + resultado.movimentosAssociados().size()
                                + " · Excessos por justificar " + pendentes.size()
                                + (pendentes.isEmpty() ? "." : ". Abre um movimento para o justificar, se quiseres."));
                        if (!pendentes.isEmpty()) movimentos.mostrarExcessos(excessos, pendentes, navegar);
                    });
                    return;
                }
                var configuracao = alertas.configuracaoDoMembro(membro, List.of());
                var resultado = fecho.fecharMes(agregado, periodo, LocalDateTime.now(), movimentos.fechosPessoais(),
                        planosPessoais(), movimentos.movimentosPessoais(), linhasPessoais(), configuracao, List.of());
                if (resultado.novo()) {
                    movimentos.acrescentarFecho(resultado.fecho());
                }
                estado.setText("Mês fechado · " + resultado.movimentosAssociados().size()
                        + " movimentos associados · " + resultado.excessosPorJustificar().size() + " excessos por justificar.");
                atualizar.run();
            }
        }));
        ControlosView.acao(reabrir, () -> guardar(estado, () -> {
            if (confirmar(vista, "Reabrir o mês " + periodo + "?")) {
                if (movimentos.usaPersistencia()) {
                    ControlosView.executarConta(vista, reabrir, estado,
                            () -> fechoPersistido().reabrirMes(agregado.getId(), periodo, LocalDateTime.now()), resultado -> {
                        estado.setText("Mês reaberto. Podes voltar a alterar os movimentos.");
                        atualizar.run();
                    });
                    return;
                }
                fecho.reabrirMes(agregado, periodo, LocalDateTime.now(), movimentos.fechosPessoais(), planosPessoais());
                estado.setText("Mês reaberto. Podes voltar a alterar os movimentos deste período.");
                atualizar.run();
            }
        }));
        ControlosView.acao(anualBotao, () -> guardar(estado, () -> {
            if (confirmar(vista, "Fechar o ano " + periodo.getYear() + "? Depois do fecho anual já não podes reabrir os meses.")) {
                if (movimentos.usaPersistencia()) {
                    ControlosView.executarConta(vista, anualBotao, estado,
                            () -> fechoPersistido().fecharAno(agregado.getId(), periodo.getYear(), LocalDateTime.now()), resultado -> {
                        String mensagem = "Ano fechado · saldo " + moeda(resultado.visaoAnual().saldo());
                        if (resultado.temProposta()) {
                            mensagem += resultado.linhasPropostas().isEmpty()
                                    ? " · Sem rubricas ativas para copiar."
                                    : " · Revê a proposta antes de criar o rascunho de " + resultado.propostaSeguinte().getAno() + ".";
                        }
                        estado.setText(mensagem);
                        atualizar.run();
                    });
                    return;
                }
                var plano = planoSelecionado();
                var resultado = fecho.fecharAno(plano, LocalDateTime.now(), consultarLinhas(plano), linhasPessoais(),
                        planosPessoais(), movimentos.fechosPessoais(), movimentos.movimentosPessoais());
                estado.setText("Ano fechado · saldo " + moeda(resultado.visaoAnual().saldo())
                        + (resultado.temProposta() ? " · A proposta para o próximo ano não foi aplicada." : ""));
                atualizar.run();
            }
        }));
        meses.setOnAction(e -> {
            if (gerir) estado.setText("Consulta o estado do período selecionado.");
            atualizar.run();
        });
        atualizar.run();
    }

    private void reverProposta(BorderPane vista, Button botao, Label estado, OrcamentoAnual base,
                               Consumer<String> navegar) {
        var agregado = base.getAgregado();
        int ano = base.getAno() + 1;
        var propostas = movimentos.servicos().propostas;
        ControlosView.executarConta(vista, botao, estado, () -> {
            var destino = orcamentos.criarOrcamento(agregado, ano, planosPessoais());
            return propostas.gerarPeloAnoAnterior(destino, List.of(), consultarLinhas(base));
        }, revistas -> {
            var linhas = new VBox(4);
            for (var linha : revistas) {
                var valor = linha.getValorPrevisto();
                var media = linha.getValorMensal();
                linhas.getChildren().add(ControlosView.linhaValores(linha.getRubrica().getNome(),
                        moeda(valor) + "  ·  " + moeda(media) + "/mês"));
            }
            var lista = new javafx.scene.control.ScrollPane(linhas);
            lista.setFitToWidth(true);
            lista.setPrefViewportHeight(Math.min(260, 48 * revistas.size()));
            lista.getStyleClass().add("page-scroll");
            var totais = orcamentos.calcularResumo(revistas);
            var aviso = new Alert(Alert.AlertType.CONFIRMATION);
            ControlosView.prepararConfirmacao(vista, aviso, "Criar rascunho");
            aviso.setTitle("Proposta de " + ano);
            aviso.setHeaderText("Orçamento de " + ano + " a partir de " + base.getAno());
            aviso.getDialogPane().setPrefWidth(530);
            aviso.getDialogPane().setContent(new VBox(12,
                    ControlosView.mensagem("Valor anual e média mensal por rubrica"), lista,
                    ControlosView.linhaValores("Rendimentos anuais", moeda(totais.totalRendimentos())),
                    ControlosView.linhaValores("Gastos anuais", moeda(totais.totalGastos())),
                    ControlosView.linhaValores("Saldo previsto", moeda(totais.saldoPrevisto())),
                    ControlosView.mensagem("Podes ajustar os valores no rascunho antes de confirmar o orçamento.")));
            if (aviso.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
            ControlosView.executarConta(vista, botao, estado,
                    () -> propostas.criarRascunhoPeloAnoAnterior(agregado.getId(), ano, revistas), novo -> {
                        selecionarAno(novo.getAno());
                        navegar.accept("orcamento-detalhe");
                    });
        });
    }

    void ligarExportacao(BorderPane vista) {
        atualizarContexto();
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> lerPlano(false), dados -> mostrarExportacao(vista, dados));
    }

    private void mostrarExportacao(BorderPane vista, DadosPlano dados) {
        var plano = dados.plano();
        var doAno = dados.linhas();
        var painel = (VBox) vista.lookup("#budget-export-state");
        var estado = ControlosView.mensagem("");
        var previa = new VBox(10);
        painel.getChildren().setAll(titulo("Resumo da exportação"), estado, previa);
        texto(vista, "page-subtitle", "Ano " + periodo.getYear() + " · " + movimentos.membro().getAgregado().getNome());
        if (plano != null) painel.getChildren().add(1, ControlosView.mensagem(estadoPlano(plano)));
        texto(vista, "budget-export-description", "As previsões anuais por rubrica são sempre incluídas. "
                + "Podes acrescentar a repartição pelos doze meses.");
        ComboBox<String> formato = escolha(vista, "export-format");
        formato.getItems().setAll("CSV", "PDF");
        if (movimentos.usaPersistencia()) formato.getItems().add("Excel");
        formato.setValue("CSV");
        ComboBox<String> periodos = escolha(vista, "export-period");
        String ano = "Ano completo · " + periodo.getYear();
        periodos.getItems().setAll(ano);
        periodos.setValue(ano);
        vista.lookup("#budget-export-annual").setDisable(true);
        if (plano == null || doAno.isEmpty()) {
            vista.lookup("#budget-export-preview").setDisable(true);
            vista.lookup("#budget-export-save").setDisable(true);
            estado.setText("Não há linhas de orçamento para exportar no ano escolhido.");
            return;
        }
        CheckBox meses = (CheckBox) vista.lookup("#budget-export-monthly");
        Runnable limpar = () -> {
            previa.getChildren().clear();
            estado.setText("");
        };
        formato.setOnAction(e -> limpar.run());
        meses.setOnAction(e -> limpar.run());
        var visualizar = botao(vista, "budget-export-preview");
        ControlosView.acao(visualizar, () -> {
            limpar.run();
            boolean mensal = meses.isSelected();
            if ("Excel".equals(formato.getValue())) {
                ControlosView.executarConta(vista, visualizar, estado,
                        () -> movimentos.servicos().exportarExecucao.exportar(plano.getId(), mensal),
                        resultado -> {
                            var resumo = resultado.getTotaisDoAno();
                            previa.getChildren().addAll(titulo("Orçamento · Execução · Desvios"),
                                    ControlosView.linhaValores("Saldo previsto", moeda(resumo.saldoOrcamentado())),
                                    ControlosView.linhaValores("Saldo realizado", moeda(resumo.saldo())),
                                    ControlosView.linhaValores("Desvio", moeda(resumo.desvioTotal())));
                        });
            } else if ("PDF".equals(formato.getValue())) {
                ControlosView.executarConta(vista, visualizar, estado,
                        () -> new PreviaOrcamentoPdf(exportacao.gerarPdf(plano, doAno, mensal), 0),
                        documento -> documento.mostrar(vista, previa, estado));
            } else {
                var csv = new TextArea(exportacao.exportarOrcamentos(List.of(plano), doAno, mensal).strip());
                csv.setEditable(false);
                previa.getChildren().add(csv);
            }
        });
        Button guardar = botao(vista, "budget-export-save");
        ControlosView.acao(guardar, () -> {
            boolean pdf = "PDF".equals(formato.getValue());
            boolean mensal = meses.isSelected();
            boolean excel = "Excel".equals(formato.getValue());
            String extensao = excel ? ".xlsx" : pdf ? ".pdf" : ".csv";
            var seletor = new FileChooser();
            seletor.setTitle("Exportar orçamento anual");
            seletor.setInitialFileName("orcamento-" + plano.getAno() + extensao);
            seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    "Ficheiro " + formato.getValue(), "*" + extensao));
            var destino = seletor.showSaveDialog(vista.getScene().getWindow());
            if (destino == null) return;
            if (!destino.getName().toLowerCase(Locale.ROOT).endsWith(extensao)) {
                estado.setText("Escolhe um nome terminado em " + extensao);
                return;
            }
            ControlosView.executarConta(vista, guardar, estado, () -> {
                if (excel) {
                    var servico = movimentos.servicos().exportarExecucao;
                    return servico.guardar(servico.exportar(plano.getId(), mensal), destino.toPath());
                }
                if (pdf) {
                    return exportacao.guardarPdf(exportacao.gerarPdf(plano, doAno, mensal), destino.toPath());
                }
                String csv = exportacao.exportarOrcamentos(List.of(plano), doAno, mensal);
                return exportacao.guardar(csv, destino.toPath());
            }, ficheiro -> estado.setText("Exportação guardada em " + ficheiro.getFileName() + "."));
        });
    }

    private List<LinhaOrcamento> consultarLinhas(OrcamentoAnual plano) {
        if (plano == null) {
            return List.of();
        }
        if (movimentos.usaPersistencia()) {
            return orcamentosPersistidos().consultarDetalhe(plano.getId());
        }
        return orcamentos.consultarDetalhe(movimentos.membro(), plano,
                linhas.stream().filter(linha -> linha.getOrcamentoAnual() == plano).toList());
    }

    private void guardar(Label estado, Runnable operacao) {
        try {
            operacao.run();
        } catch (NumberFormatException erro) {
            estado.setText("Indica um valor anual válido.");
        } catch (com.gestaofinanceira.dao.DaoException erro) {
            estado.setText("Não foi possível concluir. Verifica a ligação e tenta novamente.");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException erro) {
            estado.setText(erro.getMessage());
        }
    }

    private BigDecimal valorAnual(TextField campo) {
        return new BigDecimal(campo.getText().replace(',', '.'));
    }

    private String estadoPlano(OrcamentoAnual plano) {
        return plano.isFechado() ? "Fechado" : plano.isConfirmado() ? "Confirmado (aberto)" : "Rascunho";
    }

    private boolean confirmar(BorderPane vista, String mensagem) {
        var aviso = new Alert(Alert.AlertType.CONFIRMATION, mensagem, ButtonType.CANCEL, ButtonType.OK);
        ControlosView.prepararConfirmacao(vista, aviso, "Confirmar");
        return aviso.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private ListCell<LinhaOrcamento> celulaLinha() {
        return new ListCell<>() {
            @Override
            protected void updateItem(LinhaOrcamento linha, boolean vazio) {
                super.updateItem(linha, vazio);
                setText(vazio || linha == null ? null : linha.getRubrica().getNome() + " · " + moeda(linha.getValorPrevisto()));
            }
        };
    }

    private Label titulo(String mensagem) {
        var titulo = new Label(mensagem);
        titulo.setWrapText(true);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    private void texto(BorderPane vista, String id, String mensagem) {
        ((Label) vista.lookup("#" + id)).setText(mensagem);
    }

    static String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PORTUGAL).format(valor);
    }

    @SuppressWarnings("unchecked")
    private <T> ComboBox<T> escolha(BorderPane vista, String id) {
        return (ComboBox<T>) vista.lookup("#" + id);
    }

    private Button botao(BorderPane vista, String id) {
        return (Button) vista.lookup("#" + id);
    }

    private Button botao(String texto, String estilo, Runnable acao) {
        var botao = new Button(texto);
        botao.getStyleClass().add(estilo);
        ControlosView.acao(botao, acao);
        return botao;
    }
}
