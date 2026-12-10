package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.movimentos.EstadoDespesaDividida;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EstadoDespesaDivididaDaoImpl implements EstadoDespesaDivididaDao {

    @Override
    public EstadoDespesaDividida inserir(EstadoDespesaDividida e) {
        String sql = "INSERT INTO estado_despesa_dividida (designacao, descricao) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, e.getDesignacao());
            ps.setString(2, e.getDescricao());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) e.setId(rs.getLong(1));
            }
            return e;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao inserir EstadoDespesaDividida", ex);
        }
    }

    @Override
    public boolean atualizar(EstadoDespesaDividida e) {
        String sql = "UPDATE estado_despesa_dividida SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, e.getDesignacao());
            ps.setString(2, e.getDescricao());
            ps.setLong(3, e.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao atualizar EstadoDespesaDividida", ex);
        }
    }

    @Override
    public Optional<EstadoDespesaDividida> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM estado_despesa_dividida WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoDespesaDividida por ID", ex);
        }
    }

    @Override
    public Optional<EstadoDespesaDividida> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM estado_despesa_dividida WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoDespesaDividida por designação", ex);
        }
    }

    @Override
    public List<EstadoDespesaDividida> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM estado_despesa_dividida ORDER BY id";
        List<EstadoDespesaDividida> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao listar EstadoDespesaDividida", ex);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM estado_despesa_dividida WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao eliminar EstadoDespesaDividida", ex);
        }
    }

    private EstadoDespesaDividida mapear(ResultSet rs) throws SQLException {
        return new EstadoDespesaDividida(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao")
        );
    }
}
