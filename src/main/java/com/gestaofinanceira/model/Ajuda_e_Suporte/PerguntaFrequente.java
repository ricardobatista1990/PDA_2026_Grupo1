package com.gestaofinanceira.model.Ajuda_e_Suporte;

import org.example.Ajuda_e_Suporte.CategoriaAjuda;

/**
 * Pergunta frequente (FAQ) de uma categoria de ajuda.
 * Tabela SQL: pergunta_frequente (id, categoria_ajuda_id, pergunta, resposta, ativo)
 */
public class PerguntaFrequente {

    private static final int PERGUNTA_MAX = 500; // VARCHAR(500) na base de dados

    private int id;                          // 0 = ainda nao gravada na BD
    private CategoriaAjuda categoria;        // associacao: cada pergunta pertence a 1 categoria
    private String pergunta;
    private String resposta;
    private boolean ativo;

    /** Construtor para uma pergunta NOVA (ainda sem id; fica ativa por omissao). */
    public PerguntaFrequente(CategoriaAjuda categoria, String pergunta, String resposta) {
        this(0, categoria, pergunta, resposta, true);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). */
    public PerguntaFrequente(int id, CategoriaAjuda categoria, String pergunta, String resposta, boolean ativo) {
        this.id = id;
        setCategoria(categoria);
        setPergunta(pergunta);
        setResposta(resposta);
        this.ativo = ativo;
    }

    // ---------- Getters e setters ----------

    public int getId() { return id; }

    public void setId(int id) { this.id = id; }

    public CategoriaAjuda getCategoria() { return categoria; }

    public void setCategoria(CategoriaAjuda categoria) {
        if (categoria == null) {
            throw new IllegalArgumentException("A pergunta tem de pertencer a uma categoria.");
        }
        this.categoria = categoria;
    }

    public String getPergunta() { return pergunta; }

    public void setPergunta(String pergunta) {
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("A pergunta e obrigatoria.");
        }
        if (pergunta.length() > PERGUNTA_MAX) {
            throw new IllegalArgumentException("A pergunta nao pode ter mais de " + PERGUNTA_MAX + " carateres.");
        }
        this.pergunta = pergunta.trim();
    }

    public String getResposta() { return resposta; }

    public void setResposta(String resposta) {
        if (resposta == null || resposta.isBlank()) {
            throw new IllegalArgumentException("A resposta e obrigatoria.");
        }
        this.resposta = resposta.trim();
    }

    public boolean isAtivo() { return ativo; }

    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    // ---------- Metodos uteis ----------

    /** Ajuda do pesquisar(texto) do diagrama: true se o texto aparece na pergunta ou na resposta. */
    public boolean contemTexto(String texto) {
        if (texto == null || texto.isBlank()) return false;
        String t = texto.toLowerCase();
        return pergunta.toLowerCase().contains(t) || resposta.toLowerCase().contains(t);
    }

    // ---------- Metodos herdados de Object ----------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof PerguntaFrequente)) return false;
        PerguntaFrequente outra = (PerguntaFrequente) obj;
        return id != 0 && id == outra.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "PerguntaFrequente{id=" + id + ", categoria=" + categoria.getNome()
                + ", pergunta='" + pergunta + "', ativo=" + ativo + "}";
    }
}