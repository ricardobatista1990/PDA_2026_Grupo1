package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.membro.TipoTrabalhador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoTrabalhadorDaoImpl implements TipoTrabalhadorDao {

    @Override
    public TipoTrabalhador inserir(TipoTrabalhador tipoTrabalhador) {
        String sql = "INSERT INTO tipo_trabalhador (designacao, descricao) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, tipoTrabalhador.getDesignacao());
            instrucao.setString(2, tipoTrabalhador.getDescricao());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) tipoTrabalhador.setId(resultado.getLong(1));
            }
            return tipoTrabalhador;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoTrabalhador", e);
        }
    }

    @Override
    public boolean atualizar(TipoTrabalhador tipoTrabalhador) {
        String sql = "UPDATE tipo_trabalhador SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, tipoTrabalhador.getDesignacao());
            instrucao.setString(2, tipoTrabalhador.getDescricao());
            instrucao.setLong(3, tipoTrabalhador.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoTrabalhador", e);
        }
    }

    @Override
    public Optional<TipoTrabalhador> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM tipo_trabalhador WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoTrabalhador por ID", e);
        }
    }

    @Override
    public Optional<TipoTrabalhador> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM tipo_trabalhador WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoTrabalhador por designação", e);
        }
    }

    @Override
    public List<TipoTrabalhador> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM tipo_trabalhador ORDER BY id";
        List<TipoTrabalhador> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoTrabalhador", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM tipo_trabalhador WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar TipoTrabalhador", e);
        }
    }

    private TipoTrabalhador mapear(ResultSet resultado) throws SQLException {
        return new TipoTrabalhador(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao")
        );
    }
}
