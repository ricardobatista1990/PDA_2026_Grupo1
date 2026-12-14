package com.gestaofinanceira.dao.convite;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.convite.EstadoConvite;
import java.util.List;
import java.util.Optional;

public interface EstadoConviteDao extends GenericDao<EstadoConvite> {
    Optional<EstadoConvite> procurarPorDesignacao(String designacao);
    List<EstadoConvite> listarAtivos();
}
