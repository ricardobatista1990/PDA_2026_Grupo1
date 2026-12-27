package com.gestaofinanceira.dao;

import com.gestaofinanceira.controller.gerirrubricas.RubricaDaoEmMemoria;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcHelperTest {
    private final RubricaDaoEmMemoria rubricas = new RubricaDaoEmMemoria();
    private final TipoRubrica tipoGasto = new TipoRubrica(1L, TipoRubrica.GASTO, "Gasto");
    private final Map<Long, Rubrica> lidas = new HashMap<>();

    @Test
    void mesmaRubricaSoEReutilizadaDentroDaMesmaConsulta() {
        Rubrica agua = rubricas.inserir(new Rubrica("Água", tipoGasto));
        Rubrica primeira = JdbcHelper.obterReferencia(agua.getId(), lidas, rubricas, "Falta a rubrica");
        Rubrica segunda = JdbcHelper.obterReferencia(agua.getId(), lidas, rubricas, "Falta a rubrica");
        assertSame(primeira, segunda);
        assertEquals(1, lidas.size());

        Map<Long, Rubrica> novaConsulta = new HashMap<>();
        Rubrica terceira = JdbcHelper.obterReferencia(agua.getId(), novaConsulta, rubricas, "Falta a rubrica");
        assertNotSame(primeira, terceira);
        assertEquals(primeira.getId(), terceira.getId());
    }

    @Test
    void identificadoresDiferentesMantemRubricasDistintas() {
        Rubrica agua = rubricas.inserir(new Rubrica("Água", tipoGasto));
        Rubrica gas = rubricas.inserir(new Rubrica("Gás", tipoGasto));
        JdbcHelper.obterReferencia(agua.getId(), lidas, rubricas, "Falta a rubrica");
        JdbcHelper.obterReferencia(gas.getId(), lidas, rubricas, "Falta a rubrica");

        assertEquals("Água", lidas.get(agua.getId()).getNome());
        assertEquals("Gás", lidas.get(gas.getId()).getNome());
    }

    @Test
    void referenciaEmFaltaLancaErroSemGuardarEntrada() {
        DaoException erro = assertThrows(DaoException.class,
                () -> JdbcHelper.obterReferencia(99L, lidas, rubricas, "Rubrica inexistente."));
        assertEquals("Rubrica inexistente.", erro.getMessage());
        assertTrue(lidas.isEmpty());
    }
}
