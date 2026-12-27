package com.gestaofinanceira.dao.convite;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.convite.EstadoConvite;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EstadoConviteDaoImpl implements EstadoConviteDao {

    @Override
    public EstadoConvite inserir(EstadoConvite estadoConvite) {
        String sql = "INSERT INTO estado_convite (designacao, descricao, ativo) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, estadoConvite.getDesignacao());
            instrucao.setString(2, estadoConvite.getDescricao());
            instrucao.setBoolean(3, estadoConvite.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) estadoConvite.setId(resultado.getLong(1));
            }
            return estadoConvite;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao inserir EstadoConvite", ex);
        }
    }

    @Override
    public boolean atualizar(EstadoConvite estadoConvite) {
        String sql = "UPDATE estado_convite SET designacao = ?, descricao = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, estadoConvite.getDesignacao());
            instrucao.setString(2, estadoConvite.getDescricao());
            instrucao.setBoolean(3, estadoConvite.isAtivo());
            instrucao.setLong(4, estadoConvite.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao atualizar EstadoConvite", ex);
        }
    }

    @Override
    public Optional<EstadoConvite> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao, ativo FROM estado_convite WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoConvite por ID", ex);
        }
    }

    @Override
    public Optional<EstadoConvite> procurarPorDesignacao(String designacao) {
        String sql = "SELECT id, designacao, descricao, ativo FROM estado_convite WHERE designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DaoException("Erro ao procurar EstadoConvite por designação", ex);
        }
    }

    @Override
    public List<EstadoConvite> listarTodos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM estado_convite ORDER BY id");
    }

    @Override
    public List<EstadoConvite> listarAtivos() {
        return executarLista("SELECT id, designacao, descricao, ativo FROM estado_convite WHERE ativo = TRUE ORDER BY id");
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE estado_convite SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao desativar EstadoConvite", ex);
        }
    }

    private List<EstadoConvite> executarLista(String sql) {
        List<EstadoConvite> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException ex) {
            throw new DaoException("Erro ao listar EstadoConvite", ex);
        }
    }

    private EstadoConvite mapear(ResultSet resultado) throws SQLException {
        return new EstadoConvite(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao"),
                resultado.getBoolean("ativo")
        );
    }
}
