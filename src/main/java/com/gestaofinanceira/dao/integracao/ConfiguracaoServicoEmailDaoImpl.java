package com.gestaofinanceira.dao.integracao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.integracao.MetodoAutenticacao;
import com.gestaofinanceira.model.integracao.MetodoEncriptacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConfiguracaoServicoEmailDaoImpl implements ConfiguracaoServicoEmailDao {

    @Override
    public ConfiguracaoServicoEmail inserir(ConfiguracaoServicoEmail configuracaoEmail) {
        String sql = "INSERT INTO configuracao_servico_email (servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, configuracaoEmail.getServidor());
            instrucao.setInt(2, configuracaoEmail.getPorta());
            instrucao.setString(3, configuracaoEmail.getMetodoAutenticacao().getDesignacao());
            instrucao.setString(4, configuracaoEmail.getMetodoEncriptacao().getDesignacao());
            instrucao.setString(5, configuracaoEmail.getUtilizador());
            instrucao.setString(6, configuracaoEmail.getPalavraPasse());
            instrucao.setBoolean(7, configuracaoEmail.isAtivo());
            instrucao.executeUpdate();
            configuracaoEmail.setId(JdbcHelper.extrairIdGerado(instrucao));
            return configuracaoEmail;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ConfiguracaoServicoEmail", e);
        }
    }

    @Override
    public boolean atualizar(ConfiguracaoServicoEmail configuracaoEmail) {
        String sql = "UPDATE configuracao_servico_email SET servidor = ?, porta = ?, metodo_autenticacao = ?, " +
                     "metodo_encriptacao = ?, utilizador = ?, palavra_passe = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, configuracaoEmail.getServidor());
            instrucao.setInt(2, configuracaoEmail.getPorta());
            instrucao.setString(3, configuracaoEmail.getMetodoAutenticacao().getDesignacao());
            instrucao.setString(4, configuracaoEmail.getMetodoEncriptacao().getDesignacao());
            instrucao.setString(5, configuracaoEmail.getUtilizador());
            instrucao.setString(6, configuracaoEmail.getPalavraPasse());
            instrucao.setBoolean(7, configuracaoEmail.isAtivo());
            instrucao.setLong(8, configuracaoEmail.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ConfiguracaoServicoEmail", e);
        }
    }

    @Override
    public Optional<ConfiguracaoServicoEmail> procurarPorId(Long id) {
        String sql = "SELECT id, servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo " +
                     "FROM configuracao_servico_email WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoServicoEmail por ID", e);
        }
    }

    @Override
    public Optional<ConfiguracaoServicoEmail> procurarAtiva() {
        String sql = "SELECT id, servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo " +
                     "FROM configuracao_servico_email WHERE ativo = TRUE ORDER BY id DESC LIMIT 1";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoServicoEmail ativa", e);
        }
    }

    @Override
    public List<ConfiguracaoServicoEmail> listarTodos() {
        String sql = "SELECT id, servidor, porta, metodo_autenticacao, metodo_encriptacao, utilizador, palavra_passe, ativo " +
                     "FROM configuracao_servico_email ORDER BY id DESC";
        List<ConfiguracaoServicoEmail> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ConfiguracaoServicoEmail", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE configuracao_servico_email SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ConfiguracaoServicoEmail", e);
        }
    }

    private ConfiguracaoServicoEmail mapear(ResultSet resultado) throws SQLException {
        return new ConfiguracaoServicoEmail(
                resultado.getLong("id"),
                resultado.getString("servidor"),
                resultado.getInt("porta"),
                MetodoAutenticacao.fromDesignacao(resultado.getString("metodo_autenticacao")),
                MetodoEncriptacao.fromDesignacao(resultado.getString("metodo_encriptacao")),
                resultado.getString("utilizador"),
                resultado.getString("palavra_passe"),
                resultado.getBoolean("ativo")
        );
    }
}
