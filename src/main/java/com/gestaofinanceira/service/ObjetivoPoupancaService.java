package com.gestaofinanceira.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

// Serviço que calcula o progresso dos objetivos de poupança
public class ObjetivoPoupancaService {

    // ========== ATRIBUTOS ==========

    // Valor usado para converter o rácio em percentagem e limitar o máximo
    private static final BigDecimal CEM = new BigDecimal("100");

    // ========== MÉTODOS ==========

    // Calcula o progresso (0 a 100): (rendimentos - despesas) / valor alvo x 100
    public BigDecimal calcularProgresso(BigDecimal totalRendimentos, BigDecimal totalDespesas, BigDecimal valorAlvo) {
        BigDecimal poupado = totalRendimentos.subtract(totalDespesas);

        if (poupado.signum() <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal progresso = poupado.multiply(CEM).divide(valorAlvo, 2, RoundingMode.HALF_UP);

        if (progresso.compareTo(CEM) > 0) {
            return CEM;
        }
        return progresso;
    }
}