package com.gestaofinanceira.dao.integracao;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import java.util.Optional;

public interface ConfiguracaoServicoEmailDao extends GenericDao<ConfiguracaoServicoEmail> {
    Optional<ConfiguracaoServicoEmail> procurarAtiva();
}
