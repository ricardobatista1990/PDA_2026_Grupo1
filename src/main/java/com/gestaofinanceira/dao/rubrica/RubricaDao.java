package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.rubrica.Rubrica;
import java.util.List;
import java.util.Optional;

public interface RubricaDao extends GenericDao<Rubrica> {
    Optional<Rubrica> procurarPorNome(String nome);
    List<Rubrica> listarAtivas();
    List<Rubrica> listarPorTipo(Long tipoRubricaId);
}
