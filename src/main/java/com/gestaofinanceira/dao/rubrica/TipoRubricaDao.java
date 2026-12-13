package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import java.util.Optional;

public interface TipoRubricaDao extends GenericDao<TipoRubrica> {
    Optional<TipoRubrica> procurarPorDesignacao(String designacao);
}
