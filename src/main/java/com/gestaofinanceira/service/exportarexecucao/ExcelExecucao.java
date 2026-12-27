package com.gestaofinanceira.service.exportarexecucao;

import com.gestaofinanceira.controller.analise.IndicadorRubrica;
import com.gestaofinanceira.controller.analise.Indicadores;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Usa os mesmos indicadores da análise e do CSV. As células monetárias são numéricas. */
final class ExcelExecucao {
    private final Sheet orcamento;
    private final Sheet execucao;
    private final Sheet desvios;
    private final CellStyle dinheiro;
    private final CellStyle desvioComSinal;
    private final CellStyle titulo;
    private int linha = 1;

    private ExcelExecucao(Workbook livro) {
        dinheiro = livro.createCellStyle();
        dinheiro.setDataFormat(livro.createDataFormat().getFormat("#,##0.00;[Red]-#,##0.00;0.00"));
        desvioComSinal = livro.createCellStyle();
        desvioComSinal.setDataFormat(livro.createDataFormat().getFormat("\"+\"#,##0.00;[Red]-#,##0.00;0.00"));
        titulo = livro.createCellStyle();
        Font fonte = livro.createFont();
        fonte.setBold(true);
        fonte.setColor(IndexedColors.WHITE.getIndex());
        titulo.setFont(fonte);
        titulo.setFillForegroundColor(IndexedColors.TEAL.getIndex());
        titulo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        orcamento = folha(livro, "Orçamento", "Orçamentado (€)");
        execucao = folha(livro, "Execução", "Real (€)");
        desvios = folha(livro, "Desvios", "Orçamentado (€)", "Real (€)", "Desvio (€)");
    }

    static void escrever(ResultadoExecucao resultado, Path destino) throws IOException {
        try (XSSFWorkbook livro = new XSSFWorkbook()) {
            ExcelExecucao excel = new ExcelExecucao(livro);
            if (resultado.getMeses().size() != 1) {
                excel.periodo(String.valueOf(resultado.getAno()), resultado.getTotaisDoAno());
            }
            for (Indicadores mes : resultado.getMeses()) excel.periodo(mes.inicio().toString(), mes);
            try (OutputStream saida = Files.newOutputStream(destino)) {
                livro.write(saida);
            }
        }
    }

    private Sheet folha(Workbook livro, String nome, String... valores) {
        Sheet folha = livro.createSheet(nome);
        Row topo = folha.createRow(0);
        String[] comuns = {"Período", "Tipo", "Categoria"};
        for (int i = 0; i < comuns.length + valores.length; i++) {
            Cell celula = topo.createCell(i);
            celula.setCellValue(i < 3 ? comuns[i] : valores[i - 3]);
            celula.setCellStyle(titulo);
            folha.setColumnWidth(i, (i == 2 ? 38 : 20) * 256);
        }
        folha.createFreezePane(0, 1);
        return folha;
    }

    private void periodo(String periodo, Indicadores dados) {
        for (IndicadorRubrica item : ExportarExecucaoService.ordenar(dados.rubricas())) {
            escreverLinha(periodo, item.rendimento() ? "Rendimento" : "Gasto",
                    item.rubrica() == null ? "" : item.rubrica().getNome(),
                    item.orcamentado(), item.real(), item.desvio());
        }
        escreverLinha(periodo, "Total", "Rendimentos", dados.ganhosOrcamentados(), dados.ganhos(), dados.desvioGanhos());
        escreverLinha(periodo, "Total", "Gastos", dados.gastosOrcamentados(), dados.gastos(), dados.desvioGastos());
        escreverLinha(periodo, "Total", "Saldo", dados.saldoOrcamentado(), dados.saldo(), dados.desvioTotal());
    }

    private void escreverLinha(String periodo, String tipo, String nome, BigDecimal previsto, BigDecimal real, BigDecimal desvio) {
        preencher(orcamento, periodo, tipo, nome, previsto);
        preencher(execucao, periodo, tipo, nome, real);
        preencher(desvios, periodo, tipo, nome, previsto, real, desvio);
        linha++;
    }

    private void preencher(Sheet folha, String periodo, String tipo, String nome, BigDecimal... valores) {
        Row registo = folha.createRow(linha);
        registo.createCell(0).setCellValue(periodo);
        registo.createCell(1).setCellValue(tipo);
        registo.createCell(2).setCellValue(nome);
        for (int i = 0; i < valores.length; i++) {
            Cell celula = registo.createCell(3 + i);
            celula.setCellValue(valores[i].doubleValue());
            boolean colunaDesvio = folha == desvios && i == valores.length - 1;
            celula.setCellStyle(colunaDesvio ? desvioComSinal : dinheiro);
        }
    }
}
