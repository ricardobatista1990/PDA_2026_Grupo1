package com.gestaofinanceira.service.validarnif;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NifPtTest {
    private static final String NIF = "509442013";
    private static final String NOME = "Nexperience, Unipessoal, Lda";
    private static final String RESPOSTA = """
            {"result":"success","records":{"509442013":{"nif":509442013,
            "title":"Nexperience, Unipessoal, Lda","cae":["62010","63120","62020","46510"]}},
            "nif_validation":true,"is_nif":true}
            """;

    @Test
    void apenasEmpresasComNifValido() {
        assertTrue(NifPt.empresa("PT 509 442 013"));
        assertFalse(NifPt.empresa("245190457"));
        assertFalse(NifPt.empresa("509442014"));
        assertFalse(NifPt.empresa(null));
        assertThrows(IllegalArgumentException.class, () -> NifPt.consultar("245190457"));
    }

    @Test
    void aceitaEscolhaDeQualquerCaeDevolvido() {
        var empresa = NifPt.interpretar(NIF, RESPOSTA);
        assertEquals(NOME, empresa.nome());
        assertEquals(List.of("62010", "63120", "62020", "46510"), empresa.codigos());
        var fornecedor = empresa.confirmar(NIF, NOME, "62020");
        assertTrue(fornecedor.isValidado());
        assertNull(fornecedor.getValidadoPorId());
        assertEquals("62020", fornecedor.getCae());
        assertNull(empresa.confirmar(NIF, "Editado", "62020"));
        assertNull(empresa.confirmar(NIF, NOME, "00000"));
        assertNull(empresa.confirmar("501964843", NOME, "62020"));
    }

    @Test
    void aceitaCaeUnicoMasRecusaRespostasIncompletasOuDeOutraEmpresa() {
        String unico = RESPOSTA.replace("[\"62010\",\"63120\",\"62020\",\"46510\"]", "62010");
        assertEquals(List.of("62010"), NifPt.interpretar(NIF, unico).codigos());
        assertNull(NifPt.interpretar(NIF, unico.replace("62010", "null")));
        assertNull(NifPt.interpretar(NIF, unico.replace(":509442013", ":501964843")));
        assertNull(NifPt.interpretar(NIF, unico.replace("true", "false")));
        assertNull(NifPt.interpretar(NIF, "{\"result\":\"success\",\"records\":[]}"));
    }

    @Test
    void errosExternosNaoSaoReproduzidosNaInterface() {
        var erro = assertThrows(IllegalArgumentException.class, () -> NifPt.interpretar(NIF,
                "{\"result\":\"error\",\"message\":\"detalhe remoto\"}"));
        assertFalse(erro.getMessage().contains("detalhe remoto"));
        assertThrows(IllegalArgumentException.class, () -> NifPt.interpretar(NIF, "<html>"));
    }
}
