package com.gestaofinanceira.model.rubrica;

public enum TipoRubrica {
    GASTO("Gasto", "Despesa"),
    RENDIMENTO("Rendimento", "Rendimento");

    private final String categoria;
    private final String designacaoSql;

    TipoRubrica(String categoria, String designacaoSql) {
        this.categoria = categoria;
        this.designacaoSql = designacaoSql;
    }

    public String getCategoria() {
        return categoria;
    }

    // O primeiro valor de cada tipo e o nome usado na aplicacao. O segundo e o nome usado no SQL.
    // O repositorio podera usar "Despesa" para procurar o tipo "Gasto". "Rendimento" tem o mesmo nome nos dois.
    public String getDesignacaoSql() {
        return designacaoSql;
    }
}
