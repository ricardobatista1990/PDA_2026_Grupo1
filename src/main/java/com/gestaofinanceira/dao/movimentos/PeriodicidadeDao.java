package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import java.util.Optional;

public interface PeriodicidadeDao extends GenericDao<Periodicidade> {
    Optional<Periodicidade> procurarPorDesignacao(String designacao);
}
