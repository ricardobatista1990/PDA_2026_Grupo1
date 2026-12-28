package com.gestaofinanceira.service.exportarorcamento;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.AmbienteExportacao;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class OrcamentoPdfTest {
    private final ExportarOrcamentoService servico = new ExportarOrcamentoService();
    private final Agregado casa = new Agregado("Casa");
    private final OrcamentoAnual plano = new OrcamentoAnual(casa, 2026);
    private final TipoRubrica tipo = new TipoRubrica(1L, "Gasto", "Despesas");

    @Test
    void gravaApenasOPlanoEscolhidoComOuSemReparticao(@TempDir Path pasta) throws Exception {
        LinhaOrcamento linha = new LinhaOrcamento(plano, new Rubrica("Alimentação", tipo), new BigDecimal("1000.00"));
        OrcamentoAnual anterior = new OrcamentoAnual(casa, 2025);
        LinhaOrcamento outra = new LinhaOrcamento(anterior, new Rubrica("Transportes", tipo), BigDecimal.TEN);
        for (boolean mensal : List.of(false, true)) {
            byte[] pdf = servico.gerarPdf(plano, List.of(outra, linha), mensal);
            Path ficheiro = servico.guardarPdf(pdf, pasta.resolve("plano.pdf"));
            try (PDDocument documento = Loader.loadPDF(ficheiro.toFile())) {
                String texto = new PDFTextStripper().getText(documento);
                assertTrue(texto.contains("Orçamento de 2026"));
                assertTrue(texto.contains("Pessoal"));
                assertTrue(texto.contains("Em preparação"));
                assertTrue(texto.contains("Categoria"));
                assertTrue(texto.contains("Tipo"));
                assertTrue(texto.contains("Orçamentado (€)"));
                assertFalse(texto.contains("Previsão"));
                assertEquals(mensal, texto.contains("repartição mensal"));
                assertTrue(texto.contains("Alimentação"));
                assertTrue(texto.contains("Gasto"));
                assertTrue(texto.contains("1 000,00 €"));
                assertFalse(texto.contains("Transportes"));
                assertEquals(mensal, texto.contains("Jan"));
                assertEquals(mensal, texto.contains("Dez"));
                assertEquals(mensal, texto.contains("83,34"));
                assertEquals(mensal, texto.contains("83,33"));
            }
        }
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> servico.gerarPdf(plano, List.of(outra), true));
        assertEquals("Sem categorias para exportar.", erro.getMessage());
        assertTrue(servico.exportarOrcamentos(List.of(plano), List.of(outra, linha), false)
                .endsWith("2026;Rascunho;Alimentação;Gasto;1000,00\r\n"));
    }

    @Test
    void marcaETituloUsamAsFontesDaAplicacaoEmTodasAsPaginas() throws Exception {
        var linhas = new ArrayList<LinhaOrcamento>();
        for (int i = 1; i <= 8; i++) {
            linhas.add(new LinhaOrcamento(plano, new Rubrica("Categoria " + i, tipo), BigDecimal.TEN));
        }
        plano.confirmar();
        byte[] pdf = servico.gerarPdf(plano, linhas, true, AmbienteExportacao.AGREGADO);
        try (PDDocument documento = Loader.loadPDF(pdf)) {
            assertTrue(documento.getNumberOfPages() > 1);
            for (int pagina = 1; pagina <= documento.getNumberOfPages(); pagina++) {
                StringBuilder marca = new StringBuilder();
                StringBuilder titulo = new StringBuilder();
                PDFTextStripper leitor = new PDFTextStripper() {
                    @Override
                    protected void processTextPosition(TextPosition letra) {
                        String nome = letra.getFont().getName();
                        if (nome.endsWith("PlusJakartaSans-SemiBold")) marca.append(letra.getUnicode());
                        if (nome.endsWith("Poppins-SemiBold")) titulo.append(letra.getUnicode());
                        assertTrue(letra.getFont().isEmbedded(), nome);
                        super.processTextPosition(letra);
                    }
                };
                leitor.setStartPage(pagina);
                leitor.setEndPage(pagina);
                String texto = leitor.getText(documento);
                assertEquals("margem.", marca.toString());
                assertEquals("Orçamento de 2026", titulo.toString());
                assertTrue(texto.contains("Agregado"));
                assertTrue(texto.contains("Orçamento confirmado · edição bloqueada"));
                assertTrue(texto.contains("Página " + pagina));
            }
        }
    }

    @Test
    void csvMantemAOrdemDasColunasComESemMeses() {
        LinhaOrcamento linha = new LinhaOrcamento(plano, new Rubrica("Outras despesas", tipo), BigDecimal.TEN);
        for (boolean mensal : List.of(false, true)) {
            String csv = servico.exportarOrcamentos(List.of(plano), List.of(linha), mensal);
            String meses = mensal ? ";Jan;Fev;Mar;Abr;Mai;Jun;Jul;Ago;Set;Out;Nov;Dez" : "";
            assertEquals("\uFEFFAno;Estado;Categoria;Tipo;Orçamentado" + meses, csv.lines().findFirst().orElseThrow());
            assertTrue(csv.contains("2026;Rascunho;Outras despesas;Gasto;10,00"));
        }
    }

    @Test
    void paginaSemPerderRubricasNemValoresGrandes() throws Exception {
        ArrayList<LinhaOrcamento> linhas = new ArrayList<LinhaOrcamento>();
        for (int i = 0; i < 21; i++) {
            Rubrica rubrica = new Rubrica("Rubrica " + i + " " + "W".repeat(80), tipo);
            linhas.add(new LinhaOrcamento(plano, rubrica, LinhaOrcamento.VALOR_MAXIMO));
        }
        try (PDDocument documento = Loader.loadPDF(servico.gerarPdf(plano, linhas, true))) {
            assertTrue(documento.getNumberOfPages() > 1);
            String texto = new PDFTextStripper().getText(documento);
            assertEquals(documento.getNumberOfPages(), texto.split("Orçamentado", -1).length - 1);
            assertEquals(21, texto.split("9 999 999 999,99 €", -1).length - 1);
            assertTrue(texto.contains("Rubrica 20"));
            assertTrue(texto.contains("Página " + documento.getNumberOfPages()));
        }
    }
}
