package com.gestaofinanceira.dao.agregado;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.agregado.PapelAgregado;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PapelAgregadoDaoImpl implements PapelAgregadoDao {

    @Override
    public PapelAgregado inserir(PapelAgregado papelAgregado) {
        String sql = "INSERT INTO papel_agregado (designacao, descricao) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, papelAgregado.getDesignacao());
            instrucao.setString(2, papelAgregado.getDescricao());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) papelAgregado.setId(resultado.getLong(1));
            }
            return papelAgregado;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir PapelAgregado", e);
        }
    }

    @Override
    public boolean atualizar(PapelAgregado papelAgregado) {
        String sql = "UPDATE papel_agregado SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, papelAgregado.getDesignacao());
            instrucao.setString(2, papelAgregado.getDescricao());
            instrucao.setLong(3, papelAgregado.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar PapelAgregado", e);
        }
    }

    @Override
    public Optional<PapelAgregado> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM papel_agregado WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar PapelAgregado por ID", e);
        }
    }

    @Override
    public Optional<PapelAgregado> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM papel_agregado WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar PapelAgregado por designação", e);
        }
    }

    @Override
    public List<PapelAgregado> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM papel_agregado ORDER BY id";
        List<PapelAgregado> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar PapelAgregado", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM papel_agregado WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar PapelAgregado", e);
        }
    }

    private PapelAgregado mapear(ResultSet resultado) throws SQLException {
        return new PapelAgregado(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao")
        );
    }
}
