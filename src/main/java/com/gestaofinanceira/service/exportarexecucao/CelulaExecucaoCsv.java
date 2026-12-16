package com.gestaofinanceira.service.exportarexecucao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Regras para escrever cada célula do CSV de execução orçamental, de forma que o Excel em português
 * o abra bem e <b>sem risco de fórmulas</b> (CSV injection).
 * <ul>
 *   <li>separador {@code ;} e fim de linha {@code \r\n};</li>
 *   <li>dinheiro com 2 casas e vírgula decimal ({@code 1234,50});</li>
 *   <li>meses {@code MM/aaaa} e percentagens {@code 85,50};</li>
 *   <li>texto começado por {@code = + - @} (ou por tabulador/mudança de linha) leva um
 *       apóstrofo à frente e fica entre aspas, para o Excel o mostrar como texto.</li>
 * </ul>
 */
public final class CelulaExecucaoCsv {

    public static final String SEPARADOR = ";";
    public static final String FIM_DE_LINHA = "\r\n";
    /** Marca no início do ficheiro para o Excel perceber que é UTF-8 (acentos certos). */
    public static final String BOM_UTF8 = "\uFEFF";

    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/yyyy");

    private CelulaExecucaoCsv() {
    }

    /** Texto seguro para uma célula ({@code null} → célula vazia). */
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

    /** Valor monetário com 2 casas e vírgula decimal ({@code null} → célula vazia). */
    public static String dinheiro(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /**
     * Percentagem com 2 casas e vírgula decimal, sem o símbolo % (ex.: 85.5 → "85,50").
     * {@code null} (sem orçamento, não dá para dividir) → célula vazia.
     */
    public static String percentagem(BigDecimal valor) {
        return dinheiro(valor);
    }

    /** Mês no formato português ({@code 01/2026}). */
    public static String mes(YearMonth mes) {
        return mes == null ? "" : mes.format(MES);
    }

    /** Junta as células com o separador e acaba a linha. */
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
}
