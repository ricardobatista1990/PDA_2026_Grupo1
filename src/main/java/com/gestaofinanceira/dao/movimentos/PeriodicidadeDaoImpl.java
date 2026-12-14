package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.movimentos.Periodicidade;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PeriodicidadeDaoImpl implements PeriodicidadeDao {

    @Override
    public Periodicidade inserir(Periodicidade p) {
        String sql = "INSERT INTO periodicidade (designacao, descricao, numero_dias) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getDesignacao());
            ps.setString(2, p.getDescricao());
            ps.setLong(3, p.getNumeroDias());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) p.setId(rs.getLong(1));
            }
            return p;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Periodicidade", e);
        }
    }

    @Override
    public boolean atualizar(Periodicidade p) {
        String sql = "UPDATE periodicidade SET designacao = ?, descricao = ?, numero_dias = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getDesignacao());
            ps.setString(2, p.getDescricao());
            ps.setLong(3, p.getNumeroDias());
            ps.setLong(4, p.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Periodicidade", e);
        }
    }

    @Override
    public Optional<Periodicidade> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, numero_dias FROM periodicidade WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Periodicidade por ID", e);
        }
    }

    @Override
    public Optional<Periodicidade> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, numero_dias FROM periodicidade WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Periodicidade por designação", e);
        }
    }

    @Override
    public List<Periodicidade> listarTodos() {
        String sql = "SELECT id, designacao, descricao, numero_dias FROM periodicidade ORDER BY numero_dias";
        List<Periodicidade> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Periodicidade", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM periodicidade WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar Periodicidade", e);
        }
    }

    private Periodicidade mapear(ResultSet rs) throws SQLException {
        return new Periodicidade(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao"),
                rs.getLong("numero_dias")
        );
    }
}
