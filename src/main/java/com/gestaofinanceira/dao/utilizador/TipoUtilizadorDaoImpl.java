package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoUtilizadorDaoImpl implements TipoUtilizadorDao {

    /** Serializa a criação da primeira conta do tipo indicado na transação do chamador. */
    public boolean bloquearTipo(Long id) {
        String sql = "SELECT id FROM tipo_utilizador WHERE id = ? AND ativo = TRUE FOR UPDATE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao bloquear o tipo de utilizador.", e);
        }
    }

    @Override
    public TipoUtilizador inserir(TipoUtilizador tipoUtilizador) {
        String sql = "INSERT INTO tipo_utilizador (designacao, descricao, ativo) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, tipoUtilizador.getDesignacao());
            instrucao.setString(2, tipoUtilizador.getDescricao());
            instrucao.setBoolean(3, tipoUtilizador.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) tipoUtilizador.setId(resultado.getLong(1));
            }
            return tipoUtilizador;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoUtilizador", e);
        }
    }

    @Override
    public boolean atualizar(TipoUtilizador tipoUtilizador) {
        String sql = "UPDATE tipo_utilizador SET designacao = ?, descricao = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, tipoUtilizador.getDesignacao());
            instrucao.setString(2, tipoUtilizador.getDescricao());
            instrucao.setBoolean(3, tipoUtilizador.isAtivo());
            instrucao.setLong(4, tipoUtilizador.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoUtilizador", e);
        }
    }

    @Override
    public Optional<TipoUtilizador> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_utilizador WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoUtilizador por ID", e);
        }
    }

    @Override
    public Optional<TipoUtilizador> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, ativo FROM tipo_utilizador WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoUtilizador por designação", e);
        }
    }

    @Override
    public List<TipoUtilizador> listarTodos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM tipo_utilizador ORDER BY id");
    }

    @Override
    public List<TipoUtilizador> listarAtivos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM tipo_utilizador WHERE ativo = TRUE ORDER BY id");
    }

    @Override
    public boolean eliminar(Long id) {
        // Eliminação lógica (RN-12)
        String sql = "UPDATE tipo_utilizador SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar TipoUtilizador", e);
        }
    }

    private List<TipoUtilizador> executarLista(String sql) {
        List<TipoUtilizador> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoUtilizador", e);
        }
    }

    private TipoUtilizador mapear(ResultSet resultado) throws SQLException {
        return new TipoUtilizador(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao"),
                resultado.getBoolean("ativo")
        );
    }
}
