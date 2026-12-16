package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UtilizadorDao extends GenericDao<Utilizador> {
    Optional<Utilizador> procurarPorEmail(String email);
    Optional<Utilizador> procurarPorNif(String nif);
    List<Utilizador> listarAtivos();

    record Conta(Utilizador utilizador, boolean bloqueioAdministrativo, LocalDateTime bloqueioTemporarioAte) {}

    Long procurarIdAgregadoPessoal(Long utilizadorId);
    Conta procurarParaAutenticar(String email);
    Conta procurarParaEditar(Long id);
    void guardarAutenticacao(Utilizador utilizador, LocalDateTime ate);
    void guardarBloqueioAdministrativo(Utilizador conta, boolean bloquear);
    void associarAgregadoPessoal(Utilizador utilizador, Agregado agregado);
}
