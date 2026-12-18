package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.service.validarnif.NifService;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Currency;
import java.util.LinkedHashSet;
import java.util.List;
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
 *   <li>Lê o QR fiscal localmente e usa OCR se faltar texto ou identificação fiscal;</li>
 *   <li>Dá prioridade ao emitente, data e total do QR fiscal quando disponível;</li>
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
    private static final Pattern NIF_PARTIDO = Pattern.compile(
            "(?i)(\\b(?:NIF|NIPC|contribuinte)\\b[^0-9\\r\\n\\f|;]{0,30})"
                    + "(\\d(?:\\h*(?:\\r?\\n\\h*)?\\d){8})(?![a-z0-9])");
    private static final Pattern MATRICULA = Pattern.compile(
            "(?iu)\\bNIPC\\h+e\\h+matr[ií]cula\\h+na\\h+C\\.?R\\.?C\\.?\\h+n[.º°o]*\\h*(?=\\d{9}\\b)");
    private static final Pattern REGISTO_COMERCIAL = Pattern.compile(
            "(?iu)\\b(?:C\\.?R\\.?C\\.?|reg(?:isto|\\.) comercial|conservatória do registo comercial)\\b");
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
    private static final Pattern DATA_DMA = Pattern.compile("\\b(\\d{2})[-/.](\\d{2})[-/.](\\d{4})\\b");
    private static final Pattern DATA_AMD = Pattern.compile("\\b(\\d{4})[-/](\\d{2})[-/](\\d{2})\\b");
    private static final Pattern DATA = Pattern.compile(DATA_DMA.pattern() + "|" + DATA_AMD.pattern());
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
        var codigos = QrFiscal.ler(ficheiro);
        if (codigos.size() > 1) {
            throw new IllegalArgumentException("O PDF contém várias faturas. Seleciona uma fatura de cada vez.");
        }
        var qr = codigos.stream().findFirst();
        if (!temTexto(texto) && qr.isEmpty()) {
            texto = lerSemFalhar(leitorOcr, ficheiro);
            origem = LeituraFatura.ORIGEM_OCR;
            if (!temTexto(texto)) return new LeituraFatura(LeituraFatura.ORIGEM_MANUAL);
        }
        var leitura = interpretar(texto, origem);
        if (qr.isPresent()) {
            var dados = qr.get();
            leitura.setNif(dados.nif());
            leitura.setNifsPorConfirmar(List.of());
            if (texto != null && leitura.getNomeComercial() == null) {
                leitura.setNomeComercial(nomeJuntoAoNif(texto, dados.nif()));
            }
            leitura.setData(dados.data());
            if (!leitura.isMoedaEstrangeira()) leitura.setTotal(dados.total());
        } else if (LeituraFatura.ORIGEM_DIGITAL.equals(origem)) {
            boolean procurarEmitente = leitura.getNif() == null && leitura.getNifsPorConfirmar().isEmpty()
                    && !ROTULO_CLIENTE.matcher(normalizarParaPesquisa(texto)).find();
            boolean procurarValor = leitura.getTotal() == null && !leitura.isMoedaEstrangeira();
            if (procurarEmitente || procurarValor || leitura.getData() == null) {
                // Uma única passagem pela imagem completa apenas os campos em falta.
                var extra = interpretar(lerSemFalhar(leitorOcr, ficheiro), LeituraFatura.ORIGEM_OCR);
                if (leitura.getData() == null) leitura.setData(extra.getData());
                if (procurarValor) {
                    leitura.setMoedaEstrangeira(extra.isMoedaEstrangeira());
                    leitura.setTotal(extra.getTotal());
                }
                if (procurarEmitente) {
                    leitura.setNifsPorConfirmar(extra.getNif() == null
                            ? extra.getNifsPorConfirmar() : List.of(extra.getNif()));
                }
            }
        }
        return leitura;
    }

    /**
     * Procura os dados num texto já extraído. Público para se poder testar e reutilizar.
     */
    public LeituraFatura interpretar(String texto, String origem) {
        LeituraFatura leitura = new LeituraFatura(origem);
        if (texto == null) {
            return leitura;
        }
        var nifs = identificarNifs(texto);
        leitura.setNif(nifs.emitente());
        leitura.setNifsPorConfirmar(nifs.opcoes());
        leitura.setData(procurarData(texto));
        leitura.setMoedaEstrangeira(temMoedaEstrangeira(texto));
        if (!leitura.isMoedaEstrangeira()) leitura.setTotal(procurarTotal(texto));
        leitura.setNomeComercial(primeiraLinha(texto));
        leitura.setIndicioRubrica(ClassificacaoFatura.indicio(texto));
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
        return identificarNifs(texto).emitente();
    }

    private record Nifs(String emitente, List<String> opcoes) {}

    private static Nifs identificarNifs(String texto) {
        if (texto == null || texto.isBlank()) {
            return new Nifs(null, List.of());
        }
        // PDFs com pontuação, espaços não separáveis ou o número na linha seguinte.
        String normalizado = texto.replace('\u00a0', ' ').replace('\u202f', ' ')
                .replaceAll("(?i)\\bN\\.I\\.F\\b\\.?", "NIF")
                .replaceAll("(?i)\\bN\\.I\\.P\\.C\\b\\.?", "NIPC")
                .replaceAll("(?i)(\\b(?:NIF|NIPC|contribuinte)\\b[^0-9\\r\\n|;]{0,30})\\R\\h*(?=(?:PT\\h*)?\\d{3})", "$1 ");
        // Juntar os nove dígitos apenas depois de um rótulo fiscal, sem atravessar linhas vazias.
        normalizado = NIF_PARTIDO.matcher(normalizado).replaceAll(m ->
                Matcher.quoteReplacement(m.group(1) + m.group(2).replaceAll("\\s+", "")));
        String[] linhas = normalizado.split("\\R");
        var fornecedores = new LinkedHashSet<String>();
        var duvidas = new LinkedHashSet<String>();
        var clientes = new LinkedHashSet<String>();

        for (int i = 0; i < linhas.length; i++) {
            String linha = linhas[i];
            // O rodapé de algumas lojas usa o NIPC como número de matrícula.
            boolean matricula = MATRICULA.matcher(linha).find() && !ROTULO_CLIENTE.matcher(linha).find();
            if (matricula) linha = MATRICULA.matcher(linha).replaceFirst("NIPC: ");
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
                if (papel == PapelNif.DESCONHECIDO && nif.startsWith("5")
                        && entreRotuloENumero.matches("[ :.-]*") && !temConflitoRotulos(linha)
                        && (blocoSocietario(linhas, i) || (matricula && linha.substring(m.end())
                            .matches("(?iu).*capital\\s+social\\b.*")))) {
                    papel = PapelNif.FORNECEDOR;
                }
                if (papel == PapelNif.DESCONHECIDO && antesNaLinha.isBlank() && entreRotuloENumero.matches("[ :.-]*")
                        && linha.substring(m.end()).isBlank() && coincideComRegistoComercial(linhas, i, nif)) {
                    papel = PapelNif.FORNECEDOR;
                }
                if (!NifService.isNifPortuguesValido(nif)) continue;
                switch (papel) {
                    case FORNECEDOR -> fornecedores.add(nif);
                    case CLIENTE -> clientes.add(nif);
                    case DESCONHECIDO -> duvidas.add(nif);
                }
            }
        }
        if (fornecedores.size() == 1 && java.util.Collections.disjoint(fornecedores, clientes)) {
            return new Nifs(fornecedores.iterator().next(), List.of());
        }
        fornecedores.addAll(duvidas);
        fornecedores.removeAll(clientes);
        return new Nifs(null, List.copyOf(fornecedores));
    }

    private static boolean blocoSocietario(String[] linhas, int i) {
        return i + 2 < linhas.length
                && linhas[i + 1].strip().matches("(?iu)capital\\s+social\\b.*")
                && REGISTO_COMERCIAL.matcher(linhas[i + 2]).find()
                && !ROTULO_CLIENTE.matcher(linhas[i]).find();
    }

    // Algumas lojas repetem o número da matrícula no cabeçalho, antes da secção do cliente.
    private static boolean coincideComRegistoComercial(String[] linhas, int indice, String nif) {
        if (indice < 1 || indice > 12 || !nif.startsWith("5")) return false;
        for (int i = 0; i < indice; i++) {
            if (ROTULO_CLIENTE.matcher(normalizarParaPesquisa(linhas[i])).find()) return false;
        }
        String registo = linhas[indice - 1].strip();
        return REGISTO_COMERCIAL.matcher(registo).find() && registo.replaceAll("\\D", "").equals(nif);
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
        // Seguir o bloco de morada até ao rótulo, à separação de secção ou ao NIF anterior.
        for (int i = indiceLinha - 1; i >= 0; i--) {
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

    /** A emissão é a data do movimento. Uma data de vencimento isolada exige revisão manual. */
    static LocalDate procurarData(String texto) {
        if (texto == null) return null;
        LocalDate primeira = null;
        LocalDate comRotulo = null;
        String rotuloAnterior = "";
        for (String linha : texto.split("\\R")) {
            Matcher datasNaLinha = DATA.matcher(linha);
            int inicio = 0;
            while (datasNaLinha.find()) {
                // Numa linha com duas datas, cada uma usa apenas o texto que a precede.
                String rotulo = normalizarParaPesquisa(linha.substring(inicio, datasNaLinha.start()));
                // Por vezes o OCR coloca a data sozinha na linha seguinte.
                if (inicio == 0 && rotulo.isBlank()) rotulo = rotuloAnterior;
                inicio = datasNaLinha.end();
                LocalDate data = dataNaLinha(datasNaLinha.group());
                if (data == null || rotulo.contains("vencimento") || rotulo.contains("pagamento")
                        || rotulo.contains("data limite") || rotulo.contains("validade")) continue;
                if (rotulo.contains("emissao") || rotulo.contains("data da fatura")
                        || rotulo.contains("data do documento")) return data;
                if (comRotulo == null && rotulo.contains("data")) comRotulo = data;
                if (primeira == null) primeira = data;
            }
            rotuloAnterior = inicio == 0 ? normalizarParaPesquisa(linha) : "";
        }
        return comRotulo != null ? comRotulo : primeira;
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
        BigDecimal explicito = null;
        String[] linhas = texto.split("\\R");
        Pattern totalFinal = Pattern.compile("(?iu)\\btotal(?:\\s+(?:pago|a pagar))?\\s*:?\\s*(?:€\\s*)?\\d[\\d .]*[.,]\\d{2}\\s*(?:€|EUR)?\\s*$");
        for (int i = 0; i < linhas.length; i++) {
            String linha = linhas[i];
            Matcher finalLinha = totalFinal.matcher(linha);
            if (finalLinha.find()) {
                String prefixo = linha.substring(0, finalLinha.start()).strip();
                if (prefixo.matches("(?iu).*\\b(?:sub|iva|imposto|desconto)\\s*:?")) continue;
                explicito = ultimoValor(finalLinha.group());
                continue;
            }
            if (linha.strip().matches("(?iu)total(?:\\s+(?:pago|a pagar))?\\s*:?") && i + 1 < linhas.length
                    && linhas[i + 1].strip().matches("(?iu)\\d[\\d .]*[.,]\\d{2}\\s*(?:€|EUR)?")) {
                explicito = ultimoValor(linhas[i + 1]);
                continue;
            }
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
        return explicito != null ? explicito : total;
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

    private static String nomeJuntoAoNif(String texto, String nif) {
        String[] linhas = texto.split("\\R");
        for (int i = 0; i < linhas.length; i++) {
            if (!linhas[i].replaceAll("\\D", "").contains(nif)) continue;
            for (int j = i; j >= Math.max(0, i - 7); j--) {
                String nome = linhas[j].split("(?iu)\\s+[-–]\\s+(?:NIPC|NIF)\\b", 2)[0].strip();
                if (ROTULO_CLIENTE.matcher(nome).find()) break;
                if (nome.matches("(?iu).{2,240}\\b(?:Lda\\.?|S\\.A\\.?)")) return nome;
            }
        }
        return null;
    }

    private static String primeiraLinha(String texto) {
        for (String linha : texto.split("\\R")) {
            String limpa = linha.trim();
            if (limpa.matches("(?iu)(?:nif|nipc|contribuinte|cliente)\\b.*")) return null;
            if (limpa.matches("(?iu)(?:segunda via|duplicado|original|nif|nipc|factura|fatura)\\s*:?")) return null;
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
        if (conta >= MINIMO_CARATERES_TEXTO) return true;
        // Uma camada curta pode conter apenas o total ou um NIF legível.
        if (texto.toLowerCase(Locale.ROOT).contains("total") && procurarTotal(texto) != null) return true;
        var nifs = identificarNifs(texto);
        return nifs.emitente() != null || !nifs.opcoes().isEmpty();
    }
}
