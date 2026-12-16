package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.utilizador.UtilizadorDao.Conta;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.time.LocalDateTime;

final class ContasMySql {
    private final UtilizadorDaoImpl utilizadores = new UtilizadorDaoImpl();

    Membro consultarParticipacaoPessoal(Long utilizadorId) {
        Long agregadoId = procurarIdAgregadoPessoal(utilizadorId);
        if (agregadoId == null) {
            throw new IllegalStateException("A conta ainda não tem um agregado pessoal identificado na base.");
        }
        return new MembroDaoImpl().procurarAtivoPorUtilizadorEAgregado(utilizadorId, agregadoId)
                .orElseThrow(() -> new IllegalStateException("A participação pessoal está indisponível."));
    }

    Long procurarIdAgregadoPessoal(Long utilizadorId) {
        return utilizadores.procurarIdAgregadoPessoal(utilizadorId);
    }

    Conta procurarParaAutenticar(String email) {
        return utilizadores.procurarParaAutenticar(email);
    }

    Conta procurarParaEditar(Long id) {
        return utilizadores.procurarParaEditar(id);
    }

    void guardarAutenticacao(Utilizador utilizador, LocalDateTime ate) {
        utilizadores.guardarAutenticacao(utilizador, ate);
    }

    void guardarBloqueioAdministrativo(Utilizador conta, boolean bloquear) {
        utilizadores.guardarBloqueioAdministrativo(conta, bloquear);
    }

    void associarAgregadoPessoal(Utilizador utilizador, Agregado agregado) {
        utilizadores.associarAgregadoPessoal(utilizador, agregado);
    }

    void guardar(Utilizador utilizador, Agregado agregado, Membro membro) {
        DatabaseConnection.inTransaction(() -> {
            new AgregadoDaoImpl().inserir(agregado);
            utilizadores.inserir(utilizador);
            new MembroDaoImpl().inserir(membro);
            associarAgregadoPessoal(utilizador, agregado);
            return null;
        });
    }
}
