package com.gestaofinanceira.service.exportarOrcamento;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Regras de escrita de um CSV que o Excel (em português) abre bem:
 * separador {@code ;}, vírgula decimal e texto com aspas quando precisa.
 */
public final class FormatoCsv {

    public static final String SEPARADOR = ";";
    public static final String FIM_DE_LINHA = "\r\n";
    /** Marca no início do ficheiro para o Excel perceber que é UTF-8 (acentos certos). */
    public static final String BOM_UTF8 = "﻿";

    private FormatoCsv() {
    }

    /**
     * Prepara um texto para uma célula: se tiver {@code ;}, aspas ou mudança de linha,
     * fica entre aspas (e as aspas lá dentro passam a duplas).
     */
    public static String texto(String valor) {
        if (valor == null) {
            return "";
        }
        boolean precisaAspas = valor.contains(SEPARADOR) || valor.contains("\"")
                || valor.contains("\n") || valor.contains("\r");
        if (!precisaAspas) {
            return valor;
        }
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }

    /** Escreve um valor com 2 casas e vírgula decimal (ex.: 1234.5 → "1234,50"). */
    public static String dinheiro(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** Junta as células de uma linha com o separador. */
    public static String linha(String... celulas) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < celulas.length; i++) {
            if (i > 0) {
                sb.append(SEPARADOR);
            }
            sb.append(celulas[i]);
        }
        return sb.append(FIM_DE_LINHA).toString();
    }
}
