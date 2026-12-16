package com.gestaofinanceira.dao.ajudaesuporte;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.ajudaesuporte.PerguntaFrequente;
import java.util.List;

public interface PerguntaFrequenteDao extends GenericDao<PerguntaFrequente> {
    List<PerguntaFrequente> listarPorCategoria(Long categoriaAjudaId);
    List<PerguntaFrequente> pesquisarPorTexto(String termo);
}
