package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CodigoRecuperacaoDaoImpl implements CodigoRecuperacaoDao {

    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();

    @Override
    public CodigoRecuperacao inserir(CodigoRecuperacao c) {
        String sql = "INSERT INTO codigo_recuperacao (utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, c.getUtilizador().getId());
            ps.setString(2, c.getCodigo());
            ps.setTimestamp(3, Timestamp.valueOf(c.getDataExpiracao()));
            ps.setBoolean(4, c.isUsado());
            ps.setBoolean(5, c.isAtivo());
            ps.setInt(6, c.getTentativasFalhadas());
            ps.executeUpdate();
            c.setId(JdbcHelper.extrairIdGerado(ps));
            return c;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir CodigoRecuperacao", e);
        }
    }

    @Override
    public boolean atualizar(CodigoRecuperacao c) {
        String sql = "UPDATE codigo_recuperacao SET usado = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, c.isUsado());
            ps.setBoolean(2, c.isAtivo());
            ps.setLong(3, c.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar CodigoRecuperacao", e);
        }
    }

    /** Soma uma falha e desativa o código ao atingir o limite. */
    public boolean registarTentativaFalhada(Long id, int limite) {
        String sql = "UPDATE codigo_recuperacao SET "
                + "ativo = CASE WHEN tentativas_falhadas + 1 >= ? THEN FALSE ELSE ativo END, "
                + "tentativas_falhadas = tentativas_falhadas + 1 WHERE id = ? AND ativo = TRUE AND usado = FALSE";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            ps.setLong(2, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao gravar a tentativa de recuperação.", e);
        }
    }

    /** Invalida os restantes pedidos confirmados da mesma conta. */
    public void desativarOutrosPedidos(Long utilizadorId, Long manterId) {
        String sql = "UPDATE codigo_recuperacao SET ativo = FALSE "
                + "WHERE utilizador_id = ? AND id <> ? AND ativo = TRUE AND usado = FALSE";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            ps.setLong(2, manterId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("Erro ao invalidar os pedidos anteriores.", e);
        }
    }

    @Override
    public Optional<CodigoRecuperacao> procurarPorId(Long id) {
        String sql = "SELECT id, utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas FROM codigo_recuperacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            ps.setTimestamp(2, Timestamp.valueOf(java.time.LocalDateTime.now()));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar último código válido", e);
        }
    }

    @Override
    public List<CodigoRecuperacao> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT id, utilizador_id, codigo, data_expiracao, usado, ativo, tentativas_falhadas FROM codigo_recuperacao WHERE utilizador_id = ? ORDER BY id DESC";
        List<CodigoRecuperacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todos os códigos", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE codigo_recuperacao SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar CodigoRecuperacao", e);
        }
    }

    private CodigoRecuperacao mapear(ResultSet rs) throws SQLException {
        long uId = rs.getLong("utilizador_id");
        Utilizador utilizador = utilizadorDao.procurarPorId(uId)
                .orElseThrow(() -> new DaoException("Utilizador não encontrado para ID: " + uId));
        return new CodigoRecuperacao(
                rs.getLong("id"),
                utilizador,
                rs.getString("codigo"),
                rs.getTimestamp("data_expiracao").toLocalDateTime(),
                rs.getBoolean("usado"),
                rs.getBoolean("ativo"),
                rs.getInt("tentativas_falhadas")
        );
    }
}
