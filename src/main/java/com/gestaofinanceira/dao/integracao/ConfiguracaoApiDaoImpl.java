package com.gestaofinanceira.dao.integracao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.model.integracao.ConfiguracaoApi;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConfiguracaoApiDaoImpl implements ConfiguracaoApiDao {

    @Override
    public ConfiguracaoApi inserir(ConfiguracaoApi configuracaoApi) {
        String sql = "INSERT INTO configuracao_api (nome, url, chave, segredo, limite_pedidos, ativo) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, configuracaoApi.getNome());
            instrucao.setString(2, configuracaoApi.getUrl());
            instrucao.setString(3, configuracaoApi.getChave());
            if (configuracaoApi.getSegredo() == null) {
                instrucao.setNull(4, Types.VARCHAR);
            } else {
                instrucao.setString(4, configuracaoApi.getSegredo());
            }
            instrucao.setInt(5, configuracaoApi.getLimitePedidos());
            instrucao.setBoolean(6, configuracaoApi.isAtivo());
            instrucao.executeUpdate();
            configuracaoApi.setId(JdbcHelper.extrairIdGerado(instrucao));
            return configuracaoApi;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ConfiguracaoApi", e);
        }
    }

    @Override
    public boolean atualizar(ConfiguracaoApi configuracaoApi) {
        String sql = "UPDATE configuracao_api SET nome = ?, url = ?, chave = ?, segredo = ?, limite_pedidos = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, configuracaoApi.getNome());
            instrucao.setString(2, configuracaoApi.getUrl());
            instrucao.setString(3, configuracaoApi.getChave());
            if (configuracaoApi.getSegredo() == null) {
                instrucao.setNull(4, Types.VARCHAR);
            } else {
                instrucao.setString(4, configuracaoApi.getSegredo());
            }
            instrucao.setInt(5, configuracaoApi.getLimitePedidos());
            instrucao.setBoolean(6, configuracaoApi.isAtivo());
            instrucao.setLong(7, configuracaoApi.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ConfiguracaoApi", e);
        }
    }

    @Override
    public Optional<ConfiguracaoApi> procurarPorId(Long id) {
        String sql = "SELECT id, nome, url, chave, segredo, limite_pedidos, ativo FROM configuracao_api WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoApi por ID", e);
        }
    }

    @Override
    public Optional<ConfiguracaoApi> procurarPorNome(String nome) {
        String sql = "SELECT id, nome, url, chave, segredo, limite_pedidos, ativo FROM configuracao_api WHERE nome = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, nome.trim());
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ConfiguracaoApi", e);
        }
    }

    private List<ConfiguracaoApi> executarLista(String sql) {
        List<ConfiguracaoApi> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ConfiguracaoApi", e);
        }
    }

    private ConfiguracaoApi mapear(ResultSet resultado) throws SQLException {
        return new ConfiguracaoApi(
                resultado.getLong("id"),
                resultado.getString("nome"),
                resultado.getString("url"),
                resultado.getString("chave"),
                resultado.getString("segredo"),
                resultado.getInt("limite_pedidos"),
                resultado.getBoolean("ativo")
        );
    }
}
