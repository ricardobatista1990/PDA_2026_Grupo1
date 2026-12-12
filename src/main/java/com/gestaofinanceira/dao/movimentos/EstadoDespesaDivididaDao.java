package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.movimentos.EstadoDespesaDividida;
import java.util.Optional;

public interface EstadoDespesaDivididaDao extends GenericDao<EstadoDespesaDividida> {
    Optional<EstadoDespesaDividida> procurarPorDesignacao(String designacao);
}
