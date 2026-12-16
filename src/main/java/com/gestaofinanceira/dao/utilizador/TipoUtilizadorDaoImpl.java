package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoUtilizadorDaoImpl implements TipoUtilizadorDao {

    /** Serializa a criação da primeira conta do tipo indicado na transação do chamador. */
    public boolean bloquearTipo(Long id) {
        String sql = "SELECT id FROM tipo_utilizador WHERE id = ? AND ativo = TRUE FOR UPDATE";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao bloquear o tipo de utilizador.", e);
        }
    }

    @Override
    public TipoUtilizador inserir(TipoUtilizador entity) {
        String sql = "INSERT INTO tipo_utilizador (designacao, descricao, ativo) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, entity.getDesignacao());
            ps.setString(2, entity.getDescricao());
            ps.setBoolean(3, entity.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) entity.setId(rs.getLong(1));
            }
            return entity;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoUtilizador", e);
        }
    }

    @Override
    public boolean atualizar(TipoUtilizador entity) {
        String sql = "UPDATE tipo_utilizador SET designacao = ?, descricao = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, entity.getDesignacao());
            ps.setString(2, entity.getDescricao());
            ps.setBoolean(3, entity.isAtivo());
            ps.setLong(4, entity.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoUtilizador", e);
        }
    }

    @Override
    public Optional<TipoUtilizador> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_utilizador WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoUtilizador por ID", e);
        }
    }

    @Override
    public Optional<TipoUtilizador> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_utilizador WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoUtilizador por designação", e);
        }
    }

    @Override
    public List<TipoUtilizador> listarTodos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM tipo_utilizador ORDER BY id");
    }

    @Override
    public List<TipoUtilizador> listarAtivos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM tipo_utilizador WHERE ativo = TRUE ORDER BY id");
    }

    @Override
    public boolean eliminar(Long id) {
        // Eliminação lógica (RN-12)
        String sql = "UPDATE tipo_utilizador SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar TipoUtilizador", e);
        }
    }

    private List<TipoUtilizador> executarLista(String sql) {
        List<TipoUtilizador> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoUtilizador", e);
        }
    }

    private TipoUtilizador mapear(ResultSet rs) throws SQLException {
        return new TipoUtilizador(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao"),
                rs.getBoolean("ativo")
        );
    }
}
