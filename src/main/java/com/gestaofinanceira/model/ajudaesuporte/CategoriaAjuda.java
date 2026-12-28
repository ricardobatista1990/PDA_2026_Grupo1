package com.gestaofinanceira.model.ajudaesuporte;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

/**
 * Categoria de ajuda (chatbot). Relacao reflexiva: uma categoria pode ter uma categoria-pai.
 * Tabela SQL: categoria_ajuda (id, nome, categoria_pai_id, ativo)
 */
public class CategoriaAjuda implements EntidadeIdentificavel {

    private static final int NOME_MAX = 100; // VARCHAR(100) na base de dados

    private Long id;                  // null = ainda nao gravada; depois de atribuido, nao pode mudar
    private String nome;
    private CategoriaAjuda categoriaPai; // null = categoria de topo
    private boolean ativo;

    /** Construtor para uma categoria NOVA (sem id; fica ativa por omissao). */
    public CategoriaAjuda(String nome, CategoriaAjuda categoriaPai) {
        this(null, nome, categoriaPai, true);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). O id pode ser null. */
    public CategoriaAjuda(Long id, String nome, CategoriaAjuda categoriaPai, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null) {
            validarId(id);
        }
        this.id = id;
        setNome(nome);
        setCategoriaPai(categoriaPai);
        this.ativo = ativo;
    }

    // ---------- Getters e setters ----------

    public Long getId() { return id; }

    /**
     * Atribui o id depois de a categoria ser gravada. So pode ser feito uma vez.
     * Depois de atribuido, o id nao pode ser alterado.
     */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public String getNome() { return nome; }

    public void setNome(String nome) {
        if (nome == null) {
            throw new IllegalArgumentException("O nome da categoria é obrigatório.");
        }
        String limpo = nome.trim();
        if (limpo.isEmpty()) {
            throw new IllegalArgumentException("O nome da categoria é obrigatório.");
        }
        if (limpo.length() > NOME_MAX) {
            throw new IllegalArgumentException("O nome não pode ter mais de " + NOME_MAX + " caracteres.");
        }
        this.nome = limpo;
    }

    public CategoriaAjuda getCategoriaPai() { return categoriaPai; }

    public void setCategoriaPai(CategoriaAjuda categoriaPai) {
        if (categoriaPai == this) {
            throw new IllegalArgumentException("Uma categoria não pode ser subcategoria de si própria.");
        }
        // Mesmo id = mesma categoria gravada, mesmo que seja outra instancia.
        // Os ciclos mais longos (A -> B -> A) sao verificados no service.
        if (categoriaPai != null && this.id != null && this.id.equals(categoriaPai.getId())) {
            throw new IllegalArgumentException("Uma categoria não pode ser subcategoria de si própria.");
        }
        this.categoriaPai = categoriaPai;
    }

    public boolean isAtivo() { return ativo; }

    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    // ---------- Metodos uteis ----------

    /** true se for uma categoria de topo (sem pai). */
    public boolean isTopo() {
        return categoriaPai == null;
    }

    // ---------- Validacao do id (privado) ----------

    private static void validarId(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("O id tem de ser um numero positivo.");
        }
    }

    // ---------- Metodos herdados de Object ----------

    /**
     * Duas categorias sao iguais se tiverem o mesmo id atribuido.
     * Sem id, so sao iguais a si proprias.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CategoriaAjuda)) return false;
        CategoriaAjuda outra = (CategoriaAjuda) obj;
        return id != null && id.equals(outra.id);
    }

    /**
     * O hashCode nao depende do id, por isso nao muda quando o id e atribuido.
     * Se mudasse, um HashSet deixaria de encontrar o objeto inserido antes da atribuicao.
     * Custo: todas as categorias caem no mesmo balde do HashSet. Para o tamanho desta
     * aplicacao, e uma troca aceitavel.
     */
    @Override
    public int hashCode() {
        return CategoriaAjuda.class.hashCode();
    }

    @Override
    public String toString() {
        return "CategoriaAjuda{id=" + id + ", nome='" + nome + "', pai="
                + (categoriaPai == null ? "nenhum" : categoriaPai.getNome())
                + ", ativo=" + ativo + "}";
    }
}