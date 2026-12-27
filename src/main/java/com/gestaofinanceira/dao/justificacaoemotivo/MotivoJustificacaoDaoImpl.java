package com.gestaofinanceira.dao.justificacaoemotivo;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MotivoJustificacaoDaoImpl implements MotivoJustificacaoDao {

    @Override
    public MotivoJustificacao inserir(MotivoJustificacao motivoJustificacao) {
        String sql = "INSERT INTO motivo_justificacao (designacao, descricao) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, motivoJustificacao.getDesignacao());
            instrucao.setString(2, motivoJustificacao.getDescricao());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) motivoJustificacao.setId(resultado.getLong(1));
            }
            return motivoJustificacao;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir MotivoJustificacao", e);
        }
    }

    @Override
    public boolean atualizar(MotivoJustificacao motivoJustificacao) {
        String sql = "UPDATE motivo_justificacao SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, motivoJustificacao.getDesignacao());
            instrucao.setString(2, motivoJustificacao.getDescricao());
            instrucao.setLong(3, motivoJustificacao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar MotivoJustificacao", e);
        }
    }

    @Override
    public Optional<MotivoJustificacao> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM motivo_justificacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar MotivoJustificacao por ID", e);
        }
    }

    @Override
    public Optional<MotivoJustificacao> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao FROM motivo_justificacao WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar MotivoJustificacao por designação", e);
        }
    }

    @Override
    public List<MotivoJustificacao> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM motivo_justificacao ORDER BY id";
        List<MotivoJustificacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar MotivoJustificacao", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM motivo_justificacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar MotivoJustificacao", e);
        }
    }

    private MotivoJustificacao mapear(ResultSet resultado) throws SQLException {
        return new MotivoJustificacao(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao")
        );
    }
}
