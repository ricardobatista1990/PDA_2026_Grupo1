package com.gestaofinanceira.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

// Serviço que calcula o progresso dos objetivos de poupança
public class ProgressoPoupancaService {

    // -- Atributos --

    // Valor usado para converter o rácio em percentagem e limitar o máximo
    private static final BigDecimal CEM = new BigDecimal("100");

    // -- Métodos --

    // Calcula o progresso do objetivo em percentagem (de 0 a 100)
    public BigDecimal calcularProgresso(BigDecimal totalRendimentos, BigDecimal totalDespesas, BigDecimal valorAlvo) {

        // Os totais têm de existir e não podem ser negativos
        if (totalRendimentos == null || totalRendimentos.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("O total de rendimentos tem de existir e não pode ser negativo.");
        }
        if (totalDespesas == null || totalDespesas.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("O total de despesas tem de existir e não pode ser negativo.");
        }

        // O valor alvo tem de existir e ser maior que zero
        if (valorAlvo == null || valorAlvo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }

        // Dinheiro poupado = o que se ganhou menos o que se gastou
        BigDecimal poupado = totalRendimentos.subtract(totalDespesas);

        // Se não se poupou nada, o progresso é 0
        if (poupado.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        // Percentagem = poupado / valor alvo x 100
        BigDecimal percentagem = poupado.multiply(CEM).divide(valorAlvo, 2, RoundingMode.HALF_UP);

        // O progresso nunca passa dos 100%
        if (percentagem.compareTo(CEM) > 0) {
            return CEM;
        }

        return percentagem;
    }
}