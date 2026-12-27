package com.gestaofinanceira.model.integracao;

/**
 * Exceção verificada (checked) lançada quando os dados de uma configuração
 * não cumprem as regras da base de dados / do negócio.
 * Guarda o nome do campo em falta para o controller poder dar foco ao campo certo.
 */
public class ValidacaoException extends Exception {

    private static final long serialVersionUID = 2150527097931309654L;
    private final String campo;

    public ValidacaoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    /** Nome do atributo inválido (ex.: "porta"). */
    public String getCampo() {
        return campo;
    }
}