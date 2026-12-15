package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import java.util.List;

public interface DespesaDivididaDao extends GenericDao<DespesaDividida> {
    boolean existePorMovimento(Long movimentoId);

    List<DespesaDividida> listarPorMovimento(Long movimentoId);
    List<DespesaDividida> listarPorUtilizador(Long utilizadorId);
}
