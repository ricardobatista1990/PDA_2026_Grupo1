package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.membro.Membro;
import java.util.List;
import java.util.Optional;

public interface MembroDao extends GenericDao<Membro> {
    List<Membro> listarPorAgregado(Long agregadoId);
    List<Membro> listarPorUtilizador(Long utilizadorId);
    Optional<Membro> procurarAtivoPorUtilizadorEAgregado(Long utilizadorId, Long agregadoId);
}
