package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.service.validarnif.NifService;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Locale;
import java.util.Set;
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
            "(?i)\\b(?:NIF|NIPC|contribuinte)\\b([^0-9:\\r\\n|;]{0,30}(?::[ \\t]*)?)"
                    + "(?<![A-Za-z0-9])((?:PT[ \\t.-]*)?\\d{3}(?:(?:[ \\t]+|[.-])?\\d{3}){2})(?![A-Za-z0-9])");
    private static final Pattern SUFIXO_POSTERIOR = Pattern.compile(
            "^ ?(?:\\(([^()\\r\\n]{1,30})\\)|[-/] ?([A-Za-z\\u00C0-\\u00FF]+(?: [A-Za-z\\u00C0-\\u00FF]+){0,2}))[.,]?$");
    private static final Pattern ROTULO_FORNECEDOR = Pattern.compile(
            "(?i)\\b(?:fornecedor|emitente|emissor|vendedor|prestador|faturado\\s+por)\\b");
    private static final Pattern ROTULO_CLIENTE = Pattern.compile(
            "(?i)\\b(?:cliente|adquirente|comprador|consumidor|destinatario|faturado\\s+a)\\b");
    private static final Set<String> PALAVRAS_ENTRE_ROTULO_NIF = Set.of(
            "fornecedor", "emitente", "emissor", "vendedor", "prestador", "faturado", "por",
            "cliente", "adquirente", "comprador", "consumidor", "destinatario", "a", "ao",
            "de", "do", "da", "dos", "das", "e", "ou",
            "nif", "nipc", "contribuinte", "fiscal", "n", "no", "nr", "num", "numero",
            "entidade", "emissora", "empresa", "sujeito", "passivo", "final");
    private static final int LINHAS_CONTEXTO_SECCAO = 5;
    private static final Pattern DATA_DMA = Pattern.compile("\\b(\\d{2})[-/.](\\d{2})[-/.](\\d{4})\\b");
    private static final Pattern DATA_AMD = Pattern.compile("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b");
    private static final Pattern IVA_INCLUIDO = Pattern.compile(
            "(?:\\biva\\s+incl(?:uido\\b|\\.?)|\\b(?:com\\s+iva|c/\\s*iva)\\b)");
    private static final Pattern PALAVRA_IVA = Pattern.compile("\\biva\\b");
    private static final Pattern VALOR = Pattern.compile(
            "(?<![\\d.,])(?:([-\\u2212])\\s*)?(\\d{1,3}(?:[ .]\\d{3})*[.,]\\d{2}|\\d+[.,]\\d{2})(?!\\d)");

    // Evita interpretar palavras como "IVA" ou "com" como códigos monetários.
    private static final Pattern MOEDA = Pattern.compile(
            "(?im)^\\s*[a-z]{3}\\s*$|\\b(?:moeda|currency)\\s*:?\\s*([a-z]{3})\\b|\\b([a-z]{3})\\s*\\d+[.,]\\d{2}|\\d+[.,]\\d{2}\\s*([a-z]{3})\\b");

    private boolean temMoedaEstrangeira(String texto) {
        if (texto.chars().anyMatch(c -> c != '€' && Character.getType(c) == Character.CURRENCY_SYMBOL)) return true;
        Matcher moeda = MOEDA.matcher(texto);
        while (moeda.find()) {
            String codigo = moeda.group().replaceAll("(?i)moeda|currency|[^a-z]", "").toUpperCase(Locale.ROOT);
            if (!codigo.equals("EUR") && Currency.getAvailableCurrencies().stream()
                    .anyMatch(c -> c.getCurrencyCode().equals(codigo))) return true;
        }
        return false;
    }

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
        leitura.setMoedaEstrangeira(temMoedaEstrangeira(texto));
        if (!leitura.isMoedaEstrangeira()) leitura.setTotal(procurarTotal(texto));
        leitura.setNomeComercial(primeiraLinha(texto));
        return leitura;
    }

    // ------------------------------------------------------------------ procurar campos

    private enum PapelNif {
        FORNECEDOR,
        CLIENTE,
        DESCONHECIDO
    }

    /**
     * Procura o NIF do emitente/fornecedor no texto da fatura.
     * <p>
     * Prefere explicitamente NIF portugueses válidos identificados como emitente/fornecedor e nunca
     * devolve um NIF identificado como cliente/adquirente, um NIF estrangeiro nem um NIF com dígito
     * de controlo inválido. Quando não é possível distinguir com segurança (ex.: sem rótulo claro,
     * conflito de contexto, apenas NIF de cliente ou múltiplos NIF de fornecedor distintos), devolve
     * {@code null} para o utilizador confirmar manualmente.
     */
    static String procurarNif(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String[] linhas = texto.split("\\R");
        String fornecedorValido = null;

        for (int i = 0; i < linhas.length; i++) {
            String linha = linhas[i];
            Matcher m = NIF.matcher(linha);
            int limiteAnterior = 0;
            while (m.find()) {
                String entreRotuloENumero = m.group(1);
                if (!entreRotuloValido(entreRotuloENumero)) {
                    continue;
                }
                String nif = m.group(2).toUpperCase(Locale.ROOT).replace("PT", "").replaceAll("[\\s.-]+", "");
                String antesNaLinha = extrairSegmentoAnterior(linha, limiteAnterior, m.start());
                String depoisNaLinha = extrairSegmentoPosterior(linha, m.end());
                limiteAnterior = m.end();

                PapelNif papel = classificarPapelNif(entreRotuloENumero, antesNaLinha, depoisNaLinha, linhas, i);
                if (papel != PapelNif.FORNECEDOR || !NifService.isNifPortuguesValido(nif)) {
                    continue;
                }
                if (fornecedorValido != null && !fornecedorValido.equals(nif)) {
                    return null; // ambíguo: mais do que um NIF de fornecedor distinto
                }
                fornecedorValido = nif;
            }
        }
        return fornecedorValido;
    }

    private static PapelNif classificarPapelNif(String entreRotuloENumero, String antesNaLinha,
                                                String depoisNaLinha, String[] linhas, int indiceLinha) {
        if (temConflitoRotulos(entreRotuloENumero)) {
            return PapelNif.DESCONHECIDO;
        }
        PapelNif direto = classificarTexto(entreRotuloENumero);
        if (direto != PapelNif.DESCONHECIDO) {
            return direto;
        }
        String contextoLinha = antesNaLinha + " " + depoisNaLinha;
        if (temConflitoRotulos(contextoLinha)) {
            return PapelNif.DESCONHECIDO;
        }
        PapelNif naLinha = classificarTexto(contextoLinha);
        PapelNif contextoAnterior = classificarContextoAnterior(linhas, indiceLinha);
        if (naLinha != PapelNif.DESCONHECIDO && contextoAnterior != PapelNif.DESCONHECIDO
                && naLinha != contextoAnterior) {
            return PapelNif.DESCONHECIDO; // conflito entre contexto anterior e texto na linha
        }
        return naLinha != PapelNif.DESCONHECIDO ? naLinha : contextoAnterior;
    }

    private static PapelNif classificarContextoAnterior(String[] linhas, int indiceLinha) {
        int linhasVerificadas = 0;
        for (int i = indiceLinha - 1; i >= 0 && linhasVerificadas < LINHAS_CONTEXTO_SECCAO; i--) {
            String anterior = linhas[i].trim();
            if (anterior.isEmpty()) {
                break; // linha em branco separa secções
            }
            Matcher nifAnterior = NIF.matcher(anterior);
            int fimUltimoNif = -1;
            while (nifAnterior.find()) {
                if (entreRotuloValido(nifAnterior.group(1))) {
                    fimUltimoNif = nifAnterior.end();
                }
            }
            if (fimUltimoNif >= 0) {
                String aposUltimoNif = anterior.substring(fimUltimoNif);
                if (iniciaNovaColuna(aposUltimoNif)) {
                    if (temConflitoRotulos(aposUltimoNif)) {
                        return PapelNif.DESCONHECIDO;
                    }
                    PapelNif papelColuna = classificarTexto(aposUltimoNif);
                    if (papelColuna != PapelNif.DESCONHECIDO) {
                        return papelColuna;
                    }
                }
                break; // não atravessar outro NIF
            }
            if (temConflitoRotulos(anterior)) {
                return PapelNif.DESCONHECIDO;
            }
            PapelNif papel = classificarTexto(anterior);
            if (papel != PapelNif.DESCONHECIDO) {
                return papel;
            }
            linhasVerificadas++;
        }
        return PapelNif.DESCONHECIDO;
    }

    private static boolean entreRotuloValido(String entreRotuloENumero) {
        if (entreRotuloENumero == null || entreRotuloENumero.isBlank()) {
            return true;
        }
        String semIndicadoresOrdinais = entreRotuloENumero.replace('\u00BA', ' ').replace('\u00AA', ' ');
        String normalizado = normalizarParaPesquisa(semIndicadoresOrdinais);
        String[] palavras = normalizado.split("[^a-z]+");
        for (String palavra : palavras) {
            if (!palavra.isEmpty() && !PALAVRAS_ENTRE_ROTULO_NIF.contains(palavra)) {
                return false;
            }
        }
        return true;
    }

    private static boolean iniciaNovaColuna(String texto) {
        return texto.startsWith("  ") || texto.startsWith("\t")
                || texto.startsWith("|") || texto.startsWith(";")
                || texto.startsWith(" |") || texto.startsWith(" ;");
    }

    private static boolean temConflitoRotulos(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String normalizado = normalizarParaPesquisa(texto);
        return ROTULO_FORNECEDOR.matcher(normalizado).find() && ROTULO_CLIENTE.matcher(normalizado).find();
    }

    private static PapelNif classificarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return PapelNif.DESCONHECIDO;
        }
        String normalizado = normalizarParaPesquisa(texto);
        boolean temFornecedor = ROTULO_FORNECEDOR.matcher(normalizado).find();
        boolean temCliente = ROTULO_CLIENTE.matcher(normalizado).find();
        if (temFornecedor && temCliente) {
            return PapelNif.DESCONHECIDO;
        }
        if (temCliente) {
            return PapelNif.CLIENTE;
        }
        if (temFornecedor) {
            return PapelNif.FORNECEDOR;
        }
        return PapelNif.DESCONHECIDO;
    }

    private static String normalizarParaPesquisa(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    private static String extrairSegmentoAnterior(String linha, int limiteAnterior, int fim) {
        String trecho = linha.substring(limiteAnterior, fim);
        int ultimoSeparador = Math.max(trecho.lastIndexOf('|'),
                Math.max(trecho.lastIndexOf(';'), trecho.lastIndexOf('\t')));
        return ultimoSeparador >= 0 ? trecho.substring(ultimoSeparador + 1) : trecho;
    }

    /**
     * Captura apenas um sufixo imediato que qualifique o próprio NIF (ex.: {@code (Fornecedor)},
     * {@code - Emitente}). Nunca captura colunas seguintes (2+ espaços/tab/separador) nem novos
     * campos seguidos de {@code :}.
     */
    private static String extrairSegmentoPosterior(String linha, int inicio) {
        String resto = linha.substring(inicio);
        if (resto.isEmpty() || iniciaNovaColuna(resto)) {
            return "";
        }
        int corte = resto.length();
        Matcher proximoNif = NIF.matcher(resto);
        if (proximoNif.find()) {
            corte = Math.min(corte, proximoNif.start());
        }
        int doisEspacos = resto.indexOf("  ");
        if (doisEspacos >= 0) {
            corte = Math.min(corte, doisEspacos);
        }
        for (int idx = 0; idx < corte; idx++) {
            char c = resto.charAt(idx);
            if (c == '|' || c == ';' || c == '\t') {
                corte = idx;
                break;
            }
        }
        String bloco = resto.substring(0, corte).replaceAll("[ \\t]+$", "");
        if (bloco.isEmpty() || bloco.contains(":")) {
            return "";
        }
        Matcher sufixo = SUFIXO_POSTERIOR.matcher(bloco);
        if (!sufixo.matches()) {
            return "";
        }
        return sufixo.group(1) != null ? sufixo.group(1) : sufixo.group(2);
    }

    /** A primeira data válida; dá preferência às linhas com a palavra "data". */
    static LocalDate procurarData(String texto) {
        if (texto == null) {
            return null;
        }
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
     * O valor da última linha com "total" que não seja subtotal nem uma linha de montante de IVA
     * (aceita menções como "Total (IVA incluído): 23,45 €").
     */
    static BigDecimal procurarTotal(String texto) {
        if (texto == null) {
            return null;
        }
        BigDecimal total = null;
        for (String linha : texto.split("\\R")) {
            String normalizada = normalizarParaPesquisa(linha);
            if (!normalizada.contains("total") || normalizada.contains("subtotal")) {
                continue;
            }
            String semIvaIncluido = IVA_INCLUIDO.matcher(normalizada).replaceAll("");
            if (PALAVRA_IVA.matcher(semIvaIncluido).find()) {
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

    /**
     * Converte "1.234,56", "1 234,56", "1234.56" ou "23,45" em número positivo.
     * Ignora valores negativos (ex.: "-23,45 €") e valores truncados com 3+ casas decimais.
     */
    private static BigDecimal ultimoValor(String linha) {
        Matcher m = VALOR.matcher(linha);
        String ultimoNumero = null;
        boolean ultimoNegativo = false;
        while (m.find()) {
            ultimoNumero = m.group(2);
            ultimoNegativo = m.group(1) != null && isSinalNegativo(linha, m.start(1), m.end(1), m.start(2));
        }
        if (ultimoNumero == null || ultimoNegativo) {
            return null;
        }
        String semEspacos = ultimoNumero.replace(" ", "");
        String decimal = semEspacos.substring(semEspacos.length() - 3).replace(',', '.');
        String inteira = semEspacos.substring(0, semEspacos.length() - 3).replace(".", "").replace(",", "");
        BigDecimal valor = new BigDecimal(inteira + decimal);
        return valor.compareTo(BigDecimal.ZERO) > 0 ? valor : null;
    }

    private static boolean isSinalNegativo(String linha, int inicioSinal, int fimSinal, int inicioNumero) {
        if (fimSinal == inicioNumero) {
            return true; // sinal colado ao número (ex.: "-23,45")
        }
        int anterior = inicioSinal - 1;
        while (anterior >= 0 && Character.isWhitespace(linha.charAt(anterior))) {
            anterior--;
        }
        // Ex.: "Total - 23,45 €" usa hífen separador; "Total: - 23,45 €" ou "- 23,45 €" é negativo.
        return anterior < 0 || !Character.isLetterOrDigit(linha.charAt(anterior));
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
