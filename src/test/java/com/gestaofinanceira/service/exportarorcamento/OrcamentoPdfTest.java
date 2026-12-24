package com.gestaofinanceira.service.exportarorcamento;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrcamentoPdfTest {
    private final ExportarOrcamentoService servico = new ExportarOrcamentoService();
    private final Agregado casa = new Agregado("Casa");
    private final OrcamentoAnual plano = new OrcamentoAnual(casa, 2026);
    private final TipoRubrica tipo = new TipoRubrica(1L, "Gasto", "Despesas");

    @Test
    void gravaApenasOPlanoEscolhidoComOuSemReparticao(@TempDir Path pasta) throws Exception {
        var linha = new LinhaOrcamento(plano, new Rubrica("Alimentação", tipo), new BigDecimal("1000.00"));
        var anterior = new OrcamentoAnual(casa, 2025);
        var outra = new LinhaOrcamento(anterior, new Rubrica("Transportes", tipo), BigDecimal.TEN);
        for (boolean mensal : List.of(false, true)) {
            var pdf = servico.gerarPdf(plano, List.of(outra, linha), mensal);
            var ficheiro = servico.guardarPdf(pdf, pasta.resolve("plano.pdf"));
            try (var documento = Loader.loadPDF(ficheiro.toFile())) {
                String texto = new PDFTextStripper().getText(documento);
                assertTrue(texto.contains("Orçamento de 2026"));
                assertTrue(texto.contains("Alimentação"));
                assertTrue(texto.contains("1000,00 €"));
                assertFalse(texto.contains("Transportes"));
                assertEquals(mensal, texto.contains("Jan"));
                assertEquals(mensal, texto.contains("Dez"));
                assertEquals(mensal, texto.contains("83,34"));
                assertEquals(mensal, texto.contains("83,33"));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> servico.gerarPdf(plano, List.of(outra), true));
        assertTrue(servico.exportarOrcamentos(List.of(plano), List.of(outra, linha), false)
                .endsWith("2026;Rascunho;Alimentação;Gasto;1000,00\r\n"));
    }

    @Test
    void cabecalhoSegueEstadoETotaisDoPlano() throws Exception {
        var entrada = new TipoRubrica(2L, "Rendimento", "Entradas");
        var linhas = List.of(new LinhaOrcamento(plano, new Rubrica("Salário", entrada), BigDecimal.valueOf(800)),
                new LinhaOrcamento(plano, new Rubrica("Casa", tipo), BigDecimal.valueOf(350)));
        for (String estado : List.of("Rascunho", "Confirmado", "Fechado")) {
            if (estado.equals("Confirmado")) plano.confirmar();
            if (estado.equals("Fechado")) plano.fecharAno();
            try (var pdf = Loader.loadPDF(servico.gerarPdf(plano, linhas, false))) {
                var texto = new PDFTextStripper().getText(pdf);
                assertTrue(texto.contains("margem."));
                assertTrue(texto.contains(estado));
                var normalizado = texto.replaceAll("\\s+", " ");
                assertTrue(normalizado.contains("Rendimentos anuais 800,00 €"), texto);
                assertTrue(normalizado.contains("Gastos anuais 350,00 €"), texto);
                assertTrue(normalizado.contains("Saldo anual 450,00 €"), texto);
            }
        }
    }

    @Test
    void paginaSemPerderRubricasNemValoresGrandes() throws Exception {
        var linhas = new ArrayList<LinhaOrcamento>();
        for (int i = 0; i < 21; i++) {
            var rubrica = new Rubrica("Rubrica " + i + " " + "W".repeat(80), tipo);
            linhas.add(new LinhaOrcamento(plano, rubrica, LinhaOrcamento.VALOR_MAXIMO));
        }
        try (var documento = Loader.loadPDF(servico.gerarPdf(plano, linhas, true))) {
            assertTrue(documento.getNumberOfPages() > 1);
            String texto = new PDFTextStripper().getText(documento);
            assertEquals(21, texto.split("9999999999,99 €", -1).length - 1);
            assertTrue(texto.contains("Rubrica 20"));
            assertTrue(texto.contains("Página " + documento.getNumberOfPages()));
        }
    }
}
