package com.gestaofinanceira.dao.integracao;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.integracao.ConfiguracaoApi;
import java.util.List;
import java.util.Optional;

public interface ConfiguracaoApiDao extends GenericDao<ConfiguracaoApi> {
    Optional<ConfiguracaoApi> procurarPorNome(String nome);
    List<ConfiguracaoApi> listarAtivas();
}
