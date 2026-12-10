package com.gestaofinanceira.dao;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import java.util.List;
import java.util.Optional;

/**
 * Contrato genérico CRUD para entidades persistentes identificadas por Long (INT UNSIGNED).
 */
public interface GenericDao<T extends EntidadeIdentificavel> {

    T inserir(T entidade);

    boolean atualizar(T entidade);

    Optional<T> procurarPorId(Long id);

    List<T> listarTodos();

    /**
     * Remove ou desativa logicamente o registo, de acordo com o esquema e as regras do domínio.
     * Para entidades sem coluna de eliminação lógica, a implementação pode aplicar uma
     * transição de estado ou rejeitar a operação para preservar o histórico.
     */
    boolean eliminar(Long id);
}
