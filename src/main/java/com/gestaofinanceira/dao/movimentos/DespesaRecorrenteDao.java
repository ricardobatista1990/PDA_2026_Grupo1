package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import java.util.List;

public interface DespesaRecorrenteDao extends GenericDao<DespesaRecorrente> {
    List<DespesaRecorrente> listarAtivas();
}
