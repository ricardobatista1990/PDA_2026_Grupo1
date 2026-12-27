package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.Membro;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface MembroDao extends GenericDao<Membro> {
    List<Membro> listarPorAgregado(Long agregadoId);
    Map<Long, List<Membro>> listarPorAgregados(List<Agregado> agregados);
    List<Membro> listarPorUtilizador(Long utilizadorId);
    /** Muda o estado apenas se a participação ainda estiver pendente e sem saída. */
    boolean responderProposta(Long membroId, Long novoEstadoId);

    Optional<Membro> procurarAtivoPorUtilizadorEAgregado(Long utilizadorId, Long agregadoId);
}
