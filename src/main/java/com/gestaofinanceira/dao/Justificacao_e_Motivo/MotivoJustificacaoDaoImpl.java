package com.gestaofinanceira.dao.Justificacao_e_Motivo;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MotivoJustificacaoDaoImpl implements MotivoJustificacaoDao {

    @Override
    public MotivoJustificacao inserir(MotivoJustificacao m) {
        String sql = "INSERT INTO motivo_justificacao (designacao, descricao) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, m.getDesignacao());
            ps.setString(2, m.getDescricao());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) m.setId(rs.getLong(1));
            }
            return m;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir MotivoJustificacao", e);
        }
    }

    @Override
    public boolean atualizar(MotivoJustificacao m) {
        String sql = "UPDATE motivo_justificacao SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, m.getDesignacao());
            ps.setString(2, m.getDescricao());
            ps.setLong(3, m.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar MotivoJustificacao", e);
        }
    }

    @Override
    public Optional<MotivoJustificacao> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM motivo_justificacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar MotivoJustificacao por ID", e);
        }
    }

    @Override
    public Optional<MotivoJustificacao> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM motivo_justificacao WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar MotivoJustificacao por designação", e);
        }
    }

    @Override
    public List<MotivoJustificacao> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM motivo_justificacao ORDER BY id";
        List<MotivoJustificacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar MotivoJustificacao", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM motivo_justificacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar MotivoJustificacao", e);
        }
    }

    private MotivoJustificacao mapear(ResultSet rs) throws SQLException {
        return new MotivoJustificacao(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao")
        );
    }
}
