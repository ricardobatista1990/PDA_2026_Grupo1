package com.gestaofinanceira.model.integracao;

/**
 * Métodos de autenticação SMTP suportados.
 * Não há "sem autenticação": utilizador e palavra_passe são NOT NULL no SQL.
 * Na BD (configuracao_servico_email.metodo_autenticacao, VARCHAR(50)) guarda-se a designação.
 */
public enum MetodoAutenticacao {
    PLAIN("PLAIN"),
    LOGIN("LOGIN"),
    CRAM_MD5("CRAM-MD5"),
    XOAUTH2("XOAUTH2");

    private final String designacao;

    private MetodoAutenticacao(String designacao) {
        this.designacao = designacao;
    }

    /** Texto guardado na base de dados. */
    public String getDesignacao() {
        return designacao;
    }

    /** Converte o texto lido da BD na constante correspondente. */
    public static MetodoAutenticacao fromDesignacao(String designacao) {
        for (MetodoAutenticacao metodoAutenticacao : values()) {
            if (metodoAutenticacao.designacao.equalsIgnoreCase(designacao)) {
                return metodoAutenticacao;
            }
        }
        throw new IllegalArgumentException("Método de autenticação desconhecido: " + designacao);
    }

    /** Usado pela ComboBox do JavaFX para mostrar o texto. */
    @Override
    public String toString() {
        return designacao;
    }
}