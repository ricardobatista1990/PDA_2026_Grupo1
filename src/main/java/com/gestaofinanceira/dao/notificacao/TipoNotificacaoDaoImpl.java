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
    public TipoNotificacao inserir(TipoNotificacao tipoNotificacao) {
        String sql = "INSERT INTO tipo_notificacao (designacao, descricao, ativo) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, tipoNotificacao.getDesignacao());
            instrucao.setString(2, tipoNotificacao.getDescricao());
            instrucao.setBoolean(3, tipoNotificacao.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) tipoNotificacao.setId(resultado.getLong(1));
            }
            return tipoNotificacao;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoNotificacao", e);
        }
    }

    @Override
    public boolean atualizar(TipoNotificacao tipoNotificacao) {
        String sql = "UPDATE tipo_notificacao SET designacao = ?, descricao = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, tipoNotificacao.getDesignacao());
            instrucao.setString(2, tipoNotificacao.getDescricao());
            instrucao.setBoolean(3, tipoNotificacao.isAtivo());
            instrucao.setLong(4, tipoNotificacao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoNotificacao", e);
        }
    }

    @Override
    public Optional<TipoNotificacao> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_notificacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoNotificacao por ID", e);
        }
    }

    @Override
    public Optional<TipoNotificacao> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_notificacao WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar TipoNotificacao", e);
        }
    }

    private List<TipoNotificacao> executarLista(String sql) {
        List<TipoNotificacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoNotificacao", e);
        }
    }

    private TipoNotificacao mapear(ResultSet resultado) throws SQLException {
        return new TipoNotificacao(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao"),
                resultado.getBoolean("ativo")
        );
    }
}
