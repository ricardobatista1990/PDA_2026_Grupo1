package com.gestaofinanceira.model.integracao;

/**
 * Métodos de encriptação da ligação SMTP.
 * Na BD (configuracao_servico_email.metodo_encriptacao, VARCHAR(50)) guarda-se a designação.
 */
public enum MetodoEncriptacao {
    NENHUMA("Nenhuma", 25),
    STARTTLS("STARTTLS", 587),
    SSL_TLS("SSL/TLS", 465);

    private final String designacao;
    private final int portaPadrao;

    private MetodoEncriptacao(String designacao, int portaPadrao) {
        this.designacao = designacao;
        this.portaPadrao = portaPadrao;
    }

    /** Texto guardado na base de dados. */
    public String getDesignacao() {
        return designacao;
    }

    /** Porta habitualmente usada com este método (sugestão para o formulário). */
    public int getPortaPadrao() {
        return portaPadrao;
    }

    /** Converte o texto lido da BD na constante correspondente. */
    public static MetodoEncriptacao fromDesignacao(String designacao) {
        for (MetodoEncriptacao metodoEncriptacao : values()) {
            if (metodoEncriptacao.designacao.equalsIgnoreCase(designacao)) {
                return metodoEncriptacao;
            }
        }
        throw new IllegalArgumentException("Método de encriptação desconhecido: " + designacao);
    }

    /** Usado pela ComboBox do JavaFX para mostrar o texto. */
    @Override
    public String toString() {
        return designacao;
    }
}