package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.util.List;
import java.util.Optional;

public interface UtilizadorDao extends GenericDao<Utilizador> {
    Optional<Utilizador> procurarPorEmail(String email);
    Optional<Utilizador> procurarPorNif(String nif);
    List<Utilizador> listarAtivos();
}
