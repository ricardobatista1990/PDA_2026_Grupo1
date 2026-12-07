package com.gestaofinanceira.model.Documento_PDF;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.movimentos.Movimento;
import java.util.Objects;

/**
 * Documento PDF (fatura ou recibo) associado a um movimento.
 * Tabela SQL: documento_pdf (id, movimento_id, nome_ficheiro, caminho)
 *
 * Regras (cartao M08):
 *  - Cada documento pertence a exatamente um movimento.
 *  - Um movimento pode ter zero ou um documento. Esta regra e garantida no SQL
 *    (UNIQUE em movimento_id) e na camada DAO, nao aqui.
 *  - Nao implementa OCR.
 */
public class DocumentoPdf implements EntidadeIdentificavel {

    private static final int NOME_MAX = 255;     // VARCHAR(255) na base de dados
    private static final int CAMINHO_MAX = 500;  // VARCHAR(500) na base de dados

    private Long id;                  // null = ainda nao gravado na BD
    private Movimento movimento;      // associacao: cada documento pertence a 1 movimento
    private String nomeFicheiro;
    private String caminho;

    /** Construtor para um documento NOVO (ainda sem id). */
    public DocumentoPdf(Movimento movimento, String nomeFicheiro, String caminho) {
        this(null, movimento, nomeFicheiro, caminho);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). O id pode ser null. */
    public DocumentoPdf(Long id, Movimento movimento, String nomeFicheiro, String caminho) {
        ValidacaoId.validar(id);
        setId(id);
        setMovimento(movimento);
        setNomeFicheiro(nomeFicheiro);
        setCaminho(caminho);
    }

    // ---------- Getters e setters ----------

    public Long getId() { return id; }

    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public Movimento getMovimento() { return movimento; }

    public void setMovimento(Movimento movimento) {
        if (movimento == null) {
            throw new IllegalArgumentException("O documento tem de pertencer a um movimento.");
        }
        this.movimento = movimento;
    }

    public String getNomeFicheiro() { return nomeFicheiro; }

    public void setNomeFicheiro(String nomeFicheiro) {
        if (nomeFicheiro == null) {
            throw new IllegalArgumentException("O nome do ficheiro e obrigatorio.");
        }
        String limpo = nomeFicheiro.trim();
        if (limpo.isEmpty()) {
            throw new IllegalArgumentException("O nome do ficheiro e obrigatorio.");
        }
        if (limpo.length() > NOME_MAX) {
            throw new IllegalArgumentException("O nome do ficheiro nao pode ter mais de " + NOME_MAX + " carateres.");
        }
        this.nomeFicheiro = limpo;
    }

    public String getCaminho() { return caminho; }

    public void setCaminho(String caminho) {
        if (caminho == null) {
            throw new IllegalArgumentException("O caminho do ficheiro e obrigatorio.");
        }
        String limpo = caminho.trim();
        if (limpo.isEmpty()) {
            throw new IllegalArgumentException("O caminho do ficheiro e obrigatorio.");
        }
        if (limpo.length() > CAMINHO_MAX) {
            throw new IllegalArgumentException("O caminho nao pode ter mais de " + CAMINHO_MAX + " carateres.");
        }
        this.caminho = limpo;
    }

    // ---------- Metodos herdados de Object ----------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof DocumentoPdf)) return false;
        DocumentoPdf outro = (DocumentoPdf) obj;
        return id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return DocumentoPdf.class.hashCode();
    }

    @Override
    public String toString() {
        return "DocumentoPdf{id=" + id + ", nomeFicheiro='" + nomeFicheiro
                + "', caminho='" + caminho + "'}";
    }
}