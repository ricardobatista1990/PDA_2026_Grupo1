package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import java.util.Optional;

public interface TipoTrabalhadorDao extends GenericDao<TipoTrabalhador> {
    Optional<TipoTrabalhador> procurarPorDesignacao(String designacao);
}
