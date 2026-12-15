package com.gestaofinanceira.service.lerpdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários JUnit 5 para {@link RegistoFaturaService} (D13 · PK3 · UC18/UC19).
 */
class RegistoFaturaServiceTest {

    private RegistoFaturaService registoService;
    private Utilizador utilizador;
    private Agregado agregado;
    private Rubrica rubricaAlimentacao;

    @BeforeEach
    void preparar() {
        registoService = new RegistoFaturaService();
        TipoUtilizador tipoAdulto = new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", true);
        utilizador = new Utilizador(tipoAdulto, "Ana Silva", "ana@exemplo.pt", "hashSeguro123");
        agregado = new Agregado("Casa Silva");
        TipoRubrica tipoDespesa = new TipoRubrica(1L, TipoRubrica.GASTO, "Rubrica de despesas");
        rubricaAlimentacao = new Rubrica("Alimentação", tipoDespesa);
    }

    @Test
    @DisplayName("Confirmação antes de gravar: leitura OCR é apenas proposta e só confirmar guarda movimento e PDF")
    void confirmacaoAntesDeGravar() {
        String textoFatura = "Café Central\n"
                + "NIF Cliente: 501964843\n"
                + "NIPC Fornecedor: 245190457\n"
                + "Data: 14/04/2026\n"
                + "Total: 15,80 €";
        OcrService ocrService = new OcrService(p -> textoFatura, p -> "");
        List<Movimento> movimentos = new ArrayList<>();
        List<DocumentoPdf> documentos = new ArrayList<>();

        LeituraFatura proposta = ocrService.lerFatura(Path.of("fatura_cafe.pdf"));
        assertTrue(movimentos.isEmpty());
        assertTrue(documentos.isEmpty());

        // O utilizador revê e pode ajustar o nome comercial antes de confirmar
        proposta.setNomeComercial("Café Central - Baixa");
        Fornecedor fornecedor = new Fornecedor("245190457", "Café Central, Lda.", "56301");
        fornecedor.validarPelaApi();

        DocumentoPdf doc = registoService.confirmar(
                proposta, utilizador, agregado, rubricaAlimentacao, fornecedor,
                "Pequeno-almoço", true, "fatura_cafe.pdf", "/faturas/2026/fatura_cafe.pdf",
                movimentos, documentos);

        assertEquals(1, movimentos.size());
        assertEquals(1, documentos.size());
        Movimento gravado = doc.getMovimento();
        assertNotNull(gravado);
        assertSame(movimentos.get(0), gravado);
        assertSame(fornecedor, gravado.getFornecedor());
        assertEquals("Café Central - Baixa", gravado.getNomeComercial());
        assertEquals(new BigDecimal("15.80"), gravado.getValor());
        assertEquals(LocalDate.of(2026, 4, 14), gravado.getDataDocumento());
    }

    @Test
    @DisplayName("Alternativa manual permite preencher dados e confirmar sem fornecedor (fornecedor opcional)")
    void alternativaManualSemFornecedor() {
        LeituraFatura manual = new LeituraFatura(LeituraFatura.ORIGEM_MANUAL);
        List<Movimento> movimentos = new ArrayList<>();
        List<DocumentoPdf> documentos = new ArrayList<>();

        // Sem data/total ainda não deixa confirmar
        assertThrows(IllegalArgumentException.class, () -> registoService.confirmar(
                manual, utilizador, agregado, rubricaAlimentacao, null,
                "Compra na feira", true, "recibo.pdf", "/faturas/recibo.pdf",
                movimentos, documentos));
        assertTrue(movimentos.isEmpty());
        assertTrue(documentos.isEmpty());

        manual.setData(LocalDate.of(2026, 4, 16));
        manual.setTotal(new BigDecimal("9.50"));
        manual.setNomeComercial("Banca da Fruta");

        DocumentoPdf doc = registoService.confirmar(
                manual, utilizador, agregado, rubricaAlimentacao, null,
                "Compra na feira", true, "recibo.pdf", "/faturas/recibo.pdf",
                movimentos, documentos);

        assertEquals(1, movimentos.size());
        assertEquals(1, documentos.size());
        assertNull(doc.getMovimento().getFornecedor());
        assertEquals("Banca da Fruta", doc.getMovimento().getNomeComercial());
    }

    @Test
    @DisplayName("Documento PDF é único por movimento (anexarDocumento rejeita duplicado por referência e por ID)")
    void documentoPdfUnicoPorMovimento() {
        Movimento mov1 = new Movimento(utilizador, agregado, rubricaAlimentacao,
                new BigDecimal("20.00"), LocalDate.of(2026, 4, 10), "Compras", true);
        mov1.setId(10L);
        List<DocumentoPdf> documentos = new ArrayList<>();

        DocumentoPdf primeiro = registoService.anexarDocumento(mov1, "f1.pdf", "/docs/f1.pdf", documentos);
        assertEquals(1, documentos.size());
        assertSame(mov1, primeiro.getMovimento());

        // Mesmo objeto
        assertThrows(IllegalStateException.class,
                () -> registoService.anexarDocumento(mov1, "f2.pdf", "/docs/f2.pdf", documentos));

        // Outra instância com o mesmo ID
        Movimento copiaComMesmoId = new Movimento(utilizador, agregado, rubricaAlimentacao,
                new BigDecimal("20.00"), LocalDate.of(2026, 4, 10), "Compras", true);
        copiaComMesmoId.setId(10L);
        assertThrows(IllegalStateException.class,
                () -> registoService.anexarDocumento(copiaComMesmoId, "f2.pdf", "/docs/f2.pdf", documentos));
        assertEquals(1, documentos.size());
    }

    @Test
    @DisplayName("confirmar é atómico: se falhar a adição do documento PDF, o movimento é removido")
    void confirmarAtomicoSeDocumentoFalhar() {
        LeituraFatura leitura = new LeituraFatura(LeituraFatura.ORIGEM_MANUAL);
        leitura.setData(LocalDate.of(2026, 4, 10));
        leitura.setTotal(new BigDecimal("30.00"));

        List<Movimento> movimentos = new ArrayList<>();
        List<DocumentoPdf> documentosQueFalham = new AbstractList<>() {
            @Override
            public DocumentoPdf get(int index) {
                throw new IndexOutOfBoundsException();
            }

            @Override
            public int size() {
                return 0;
            }

            @Override
            public boolean add(DocumentoPdf documentoPdf) {
                throw new IllegalStateException("Falha simulada ao gravar documento");
            }
        };

        assertThrows(IllegalStateException.class, () -> registoService.confirmar(
                leitura, utilizador, agregado, rubricaAlimentacao, null,
                "Teste atomicidade", true, "doc.pdf", "/docs/doc.pdf",
                movimentos, documentosQueFalham));
        assertTrue(movimentos.isEmpty(), "O movimento deve ser retirado se o documento falhar.");
    }

    @Test
    @DisplayName("Rejeita fornecedor cujo NIF não coincide com o NIF da leitura")
    void rejeitaFornecedorComNifDiferenteDaLeitura() {
        LeituraFatura leitura = new LeituraFatura(LeituraFatura.ORIGEM_DIGITAL);
        leitura.setNif("245190457");
        leitura.setData(LocalDate.of(2026, 4, 10));
        leitura.setTotal(new BigDecimal("12.00"));

        Fornecedor outroFornecedor = new Fornecedor("501964843", "Outra Empresa", "47111");
        List<Movimento> movimentos = new ArrayList<>();
        List<DocumentoPdf> documentos = new ArrayList<>();

        assertThrows(IllegalArgumentException.class, () -> registoService.confirmar(
                leitura, utilizador, agregado, rubricaAlimentacao, outroFornecedor,
                "Despesa", true, "doc.pdf", "/docs/doc.pdf",
                movimentos, documentos));
        assertTrue(movimentos.isEmpty());
        assertTrue(documentos.isEmpty());
    }

    @Test
    @DisplayName("ultimoMovimentoDoFornecedor devolve o movimento ativo mais recente e ignora movimentos com data nula")
    void ultimoMovimentoDoFornecedorDevolveMaisRecenteAtivo() {
        Fornecedor fornecedor = new Fornecedor("245190457", "Supermercado, S.A.", "47111");
        Movimento semData = new Movimento();
        semData.setFornecedor(fornecedor);

        Movimento antigo = new Movimento(utilizador, agregado, rubricaAlimentacao,
                new BigDecimal("10.00"), LocalDate.of(2026, 3, 1), "Antigo", true);
        antigo.setFornecedor(fornecedor);

        Movimento recente = new Movimento(utilizador, agregado, rubricaAlimentacao,
                new BigDecimal("25.00"), LocalDate.of(2026, 4, 10), "Recente", false);
        recente.setFornecedor(fornecedor);

        Movimento inativoMaisRecente = new Movimento(utilizador, agregado, rubricaAlimentacao,
                new BigDecimal("50.00"), LocalDate.of(2026, 4, 20), "Inativo", true);
        inativoMaisRecente.setFornecedor(fornecedor);
        inativoMaisRecente.setAtivo(false);

        Movimento encontrado = registoService.ultimoMovimentoDoFornecedor(
                fornecedor, List.of(semData, antigo, recente, inativoMaisRecente));
        assertSame(recente, encontrado);
        assertNull(registoService.ultimoMovimentoDoFornecedor(fornecedor, List.of(semData)));
    }

    @Test
    @DisplayName("confirmar rejeita Fornecedor inválido passado diretamente sem alterar listas")
    void confirmarRejeitaFornecedorInvalidoPassadoDiretamente() {
        LeituraFatura leitura = new LeituraFatura(LeituraFatura.ORIGEM_MANUAL);
        leitura.setData(LocalDate.of(2026, 4, 10));
        leitura.setTotal(new BigDecimal("18.50"));

        Fornecedor denominacaoLonga = new Fornecedor("245190457", "D".repeat(256), "47111");
        Fornecedor caeLongo = new Fornecedor("245190457", "Empresa", "1".repeat(11));
        Fornecedor nifLongo = new Fornecedor("A".repeat(21), "Empresa", "47111");
        Fornecedor nifZeros = new Fornecedor("000000000", "Empresa", "47111");

        List<Movimento> movimentos = new ArrayList<>();
        List<DocumentoPdf> documentos = new ArrayList<>();

        for (Fornecedor invalido : List.of(denominacaoLonga, caeLongo, nifLongo, nifZeros)) {
            assertThrows(IllegalArgumentException.class, () -> registoService.confirmar(
                    leitura, utilizador, agregado, rubricaAlimentacao, invalido,
                    "Compra", true, "fatura.pdf", "/docs/fatura.pdf",
                    movimentos, documentos));
        }
        assertTrue(movimentos.isEmpty());
        assertTrue(documentos.isEmpty());
    }

    @Test
    @DisplayName("DocumentoPdf respeita os limites SQL 255 (nomeFicheiro) e 500 (caminho) de forma atómica")
    void documentoPdfRespeitaLimitesSql() {
        LeituraFatura leitura = new LeituraFatura(LeituraFatura.ORIGEM_MANUAL);
        leitura.setData(LocalDate.of(2026, 4, 10));
        leitura.setTotal(new BigDecimal("22.00"));

        String nome255 = "f".repeat(251) + ".pdf";
        String nome256 = "f".repeat(252) + ".pdf";
        String caminho500 = "/" + "a".repeat(499);
        String caminho501 = "/" + "a".repeat(500);

        List<Movimento> movimentos = new ArrayList<>();
        List<DocumentoPdf> documentos = new ArrayList<>();

        assertThrows(IllegalArgumentException.class, () -> registoService.confirmar(
                leitura, utilizador, agregado, rubricaAlimentacao, null,
                "Compra", true, nome256, caminho500, movimentos, documentos));
        assertThrows(IllegalArgumentException.class, () -> registoService.confirmar(
                leitura, utilizador, agregado, rubricaAlimentacao, null,
                "Compra", true, nome255, caminho501, movimentos, documentos));
        assertTrue(movimentos.isEmpty());
        assertTrue(documentos.isEmpty());

        DocumentoPdf valido = registoService.confirmar(
                leitura, utilizador, agregado, rubricaAlimentacao, null,
                "Compra", true, nome255, caminho500, movimentos, documentos);
        assertEquals(nome255, valido.getNomeFicheiro());
        assertEquals(caminho500, valido.getCaminho());
        assertEquals(1, movimentos.size());
        assertEquals(1, documentos.size());
    }
}
