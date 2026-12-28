package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.service.AmbienteExportacao;
import com.gestaofinanceira.service.exportarexecucao.ExportarExecucaoService;
import com.gestaofinanceira.service.exportarorcamento.ExportarOrcamentoService;

import java.io.File;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/** Exporta o orçamento ou a execução apresentada na análise. */
final class ExportacaoOrcamentoView {
    private final OrcamentosController orcamentos;
    private final MovimentosController movimentos;
    private final ExportarOrcamentoService exportacao = new ExportarOrcamentoService();

    ExportacaoOrcamentoView(OrcamentosController orcamentos, MovimentosController movimentos) {
        this.orcamentos = orcamentos;
        this.movimentos = movimentos;
    }

    private AmbienteExportacao ambienteAtual() {
        return movimentos.pessoal(movimentos.membro()) ? AmbienteExportacao.PESSOAL : AmbienteExportacao.AGREGADO;
    }

    void ligarExecucao(BorderPane vista, OrcamentoAnual plano, YearMonth mes) {
        Button abrir = (Button) vista.lookup("#show-export");
        VBox painel = (VBox) vista.lookup("#analysis-export");
        painel.setManaged(false);
        painel.setVisible(false);
        abrir.setText("Exportar execução");
        abrir.getStyleClass().setAll("button", "action-button");
        abrir.setVisible(plano != null);
        abrir.setManaged(plano != null);
        if (plano == null) return;
        Label periodoExportado = new Label(periodoVisivel(plano, mes));
        periodoExportado.setId("execution-year");
        Label estado = ControlosView.mensagem("");
        estado.setId("execution-status");
        ComboBox<String> formato = new ComboBox<String>();
        formato.setId("execution-format");
        formato.setAccessibleText("Formato de exportação");
        formato.getItems().addAll("CSV", "Excel");
        formato.setValue("CSV");
        formato.getStyleClass().add("soft-field");
        Button exportar = new Button("Guardar ficheiro");
        exportar.setId("execution-export");
        exportar.getStyleClass().add("action-button");
        ControlosView.acao(exportar,
                () -> exportarExecucao(vista, exportar, estado, plano, mes, formato.getValue()));
        FlowPane opcoes = new FlowPane(12, 8, periodoExportado, new Label("Formato"), formato, exportar);
        opcoes.setAlignment(Pos.CENTER_LEFT);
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

    private static String periodoVisivel(OrcamentoAnual plano, YearMonth mes) {
        return mes == null ? "Ano " + plano.getAno()
                : mes.format(DateTimeFormatter.ofPattern("MMMM uuuu", Locale.forLanguageTag("pt-PT")));
    }

    private void exportarExecucao(BorderPane vista, Button botao, Label estado,
                                  OrcamentoAnual plano, YearMonth mes, String formato) {
        ExportarExecucaoService servico = movimentos.servicos().exportarExecucao;
        AmbienteExportacao ambiente = ambienteAtual();
        ControlosView.executar(vista, botao, estado, () -> mes == null
                ? servico.exportar(plano.getId(), false) : servico.exportarMes(plano.getId(), mes), resultado -> {
            if (resultado.getLinhas() == 0) {
                estado.setText("Sem categorias para exportar em " + resultado.getAno() + ".");
                return;
            }
            String referencia = mes == null ? String.valueOf(resultado.getAno()) : mes.toString();
            File destino = escolherDestino(vista, estado, "Exportar execução · " + periodoVisivel(plano, mes),
                    "execucao_" + referencia, formato, extensaoDoFormato(formato));
            if (destino != null) {
                ControlosView.executar(vista, botao, estado,
                        () -> servico.guardar(resultado, destino.toPath(), ambiente),
                        ficheiro -> estado.setText("Exportação guardada em " + ficheiro.getFileName() + "."));
            }
        });
    }

    void mostrar(BorderPane vista, OrcamentoAnual plano, List<LinhaOrcamento> linhasDoAno, YearMonth periodo) {
        VBox painel = (VBox) vista.lookup("#budget-export-state");
        Label estado = ControlosView.mensagem("");
        VBox previa = new VBox(10);
        previa.setMinWidth(0);
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        painel.getChildren().setAll(estado, previa);
        painel.visibleProperty().bind(estado.managedProperty().or(Bindings.isNotEmpty(previa.getChildren())));
        painel.managedProperty().bind(painel.visibleProperty());
        orcamentos.texto(vista, "page-subtitle", "Orçamento anual · " + periodo.getYear()
                + " · " + movimentos.nomeContexto(movimentos.membro()));
        ComboBox<String> formato = orcamentos.escolha(vista, "export-format");
        formato.getItems().setAll("CSV", "PDF");
        if (movimentos.usaPersistencia()) formato.getItems().add("Excel");
        formato.setValue("CSV");
        Button visualizar = orcamentos.botao(vista, "budget-export-preview");
        Button guardar = orcamentos.botao(vista, "budget-export-save");
        if (plano == null || linhasDoAno.isEmpty()) {
            estado.setText("Não há categorias orçamentadas no ano escolhido.");
            visualizar.setDisable(true);
            guardar.setDisable(true);
            return;
        }
        if (movimentos.gestorAtual() && plano.isEditavel() && !plano.isConfirmado()) {
            orcamentos.botao(vista, "go-orcamento-detalhe").setText("Voltar ao rascunho");
        }
        // Só durante esta visita ao ecrã, um PDF por opção de repartição.
        AmbienteExportacao ambiente = ambienteAtual();
        var documentos = new HashMap<Boolean, byte[]>();
        Function<Boolean, byte[]> pdf = mensal -> documentos.computeIfAbsent(mensal,
                incluirMeses -> exportacao.gerarPdf(plano, linhasDoAno, incluirMeses, ambiente));
        CheckBox meses = (CheckBox) vista.lookup("#budget-export-monthly");
        Runnable limpar = () -> {
            previa.getChildren().clear();
            previa.setAlignment(Pos.TOP_LEFT);
            estado.getStyleClass().remove("feedback-error");
            estado.setText("");
            orcamentos.texto(vista, "budget-export-description", "Excel".equals(formato.getValue())
                    ? "O Excel inclui o orçamento, a execução e os desvios por categoria."
                    : meses.isSelected() ? "O ficheiro inclui os valores anuais e mensais por categoria."
                    : "O ficheiro inclui os valores anuais por categoria.");
        };
        limpar.run();
        formato.setOnAction(evento -> limpar.run());
        meses.setOnAction(evento -> limpar.run());
        ControlosView.acao(visualizar, () -> {
            limpar.run();
            mostrarPrevia(vista, previa, estado, plano, linhasDoAno, formato.getValue(), meses.isSelected(), pdf);
        });
        ControlosView.acao(guardar, () ->
                guardarOrcamento(vista, estado, plano, linhasDoAno, formato.getValue(), meses.isSelected(), pdf));
    }

    private void mostrarPrevia(BorderPane vista, VBox previa, Label estado, OrcamentoAnual plano,
                               List<LinhaOrcamento> linhasDoAno, String formato, boolean mensal,
                               Function<Boolean, byte[]> pdf) {
        Button visualizar = orcamentos.botao(vista, "budget-export-preview");
        if ("Excel".equals(formato)) {
            ControlosView.executarConta(vista, visualizar, estado,
                    () -> movimentos.servicos().exportarExecucao.exportar(plano.getId(), mensal),
                    resultado -> {
                        Indicadores resumo = resultado.getTotaisDoAno();
                        previa.getChildren().addAll(orcamentos.titulo("Orçamento · Execução · Desvios"),
                                ControlosView.linhaValores("Saldo orçamentado", orcamentos.moeda(resumo.saldoOrcamentado())),
                                ControlosView.linhaValores("Saldo real", orcamentos.moeda(resumo.saldo())),
                                ControlosView.linhaValores("Desvio", movimentos.comSinal(resumo.desvioTotal())));
                    });
        } else if ("PDF".equals(formato)) {
            ControlosView.executarConta(vista, visualizar, estado,
                    () -> new PreviaOrcamentoPdf(pdf.apply(mensal), 0),
                    documento -> documento.mostrar(vista, previa, estado));
        } else {
            TextArea csv = new TextArea(exportacao.exportarOrcamentos(List.of(plano), linhasDoAno, mensal).strip());
            csv.setEditable(false);
            csv.setAccessibleText("Pré-visualização do CSV");
            previa.getChildren().add(csv);
        }
    }

    private String extensaoDoFormato(String formato) {
        if ("Excel".equals(formato)) {
            return ".xlsx";
        }
        if ("PDF".equals(formato)) {
            return ".pdf";
        }
        return ".csv";
    }

    private void guardarOrcamento(BorderPane vista, Label estado, OrcamentoAnual plano,
                                  List<LinhaOrcamento> linhasDoAno, String formato, boolean mensal,
                               Function<Boolean, byte[]> pdf) {
        Button guardar = orcamentos.botao(vista, "budget-export-save");
        AmbienteExportacao ambiente = ambienteAtual();
        String extensao = extensaoDoFormato(formato);
        File destino = escolherDestino(vista, estado, "Exportar orçamento anual",
                "orcamento-" + plano.getAno(), "Ficheiro " + formato, extensao);
        if (destino == null) {
            return;
        }
        ControlosView.executarConta(vista, guardar, estado, () -> {
            if ("Excel".equals(formato)) {
                ExportarExecucaoService servico = movimentos.servicos().exportarExecucao;
                return servico.guardar(servico.exportar(plano.getId(), mensal), destino.toPath(), ambiente);
            }
            if ("PDF".equals(formato)) {
                return exportacao.guardarPdf(pdf.apply(mensal), destino.toPath());
            }
            String csv = exportacao.exportarOrcamentos(List.of(plano), linhasDoAno, mensal);
            return exportacao.guardar(csv, destino.toPath());
        }, ficheiro -> estado.setText("Exportação guardada em " + ficheiro.getFileName() + "."));
    }

    private File escolherDestino(BorderPane vista, Label estado, String titulo, String nome,
                                 String formato, String extensao) {
        FileChooser seletor = new FileChooser();
        seletor.setTitle(titulo);
        seletor.setInitialFileName(nome + extensao);
        seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter(formato, "*" + extensao));
        File destino = seletor.showSaveDialog(vista.getScene().getWindow());
        if (destino == null) {
            return null;
        }
        if (!destino.getName().toLowerCase(Locale.ROOT).endsWith(extensao)) {
            estado.setText("Escolhe um nome terminado em " + extensao + ".");
            return null;
        }
        return destino;
    }
}
