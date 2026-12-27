package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.movimentos.EstadoDespesaDividida;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EstadoDespesaDivididaDaoImpl implements EstadoDespesaDivididaDao {

    @Override
    public EstadoDespesaDividida inserir(EstadoDespesaDividida estado) {
        String sql = "INSERT INTO estado_despesa_dividida (designacao, descricao) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, estado.getDesignacao());
            instrucao.setString(2, estado.getDescricao());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) estado.setId(resultado.getLong(1));
            }
            return estado;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao inserir EstadoDespesaDividida", ex);
        }
    }

    @Override
    public boolean atualizar(EstadoDespesaDividida estado) {
        String sql = "UPDATE estado_despesa_dividida SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, estado.getDesignacao());
            instrucao.setString(2, estado.getDescricao());
            instrucao.setLong(3, estado.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao atualizar EstadoDespesaDividida", ex);
        }
    }

    @Override
    public Optional<EstadoDespesaDividida> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM estado_despesa_dividida WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoDespesaDividida por ID", ex);
        }
    }

    @Override
    public Optional<EstadoDespesaDividida> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM estado_despesa_dividida WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoDespesaDividida por designação", ex);
        }
    }

    @Override
    public List<EstadoDespesaDividida> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM estado_despesa_dividida ORDER BY id";
        List<EstadoDespesaDividida> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao listar EstadoDespesaDividida", ex);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM estado_despesa_dividida WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao eliminar EstadoDespesaDividida", ex);
        }
    }

    private EstadoDespesaDividida mapear(ResultSet resultado) throws SQLException {
        return new EstadoDespesaDividida(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao")
        );
    }
}
