package com.gestaofinanceira.controller.analise;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IndicadoresTest {
    @ParameterizedTest
    @CsvSource({
            "1000, 80, 20",
            "1000, 120, -20",
            "1050, 100, 50",
            "950, 100, -50",
            "980, 80, 0",
            "1020.55, 80.25, 40.30"
    })
    void desvioFavoravelEPositivoESomaOsDesviosParciais(BigDecimal ganhos, BigDecimal gastos, BigDecimal esperado) {
        YearMonth mes = YearMonth.of(2027, 2);
        Indicadores dados = new Indicadores(mes, mes, ganhos, gastos,
                new BigDecimal("1000"), new BigDecimal("100"), BigDecimal.ZERO, List.of());

        assertEquals(0, esperado.compareTo(dados.desvioTotal()));
        assertEquals(0, dados.desvioGanhos().add(dados.desvioGastos()).compareTo(dados.desvioTotal()));
    }
}
