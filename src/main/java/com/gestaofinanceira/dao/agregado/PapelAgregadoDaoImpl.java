package com.gestaofinanceira.dao.agregado;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.agregado.PapelAgregado;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PapelAgregadoDaoImpl implements PapelAgregadoDao {

    @Override
    public PapelAgregado inserir(PapelAgregado p) {
        String sql = "INSERT INTO papel_agregado (designacao, descricao) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getDesignacao());
            ps.setString(2, p.getDescricao());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) p.setId(rs.getLong(1));
            }
            return p;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir PapelAgregado", e);
        }
    }

    @Override
    public boolean atualizar(PapelAgregado p) {
        String sql = "UPDATE papel_agregado SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getDesignacao());
            ps.setString(2, p.getDescricao());
            ps.setLong(3, p.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar PapelAgregado", e);
        }
    }

    @Override
    public Optional<PapelAgregado> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM papel_agregado WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar PapelAgregado por ID", e);
        }
    }

    @Override
    public Optional<PapelAgregado> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM papel_agregado WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar PapelAgregado por designação", e);
        }
    }

    @Override
    public List<PapelAgregado> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM papel_agregado ORDER BY id";
        List<PapelAgregado> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar PapelAgregado", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM papel_agregado WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar PapelAgregado", e);
        }
    }

    private PapelAgregado mapear(ResultSet rs) throws SQLException {
        return new PapelAgregado(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao")
        );
    }
}
