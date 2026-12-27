package com.gestaofinanceira.service.lerpdf;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/**
 * O que se conseguiu ler de uma fatura (UC18, QR fiscal).
 * <p>
 * É só uma <b>proposta</b>: nada é gravado. O utilizador revê, corrige com os setters o que
 * estiver errado ou em falta e só depois confirma ({@link RegistoFaturaService#confirmar}).
 * Um PDF sem QR fiscal válido permite preencher os campos à mão. Ao anexar,
 * uma falha de leitura deixa o documento anterior intacto.
 */
public class LeituraFatura {

    public static final String ORIGEM_QR = "QR fiscal";
    public static final String ORIGEM_MANUAL = "Manual";

    private final String origem;
    private final Anexo anexo;
    private String nif;
    private LocalDate data;
    private BigDecimal total;
    private String nomeComercial;
    private String indicioRubrica;

    public static LeituraFatura lerFatura(Path pdf) {
        return ler(pdf, false);
    }

    /** Exige um ficheiro que possa ser guardado, mesmo quando não há QR fiscal. */
    public static LeituraFatura lerParaAnexar(Path pdf) {
        return ler(pdf, true);
    }

    /** O leitor e a gravação usam a mesma versão do ficheiro, mesmo se o original mudar. */
    public static final class Anexo {
        private final String nome;
        private final byte[] conteudo;

        private Anexo(String nome, byte[] conteudo) {
            this.nome = nome;
            this.conteudo = conteudo;
        }

        public String nome() { return nome; }
        public byte[] conteudo() { return conteudo.clone(); }
    }

    public Anexo getAnexo() {
        return anexo;
    }

    private static boolean extensaoPdf(Path pdf) {
        return pdf != null && pdf.getFileName() != null
                && pdf.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf");
    }

    public static boolean parecePdfLocal(Path pdf) {
        if (!extensaoPdf(pdf) || !Files.isRegularFile(pdf, LinkOption.NOFOLLOW_LINKS)) return false;
        try (InputStream entrada = Files.newInputStream(pdf)) {
            return "%PDF-".equals(new String(entrada.readNBytes(5), StandardCharsets.US_ASCII));
        } catch (IOException erro) {
            return false;
        }
    }

    private static Anexo lerAnexo(Path pdf) {
        if (!Files.isRegularFile(pdf, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Escolhe um PDF local válido.");
        }
        try (InputStream entrada = Files.newInputStream(pdf, LinkOption.NOFOLLOW_LINKS)) {
            byte[] dados = entrada.readNBytes(RegistoFaturaService.LIMITE_PDF + 1);
            if (dados.length > RegistoFaturaService.LIMITE_PDF) {
                throw new IllegalArgumentException("Escolhe um PDF até 10 MB.");
            }
            if (dados.length < 5 || !"%PDF-".equals(new String(dados, 0, 5, StandardCharsets.US_ASCII))) {
                throw new IllegalArgumentException("Escolhe um PDF local válido.");
            }
            return new Anexo(pdf.getFileName().toString(), dados);
        } catch (IOException erro) {
            throw new IllegalArgumentException("Não foi possível ler o PDF. Escolhe novamente o ficheiro.", erro);
        }
    }

    private static LeituraFatura ler(Path pdf, boolean anexar) {
        if (!extensaoPdf(pdf)) throw new IllegalArgumentException("Seleciona um ficheiro PDF.");
        Anexo anexo = anexar ? lerAnexo(pdf) : null;
        Set<QrFiscal> codigos;
        String indicio;
        try (PDDocument documento = anexar ? Loader.loadPDF(anexo.conteudo) : Loader.loadPDF(pdf.toFile())) {
            if (anexar && documento.getNumberOfPages() == 0) throw new IOException("PDF sem páginas.");
            codigos = QrFiscal.ler(documento);
            indicio = codigos.size() > 1 ? null : lerIndicio(documento);
        } catch (IOException | RuntimeException erro) {
            if (anexar) throw new IllegalArgumentException("Escolhe um PDF legível, com páginas e sem palavra-passe.", erro);
            // Não usar o QR de uma leitura parcial se falhar uma página.
            return new LeituraFatura(ORIGEM_MANUAL);
        }
        if (codigos.size() > 1) {
            throw new IllegalArgumentException("O PDF contém várias faturas. Seleciona uma fatura de cada vez.");
        }
        LeituraFatura proposta = new LeituraFatura(codigos.isEmpty() ? ORIGEM_MANUAL : ORIGEM_QR, anexo);
        proposta.indicioRubrica = indicio;
        if (codigos.isEmpty()) return proposta;
        QrFiscal qr = codigos.iterator().next();
        proposta.setNif(qr.nif());
        proposta.setData(qr.data());
        proposta.setTotal(qr.total());
        return proposta;
    }

    // O texto só ajuda a escolher a rubrica. Os dados fiscais continuam a vir do QR.
    private static String lerIndicio(PDDocument documento) {
        try {
            PDFTextStripper leitor = new PDFTextStripper();
            leitor.setSortByPosition(true);
            return ClassificacaoFatura.indicio(leitor.getText(documento));
        } catch (IOException | RuntimeException erro) {
            return null; // Uma falha no texto opcional não invalida um QR legível.
        }
    }

    public String getIndicioRubrica() {
        return indicioRubrica;
    }

    public LeituraFatura(String origem) {
        this(origem, null);
    }

    private LeituraFatura(String origem, Anexo anexo) {
        if (!ORIGEM_QR.equals(origem) && !ORIGEM_MANUAL.equals(origem)) {
            throw new IllegalArgumentException("Origem da leitura desconhecida.");
        }
        this.origem = origem;
        this.anexo = anexo;
    }

    /** @return de onde vieram os dados: QR fiscal ou manual */
    public String getOrigem() {
        return origem;
    }

    /** @return {@code true} se o utilizador tiver de preencher tudo à mão */
    public boolean isManual() {
        return ORIGEM_MANUAL.equals(origem);
    }

    /** @return nomes dos campos que ainda faltam (o ecrã pode destacá-los) */
    public List<String> camposEmFalta() {
        List<String> falta = new ArrayList<>();
        if (data == null) {
            falta.add("data");
        }
        if (total == null) {
            falta.add("total");
        }
        return falta;
    }

    /** @return {@code true} se já tiver a data e o total (o NIF e o nome comercial são opcionais) */
    public boolean isCompleta() {
        return camposEmFalta().isEmpty();
    }

    public String getNif() {
        return nif;
    }

    /** O NIF é opcional (o fornecedor é opcional no movimento). Espaços são removidos. */
    public void setNif(String nif) {
        this.nif = (nif == null || nif.trim().isEmpty()) ? null : nif.replace(" ", "").trim();
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        if (total != null && total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O total tem de ser maior que zero.");
        }
        this.total = total;
    }

    public String getNomeComercial() {
        return nomeComercial;
    }

    public void setNomeComercial(String nomeComercial) {
        this.nomeComercial = (nomeComercial == null || nomeComercial.trim().isEmpty()) ? null : nomeComercial.trim();
    }

    @Override
    public String toString() {
        return "LeituraFatura{origem=" + origem + ", nif=" + nif + ", data=" + data
                + ", total=" + total + ", nomeComercial=" + nomeComercial + '}';
    }
}
