package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.membro.EstadoParticipacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EstadoParticipacaoDaoImpl implements EstadoParticipacaoDao {

    @Override
    public EstadoParticipacao inserir(EstadoParticipacao e) {
        String sql = "INSERT INTO estado_participacao (designacao, descricao) VALUES (?, ?)";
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
            throw new DaoException("Erro ao inserir EstadoParticipacao", ex);
        }
    }

    @Override
    public boolean atualizar(EstadoParticipacao e) {
        String sql = "UPDATE estado_participacao SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, e.getDesignacao());
            ps.setString(2, e.getDescricao());
            ps.setLong(3, e.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao atualizar EstadoParticipacao", ex);
        }
    }

    @Override
    public Optional<EstadoParticipacao> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM estado_participacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoParticipacao por ID", ex);
        }
    }

    @Override
    public Optional<EstadoParticipacao> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM estado_participacao WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoParticipacao por designação", ex);
        }
    }

    @Override
    public List<EstadoParticipacao> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM estado_participacao ORDER BY id";
        List<EstadoParticipacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao listar EstadoParticipacao", ex);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM estado_participacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao eliminar EstadoParticipacao", ex);
        }
    }

    private EstadoParticipacao mapear(ResultSet rs) throws SQLException {
        return new EstadoParticipacao(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao")
        );
    }
}
