package com.gestaofinanceira.service.lerPDF;

import com.gestaofinanceira.service.validarNIF.NifService;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ler uma fatura em PDF (PK3 · UC18 cenário alternativo · RF-DOC-01 a RF-DOC-03).
 * <p>
 * Passos:
 * <ol>
 *   <li>Só aceita ficheiros {@code .pdf};</li>
 *   <li>Tenta ler o texto diretamente (<b>PDF digital</b>);</li>
 *   <li>Se quase não houver texto, é um <b>PDF digitalizado</b>: usa o OCR;</li>
 *   <li>Procura no texto o <b>NIF</b>, a <b>data</b> e o <b>total</b> (e sugere o nome comercial);</li>
 *   <li>Se tudo falhar, devolve uma leitura vazia para preenchimento <b>manual</b>.</li>
 * </ol>
 * Nada é gravado aqui: o resultado é uma proposta que o utilizador confirma depois.
 */
public class OcrService {

    /** Abaixo deste número de letras/algarismos, considera-se que o PDF não tem texto (é uma imagem). */
    public static final int MINIMO_CARATERES_TEXTO = 20;

    private static final Pattern NIF = Pattern.compile(
            "(?i)(?:NIF|NIPC|contribuinte)[^0-9]{0,20}((?:PT)?\\s*\\d{3}\\s*\\d{3}\\s*\\d{3})");
    private static final Pattern DATA_DMA = Pattern.compile("\\b(\\d{2})[-/.](\\d{2})[-/.](\\d{4})\\b");
    private static final Pattern DATA_AMD = Pattern.compile("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b");
    private static final Pattern VALOR = Pattern.compile("(\\d{1,3}(?:[ .]\\d{3})*(?:[.,]\\d{2})|\\d+[.,]\\d{2})");

    private final LeitorTextoPdf leitorDigital;
    private final LeitorTextoPdf leitorOcr;

    /**
     * @param leitorDigital lê o texto de PDFs digitais (ex.: PDFBox)
     * @param leitorOcr     lê por OCR PDFs digitalizados (ex.: Tesseract)
     */
    public OcrService(LeitorTextoPdf leitorDigital, LeitorTextoPdf leitorOcr) {
        if (leitorDigital == null || leitorOcr == null) {
            throw new IllegalArgumentException("Os leitores de PDF digital e de OCR são obrigatórios.");
        }
        this.leitorDigital = leitorDigital;
        this.leitorOcr = leitorOcr;
    }

    /**
     * Lê a fatura e devolve uma proposta para o utilizador confirmar.
     *
     * @param ficheiro PDF carregado pelo utilizador
     * @return a leitura (digital, OCR ou, se falhar, manual e vazia)
     * @throws IllegalArgumentException se o ficheiro for nulo ou não for PDF
     */
    public LeituraFatura lerFatura(Path ficheiro) {
        if (ficheiro == null || ficheiro.getFileName() == null) {
            throw new IllegalArgumentException("O ficheiro é obrigatório.");
        }
        if (!ficheiro.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new IllegalArgumentException("Nesta fase só são aceites ficheiros PDF.");
        }

        String texto = lerSemFalhar(leitorDigital, ficheiro);
        String origem = LeituraFatura.ORIGEM_DIGITAL;
        if (!temTexto(texto)) {
            texto = lerSemFalhar(leitorOcr, ficheiro);
            origem = LeituraFatura.ORIGEM_OCR;
        }
        if (!temTexto(texto)) {
            return new LeituraFatura(LeituraFatura.ORIGEM_MANUAL);
        }
        return interpretar(texto, origem);
    }

    /**
     * Procura os dados num texto já extraído. Público para se poder testar e reutilizar.
     */
    public LeituraFatura interpretar(String texto, String origem) {
        LeituraFatura leitura = new LeituraFatura(origem);
        if (texto == null) {
            return leitura;
        }
        leitura.setNif(procurarNif(texto));
        leitura.setData(procurarData(texto));
        leitura.setTotal(procurarTotal(texto));
        leitura.setNomeComercial(primeiraLinha(texto));
        return leitura;
    }

    // ------------------------------------------------------------------ procurar campos

    /** O primeiro NIF com dígito de controlo certo (normalmente o do emitente, no topo da fatura). */
    static String procurarNif(String texto) {
        Matcher m = NIF.matcher(texto);
        String primeiroEncontrado = null;
        while (m.find()) {
            String nif = m.group(1).toUpperCase(Locale.ROOT).replace("PT", "").replaceAll("\\s", "");
            if (NifService.isNifPortuguesValido(nif)) {
                return nif;
            }
            if (primeiroEncontrado == null) {
                primeiroEncontrado = nif;
            }
        }
        return primeiroEncontrado; // pode estar mal lido: o NifService avisa depois
    }

    /** A primeira data válida; dá preferência às linhas com a palavra "data". */
    static LocalDate procurarData(String texto) {
        String[] linhas = texto.split("\\R");
        for (String linha : linhas) {
            if (linha.toLowerCase(Locale.ROOT).contains("data")) {
                LocalDate data = dataNaLinha(linha);
                if (data != null) {
                    return data;
                }
            }
        }
        for (String linha : linhas) {
            LocalDate data = dataNaLinha(linha);
            if (data != null) {
                return data;
            }
        }
        return null;
    }

    /**
     * O valor da última linha com "total" que não seja subtotal nem de IVA
     * (ex.: "TOTAL A PAGAR 23,45 €").
     */
    static BigDecimal procurarTotal(String texto) {
        BigDecimal total = null;
        for (String linha : texto.split("\\R")) {
            String minusculas = linha.toLowerCase(Locale.ROOT);
            if (!minusculas.contains("total") || minusculas.contains("subtotal") || minusculas.contains("iva")) {
                continue;
            }
            BigDecimal valor = ultimoValor(linha);
            if (valor != null) {
                total = valor;
            }
        }
        return total;
    }

    private static LocalDate dataNaLinha(String linha) {
        try {
            Matcher dma = DATA_DMA.matcher(linha);
            if (dma.find()) {
                return LocalDate.of(Integer.parseInt(dma.group(3)), Integer.parseInt(dma.group(2)),
                        Integer.parseInt(dma.group(1)));
            }
            Matcher amd = DATA_AMD.matcher(linha);
            if (amd.find()) {
                return LocalDate.of(Integer.parseInt(amd.group(1)), Integer.parseInt(amd.group(2)),
                        Integer.parseInt(amd.group(3)));
            }
        } catch (DateTimeException e) {
            return null; // ex.: 31-02-2026
        }
        return null;
    }

    /** Converte "1.234,56", "1 234,56", "1234.56" ou "23,45" em número. */
    private static BigDecimal ultimoValor(String linha) {
        Matcher m = VALOR.matcher(linha);
        String ultimo = null;
        while (m.find()) {
            ultimo = m.group(1);
        }
        if (ultimo == null) {
            return null;
        }
        String semEspacos = ultimo.replace(" ", "");
        String decimal = semEspacos.substring(semEspacos.length() - 3).replace(',', '.');
        String inteira = semEspacos.substring(0, semEspacos.length() - 3).replace(".", "").replace(",", "");
        BigDecimal valor = new BigDecimal(inteira + decimal);
        return valor.compareTo(BigDecimal.ZERO) > 0 ? valor : null;
    }

    private static String primeiraLinha(String texto) {
        for (String linha : texto.split("\\R")) {
            String limpa = linha.trim();
            if (!limpa.isEmpty()) {
                return limpa.length() > 255 ? limpa.substring(0, 255) : limpa;
            }
        }
        return null;
    }

    private static String lerSemFalhar(LeitorTextoPdf leitor, Path ficheiro) {
        try {
            return leitor.lerTexto(ficheiro);
        } catch (Exception e) {
            return null; // a leitura falhou: passa-se ao passo seguinte (OCR ou manual)
        }
    }

    private static boolean temTexto(String texto) {
        if (texto == null) {
            return false;
        }
        int conta = 0;
        for (int i = 0; i < texto.length(); i++) {
            if (Character.isLetterOrDigit(texto.charAt(i))) {
                conta++;
            }
        }
        return conta >= MINIMO_CARATERES_TEXTO;
    }
}
