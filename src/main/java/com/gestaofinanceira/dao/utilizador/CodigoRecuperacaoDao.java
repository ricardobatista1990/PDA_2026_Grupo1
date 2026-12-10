package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import java.util.List;
import java.util.Optional;

public interface CodigoRecuperacaoDao extends GenericDao<CodigoRecuperacao> {
    Optional<CodigoRecuperacao> procurarUltimoValidoPorUtilizador(Long utilizadorId);
    List<CodigoRecuperacao> listarPorUtilizador(Long utilizadorId);
}
