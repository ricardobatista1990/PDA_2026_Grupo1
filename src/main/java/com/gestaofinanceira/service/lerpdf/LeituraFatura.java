package com.gestaofinanceira.service.lerpdf;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * O que se conseguiu ler de uma fatura (UC18, cenário OCR).
 * <p>
 * É só uma <b>proposta</b>: nada é gravado. O utilizador revê, corrige com os setters o que
 * estiver errado ou em falta e só depois confirma ({@link RegistoFaturaService#confirmar}).
 * Se a leitura falhar, vem vazia e com origem {@link #ORIGEM_MANUAL}: o utilizador preenche à mão.
 */
public class LeituraFatura {

    public static final String ORIGEM_DIGITAL = "PDF digital";
    public static final String ORIGEM_OCR = "PDF digitalizado (OCR)";
    public static final String ORIGEM_MANUAL = "Manual";

    private final String origem;
    private String nif;
    private List<String> nifsPorConfirmar = List.of();

    public List<String> getNifsPorConfirmar() { return nifsPorConfirmar; }
    void setNifsPorConfirmar(List<String> opcoes) { nifsPorConfirmar = List.copyOf(opcoes); }
    private LocalDate data;
    private BigDecimal total;
    private boolean moedaEstrangeira;

    public boolean isMoedaEstrangeira() {
        return moedaEstrangeira;
    }

    void setMoedaEstrangeira(boolean moedaEstrangeira) {
        this.moedaEstrangeira = moedaEstrangeira;
    }
    private String nomeComercial;
    private String indicioRubrica;

    public String getIndicioRubrica() { return indicioRubrica; }
    void setIndicioRubrica(String nome) { indicioRubrica = nome; }

    public LeituraFatura(String origem) {
        if (!ORIGEM_DIGITAL.equals(origem) && !ORIGEM_OCR.equals(origem) && !ORIGEM_MANUAL.equals(origem)) {
            throw new IllegalArgumentException("Origem da leitura desconhecida.");
        }
        this.origem = origem;
    }

    /** @return de onde vieram os dados: PDF digital, OCR ou manual */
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
