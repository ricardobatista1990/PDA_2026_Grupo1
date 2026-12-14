package com.gestaofinanceira.dao.integracao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.integracao.MetodoAutenticacao;
import com.gestaofinanceira.model.integracao.MetodoEncriptacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConfiguracaoServicoEmailDaoImpl implements ConfiguracaoServicoEmailDao {

    @Override
    public ConfiguracaoServicoEmail inserir(ConfiguracaoServicoEmail c) {
        String sql = "INSERT INTO configuracao_servico_email (servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getServidor());
            ps.setInt(2, c.getPorta());
            ps.setString(3, c.getMetodoAutenticacao().getDesignacao());
            ps.setString(4, c.getMetodoEncriptacao().getDesignacao());
            ps.setString(5, c.getUtilizador());
            ps.setString(6, c.getPalavraPasse());
            ps.setBoolean(7, c.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) c.setId(rs.getLong(1));
            }
            return c;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ConfiguracaoServicoEmail", e);
        }
    }

    @Override
    public boolean atualizar(ConfiguracaoServicoEmail c) {
        String sql = "UPDATE configuracao_servico_email SET servidor = ?, porta = ?, metodo_autenticacao = ?, " +
                     "metodo_encriptacao = ?, utilizador = ?, palavra_passe = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getServidor());
            ps.setInt(2, c.getPorta());
            ps.setString(3, c.getMetodoAutenticacao().getDesignacao());
            ps.setString(4, c.getMetodoEncriptacao().getDesignacao());
            ps.setString(5, c.getUtilizador());
            ps.setString(6, c.getPalavraPasse());
            ps.setBoolean(7, c.isAtivo());
            ps.setLong(8, c.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ConfiguracaoServicoEmail", e);
        }
    }

    @Override
    public Optional<ConfiguracaoServicoEmail> procurarPorId(Long id) {
        String sql = "SELECT id, servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo " +
                     "FROM configuracao_servico_email WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoServicoEmail por ID", e);
        }
    }

    @Override
    public Optional<ConfiguracaoServicoEmail> procurarAtiva() {
        String sql = "SELECT id, servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo " +
                     "FROM configuracao_servico_email WHERE ativo = TRUE ORDER BY id DESC LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoServicoEmail ativa", e);
        }
    }

    @Override
    public List<ConfiguracaoServicoEmail> listarTodos() {
        String sql = "SELECT id, servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo " +
                     "FROM configuracao_servico_email ORDER BY id DESC";
        List<ConfiguracaoServicoEmail> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ConfiguracaoServicoEmail", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE configuracao_servico_email SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ConfiguracaoServicoEmail", e);
        }
    }

    private ConfiguracaoServicoEmail mapear(ResultSet rs) throws SQLException {
        return new ConfiguracaoServicoEmail(
                rs.getLong("id"),
                rs.getString("servidor"),
                rs.getInt("porta"),
                MetodoAutenticacao.fromDesignacao(rs.getString("metodo_autenticacao")),
                MetodoEncriptacao.fromDesignacao(rs.getString("metodo_encriptacao")),
                rs.getString("utilizador"),
                rs.getString("palavra_passe"),
                rs.getBoolean("ativo")
        );
    }
}
