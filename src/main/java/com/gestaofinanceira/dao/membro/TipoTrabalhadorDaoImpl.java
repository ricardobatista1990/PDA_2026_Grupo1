package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.membro.TipoTrabalhador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoTrabalhadorDaoImpl implements TipoTrabalhadorDao {

    @Override
    public TipoTrabalhador inserir(TipoTrabalhador t) {
        String sql = "INSERT INTO tipo_trabalhador (designacao, descricao) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, t.getDesignacao());
            ps.setString(2, t.getDescricao());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) t.setId(rs.getLong(1));
            }
            return t;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoTrabalhador", e);
        }
    }

    @Override
    public boolean atualizar(TipoTrabalhador t) {
        String sql = "UPDATE tipo_trabalhador SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, t.getDesignacao());
            ps.setString(2, t.getDescricao());
            ps.setLong(3, t.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoTrabalhador", e);
        }
    }

    @Override
    public Optional<TipoTrabalhador> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM tipo_trabalhador WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoTrabalhador por ID", e);
        }
    }

    @Override
    public Optional<TipoTrabalhador> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM tipo_trabalhador WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoTrabalhador por designação", e);
        }
    }

    @Override
    public List<TipoTrabalhador> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM tipo_trabalhador ORDER BY id";
        List<TipoTrabalhador> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoTrabalhador", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM tipo_trabalhador WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar TipoTrabalhador", e);
        }
    }

    private TipoTrabalhador mapear(ResultSet rs) throws SQLException {
        return new TipoTrabalhador(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao")
        );
    }
}
