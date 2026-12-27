package com.gestaofinanceira.dao.fornecedor;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.fornecedor.Fornecedor;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FornecedorDaoImpl implements FornecedorDao {

    @Override
    public Fornecedor inserir(Fornecedor fornecedor) {
        String sql = "INSERT INTO fornecedor (nif, denominacao, cae, validado, validado_por_id, ativo) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, fornecedor.getNif());
            instrucao.setString(2, fornecedor.getDenominacao());
            instrucao.setString(3, fornecedor.getCae());
            instrucao.setBoolean(4, fornecedor.isValidado());
            if (fornecedor.getValidadoPorId() == null) {
                instrucao.setNull(5, Types.BIGINT);
            } else {
                instrucao.setLong(5, fornecedor.getValidadoPorId());
            }
            instrucao.setBoolean(6, fornecedor.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do fornecedor.");
                }
                fornecedor.setId(resultado.getLong(1));
            }
            return fornecedor;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Fornecedor", e);
        }
    }

    @Override
    public boolean atualizar(Fornecedor fornecedor) {
        String sql = "UPDATE fornecedor SET nif = ?, denominacao = ?, cae = ?, validado = ?, validado_por_id = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, fornecedor.getNif());
            instrucao.setString(2, fornecedor.getDenominacao());
            instrucao.setString(3, fornecedor.getCae());
            instrucao.setBoolean(4, fornecedor.isValidado());
            if (fornecedor.getValidadoPorId() == null) {
                instrucao.setNull(5, Types.BIGINT);
            } else {
                instrucao.setLong(5, fornecedor.getValidadoPorId());
            }
            instrucao.setBoolean(6, fornecedor.isAtivo());
            instrucao.setLong(7, fornecedor.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Fornecedor", e);
        }
    }

    @Override
    public Optional<Fornecedor> procurarPorId(Long id) {
        String sql = "SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Fornecedor por ID", e);
        }
    }

    @Override
    public Optional<Fornecedor> procurarPorNif(String nif) {
        String sql = "SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor WHERE nif = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, nif.replace(" ", ""));
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Fornecedor por NIF", e);
        }
    }

    @Override
    public List<Fornecedor> listarTodos() {
        return executarLista("SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor ORDER BY denominacao");
    }

    @Override
    public List<Fornecedor> listarAtivos() {
        return executarLista("SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor WHERE ativo = TRUE ORDER BY denominacao");
    }

    @Override
    public List<Fornecedor> listarPorValidacao(boolean validado) {
        String sql = "SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor WHERE validado = ? AND ativo = TRUE ORDER BY denominacao";
        List<Fornecedor> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setBoolean(1, validado);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Fornecedores por validação", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE fornecedor SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Fornecedor", e);
        }
    }

    private List<Fornecedor> executarLista(String sql) {
        List<Fornecedor> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Fornecedores", e);
        }
    }

    private Fornecedor mapear(ResultSet resultado) throws SQLException {
        long valPor = resultado.getLong("validado_por_id");
        Long validadoPorId = resultado.wasNull() ? null : valPor;
        return new Fornecedor(
                resultado.getLong("id"),
                resultado.getString("nif"),
                resultado.getString("denominacao"),
                resultado.getString("cae"),
                resultado.getBoolean("validado"),
                validadoPorId,
                resultado.getBoolean("ativo")
        );
    }
}
