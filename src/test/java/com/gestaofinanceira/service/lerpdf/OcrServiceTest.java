package com.gestaofinanceira.service.lerpdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários JUnit 5 para {@link OcrService} (D13 · PK3 · UC18).
 */
class OcrServiceTest {

    @Test
    void distingueEmissaoDeVencimentoEPagamento() {
        var emissao = LocalDate.of(2026, 12, 16);
        assertEquals(emissao, OcrService.procurarData("Data de vencimento: 16/01/2027\nData de emissão: 16/12/2026"));
        assertEquals(emissao, OcrService.procurarData("Vencimento 16/01/2027 | Emissão 2026-12-16"));
        assertEquals(emissao, OcrService.procurarData("Emissão 16-12-2026   Data limite: 16-01-2027"));
        assertNull(OcrService.procurarData("Data limite de pagamento: 16/01/2027"));
        assertNull(OcrService.procurarData("Data de vencimento\n16/01/2027"));
        assertEquals(emissao, OcrService.procurarData("Entrega 15/12/2026\nEmissão\n2026-12-16"));
    }

    @Test
    void soPreencheTotaisEmEuros() {
        var servico = new OcrService(pdf -> "", pdf -> "");
        for (String texto : java.util.List.of("Currency: USD\nTotal 23,45", "USD\nTotal 23,45", "Total 23,45 USD", "Total £23.45", "Total CHF 23,45",
                "Moeda: BRL\nTotal 23,45", "Total 23,45 € / $25.00")) {
            var leitura = servico.interpretar(texto, LeituraFatura.ORIGEM_OCR);
            assertTrue(leitura.isMoedaEstrangeira(), texto);
            assertNull(leitura.getTotal());
        }
        assertEquals(new BigDecimal("23.45"), servico.interpretar("Total 23,45 EUR",
                LeituraFatura.ORIGEM_DIGITAL).getTotal());
    }

    @Test
    @DisplayName("Caso PR #38: quando NIF Cliente aparece antes de NIPC Fornecedor, devolve o NIF do fornecedor")
    void prefereFornecedorMesmoQuandoClienteApareceAntes() {
        String texto = "Supermercado Exemplo\n"
                + "NIF Cliente: 501964843\n"
                + "NIPC Fornecedor: 245190457\n"
                + "Data: 12-04-2026\n"
                + "TOTAL A PAGAR: 23,45 €";

        assertEquals("245190457", OcrService.procurarNif(texto));

        OcrService service = new OcrService(p -> texto, p -> "");
        LeituraFatura leitura = service.lerFatura(Path.of("fatura.pdf"));
        assertEquals(LeituraFatura.ORIGEM_DIGITAL, leitura.getOrigem());
        assertEquals("245190457", leitura.getNif());
        assertEquals(LocalDate.of(2026, 4, 12), leitura.getData());
        assertEquals(new BigDecimal("23.45"), leitura.getTotal());
        assertEquals("Supermercado Exemplo", leitura.getNomeComercial());
    }

    @Test
    @DisplayName("Distingue cliente e fornecedor na mesma linha separada por delimitador")
    void distingueClienteEFornecedorNaMesmaLinha() {
        String texto = "NIF Cliente: 501964843 | NIPC Fornecedor: 245190457";

        assertEquals("245190457", OcrService.procurarNif(texto));
    }

    @Test
    @DisplayName("Reconhece secções separadas de Adquirente/Cliente e Emitente/Fornecedor")
    void reconheceSeccoesSeparadasDeClienteEEmitente() {
        String texto = "Adquirente:\n"
                + "Maria Silva\n"
                + "Contribuinte: 501 964 843\n"
                + "\n"
                + "Emitente:\n"
                + "Padaria Central, Lda.\n"
                + "NIF: PT 245 190 457\n"
                + "Data emissão: 2026-04-15\n"
                + "Total: 8,90 €";

        assertEquals("245190457", OcrService.procurarNif(texto));
    }

    @Test
    @DisplayName("Caso ambíguo sem rótulo deixa NIF por confirmar (null)")
    void nifSemRotuloFicaPorConfirmar() {
        String textoUmNif = "Padaria Central\n"
                + "NIF: 501964843\n"
                + "Data: 10/04/2026\n"
                + "Total: 12,50 €";
        String textoDoisNifs = "Fatura Simplificada\n"
                + "NIF: 501964843\n"
                + "NIF: 245190457\n"
                + "Total: 12,50 €";

        assertNull(OcrService.procurarNif(textoUmNif));
        assertNull(OcrService.procurarNif(textoDoisNifs));
    }

    @Test
    @DisplayName("Quando existe apenas NIF de cliente ou adquirente, deixa NIF por confirmar (null)")
    void apenasNifDeClienteFicaPorConfirmar() {
        String textoCliente = "Café Central\n"
                + "NIF Cliente: 501964843\n"
                + "Data: 10/04/2026\n"
                + "Total: 4,20 €";
        String textoAdquirente = "Destinatário:\n"
                + "João Costa\n"
                + "NIF: 501964843\n"
                + "Total: 4,20 €";

        assertNull(OcrService.procurarNif(textoCliente));
        assertNull(OcrService.procurarNif(textoAdquirente));
    }

    @Test
    @DisplayName("Múltiplos NIF de fornecedor distintos são ambíguos e ficam por confirmar (null)")
    void multiplosNifsDeFornecedorDistintosFicamPorConfirmar() {
        String texto = "NIPC Fornecedor: 245190457\n"
                + "NIF Emitente: 501964843";

        assertNull(OcrService.procurarNif(texto));
    }

    @Test
    @DisplayName("Layout de 2 colunas nunca devolve NIF do cliente por contexto à direita")
    void layoutDuasColunasNuncaDevolveNifCliente() {
        String duasColunasComSegundoNif = "Cliente:\n"
                + "NIF: 501964843   Emitente: Padaria Central\n"
                + "NIF: 245190457";
        String duasColunasSemSegundoNif = "Cliente:\n"
                + "NIF: 501964843   Emitente: Padaria Central";
        String colunaDireitaFaturadoPor = "NIF: 501964843   Faturado por: Empresa X";
        String conflitoContextoAnteriorESufixo = "Cliente:\n"
                + "João Silva\n"
                + "NIF: 501964843 (Fornecedor)";

        assertEquals("245190457", OcrService.procurarNif(duasColunasComSegundoNif));
        assertNull(OcrService.procurarNif(duasColunasSemSegundoNif));
        assertNull(OcrService.procurarNif(colunaDireitaFaturadoPor));
        assertNull(OcrService.procurarNif(conflitoContextoAnteriorESufixo));

        // Sufixos imediatos que qualificam o próprio NIF continuam a ser aceites sem conflito
        assertEquals("245190457", OcrService.procurarNif("NIF: 245190457 (Fornecedor)"));
        assertEquals("245190457", OcrService.procurarNif("NIF: 245190457 - Emitente"));
    }

    @Test
    @DisplayName("Linha em branco após Emitente interrompe o contexto de secção")
    void linhaEmBrancoInterrompeContextoDeSeccao() {
        String texto = "Emitente:\n"
                + "Padaria Central\n"
                + "\n"
                + "João Silva\n"
                + "NIF: 501964843";

        assertNull(OcrService.procurarNif(texto));
    }

    @Test
    @DisplayName("Reconhece NIF de fornecedor após bloco de morada completa com 3 linhas")
    void reconheceMoradaDeTresLinhasSobEmitente() {
        String texto = "Emitente:\n"
                + "Padaria Central\n"
                + "Rua A, 1\n"
                + "1000-001 Lisboa\n"
                + "NIF: 245190457";

        assertEquals("245190457", OcrService.procurarNif(texto));
    }

    @Test
    @DisplayName("Aceita o mesmo NIF de fornecedor repetido e formatos com pontos e hífens")
    void aceitaMesmoNifRepetidoESeparadoresPontoHifen() {
        String repetido = "NIPC Fornecedor: 245190457\n"
                + "Emitente NIF: PT 245 190 457";
        String comPontos = "NIF Fornecedor: 245.190.457";
        String comHifens = "NIF Fornecedor: 245-190-457";

        assertEquals("245190457", OcrService.procurarNif(repetido));
        assertEquals("245190457", OcrService.procurarNif(comPontos));
        assertEquals("245190457", OcrService.procurarNif(comHifens));
    }

    @Test
    @DisplayName("Rejeita NIFs estrangeiros, falsos positivos de outros campos, dígito inválido e 000000000")
    void rejeitaEstrangeirosFalsosPositivosEInvalidos() {
        assertNull(OcrService.procurarNif("NIF Fornecedor: ES245190457"));
        assertNull(OcrService.procurarNif("NIF Fornecedor: FR501964843"));
        assertNull(OcrService.procurarNif("NIF Fornecedor: --- Tel: 912345678"));
        assertNull(OcrService.procurarNif("Contribuinte Fornecedor (isento) Ref: 245190457"));
        assertNull(OcrService.procurarNif("NIPC Fornecedor: 245190458"));
        assertNull(OcrService.procurarNif("NIPC Fornecedor: 000000000"));
    }

    @Test
    @DisplayName("procurarTotal aceita IVA incluído e rejeita truncagem de 3 casas decimais e valores negativos")
    void procurarTotalCasosLimite() {
        String ivaIncluido = "Subtotal: 19,07 €\n"
                + "Total de IVA: 4,38 €\n"
                + "Total (IVA incluído): 23,45 €";
        assertEquals(new BigDecimal("23.45"), OcrService.procurarTotal(ivaIncluido));

        assertNull(OcrService.procurarTotal("Valor IVA: 4,38 €\nTotal IVA: 4,38 €"));
        assertNull(OcrService.procurarTotal("Total: 12,345"));
        assertNull(OcrService.procurarTotal("Total: -23,45 €"));
        assertNull(OcrService.procurarTotal("Total: - 23,45 €"));
    }

    @Test
    @DisplayName("PDF digital com texto suficiente não recorre ao OCR")
    void pdfDigitalNaoChamaOcr() {
        AtomicBoolean ocrChamado = new AtomicBoolean(false);
        String textoDigital = "Mercearia Bairro\n"
                + "NIF Fornecedor: 245190457\n"
                + "Data: 05/04/2026\n"
                + "Subtotal: 10,00 €\n"
                + "Total IVA: 2,30 €\n"
                + "Total a pagar: 12,30 €";

        OcrService service = new OcrService(
                p -> textoDigital,
                p -> {
                    ocrChamado.set(true);
                    return "";
                });

        LeituraFatura leitura = service.lerFatura(Path.of("fatura_digital.pdf"));
        assertFalse(ocrChamado.get());
        assertEquals(LeituraFatura.ORIGEM_DIGITAL, leitura.getOrigem());
        assertFalse(leitura.isManual());
        assertTrue(leitura.isCompleta());
        assertEquals("245190457", leitura.getNif());
        assertEquals(new BigDecimal("12.30"), leitura.getTotal());
    }

    @Test
    @DisplayName("PDF digitalizado (sem texto digital) usa fallback para OCR")
    void pdfDigitalizadoRecorreAoOcr() {
        String textoOcr = "Farmácia Saúde\n"
                + "Emitente NIF: 245190457\n"
                + "Data: 2026-04-08\n"
                + "TOTAL 19,95 EUR";

        OcrService service = new OcrService(p -> "   ", p -> textoOcr);
        LeituraFatura leitura = service.lerFatura(Path.of("fatura_scan.pdf"));

        assertEquals(LeituraFatura.ORIGEM_OCR, leitura.getOrigem());
        assertFalse(leitura.isManual());
        assertEquals("245190457", leitura.getNif());
        assertEquals(LocalDate.of(2026, 4, 8), leitura.getData());
        assertEquals(new BigDecimal("19.95"), leitura.getTotal());
    }

    @Test
    @DisplayName("Falha na leitura digital e no OCR devolve alternativa manual vazia")
    void falhaDigitalEOcrDevolveAlternativaManual() {
        OcrService service = new OcrService(
                p -> {
                    throw new IllegalStateException("PDF corrompido");
                },
                p -> {
                    throw new IllegalStateException("OCR indisponível");
                });

        LeituraFatura leitura = service.lerFatura(Path.of("ilegivel.pdf"));
        assertEquals(LeituraFatura.ORIGEM_MANUAL, leitura.getOrigem());
        assertTrue(leitura.isManual());
        assertFalse(leitura.isCompleta());
        assertNull(leitura.getNif());
        assertNull(leitura.getData());
        assertNull(leitura.getTotal());
        assertNull(leitura.getNomeComercial());
    }

    @Test
    @DisplayName("Rejeita ficheiro nulo ou que não seja PDF")
    void rejeitaFicheiroInvalido() {
        OcrService service = new OcrService(p -> "", p -> "");

        assertThrows(IllegalArgumentException.class, () -> service.lerFatura(null));
        assertThrows(IllegalArgumentException.class, () -> service.lerFatura(Path.of("fatura.png")));
        assertThrows(IllegalArgumentException.class, () -> new OcrService(null, p -> ""));
        assertThrows(IllegalArgumentException.class, () -> new OcrService(p -> "", null));
    }

    @Test
    void distingueMatriculaDaLojaDoNifDoCliente() {
        String cabecalho = "Loja SA\nRegistada CRC Porto sob nº 509442013\nNIF: PT509442013\n";
        assertEquals("509442013", OcrService.procurarNif(cabecalho + "Fatura Original\nCliente: Exemplo\nNIF: PT501964843"));
        assertNull(OcrService.procurarNif("Cliente:\n" + cabecalho));
        assertNull(OcrService.procurarNif(cabecalho.replace("nº 509442013", "nº 501964843")));
    }

    @Test
    void leNifComPontuacaoOuEmDuasLinhasSemConfundirCliente() {
        assertEquals("509442013", OcrService.procurarNif("N.I.F. do emitente:\nPT 509\u00a0442\u202f013"));
        assertEquals("509442013", OcrService.procurarNif("Fornecedor N.I.P.C.: 509442013\nCliente NIF:\n501964843"));
        assertNull(OcrService.procurarNif("Cliente N.I.F.:\n509442013"));
        assertNull(OcrService.procurarNif("Emitente NIF:\n509442013\nFornecedor NIPC:\n501964843"));
    }

    @Test
    void aceitaQuebrasDentroDoNumeroEBlocoLongo() {
        String nif = "509442013";
        for (int i = 1; i < nif.length(); i++) {
            assertEquals(nif, OcrService.procurarNif("NIF do fornecedor: "
                    + nif.substring(0, i) + "\n" + nif.substring(i)));
        }
        assertEquals(nif, OcrService.procurarNif("Emitente\nLoja\nRua\nPorto\nPortugal\nEmail\nNIF: 509442013"));
        assertNull(OcrService.procurarNif("Fornecedor NIF: 509\n\n442013"));
        assertNull(OcrService.procurarNif("Fornecedor NIF: 509\n442014"));
    }

    @Test
    void sugereSemConsultarEExcluiOCliente() {
        var servico = new OcrService(p -> "", p -> "");
        var proposta = servico.interpretar("Loja Lda\nNIF: 509442013\nNIF Cliente: 501964843",
                LeituraFatura.ORIGEM_DIGITAL);
        assertNull(proposta.getNif());
        assertEquals(java.util.List.of("509442013"), proposta.getNifsPorConfirmar());
        var conflito = servico.interpretar("Fornecedor NIF: 509442013\nEmitente NIF: 501964843",
                LeituraFatura.ORIGEM_DIGITAL);
        assertNull(conflito.getNif());
        assertEquals(2, conflito.getNifsPorConfirmar().size());
        var cliente = servico.interpretar("Cliente NIF: 509\n442013", LeituraFatura.ORIGEM_DIGITAL);
        assertNull(cliente.getNif());
        assertTrue(cliente.getNifsPorConfirmar().isEmpty());
    }

    @Test
    void ocrComplementarNaoSubstituiTotalNemConfirmaSozinho() {
        var leitura = new OcrService(p -> "Total: 12,50 EUR",
                p -> "NIF do fornecedor: 509442013\nTotal: 90,00 EUR").lerFatura(Path.of("misto.pdf"));
        assertEquals(new BigDecimal("12.50"), leitura.getTotal());
        assertNull(leitura.getNif());
        assertEquals(java.util.List.of("509442013"), leitura.getNifsPorConfirmar());
    }

    @Test
    void imagemCompletaDataOuTotalSemTrocarValoresDigitais() {
        var leitura = new OcrService(p -> "NIF do fornecedor: 509442013\nData: 10/03/2026",
                p -> "Data: 01/01/2026\nTotal: 25,50 EUR").lerFatura(Path.of("misto.pdf"));
        assertEquals(java.time.LocalDate.of(2026, 3, 10), leitura.getData());
        assertEquals(new BigDecimal("25.50"), leitura.getTotal());
        var outra = new OcrService(p -> "NIF do fornecedor: 509442013\nTotal: 20,00 EUR",
                p -> "Data: 10/03/2026\nTotal: 90,00 EUR").lerFatura(Path.of("misto.pdf"));
        assertEquals(leitura.getData(), outra.getData());
        assertEquals(new BigDecimal("20.00"), outra.getTotal());
    }
}
