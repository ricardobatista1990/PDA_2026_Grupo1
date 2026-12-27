package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.membro.EstadoParticipacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EstadoParticipacaoDaoImpl implements EstadoParticipacaoDao {

    @Override
    public EstadoParticipacao inserir(EstadoParticipacao estadoParticipacao) {
        String sql = "INSERT INTO estado_participacao (designacao, descricao) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, estadoParticipacao.getDesignacao());
            instrucao.setString(2, estadoParticipacao.getDescricao());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) estadoParticipacao.setId(resultado.getLong(1));
            }
            return estadoParticipacao;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao inserir EstadoParticipacao", ex);
        }
    }

    @Override
    public boolean atualizar(EstadoParticipacao estadoParticipacao) {
        String sql = "UPDATE estado_participacao SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, estadoParticipacao.getDesignacao());
            instrucao.setString(2, estadoParticipacao.getDescricao());
            instrucao.setLong(3, estadoParticipacao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao atualizar EstadoParticipacao", ex);
        }
    }

    @Override
    public Optional<EstadoParticipacao> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM estado_participacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoParticipacao por ID", ex);
        }
    }

    @Override
    public Optional<EstadoParticipacao> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM estado_participacao WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoParticipacao por designação", ex);
        }
    }

    @Override
    public List<EstadoParticipacao> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM estado_participacao ORDER BY id";
        List<EstadoParticipacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao listar EstadoParticipacao", ex);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM estado_participacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao eliminar EstadoParticipacao", ex);
        }
    }

    private EstadoParticipacao mapear(ResultSet resultado) throws SQLException {
        return new EstadoParticipacao(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao")
        );
    }
}
