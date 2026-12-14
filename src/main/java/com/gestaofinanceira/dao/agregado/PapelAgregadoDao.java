package com.gestaofinanceira.dao.agregado;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import java.util.Optional;

public interface PapelAgregadoDao extends GenericDao<PapelAgregado> {
    Optional<PapelAgregado> procurarPorDesignacao(String designacao);
}
