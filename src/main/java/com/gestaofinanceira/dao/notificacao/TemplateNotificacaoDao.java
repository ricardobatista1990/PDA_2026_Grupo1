package com.gestaofinanceira.dao.notificacao;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import java.util.List;

public interface TemplateNotificacaoDao extends GenericDao<TemplateNotificacao> {
    List<TemplateNotificacao> listarAtivos();
    List<TemplateNotificacao> listarPorTipo(Long tipoNotificacaoId);
}
