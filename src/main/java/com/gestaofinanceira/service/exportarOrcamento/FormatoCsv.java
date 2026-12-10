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
     * Prepara um texto para uma célula, de forma <b>segura</b>:
     * <ul>
     *   <li><b>Fórmulas:</b> se o texto começar (ignorando espaços) por {@code = + - @}, ou começar
     *       por um tabulador ou mudança de linha, leva um apóstrofo à frente ({@code '=1+1}).
     *       Assim o Excel mostra-o como texto e nunca o executa como fórmula;</li>
     *   <li><b>Caracteres de controlo</b> (invisíveis, exceto tabulador e mudanças de linha) são retirados;</li>
     *   <li><b>Aspas:</b> se tiver {@code ;}, aspas, mudança de linha ou o apóstrofo de proteção, fica entre
     *       aspas e as aspas lá dentro passam a duplas;</li>
     *   <li>os acentos ficam como estão (o ficheiro é UTF-8 com {@link #BOM_UTF8}).</li>
     * </ul>
     * Exemplos: {@code Alimentação} → {@code Alimentação}; {@code =1+1} → {@code "'=1+1"};
     * {@code Casa; Luz} → {@code "Casa; Luz"}; {@code Diz "olá"} → {@code "Diz ""olá"""}.
     */
    public static String texto(String valor) {
        if (valor == null) {
            return "";
        }
        String limpo = semCaracteresDeControlo(valor);
        boolean protegido = pareceFormula(limpo);
        if (protegido) {
            limpo = "'" + limpo;
        }
        boolean precisaAspas = protegido || limpo.contains(SEPARADOR) || limpo.contains("\"")
                || limpo.contains("\n") || limpo.contains("\r");
        if (!precisaAspas) {
            return limpo;
        }
        return "\"" + limpo.replace("\"", "\"\"") + "\"";
    }

    /** Começa (ignorando espaços) por = + - @, ou começa por tabulador ou mudança de linha? */
    static boolean pareceFormula(String texto) {
        if (texto.isEmpty()) {
            return false;
        }
        char primeiro = texto.charAt(0);
        if (primeiro == '\t' || primeiro == '\r' || primeiro == '\n') {
            return true;
        }
        String semEspacos = texto.stripLeading();
        if (semEspacos.isEmpty()) {
            return false;
        }
        char c = semEspacos.charAt(0);
        return c == '=' || c == '+' || c == '-' || c == '@';
    }

    /** Retira caracteres de controlo invisíveis (mantém tabulador e mudanças de linha). */
    private static String semCaracteresDeControlo(String texto) {
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (!Character.isISOControl(c) || c == '\t' || c == '\n' || c == '\r') {
                sb.append(c);
            }
        }
        return sb.toString();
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
