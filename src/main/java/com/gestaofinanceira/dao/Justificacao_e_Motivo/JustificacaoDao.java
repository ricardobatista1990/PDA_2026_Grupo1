package com.gestaofinanceira.dao.Justificacao_e_Motivo;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import java.util.List;

public interface JustificacaoDao extends GenericDao<Justificacao> {
    List<Justificacao> listarPorMovimento(Long movimentoId);
}
