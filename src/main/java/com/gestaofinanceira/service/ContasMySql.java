package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

final class ContasMySql {
    record Conta(Utilizador utilizador, boolean bloqueioAdministrativo, LocalDateTime bloqueioTemporarioAte) {
    }

    Membro consultarParticipacaoPessoal(Long utilizadorId) {
        Long agregadoId = procurarIdAgregadoPessoal(utilizadorId);
        if (agregadoId == null) {
            throw new IllegalStateException("A conta ainda não tem um agregado pessoal identificado na base.");
        }
        return new MembroDaoImpl().procurarAtivoPorUtilizadorEAgregado(utilizadorId, agregadoId)
                .orElseThrow(() -> new IllegalStateException("A participação pessoal está indisponível."));
    }

    Long procurarIdAgregadoPessoal(Long utilizadorId) {
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(
                "SELECT agregado_pessoal_id FROM utilizador WHERE id = ?")) {
            stmt.setLong(1, utilizadorId);
            try (var rs = stmt.executeQuery()) {
                return rs.next() ? rs.getObject(1, Long.class) : null;
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao consultar a participação pessoal.", erro);
        }
    }

    Conta procurarParaAutenticar(String email) {
        return bloquearConta("email", email);
    }

    Conta procurarParaEditar(Long id) {
        return bloquearConta("id", id);
    }

    private Conta bloquearConta(String coluna, Object valor) {
        String sql = "SELECT id, bloqueio_administrativo, bloqueio_temporario_ate FROM utilizador "
                + ("id".equals(coluna) ? "WHERE id = ?" : "WHERE email = ?") + " FOR UPDATE";
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setObject(1, valor);
            try (var rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                var ate = rs.getTimestamp("bloqueio_temporario_ate");
                return new Conta(new UtilizadorDaoImpl().procurarPorId(rs.getLong("id")).orElseThrow(),
                        rs.getBoolean("bloqueio_administrativo"), ate == null ? null : ate.toLocalDateTime());
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao consultar a conta para autenticação.", erro);
        }
    }

    void guardarAutenticacao(Utilizador utilizador, LocalDateTime ate) {
        String sql = "UPDATE utilizador SET ultimo_login = ?, tentativas_falhadas = ?, bloqueado = ?, "
                + "data_bloqueio = ?, bloqueio_temporario_ate = ? WHERE id = ?";
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setTimestamp(1, timestamp(utilizador.getUltimoLogin()));
            stmt.setInt(2, utilizador.getTentativasFalhadas());
            stmt.setBoolean(3, utilizador.isBloqueado());
            stmt.setTimestamp(4, timestamp(utilizador.getDataBloqueio()));
            stmt.setTimestamp(5, timestamp(ate));
            stmt.setLong(6, utilizador.getId());
            stmt.executeUpdate();
        } catch (SQLException erro) {
            throw new DaoException("Erro ao atualizar o estado da autenticação.", erro);
        }
    }

    void guardarBloqueioAdministrativo(Utilizador conta, boolean bloquear) {
        String sql = "UPDATE utilizador SET bloqueio_administrativo = ?, bloqueado = ?, "
                + "data_bloqueio = ?, bloqueio_temporario_ate = NULL, tentativas_falhadas = ? WHERE id = ?";
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setBoolean(1, bloquear);
            stmt.setBoolean(2, conta.isBloqueado());
            stmt.setTimestamp(3, timestamp(conta.getDataBloqueio()));
            stmt.setInt(4, conta.getTentativasFalhadas());
            stmt.setLong(5, conta.getId());
            if (stmt.executeUpdate() != 1) {
                throw new DaoException("A conta deixou de existir.");
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao gravar o bloqueio administrativo.", erro);
        }
    }

    private Timestamp timestamp(LocalDateTime valor) {
        return valor == null ? null : Timestamp.valueOf(valor);
    }

    void guardar(Utilizador utilizador, Agregado agregado, Membro membro) {
        DatabaseConnection.inTransaction(() -> {
            new AgregadoDaoImpl().inserir(agregado);
            new UtilizadorDaoImpl().inserir(utilizador);
            new MembroDaoImpl().inserir(membro);
            associarAgregadoPessoal(utilizador, agregado);
            return null;
        });
    }

    void associarAgregadoPessoal(Utilizador utilizador, Agregado agregado) {
        String sql = "UPDATE utilizador SET agregado_pessoal_id = ? WHERE id = ?";
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, agregado.getId());
            stmt.setLong(2, utilizador.getId());
            if (stmt.executeUpdate() != 1) {
                throw new DaoException("Não foi possível associar o agregado pessoal à conta.");
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao associar o agregado pessoal à conta.", erro);
        }
    }
}
