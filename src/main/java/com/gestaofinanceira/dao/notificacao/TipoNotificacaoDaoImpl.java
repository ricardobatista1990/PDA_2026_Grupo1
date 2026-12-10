package com.gestaofinanceira.dao.notificacao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoNotificacaoDaoImpl implements TipoNotificacaoDao {

    @Override
    public TipoNotificacao inserir(TipoNotificacao t) {
        String sql = "INSERT INTO tipo_notificacao (designacao, descricao, ativo) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, t.getDesignacao());
            ps.setString(2, t.getDescricao());
            ps.setBoolean(3, t.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) t.setId(rs.getLong(1));
            }
            return t;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoNotificacao", e);
        }
    }

    @Override
    public boolean atualizar(TipoNotificacao t) {
        String sql = "UPDATE tipo_notificacao SET designacao = ?, descricao = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, t.getDesignacao());
            ps.setString(2, t.getDescricao());
            ps.setBoolean(3, t.isAtivo());
            ps.setLong(4, t.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoNotificacao", e);
        }
    }

    @Override
    public Optional<TipoNotificacao> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_notificacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoNotificacao por ID", e);
        }
    }

    @Override
    public Optional<TipoNotificacao> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_notificacao WHERE designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoNotificacao por designação", e);
        }
    }

    @Override
    public List<TipoNotificacao> listarTodos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM tipo_notificacao ORDER BY id");
    }

    @Override
    public List<TipoNotificacao> listarAtivos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM tipo_notificacao WHERE ativo = TRUE ORDER BY id");
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE tipo_notificacao SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar TipoNotificacao", e);
        }
    }

    private List<TipoNotificacao> executarLista(String sql) {
        List<TipoNotificacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoNotificacao", e);
        }
    }

    private TipoNotificacao mapear(ResultSet rs) throws SQLException {
        return new TipoNotificacao(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao"),
                rs.getBoolean("ativo")
        );
    }
}
