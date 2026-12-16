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
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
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
import java.time.LocalDateTime;
import java.time.Month;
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

    void ligarAnalise(BorderPane vista, Consumer<String> navegar) {
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> {
            var ativos = planosPessoais().stream().filter(OrcamentoAnual::isAtivo).toList();
            var detalhes = ativos.stream().flatMap(plano -> consultarLinhas(plano).stream()).toList();
            return new DadosAnalise(ativos, movimentos.lerAnalise(detalhes));
        }, dados -> {
            movimentos.ligarAnalise(vista, dados.painel(), navegar);
            if (movimentos.usaPersistencia()) ligarExportacaoExecucao(vista, dados.ativos());
        });
    }

    private void ligarExportacaoExecucao(BorderPane vista, List<OrcamentoAnual> ativos) {
        if (ativos.isEmpty()) return;

        var anos = new ComboBox<Integer>();
        anos.setId("execution-year");
        anos.setAccessibleText("Ano da execução a exportar");
        anos.getStyleClass().add("soft-field");
        for (var plano : ativos) anos.getItems().add(plano.getAno());
        int atual = YearMonth.now().getYear();
        anos.setValue(anos.getItems().contains(atual) ? atual : anos.getItems().get(0));
        var mensal = new CheckBox("Detalhe mensal");
        mensal.setId("execution-monthly");
        var estado = ControlosView.mensagem("");
        estado.setId("execution-status");
        var formato = new ComboBox<String>();
        formato.setId("execution-format");
        formato.setAccessibleText("Formato de exportação");
        formato.getItems().addAll("CSV", "Excel");
        formato.setValue("CSV");
        formato.getStyleClass().add("soft-field");
        var exportar = new Button("Exportar execução");
        exportar.setId("execution-export");
        exportar.getStyleClass().add("outline-button");
        ControlosView.acao(exportar, () -> {
            var plano = ativos.stream().filter(p -> p.getAno() == anos.getValue()).findFirst().orElseThrow();
            exportarExecucao(vista, exportar, estado, plano, mensal.isSelected(), formato.getValue());
        });

        var fecho = (Button) vista.lookup("#go-fecho");
        var conteudo = (VBox) fecho.getParent();
        int indice = conteudo.getChildren().indexOf(fecho);
        conteudo.getChildren().remove(fecho);
        var acoes = new FlowPane(10, 8, fecho, anos, mensal, formato, exportar, estado);
        acoes.getStyleClass().add("responsive-actions");
        conteudo.getChildren().add(indice, acoes);
    }

    private void exportarExecucao(BorderPane vista, Button botao, Label estado,
                                  OrcamentoAnual plano, boolean mensal, String formato) {
        var servico = movimentos.servicos().exportarExecucao;
        ControlosView.executar(vista, botao, estado, () -> servico.exportar(plano.getId(), mensal), resultado -> {
            if (resultado.getLinhas() == 0) {
                estado.setText("Sem rubricas para exportar em " + resultado.getAno() + ".");
                return;
            }
            var seletor = new FileChooser();
            seletor.setTitle("Exportar execução de " + resultado.getAno());
            String extensao = "Excel".equals(formato) ? ".xlsx" : ".csv";
            seletor.setInitialFileName("execucao_" + resultado.getAno() + (mensal ? "_mensal" : "") + extensao);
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

    private record DadosPlano(OrcamentoAnual plano, List<LinhaOrcamento> linhas) {}
    private record DadosResumo(DadosPlano dados, Indicadores totais) {}

    private DadosPlano lerPlano(boolean gerir) {
        var plano = gerir ? planoParaGestao() : planoSelecionado();
        return new DadosPlano(plano, plano == null || !plano.isAtivo() ? List.of() : consultarLinhas(plano));
    }

    void ligarResumo(BorderPane vista) {
        atualizarContexto();
        texto(vista, "page-subtitle", movimentos.usaPersistencia() ? "Orçamentos MySQL · valores anuais por rubrica" : "Orçamentos desta execução · valores anuais por rubrica");
        ComboBox<Integer> ano = escolha(vista, "budget-year");
        ComboBox<Month> mes = escolha(vista, "budget-month");
        ano.getItems().setAll(IntStream.rangeClosed(OrcamentoAnual.ANO_MINIMO, OrcamentoAnual.ANO_MAXIMO).boxed().toList());
        mes.getItems().setAll(Month.values());
        mes.setCellFactory(ignored -> celulaMes());
        mes.setButtonCell(celulaMes());
        ano.setValue(periodo.getYear());
        mes.setValue(periodo.getMonth());
        for (ComboBox<?> escolha : List.of(ano, mes)) {
            escolha.setDisable(false);
            escolha.setTooltip(null);
            escolha.setAccessibleHelp(null);
        }
        Runnable atualizar = () -> {
            periodo = YearMonth.of(ano.getValue(), mes.getValue());
            ControlosView.carregarPagina(vista, movimentos.usaPersistencia(), () -> {
                var dados = lerPlano(false);
                return new DadosResumo(dados, movimentos.indicadores(periodo, dados.linhas()));
            }, resultado -> {
                var plano = resultado.dados().plano();
                var doAno = resultado.dados().linhas();
                var totais = resultado.totais();
                texto(vista, "budget-income-value", plano == null ? "—" : moeda(totais.ganhosOrcamentados()));
                texto(vista, "budget-expected-value", plano == null ? "—" : moeda(totais.gastosOrcamentados()));
                texto(vista, "budget-actual-value", moeda(totais.gastos()));
                var painel = (VBox) vista.lookup("#budget-execution");
                painel.getChildren().removeIf(node -> node.getStyleClass().contains("budget-row"));
                if (totais.rubricas().isEmpty()) {
                    painel.getChildren().add(ControlosView.mensagem("Sem dados de execução para este mês."));
                    painel.getChildren().get(painel.getChildren().size() - 1).getStyleClass().add("budget-row");
                }
                for (var rubrica : totais.rubricas()) {
                    var linha = new VBox(8, linha(rubrica.rubrica().getNome(),
                            moeda(rubrica.real()) + " / " + moeda(rubrica.orcamentado())));
                    linha.getStyleClass().add("budget-row");
                    BigDecimal taxa = rubrica.taxaExecucao();
                    if (taxa != null) {
                        var barra = new ProgressBar(Math.min(1, taxa.movePointLeft(2).doubleValue()));
                        barra.setMaxWidth(Double.MAX_VALUE);
                        linha.getChildren().add(barra);
                    }
                    painel.getChildren().add(linha);
                }
                var resumo = orcamentos.calcularResumo(doAno);
                texto(vista, "budget-annual-title", "Previsão anual · " + periodo.getYear());
                texto(vista, "budget-annual-income", plano == null ? "—" : moeda(resumo.totalRendimentos()));
                texto(vista, "budget-annual-expenses", plano == null ? "—" : moeda(resumo.totalGastos()));
                texto(vista, "budget-annual-balance", plano == null ? "—" : moeda(resumo.saldoPrevisto()));
                texto(vista, "budget-annual-status", plano == null ? "Ainda não existe orçamento para este ano."
                        : estadoPlano(plano) + (resumo.isDeficitario() ? " · previsão deficitária" : ""));
            });
        };
        ano.setOnAction(e -> atualizar.run());
        mes.setOnAction(e -> atualizar.run());
        atualizar.run();
    }

    private ListCell<Month> celulaMes() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Month mes, boolean vazio) {
                super.updateItem(mes, vazio);
                setText(vazio || mes == null ? null : mes.getDisplayName(TextStyle.FULL, PORTUGAL));
            }
        };
    }

    void ligarDetalhe(BorderPane vista, Consumer<String> navegar) {
        atualizarContexto();
        texto(vista, "page-subtitle", "Previsão anual · " + periodo.getYear() + (movimentos.usaPersistencia() ? " · MySQL" : " · dados desta execução"));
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
        texto(vista, "budget-projection-info", "A projeção divide o valor anual pelos 12 meses segundo a regra do orçamento.");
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
            montarEditor(vista, editor, plano, doAno, projecao, estado, navegar);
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
        selecionada.getSelectionModel().selectFirst();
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

    private void montarEditor(BorderPane vista, VBox editor, OrcamentoAnual plano, List<LinhaOrcamento> doAno,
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
        Runnable atualizar = () -> navegar.accept("orcamento-detalhe");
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
        var alterar = botao("Alterar valor anual", "outline-button", () -> guardar(estado, () -> {
            var linha = linhaDaRubrica(doAno, rubricas.getValue());
            if (linha == null) {
                throw new IllegalArgumentException("Seleciona uma linha de orçamento.");
            }
            if (movimentos.usaPersistencia()) {
                var valor = valorAnual(valores);
                gravarPlano(vista, estado, plano, Evento.EDICAO,
                        () -> orcamentosPersistidos().alterarValor(plano.getId(), linha.getId(), valor), atualizar);
                return;
            } else {
                orcamentos.alterarValor(plano, doAno, linha, valorAnual(valores));
            }
            atualizar.run();
        }));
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
        alterar.setDisable(true);
        retirar.setDisable(true);
        rubricas.setDisable(true);
        atualizarProjecao(vista, projecao, null);
        rubricas.valueProperty().addListener((obs, anterior, rubrica) -> {
            var linha = linhaDaRubrica(doAno, rubrica);
            adicionar.setDisable(rubrica == null || linha != null);
            alterar.setDisable(linha == null);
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
        ControlosView.acao(carregar, () -> {
            boolean atualizarCatalogo = !catalogo.isEmpty();
            ControlosView.executar(vista, carregar, estado,
                () -> movimentos.rubricasAtivas(atualizarCatalogo), lista -> {
                    catalogo.clear();
                    for (var linha : doAno) catalogo.add(linha.getRubrica());
                    for (var rubrica : lista) {
                        if (linhaDaRubrica(doAno, rubrica) == null) catalogo.add(rubrica);
                    }
                    filtrar.run();
                    if (lista.isEmpty()) estado.setText("O catálogo não tem rubricas ativas.");
                });
        });
        var acoes = new FlowPane(8, 8, carregar, adicionar, alterar, retirar, confirmar,
                acaoRascunho(vista, plano, estado, navegar));
        acoes.getStyleClass().add("responsive-actions");
        editor.getChildren().addAll(tipo, rubricas, valores, acoes);
        ValidacaoCampos.configurarCampoNumerico(vista, "budget-line-value", true, 12, null, BigDecimal.ZERO, true);
        carregar.fire();
    }

    void preencherResumo(VBox painel, List<LinhaOrcamento> linhas, String cabecalho, String descricao) {
        var totais = orcamentos.calcularResumo(linhas);
        painel.getChildren().setAll(titulo(cabecalho),
                linha("Rendimentos previstos", moeda(totais.totalRendimentos())),
                linha("Gastos previstos", moeda(totais.totalGastos())),
                linha("Saldo previsto", moeda(totais.saldoPrevisto())),
                ControlosView.mensagem(descricao + (totais.isDeficitario() ? " · previsão deficitária" : "")));
    }

    private void atualizarProjecao(BorderPane vista, GridPane projecao, LinhaOrcamento selecionada) {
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
                ? "Fechos guardados no MySQL · o período selecionado aplica-se às três ações"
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
        for (YearMonth selecao = atual; !selecao.isBefore(YearMonth.of(OrcamentoAnual.ANO_MINIMO, 1));
             selecao = selecao.minusMonths(1)) {
            meses.getItems().add(selecao);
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
                    proposta.setText("Rever proposta de " + seguinte);
                    proposta.setOnAction(e -> reverProposta(vista, proposta, estado, plano, navegar));
                }
                var mes = dados.mes();
                mensal.setText((bloqueado ? "Fechado" : "Aberto") + " · rendimentos " + moeda(mes.ganhos())
                        + " · gastos " + moeda(mes.gastos()) + " · saldo " + moeda(mes.saldo()));
                String situacao = plano == null ? "Sem orçamento anual" : estadoPlano(plano);
                anual.setText(periodo.getYear() + " · " + situacao + " · " + (12 - faltam.size()) + "/12 meses fechados");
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
                        estado.setText("Mês fechado e guardado no MySQL · " + periodo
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
                        estado.setText("Mês reaberto no MySQL. Podes voltar a alterar os movimentos.");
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
                        String mensagem = "Ano fechado no MySQL · saldo " + moeda(resultado.visaoAnual().saldo());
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

    private void reverProposta(BorderPane vista, Button botao, Label estado, OrcamentoAnual fechado,
                               Consumer<String> navegar) {
        var agregado = fechado.getAgregado();
        int ano = fechado.getAno() + 1;
        var propostas = movimentos.servicos().propostas;
        ControlosView.executarConta(vista, botao, estado, () -> {
            var destino = orcamentos.criarOrcamento(agregado, ano, planosPessoais());
            return propostas.gerarPeloAnoAnterior(destino, List.of(), consultarLinhas(fechado));
        }, revistas -> {
            var texto = new StringBuilder();
            for (var linha : revistas) {
                texto.append(linha.getRubrica().getNome()).append(" · ")
                        .append(moeda(linha.getValorPrevisto())).append("\n");
            }
            var valores = new TextArea(texto.toString());
            valores.setEditable(false);
            valores.setWrapText(true);
            valores.setPrefRowCount(Math.min(10, revistas.size() + 1));
            var aviso = new Alert(Alert.AlertType.CONFIRMATION);
            aviso.initOwner(vista.getScene().getWindow());
            aviso.setTitle("Proposta de " + ano);
            aviso.setHeaderText("Criar um rascunho para " + ano + " com estes valores anuais de " + fechado.getAno() + "?");
            aviso.getDialogPane().setContent(valores);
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
        texto(vista, "page-subtitle", "Exportação do orçamento anual");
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
                                    linha("Saldo previsto", moeda(resumo.saldoOrcamentado())),
                                    linha("Saldo realizado", moeda(resumo.saldo())),
                                    linha("Desvio", moeda(resumo.desvioTotal())));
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
            estado.setText("Não foi possível concluir a operação no MySQL.");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException erro) {
            estado.setText(erro.getMessage());
        }
    }

    private BigDecimal valorAnual(TextField campo) {
        return new BigDecimal(campo.getText().replace(',', '.'));
    }

    private String estadoPlano(OrcamentoAnual plano) {
        return plano.isFechado() ? "Fechado" : plano.isConfirmado() ? "Confirmado" : "Em preparação";
    }

    private boolean confirmar(BorderPane vista, String mensagem) {
        var aviso = new Alert(Alert.AlertType.CONFIRMATION, mensagem, ButtonType.CANCEL, ButtonType.OK);
        aviso.initOwner(vista.getScene().getWindow());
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

    private HBox linha(String nome, String valor) {
        var espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        var linha = new HBox(8, ControlosView.mensagem(nome), espaco, new Label(valor));
        linha.getStyleClass().add("data-row");
        return linha;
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

    private Button botao(String texto, String estilo, Runnable acao) {
        var botao = new Button(texto);
        botao.getStyleClass().add(estilo);
        ControlosView.acao(botao, acao);
        return botao;
    }
}
