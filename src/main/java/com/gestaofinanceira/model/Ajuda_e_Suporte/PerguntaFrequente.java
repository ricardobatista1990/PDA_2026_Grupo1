package com.gestaofinanceira.model.Ajuda_e_Suporte;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.nio.charset.StandardCharsets;

/**
 * Pergunta frequente (FAQ) de uma categoria de ajuda.
 * Tabela SQL: pergunta_frequente (id, categoria_ajuda_id, pergunta, resposta, ativo)
 *
 * CategoriaAjuda esta no mesmo pacote, por isso nao e preciso import.
 */
public class PerguntaFrequente implements EntidadeIdentificavel {

    private static final int PERGUNTA_MAX = 500;          // VARCHAR(500) na base de dados
    private static final int RESPOSTA_MAX_BYTES = 65535;  // TEXT na base de dados, medido em bytes UTF-8

    private Long id;                // null = ainda nao gravada; depois de atribuido, nao pode mudar
    private CategoriaAjuda categoria;  // cada pergunta pertence a 1 categoria
    private String pergunta;
    private String resposta;
    private boolean ativo;

    /** Construtor para uma pergunta NOVA (sem id; fica ativa por omissao). */
    public PerguntaFrequente(CategoriaAjuda categoria, String pergunta, String resposta) {
        this(null, categoria, pergunta, resposta, true);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). O id pode ser null. */
    public PerguntaFrequente(Long id, CategoriaAjuda categoria, String pergunta,
                             String resposta, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null) {
            validarId(id);
        }
        this.id = id;
        setCategoria(categoria);
        setPergunta(pergunta);
        setResposta(resposta);
        this.ativo = ativo;
    }

    // ---------- Getters e setters ----------

    public Long getId() { return id; }

    /**
     * Atribui o id depois de a pergunta ser gravada. So pode ser feito uma vez.
     */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public CategoriaAjuda getCategoria() { return categoria; }

    public void setCategoria(CategoriaAjuda categoria) {
        if (categoria == null) {
            throw new IllegalArgumentException("A pergunta tem de pertencer a uma categoria.");
        }
        this.categoria = categoria;
    }

    public String getPergunta() { return pergunta; }

    public void setPergunta(String pergunta) {
        if (pergunta == null) {
            throw new IllegalArgumentException("A pergunta e obrigatoria.");
        }
        String limpa = pergunta.trim();
        if (limpa.isEmpty()) {
            throw new IllegalArgumentException("A pergunta e obrigatoria.");
        }
        if (limpa.length() > PERGUNTA_MAX) {
            throw new IllegalArgumentException("A pergunta nao pode ter mais de " + PERGUNTA_MAX + " carateres.");
        }
        this.pergunta = limpa;
    }

    public String getResposta() { return resposta; }

    public void setResposta(String resposta) {
        if (resposta == null) {
            throw new IllegalArgumentException("A resposta e obrigatoria.");
        }
        String limpa = resposta.trim();
        if (limpa.isEmpty()) {
            throw new IllegalArgumentException("A resposta e obrigatoria.");
        }
        if (limpa.getBytes(StandardCharsets.UTF_8).length > RESPOSTA_MAX_BYTES) {
            throw new IllegalArgumentException(
                    "A resposta nao pode ter mais de " + RESPOSTA_MAX_BYTES + " bytes em UTF-8.");
        }
        this.resposta = limpa;
    }

    public boolean isAtivo() { return ativo; }

    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    // ---------- Metodos uteis ----------

    /** Pesquisa simples: true se o texto aparece na pergunta ou na resposta (sem distinguir maiusculas). */
    public boolean contemTexto(String texto) {
        if (texto == null || texto.isBlank()) return false;
        String t = texto.toLowerCase();
        return pergunta.toLowerCase().contains(t) || resposta.toLowerCase().contains(t);
    }

    // ---------- Validacao do id (privado) ----------

    private static void validarId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("O id tem de ser um numero positivo.");
        }
    }

    // ---------- Metodos herdados de Object ----------

    /**
     * Duas perguntas sao iguais se tiverem o mesmo id atribuido.
     * Sem id, so sao iguais a si proprias.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof PerguntaFrequente)) return false;
        PerguntaFrequente outra = (PerguntaFrequente) obj;
        return id != null && id.equals(outra.id);
    }

    /**
     * Mesmo criterio da CategoriaAjuda: o hashCode nao depende do id, para nao mudar
     * depois da atribuicao.
     */
    @Override
    public int hashCode() {
        return PerguntaFrequente.class.hashCode();
    }

    @Override
    public String toString() {
        return "PerguntaFrequente{id=" + id + ", categoria=" + categoria.getNome()
                + ", pergunta='" + pergunta + "', ativo=" + ativo + "}";
    }
}