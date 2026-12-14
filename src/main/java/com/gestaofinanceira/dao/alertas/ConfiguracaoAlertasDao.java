package com.gestaofinanceira.dao.alertas;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import java.util.Optional;

public interface ConfiguracaoAlertasDao extends GenericDao<ConfiguracaoAlertas> {
    Optional<ConfiguracaoAlertas> procurarPorMembro(Long membroId);
}
