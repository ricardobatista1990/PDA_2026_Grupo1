package com.gestaofinanceira.service.validarnif;

import com.gestaofinanceira.model.fornecedor.Fornecedor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes unitários JUnit 5 para {@link NifService} (D13 · PK3 · UC19).
 */
class NifServiceTest {

    @Test
    @DisplayName("Caso PR #38: criarManual rejeita NIF 21, denominação 256 e CAE 11 sem alterar a lista")
    void criarManualRejeitaLimitesExcedidosDeFormaAtomica() {
        NifService service = new NifService(null);
        List<Fornecedor> fornecedores = new ArrayList<>();

        String nif21 = "A".repeat(21);
        String denominacao256 = "D".repeat(256);
        String cae11 = "1".repeat(11);

        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual(nif21, denominacao256, cae11, fornecedores));
        assertTrue(fornecedores.isEmpty(), "A lista não pode ser alterada quando a validação falha.");

        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual(nif21, "Empresa Válida", "47111", fornecedores));
        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("ESB12345678", denominacao256, "47111", fornecedores));
        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("ESB12345678", "Empresa Válida", cae11, fornecedores));
        assertTrue(fornecedores.isEmpty(), "Nenhuma falha individual pode acrescentar fornecedores à lista.");
    }

    @Test
    @DisplayName("Limites exatos do modelo/SQL (20, 255, 10) são aceites e 21, 256, 11 rejeitados")
    void limitesExatosModeloSql() throws Exception {
        NifService service = new NifService(null);
        List<Fornecedor> fornecedores = new ArrayList<>();

        String nif20 = "ES" + "1".repeat(18); // 20 caracteres (estrangeiro)
        String denominacao255 = "D".repeat(255);
        String cae10 = "1".repeat(10);

        Fornecedor criado = service.criarManual(nif20, denominacao255, cae10, fornecedores);
        assertNotNull(criado);
        assertEquals(1, fornecedores.size());
        assertEquals(nif20, criado.getNif());
        assertEquals(denominacao255, criado.getDenominacao());
        assertEquals(cae10, criado.getCae());
        assertFalse(criado.isValidado());
        assertNull(criado.getValidadoPorId());
        criado.validar(); // deve passar sem lançar ValidacaoException

        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("ES" + "1".repeat(19), "Ok", "12345", fornecedores));
        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("FR12345678901", "X".repeat(256), "12345", fornecedores));
        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("FR12345678901", "Ok", "1".repeat(11), fornecedores));
        assertEquals(1, fornecedores.size());
    }

    @Test
    @DisplayName("Consulta API para NIF português novo valida pela API com validadoPorId nulo e usa cache depois")
    void obterFornecedorUsaApiECacheLocal() {
        AtomicInteger chamadasApi = new AtomicInteger(0);
        ConsultaNif api = nif -> {
            chamadasApi.incrementAndGet();
            return new ConsultaNif.DadosEmpresa("Modelo Continente Hipermercados, S.A.", "47111");
        };
        NifService service = new NifService(api);
        List<Fornecedor> fornecedores = new ArrayList<>();

        Fornecedor primeiro = service.obterFornecedor("PT 245 190 457", fornecedores);
        assertNotNull(primeiro);
        assertEquals("245190457", primeiro.getNif());
        assertEquals("Modelo Continente Hipermercados, S.A.", primeiro.getDenominacao());
        assertEquals("47111", primeiro.getCae());
        assertTrue(primeiro.isValidado());
        assertTrue(primeiro.isValidadoPelaApi());
        assertNull(primeiro.getValidadoPorId());
        assertEquals(1, chamadasApi.get());
        assertEquals(1, fornecedores.size());

        // Segunda consulta usa a cache sem gastar pedidos à API
        Fornecedor segundo = service.obterFornecedor("245190457", fornecedores);
        assertSame(primeiro, segundo);
        assertEquals(1, chamadasApi.get());
    }

    @Test
    @DisplayName("Alternativa manual: API em falha ou NIF estrangeiro devolvem null e permitem criarManual")
    void alternativaManualQuandoApiFalhaOuNifEstrangeiro() {
        NifService serviceApiEmBaixo = new NifService(nif -> {
            throw new RuntimeException("Sem ligação");
        });
        List<Fornecedor> fornecedores = new ArrayList<>();

        assertNull(serviceApiEmBaixo.obterFornecedor("245190457", fornecedores));
        assertTrue(fornecedores.isEmpty());

        Fornecedor manualPt = serviceApiEmBaixo.criarManual("245190457", "Fornecedor Manual, Lda.", "47111",
                fornecedores);
        assertFalse(manualPt.isValidado());
        assertNull(manualPt.getValidadoPorId());
        assertEquals(1, fornecedores.size());

        // NIF estrangeiro devolve null na consulta e é criado manualmente
        assertNull(serviceApiEmBaixo.obterFornecedor("ESB12345678", fornecedores));
        Fornecedor manualEstrangeiro = serviceApiEmBaixo.criarManual("ESB12345678", "Empresa Espanhola S.L.", "47910",
                fornecedores);
        assertFalse(manualEstrangeiro.isValidado());
        assertNull(manualEstrangeiro.getValidadoPorId());
        assertEquals(2, fornecedores.size());

        // validadoPorId continua opcional até um Administrador validar manualmente
        manualEstrangeiro.validarManualmente(7L);
        assertTrue(manualEstrangeiro.isValidadoManualmente());
        assertEquals(7L, manualEstrangeiro.getValidadoPorId());
    }

    @Test
    @DisplayName("Rejeita NIF português com dígito de controlo errado, 000000000 ou NIF > 20 caracteres")
    void rejeitaNifInvalido() {
        NifService service = new NifService(null);
        List<Fornecedor> fornecedores = new ArrayList<>();

        assertFalse(NifService.isNifPortuguesValido("000000000"));
        assertFalse(NifService.isNifPortuguesValido("245190458"));
        assertTrue(NifService.isNifPortuguesValido("PT 245 190 457"));

        assertThrows(IllegalArgumentException.class, () -> service.obterFornecedor("000000000", fornecedores));
        assertThrows(IllegalArgumentException.class, () -> service.obterFornecedor("245190458", fornecedores));
        assertThrows(IllegalArgumentException.class, () -> service.obterFornecedor("A".repeat(21), fornecedores));
        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("245190458", "Empresa", "47111", fornecedores));
        assertTrue(fornecedores.isEmpty());
    }

    @Test
    @DisplayName("Resposta da API fora dos limites SQL não é adicionada e cai para alternativa manual")
    void respostaApiForaLimitesNaoGuarda() {
        NifService service = new NifService(nif -> new ConsultaNif.DadosEmpresa("D".repeat(256), "47111"));
        List<Fornecedor> fornecedores = new ArrayList<>();

        assertNull(service.obterFornecedor("245190457", fornecedores));
        assertTrue(fornecedores.isEmpty());
    }

    @Test
    @DisplayName("Reutiliza e reativa fornecedor inativo existente sem duplicar NIF (UNIQUE)")
    void reutilizaEReativaFornecedorInativo() {
        NifService service = new NifService(null);
        List<Fornecedor> fornecedores = new ArrayList<>();
        Fornecedor inativo = new Fornecedor("245190457", "Empresa Antiga", "47111");
        inativo.setAtivo(false);
        fornecedores.add(inativo);

        Fornecedor reutilizado = service.criarManual("245190457", "Outro Nome", "47910", fornecedores);
        assertSame(inativo, reutilizado);
        assertTrue(reutilizado.isAtivo());
        assertEquals(1, fornecedores.size());
    }

    @Test
    @DisplayName("criarManual com dados inválidos para NIF inativo existente não reativa nem muta o registo")
    void criarManualInvalidoNaoReativaNemMutaFornecedorInativo() {
        NifService service = new NifService(null);
        List<Fornecedor> fornecedores = new ArrayList<>();
        Fornecedor inativo = new Fornecedor("245190457", "Empresa Antiga", "47111");
        inativo.setAtivo(false);
        fornecedores.add(inativo);

        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("245190457", "D".repeat(256), "47111", fornecedores));
        assertThrows(IllegalArgumentException.class,
                () -> service.criarManual("245190457", "Empresa Nova", "1".repeat(11), fornecedores));

        assertFalse(inativo.isAtivo(), "Falha de validação não pode reativar o fornecedor inativo.");
        assertEquals("Empresa Antiga", inativo.getDenominacao());
        assertEquals("47111", inativo.getCae());
        assertEquals(1, fornecedores.size());
    }
}
