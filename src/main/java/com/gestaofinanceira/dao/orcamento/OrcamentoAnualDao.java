package com.gestaofinanceira.dao.orcamento;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import java.util.List;
import java.util.Optional;

public interface OrcamentoAnualDao extends GenericDao<OrcamentoAnual> {
    Optional<OrcamentoAnual> procurarPorAgregadoEAno(Long agregadoId, int ano);
    List<OrcamentoAnual> listarPorAgregado(Long agregadoId);
}
