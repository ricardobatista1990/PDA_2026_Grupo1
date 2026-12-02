package com.gestaofinanceira.model.Ajuda_e_Suporte;

/**
 * Categoria de ajuda (chatbot). Relacao reflexiva: uma categoria pode ter uma categoria-pai.
 * Tabela SQL: categoria_ajuda (id, nome, categoria_pai_id, ativo)
 */
public class CategoriaAjuda {

    private static final int NOME_MAX = 100; // VARCHAR(100) na base de dados

    private int id;                        // 0 = ainda nao gravada na BD
    private String nome;
    private CategoriaAjuda categoriaPai;   // null = categoria de topo
    private boolean ativo;

    /** Construtor para uma categoria NOVA (ainda sem id; fica ativa por omissao). */
    public CategoriaAjuda(String nome, CategoriaAjuda categoriaPai) {
        this(0, nome, categoriaPai, true);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). */
    public CategoriaAjuda(int id, String nome, CategoriaAjuda categoriaPai, boolean ativo) {
        this.id = id;
        setNome(nome);
        setCategoriaPai(categoriaPai);
        this.ativo = ativo;
    }

    // ---------- Getters e setters ----------

    public int getId() { return id; }

    public void setId(int id) { this.id = id; }

    public String getNome() { return nome; }

    public void setNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("O nome da categoria e obrigatorio.");
        }
        if (nome.length() > NOME_MAX) {
            throw new IllegalArgumentException("O nome nao pode ter mais de " + NOME_MAX + " carateres.");
        }
        this.nome = nome.trim();
    }

    public CategoriaAjuda getCategoriaPai() { return categoriaPai; }

    public void setCategoriaPai(CategoriaAjuda categoriaPai) {
        if (categoriaPai == this) {
            throw new IllegalArgumentException("Uma categoria nao pode ser pai de si propria.");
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

    // ---------- Metodos herdados de Object ----------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof CategoriaAjuda)) return false;
        CategoriaAjuda outra = (CategoriaAjuda) obj;
        return id != 0 && id == outra.id;   // so compara ids de objetos ja gravados
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "CategoriaAjuda{id=" + id + ", nome='" + nome + "', pai="
                + (categoriaPai == null ? "nenhum" : categoriaPai.getNome())
                + ", ativo=" + ativo + "}";
    }
}