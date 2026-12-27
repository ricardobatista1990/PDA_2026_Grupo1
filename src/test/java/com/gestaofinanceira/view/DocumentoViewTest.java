package com.gestaofinanceira.view;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.lerpdf.FaturaPdfTeste;
import com.gestaofinanceira.service.lerpdf.LeituraFatura;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;
import com.gestaofinanceira.view.MovimentosController.Rascunho;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoViewTest {
    @Test
    void aceitaFaturaSemQrMasRejeitaSubstituicaoIlegivelOuDemasiadoGrande(@TempDir Path pasta) throws IOException {
        Path pdf = pasta.resolve("novo.pdf");
        try (PDDocument documento = new PDDocument()) {
            documento.addPage(new PDPage());
            documento.save(pdf.toFile());
        }
        assertTrue(LeituraFatura.lerParaAnexar(pdf).isManual());
        try (RandomAccessFile ficheiro = new RandomAccessFile(pdf.toFile(), "rw")) {
            ficheiro.setLength(RegistoFaturaService.LIMITE_PDF + 1);
        }
        assertTrue(assertThrows(IllegalArgumentException.class, () -> LeituraFatura.lerParaAnexar(pdf))
                .getMessage().contains("10 MB"));
        Files.writeString(pdf, "%PDF-1.7 ficheiro truncado");
        assertThrows(IllegalArgumentException.class, () -> LeituraFatura.lerParaAnexar(pdf));
        assertTrue(LeituraFatura.lerFatura(pdf).isManual());
    }

    @Test
    void conservaOCorpoDoPdfMesmoSeOOriginalDesaparecer(@TempDir Path pasta) throws Exception {
        Path pdf = FaturaPdfTeste.criar(pasta, "Servicos");
        byte[] esperado = Files.readAllBytes(pdf);
        var anexo = LeituraFatura.lerParaAnexar(pdf).getAnexo();
        Files.delete(pdf);
        anexo.conteudo()[0] = 0;
        assertEquals(pdf.getFileName().toString(), anexo.nome());
        assertArrayEquals(esperado, anexo.conteudo());
    }

    private Rascunho compraPreenchida(Path pasta) throws Exception {
        Rubrica rubrica = new Rubrica("Alimentação", new TipoRubrica(1L, TipoRubrica.GASTO, "Despesas"));
        ReferenciaPdf guardado = new ReferenciaPdf(9L, "original.pdf", "bd:pdf");
        var novo = LeituraFatura.lerParaAnexar(FaturaPdfTeste.criar(pasta, "Compra")).getAnexo();
        return new Rascunho(null, null, TipoRubrica.GASTO, rubrica,
                "Compras", "5,25", "Café Central", "14/04/2026", true, false, "Divisão igual",
                MovimentosController.SEM_REPETICAO, "", new FornecedorView.Dados("503630330", "Loja", "47191"),
                novo, guardado, "Nota pessoal", false, false, null);
    }

    @Test
    void faturaIncompletaNaoRecuperaDadosManuaisAntigos(@TempDir Path pasta) throws Exception {
        Rascunho dados = compraPreenchida(pasta);
        Rascunho revisto = dados.aplicarFatura("", "", "", false, "503630330", null);

        assertTrue(revisto.fornecedor().vazio());
        assertEquals("", revisto.nomeComercial());
        assertEquals("", revisto.descricao());
        assertNull(revisto.rubrica());
        assertEquals("", revisto.valor());
        assertEquals("", revisto.data());
        assertEquals("Nota pessoal", revisto.nota());
        assertTrue(revisto.necessaria());
        assertEquals(dados.pdf(), revisto.pdf());
        assertEquals(dados.pdfOriginal(), revisto.pdfOriginal());
    }

    @Test
    void mesmoNifExigeNovaClassificacaoEPreservaCorrecoesDaPrevia(@TempDir Path pasta) throws Exception {
        Rascunho dados = compraPreenchida(pasta);
        Rascunho revisto = dados.aplicarFatura("Reparação", "25,00", "10/09/2026", true,
                dados.fornecedor().nif(), "Serviços");

        assertNull(revisto.rubrica());
        assertEquals("", revisto.nomeComercial());
        assertEquals(new FornecedorView.Dados("503630330", "", ""), revisto.fornecedor());
        assertTrue(revisto.consultarNif());
        assertEquals("Reparação", revisto.descricao());
        assertEquals("25,00", revisto.valor());
        assertEquals("10/09/2026", revisto.data());
        assertEquals("Serviços", revisto.indicioRubrica());
    }

    @Test
    void soAbreUmaReferenciaLocalCompativelComOPdf(@TempDir Path pasta) throws IOException {
        Path pdf = pasta.resolve("fatura.pdf");
        ReferenciaPdf referencia = new ReferenciaPdf(1L, "fatura.pdf", pdf.toString());
        assertNull(DocumentoView.caminhoLocal(referencia));
        assertNull(DocumentoView.caminhoLocal(new ReferenciaPdf(1L, "fatura.pdf", "fatura.pdf")));

        try (PDDocument documento = new PDDocument()) {
            documento.addPage(new PDPage());
            documento.save(pdf.toFile());
        }
        assertEquals(pdf, DocumentoView.caminhoLocal(referencia));
        assertNull(DocumentoView.caminhoLocal(new ReferenciaPdf(1L, "outra.pdf", pdf.toString())));
        Files.writeString(pdf, "Texto sem cabeçalho PDF");
        assertNull(DocumentoView.caminhoLocal(referencia));
    }
}
