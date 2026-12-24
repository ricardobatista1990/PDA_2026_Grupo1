package com.gestaofinanceira.service.lerpdf;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * O que se conseguiu ler de uma fatura (UC18, QR fiscal).
 * <p>
 * É só uma <b>proposta</b>: nada é gravado. O utilizador revê, corrige com os setters o que
 * estiver errado ou em falta e só depois confirma ({@link RegistoFaturaService#confirmar}).
 * Se a leitura falhar, vem vazia e com origem {@link #ORIGEM_MANUAL}: o utilizador preenche à mão.
 */
public class LeituraFatura {

    public static final String ORIGEM_QR = "QR fiscal";
    public static final String ORIGEM_MANUAL = "Manual";

    private final String origem;
    private String nif;
    private LocalDate data;
    private BigDecimal total;
    private String nomeComercial;

    public static LeituraFatura lerFatura(Path pdf) {
        if (pdf == null || pdf.getFileName() == null
                || !pdf.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) {
            throw new IllegalArgumentException("Seleciona um ficheiro PDF.");
        }
        var codigos = QrFiscal.ler(pdf);
        if (codigos.size() > 1) {
            throw new IllegalArgumentException("O PDF contém várias faturas. Seleciona uma fatura de cada vez.");
        }
        if (codigos.isEmpty()) return new LeituraFatura(ORIGEM_MANUAL);
        var qr = codigos.iterator().next();
        var proposta = new LeituraFatura(ORIGEM_QR);
        proposta.setNif(qr.nif());
        proposta.setData(qr.data());
        proposta.setTotal(qr.total());
        return proposta;
    }

    public LeituraFatura(String origem) {
        if (!ORIGEM_QR.equals(origem) && !ORIGEM_MANUAL.equals(origem)) {
            throw new IllegalArgumentException("Origem da leitura desconhecida.");
        }
        this.origem = origem;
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
