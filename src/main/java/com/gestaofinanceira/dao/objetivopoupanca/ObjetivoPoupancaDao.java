package com.gestaofinanceira.dao.objetivopoupanca;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import java.util.List;

public interface ObjetivoPoupancaDao extends GenericDao<ObjetivoPoupanca> {
    List<ObjetivoPoupanca> listarPorOrcamento(Long orcamentoAnualId);
    List<ObjetivoPoupanca> listarAtivosPorOrcamento(Long orcamentoAnualId);
}
