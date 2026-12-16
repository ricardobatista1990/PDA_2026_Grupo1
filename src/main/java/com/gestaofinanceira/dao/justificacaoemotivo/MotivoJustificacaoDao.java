package com.gestaofinanceira.dao.justificacaoemotivo;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;
import java.util.Optional;

public interface MotivoJustificacaoDao extends GenericDao<MotivoJustificacao> {
    Optional<MotivoJustificacao> procurarPorDesignacao(String designacao);
}
