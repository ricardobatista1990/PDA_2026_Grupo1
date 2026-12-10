package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import java.util.Optional;

public interface EstadoParticipacaoDao extends GenericDao<EstadoParticipacao> {
    Optional<EstadoParticipacao> procurarPorDesignacao(String designacao);
}
