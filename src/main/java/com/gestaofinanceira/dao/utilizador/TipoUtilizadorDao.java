package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import java.util.List;
import java.util.Optional;

public interface TipoUtilizadorDao extends GenericDao<TipoUtilizador> {
    Optional<TipoUtilizador> procurarPorDesignacao(String designacao);
    List<TipoUtilizador> listarAtivos();
}
