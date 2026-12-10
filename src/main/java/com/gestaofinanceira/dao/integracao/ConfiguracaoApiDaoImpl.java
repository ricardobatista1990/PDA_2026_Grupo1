package com.gestaofinanceira.dao.integracao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.integracao.ConfiguracaoApi;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConfiguracaoApiDaoImpl implements ConfiguracaoApiDao {

    @Override
    public ConfiguracaoApi inserir(ConfiguracaoApi c) {
        String sql = "INSERT INTO configuracao_api (nome, url, chave, segredo, limite_pedidos, ativo) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getNome());
            ps.setString(2, c.getUrl());
            ps.setString(3, c.getChave());
            if (c.getSegredo() == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, c.getSegredo());
            ps.setInt(5, c.getLimitePedidos());
            ps.setBoolean(6, c.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) c.setId(rs.getLong(1));
            }
            return c;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ConfiguracaoApi", e);
        }
    }

    @Override
    public boolean atualizar(ConfiguracaoApi c) {
        String sql = "UPDATE configuracao_api SET nome = ?, url = ?, chave = ?, segredo = ?, limite_pedidos = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getNome());
            ps.setString(2, c.getUrl());
            ps.setString(3, c.getChave());
            if (c.getSegredo() == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, c.getSegredo());
            ps.setInt(5, c.getLimitePedidos());
            ps.setBoolean(6, c.isAtivo());
            ps.setLong(7, c.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ConfiguracaoApi", e);
        }
    }

    @Override
    public Optional<ConfiguracaoApi> procurarPorId(Long id) {
        String sql = "SELECT id, nome, url, chave, segredo, limite_pedidos, ativo FROM configuracao_api WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoApi por ID", e);
        }
    }

    @Override
    public Optional<ConfiguracaoApi> procurarPorNome(String nome) {
        String sql = "SELECT id, nome, url, chave, segredo, limite_pedidos, ativo FROM configuracao_api WHERE nome = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nome.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoApi por nome", e);
        }
    }

    @Override
    public List<ConfiguracaoApi> listarTodos() {
        return executarLista("SELECT id, nome, url, chave, segredo, limite_pedidos, ativo FROM configuracao_api ORDER BY nome");
    }

    @Override
    public List<ConfiguracaoApi> listarAtivas() {
        return executarLista("SELECT id, nome, url, chave, segredo, limite_pedidos, ativo FROM configuracao_api WHERE ativo = TRUE ORDER BY nome");
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE configuracao_api SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ConfiguracaoApi", e);
        }
    }

    private List<ConfiguracaoApi> executarLista(String sql) {
        List<ConfiguracaoApi> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ConfiguracaoApi", e);
        }
    }

    private ConfiguracaoApi mapear(ResultSet rs) throws SQLException {
        return new ConfiguracaoApi(
                rs.getLong("id"),
                rs.getString("nome"),
                rs.getString("url"),
                rs.getString("chave"),
                rs.getString("segredo"),
                rs.getInt("limite_pedidos"),
                rs.getBoolean("ativo")
        );
    }
}
