package com.gestaofinanceira.dao.notificacao;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;
import java.util.List;
import java.util.Optional;

public interface TipoNotificacaoDao extends GenericDao<TipoNotificacao> {
    Optional<TipoNotificacao> procurarPorDesignacao(String designacao);
    List<TipoNotificacao> listarAtivos();
}
