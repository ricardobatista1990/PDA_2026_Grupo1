package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClassificacaoFaturaTest {
    private final TipoRubrica gasto = new TipoRubrica(1L, "Despesa", "Gasto");
    private final Rubrica restaurante = new Rubrica(1L, "Restaurantes", gasto, true, "Alimentação");
    private final Rubrica mercado = new Rubrica(2L, "Supermercado", gasto, true, "Alimentação");
    private final Rubrica outras = new Rubrica(3L, "Outras despesas", gasto, true, "Outros");
    private final Rubrica livros = new Rubrica(4L, "Educação", gasto, true, "Educação");
    private final List<Rubrica> lista = List.of(restaurante, mercado, outras, livros);

    @Test void usaOutrasDespesasSoEmUltimoCaso() {
        assertSame(outras, ClassificacaoFatura.escolher(lista, "Alimentação", null, null, null)
                .orElseThrow().rubrica());
        assertTrue(ClassificacaoFatura.escolher(lista, "Outros", outras, outras, null).orElseThrow().generica());
        assertSame(mercado, ClassificacaoFatura.escolher(lista, "Alimentação", outras, mercado, null)
                .orElseThrow().rubrica());
        Rubrica inativa = new Rubrica(5L, "Outras despesas", gasto, false, "Outros");
        assertTrue(ClassificacaoFatura.escolher(List.of(mercado, inativa), null, null, null, null).isEmpty());
    }

    @Test void historicoEspecificoDoFornecedorTemPrioridadeSobreCaeETexto() {
        assertSame(mercado, ClassificacaoFatura.escolher(lista, "Alimentação", mercado, restaurante, null)
                .orElseThrow().rubrica());
        assertSame(mercado, ClassificacaoFatura.escolher(lista, "Educação", mercado, livros, "Educação")
                .orElseThrow().rubrica());
    }

    @Test void categoriaInequivocaVenceTextoMasCategoriaAmbiguaPermiteUsaLo() {
        assertSame(livros, ClassificacaoFatura.escolher(lista, "Educação", null, null, "Supermercado")
                .orElseThrow().rubrica());
        assertSame(restaurante, ClassificacaoFatura.escolher(lista, "Alimentação", null, null, "Restaurantes")
                .orElseThrow().rubrica());
    }

    @Test void servicoCriativoIdentificadoDistingueSeDeUmRodapeOuCaeDesconhecido() {
        assertNull(ClassificacaoFatura.indicio("Visite o nosso website em exemplo.pt"));
        String indicio = ClassificacaoFatura.indicio("Website 1,00 un 590,00\\nShooting fotográfico");
        ClassificacaoFatura proposta = ClassificacaoFatura.escolher(lista, null, null, null, indicio).orElseThrow();
        assertSame(outras, proposta.rubrica());
        assertTrue(proposta.origem().contains("fotografia"));
        assertSame(livros, ClassificacaoFatura.escolher(lista, "Educação", null, null, indicio)
                .orElseThrow().rubrica());
        assertEquals("Sem correspondência específica",
                ClassificacaoFatura.escolher(lista, null, null, null, null).orElseThrow().origem());
    }

    @Test void aceitaIndicioUnicoSemCae() {
        String indicio = ClassificacaoFatura.indicio("Livraria ISBN");
        assertSame(livros, ClassificacaoFatura.escolher(lista, null, outras, null, indicio).orElseThrow().rubrica());
        assertEquals("Subscrições", ClassificacaoFatura.indicio("Renovação de domínio"));
        assertNull(ClassificacaoFatura.indicio("ISBN e consumo de água"));
        assertNull(ClassificacaoFatura.indicio("Fatura sem descrição"));
    }
}
