package com.gestaofinanceira.dao.orcamento;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface LinhaOrcamentoDao extends GenericDao<LinhaOrcamento> {
    List<LinhaOrcamento> listarPorOrcamento(Long orcamentoAnualId);
    /** Agrupa as linhas por ID usando os orçamentos e o catálogo já lidos na transação. */
    Map<Long, List<LinhaOrcamento>> listarPorOrcamentos(List<OrcamentoAnual> orcamentos, List<Rubrica> rubricas);
    Optional<LinhaOrcamento> procurarPorOrcamentoERubrica(Long orcamentoAnualId, Long rubricaId);
}
