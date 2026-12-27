package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CodigoRecuperacaoDaoImpl implements CodigoRecuperacaoDao {

    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();

    @Override
    public CodigoRecuperacao inserir(CodigoRecuperacao codigoRecuperacao) {
        String sql = "INSERT INTO codigo_recuperacao (utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, codigoRecuperacao.getUtilizador().getId());
            instrucao.setString(2, codigoRecuperacao.getCodigo());
            instrucao.setTimestamp(3, Timestamp.valueOf(codigoRecuperacao.getDataExpiracao()));
            instrucao.setBoolean(4, codigoRecuperacao.isUsado());
            instrucao.setBoolean(5, codigoRecuperacao.isAtivo());
            instrucao.setInt(6, codigoRecuperacao.getTentativasFalhadas());
            instrucao.executeUpdate();
            codigoRecuperacao.setId(JdbcHelper.extrairIdGerado(instrucao));
            return codigoRecuperacao;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir CodigoRecuperacao", e);
        }
    }

    @Override
    public boolean atualizar(CodigoRecuperacao codigoRecuperacao) {
        String sql = "UPDATE codigo_recuperacao SET usado = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setBoolean(1, codigoRecuperacao.isUsado());
            instrucao.setBoolean(2, codigoRecuperacao.isAtivo());
            instrucao.setLong(3, codigoRecuperacao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar CodigoRecuperacao", e);
        }
    }

    /** Soma uma falha e desativa o código ao atingir o limite. */
    public boolean registarTentativaFalhada(Long id, int limite) {
        String sql = "UPDATE codigo_recuperacao SET "
                + "ativo = CASE WHEN tentativas_falhadas + 1 >= ? THEN FALSE ELSE ativo END, "
                + "tentativas_falhadas = tentativas_falhadas + 1 WHERE id = ? AND ativo = TRUE AND usado = FALSE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setInt(1, limite);
            instrucao.setLong(2, id);
            return instrucao.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao gravar a tentativa de recuperação.", e);
        }
    }

    /** Invalida os restantes pedidos confirmados da mesma conta. */
    public void desativarOutrosPedidos(Long utilizadorId, Long manterId) {
        String sql = "UPDATE codigo_recuperacao SET ativo = FALSE "
                + "WHERE utilizador_id = ? AND id <> ? AND ativo = TRUE AND usado = FALSE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            instrucao.setLong(2, manterId);
            instrucao.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("Erro ao invalidar os pedidos anteriores.", e);
        }
    }

    @Override
    public Optional<CodigoRecuperacao> procurarPorId(Long id) {
        String sql = "SELECT id, utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas FROM codigo_recuperacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar CodigoRecuperacao por ID", e);
        }
    }

    @Override
    public Optional<CodigoRecuperacao> procurarUltimoValidoPorUtilizador(Long utilizadorId) {
        String sql = "SELECT id, utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas FROM codigo_recuperacao " +
                     "WHERE utilizador_id = ? AND ativo = TRUE AND usado = FALSE AND data_expiracao > ? " +
                     "ORDER BY id DESC LIMIT 1";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            instrucao.setTimestamp(2, Timestamp.valueOf(java.time.LocalDateTime.now()));
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar último código válido", e);
        }
    }

    @Override
    public List<CodigoRecuperacao> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT id, utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas FROM codigo_recuperacao WHERE utilizador_id = ? ORDER BY id DESC";
        List<CodigoRecuperacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar códigos por utilizador", e);
        }
    }

    @Override
    public List<CodigoRecuperacao> listarTodos() {
        String sql = "SELECT id, utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas FROM codigo_recuperacao ORDER BY id DESC";
        List<CodigoRecuperacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todos os códigos", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE codigo_recuperacao SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar CodigoRecuperacao", e);
        }
    }

    private CodigoRecuperacao mapear(ResultSet resultado) throws SQLException {
        long utilizadorId = resultado.getLong("utilizador_id");
        Utilizador utilizador = utilizadorDao.procurarPorId(utilizadorId)
                .orElseThrow(() -> new DaoException("Utilizador não encontrado para ID: " + utilizadorId));
        return new CodigoRecuperacao(
                resultado.getLong("id"),
                utilizador,
                resultado.getString("codigo"),
                resultado.getTimestamp("data_expiracao").toLocalDateTime(),
                resultado.getBoolean("usado"),
                resultado.getBoolean("ativo"),
                resultado.getInt("tentativas_falhadas")
        );
    }
}
