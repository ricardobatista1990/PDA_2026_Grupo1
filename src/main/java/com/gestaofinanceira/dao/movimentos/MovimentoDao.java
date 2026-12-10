package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.movimentos.Movimento;
import java.time.LocalDate;
import java.util.List;

public interface MovimentoDao extends GenericDao<Movimento> {
    List<Movimento> listarPorAgregado(Long agregadoId);
    List<Movimento> listarPorAgregadoEPeriodo(Long agregadoId, LocalDate inicio, LocalDate fim);
    List<Movimento> listarPorUtilizador(Long utilizadorId);
    List<Movimento> listarPorRubrica(Long rubricaId);
}
