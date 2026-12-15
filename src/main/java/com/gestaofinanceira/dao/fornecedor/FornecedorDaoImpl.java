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
    public Fornecedor inserir(Fornecedor f) {
        String sql = "INSERT INTO fornecedor (nif, denominacao, cae, validado, validado_por_id, ativo) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, f.getNif());
            ps.setString(2, f.getDenominacao());
            ps.setString(3, f.getCae());
            ps.setBoolean(4, f.isValidado());
            if (f.getValidadoPorId() == null) ps.setNull(5, Types.BIGINT); else ps.setLong(5, f.getValidadoPorId());
            ps.setBoolean(6, f.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do fornecedor.");
                }
                f.setId(rs.getLong(1));
            }
            return f;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Fornecedor", e);
        }
    }

    @Override
    public boolean atualizar(Fornecedor f) {
        String sql = "UPDATE fornecedor SET nif = ?, denominacao = ?, cae = ?, validado = ?, validado_por_id = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, f.getNif());
            ps.setString(2, f.getDenominacao());
            ps.setString(3, f.getCae());
            ps.setBoolean(4, f.isValidado());
            if (f.getValidadoPorId() == null) ps.setNull(5, Types.BIGINT); else ps.setLong(5, f.getValidadoPorId());
            ps.setBoolean(6, f.isAtivo());
            ps.setLong(7, f.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Fornecedor", e);
        }
    }

    @Override
    public Optional<Fornecedor> procurarPorId(Long id) {
        String sql = "SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Fornecedor por ID", e);
        }
    }

    @Override
    public Optional<Fornecedor> procurarPorNif(String nif) {
        String sql = "SELECT id, nif, denominacao, cae, validado, validado_por_id, ativo FROM fornecedor WHERE nif = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nif.replace(" ", ""));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, validado);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Fornecedores por validação", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE fornecedor SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Fornecedor", e);
        }
    }

    private List<Fornecedor> executarLista(String sql) {
        List<Fornecedor> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Fornecedores", e);
        }
    }

    private Fornecedor mapear(ResultSet rs) throws SQLException {
        long valPor = rs.getLong("validado_por_id");
        Long validadoPorId = rs.wasNull() ? null : valPor;
        return new Fornecedor(
                rs.getLong("id"),
                rs.getString("nif"),
                rs.getString("denominacao"),
                rs.getString("cae"),
                rs.getBoolean("validado"),
                validadoPorId,
                rs.getBoolean("ativo")
        );
    }
}
