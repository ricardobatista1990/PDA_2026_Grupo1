package com.gestaofinanceira.dao.convite;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.convite.EstadoConvite;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EstadoConviteDaoImpl implements EstadoConviteDao {

    @Override
    public EstadoConvite inserir(EstadoConvite e) {
        String sql = "INSERT INTO estado_convite (designacao, descricao, ativo) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, e.getDesignacao());
            ps.setString(2, e.getDescricao());
            ps.setBoolean(3, e.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) e.setId(rs.getLong(1));
            }
            return e;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao inserir EstadoConvite", ex);
        }
    }

    @Override
    public boolean atualizar(EstadoConvite e) {
        String sql = "UPDATE estado_convite SET designacao = ?, descricao = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, e.getDesignacao());
            ps.setString(2, e.getDescricao());
            ps.setBoolean(3, e.isAtivo());
            ps.setLong(4, e.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao atualizar EstadoConvite", ex);
        }
    }

    @Override
    public Optional<EstadoConvite> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, ativo FROM estado_convite WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoConvite por ID", ex);
        }
    }

    @Override
    public Optional<EstadoConvite> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, ativo FROM estado_convite WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoConvite por designação", ex);
        }
    }

    @Override
    public List<EstadoConvite> listarTodos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM estado_convite ORDER BY id");
    }

    @Override
    public List<EstadoConvite> listarAtivos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM estado_convite WHERE ativo = TRUE ORDER BY id");
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE estado_convite SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao desativar EstadoConvite", ex);
        }
    }

    private List<EstadoConvite> executarLista(String sql) {
        List<EstadoConvite> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao listar EstadoConvite", ex);
        }
    }

    private EstadoConvite mapear(ResultSet rs) throws SQLException {
        return new EstadoConvite(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao"),
                rs.getBoolean("ativo")
        );
    }
}
