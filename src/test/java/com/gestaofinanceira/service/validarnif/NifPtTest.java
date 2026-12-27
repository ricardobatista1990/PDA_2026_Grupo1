package com.gestaofinanceira.service.validarnif;

import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.lerpdf.CategoriasCae;
import com.gestaofinanceira.service.lerpdf.CategoriasCae.Sugestao;
import com.gestaofinanceira.service.validarnif.NifPt.Empresa;

import java.util.List;

import org.junit.jupiter.api.Test;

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
        Empresa empresa = NifPt.interpretar(NIF, RESPOSTA);
        assertEquals(NOME, empresa.nome());
        assertEquals(List.of("62010", "63120", "62020", "46510"), empresa.codigos());
        Fornecedor fornecedor = empresa.confirmar(NIF, NOME, "62020");
        assertTrue(fornecedor.isValidado());
        assertNull(fornecedor.getValidadoPorId());
        assertEquals("62020", fornecedor.getCae());
        assertNull(empresa.confirmar(NIF, "Editado", "62020"));
        assertNull(empresa.confirmar(NIF, NOME, "00000"));
        assertNull(empresa.confirmar("501964843", NOME, "62020"));
    }

    @Test
    void aceitaCaeUnicoOuAusenteMasRecusaOutraEmpresa() {
        String unico = RESPOSTA.replace("[\"62010\",\"63120\",\"62020\",\"46510\"]", "62010");
        assertEquals(List.of("62010"), NifPt.interpretar(NIF, unico).codigos());
        Empresa parcial = NifPt.interpretar(NIF, unico.replace("62010", "null"));
        assertEquals(NOME, parcial.nome());
        assertTrue(parcial.caePrincipal().isEmpty());
        assertNull(parcial.confirmar(NIF, NOME, ""));
        assertNull(NifPt.interpretar(NIF, unico.replace(":509442013", ":501964843")));
        assertNull(NifPt.interpretar(NIF, unico.replace("true", "false")));
        assertNull(NifPt.interpretar(NIF, "{\"result\":\"success\",\"records\":[]}"));
    }

    @Test
    void distingueLimitePorMinutoDeOutrasRecusas() {
        assertThrows(NifPt.LimiteMinuto.class, () -> NifPt.interpretar(NIF,
                "{\"result\":\"error\",\"message\":\"Limit per minute reached. Please, try again later.\"}"));
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> NifPt.interpretar(NIF,
                "{\"result\":\"error\",\"message\":\"Invalid key\"}"));
        assertFalse(erro instanceof NifPt.LimiteMinuto);
    }

    @Test
    void errosExternosNaoSaoReproduzidosNaInterface() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> NifPt.interpretar(NIF,
                "{\"result\":\"error\",\"message\":\"detalhe remoto\"}"));
        assertFalse(erro.getMessage().contains("detalhe remoto"));
        assertThrows(IllegalArgumentException.class, () -> NifPt.interpretar(NIF, "<html>"));
    }

    @Test
    void identificaAtividadePrincipalAntesDeConsultarOCatalogo() {
        String resposta = RESPOSTA.replace("62010", "56111").replace("63120", "47730");
        assertEquals("56111", NifPt.interpretar(NIF, resposta).caePrincipal());
        String marcado = resposta.replace("\"cae\":", "\"cae_principal\":47730,\"cae\":");
        assertEquals("47730", NifPt.interpretar(NIF, marcado).caePrincipal());
    }

    @Test
    void identificaComprasPeloCodigoAntigoMesmoComAtividadesSecundarias() {
        Empresa empresa = NifPt.interpretar(NIF, RESPOSTA.replace("62010", "47191").replace("63120", "47540"));
        assertEquals("47191", empresa.caePrincipal());
        Sugestao sugestao = new CategoriasCae.Sugestao("Compras");
        TipoRubrica gasto = new com.gestaofinanceira.model.rubrica.TipoRubrica(2L, "Gasto", "Gastos");
        Rubrica outras = new com.gestaofinanceira.model.rubrica.Rubrica(1L, "Outras despesas", gasto, true, "Outros");
        Rubrica compras = new com.gestaofinanceira.model.rubrica.Rubrica(2L, "Outras compras", gasto, true, "Compras");
        Rubrica roupa = new com.gestaofinanceira.model.rubrica.Rubrica(3L, "Roupa e calçado", gasto, true, "Compras");
        assertTrue(sugestao.correspondencias(List.of(outras)).isEmpty());
        assertEquals(List.of(compras), sugestao.correspondencias(List.of(outras, compras)));
        assertEquals(List.of(compras, roupa), sugestao.correspondencias(List.of(compras, roupa)));
    }

    @Test
    void limpaEntidadesEConservaAOrdemSemDuplicados() {
        Empresa empresa = NifPt.interpretar(NIF, """
                {"result":"success","records":{"509442013":{"nif":"509442013",
                "title":"<b>Caf&eacute;</b>&nbsp; &amp; Filhos","activity":"Restaura&#231;&#227;o","status":"active",
                "cae":["47.111",47111,1111,null,{},false,"00000","erro"]}}}
                """);
        assertEquals("Café & Filhos", empresa.nome());
        assertEquals("Restauração", empresa.atividade());
        assertEquals("active", empresa.estado());
        assertEquals(List.of("47111", "01111"), empresa.codigos());
        assertTrue(empresa.principalInferido());
    }

    @Test
    void naoPromoveSecundarioSePrincipalForInvalido() {
        Empresa empresa = NifPt.interpretar(NIF, RESPOSTA.replace("\"cae\":", "\"cae_principal\":\"?\",\"cae\":"));
        assertTrue(empresa.caePrincipal().isEmpty());
        assertFalse(empresa.principalInferido());
        assertNull(NifPt.interpretar(NIF, RESPOSTA.replace(NOME, "<br>")));
        assertNull(NifPt.interpretar(NIF, RESPOSTA.replace(":509442013", ":null")));
    }
}
