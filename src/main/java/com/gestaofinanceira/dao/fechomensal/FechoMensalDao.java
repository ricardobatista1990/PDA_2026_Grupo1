package com.gestaofinanceira.dao.fechomensal;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import java.util.List;
import java.util.Optional;

public interface FechoMensalDao extends GenericDao<FechoMensal> {
    Optional<FechoMensal> procurarPorAgregadoAnoMes(Long agregadoId, int ano, int mes);
    List<FechoMensal> listarPorAgregado(Long agregadoId);

    /** Reabre um fecho, preservando o registo histórico. */
    boolean reabrir(Long id);
}
