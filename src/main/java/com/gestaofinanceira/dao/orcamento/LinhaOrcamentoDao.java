package com.gestaofinanceira.dao.orcamento;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import java.util.List;
import java.util.Optional;

public interface LinhaOrcamentoDao extends GenericDao<LinhaOrcamento> {
    List<LinhaOrcamento> listarPorOrcamento(Long orcamentoAnualId);
    Optional<LinhaOrcamento> procurarPorOrcamentoERubrica(Long orcamentoAnualId, Long rubricaId);
}
