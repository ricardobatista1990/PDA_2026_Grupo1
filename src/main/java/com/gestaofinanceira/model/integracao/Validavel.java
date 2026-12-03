package com.gestaofinanceira.model.integracao;

import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Contrato para objetos que sabem verificar se os seus dados estão prontos
 * para serem guardados na base de dados.
 */
public interface Validavel {

    /**
     * @throws ValidacaoException se algum atributo for inválido
     */
    void validar() throws ValidacaoException;
}
