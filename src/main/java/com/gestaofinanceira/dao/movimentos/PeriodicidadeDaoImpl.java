package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.movimentos.Periodicidade;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PeriodicidadeDaoImpl implements PeriodicidadeDao {

    @Override
    public Periodicidade inserir(Periodicidade periodicidade) {
        String sql = "INSERT INTO periodicidade (designacao, descricao, numero_dias) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, periodicidade.getDesignacao());
            instrucao.setString(2, periodicidade.getDescricao());
            instrucao.setLong(3, periodicidade.getNumeroDias());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) periodicidade.setId(resultado.getLong(1));
            }
            return periodicidade;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Periodicidade", e);
        }
    }

    @Override
    public boolean atualizar(Periodicidade periodicidade) {
        String sql = "UPDATE periodicidade SET designacao = ?, descricao = ?, numero_dias = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, periodicidade.getDesignacao());
            instrucao.setString(2, periodicidade.getDescricao());
            instrucao.setLong(3, periodicidade.getNumeroDias());
            instrucao.setLong(4, periodicidade.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Periodicidade", e);
        }
    }

    @Override
    public Optional<Periodicidade> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, numero_dias FROM periodicidade WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Periodicidade por ID", e);
        }
    }

    @Override
    public Optional<Periodicidade> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, numero_dias FROM periodicidade WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Periodicidade por designação", e);
        }
    }

    @Override
    public List<Periodicidade> listarTodos() {
        String sql = "SELECT id, designacao, descricao, numero_dias FROM periodicidade ORDER BY numero_dias";
        List<Periodicidade> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Periodicidade", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM periodicidade WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar Periodicidade", e);
        }
    }

    private Periodicidade mapear(ResultSet resultado) throws SQLException {
        return new Periodicidade(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao"),
                resultado.getLong("numero_dias")
        );
    }
}
