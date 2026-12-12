package com.gestaofinanceira.dao.agregado;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.agregado.Agregado;
import java.util.List;

public interface AgregadoDao extends GenericDao<Agregado> {
    List<Agregado> listarAtivos();
    List<Agregado> listarPorUtilizador(Long utilizadorId);
}
