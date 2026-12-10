package com.gestaofinanceira.dao.convite;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.convite.Convite;
import java.util.List;

public interface ConviteDao extends GenericDao<Convite> {
    List<Convite> listarPorAgregado(Long agregadoId);
    List<Convite> listarPendentesPorEmail(String email);
}
