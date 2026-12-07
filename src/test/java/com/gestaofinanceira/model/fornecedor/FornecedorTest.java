package com.gestaofinanceira.model.fornecedor;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FornecedorTest {
    @Test
    void alteracaoDoNifInvalidaConfirmacaoManual() {
        Fornecedor fornecedor = new Fornecedor("ES123", "Empresa", "123");
        fornecedor.validarManualmente(7);
        fornecedor.setNif("ES456");
        assertFalse(fornecedor.isValidado());
        assertNull(fornecedor.getValidadoPorId());
    }

    @Test
    void mesmoNifNormalizadoPreservaConfirmacaoManual() {
        Fornecedor fornecedor = new Fornecedor(1, "ES123", "Empresa", "123", true, 7, true);
        fornecedor.setNif("ES 123");
        assertTrue(fornecedor.isValidadoManualmente());
        assertEquals(Integer.valueOf(7), fornecedor.getValidadoPorId());
    }

    @Test
    void removerNifInvalidaConfirmacaoDaApi() {
        Fornecedor fornecedor = new Fornecedor("ES123", "Empresa", "123");
        fornecedor.validarPelaApi();
        fornecedor.setNif(null);
        assertFalse(fornecedor.isValidado());
        assertNull(fornecedor.getNif());
    }
}
