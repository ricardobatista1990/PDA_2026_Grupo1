package com.gestaofinanceira.dao.Ajuda_e_Suporte;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Optional;

public class CategoriaAjudaDaoImpl implements CategoriaAjudaDao {

    @Override
    public CategoriaAjuda inserir(CategoriaAjuda c) {
        String sql = "INSERT INTO categoria_ajuda (nome, categoria_pai_id, ativo) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getNome());
            if (c.getCategoriaPai() == null) ps.setNull(2, Types.BIGINT);
            else ps.setLong(2, c.getCategoriaPai().getId());
            ps.setBoolean(3, c.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) c.setId(rs.getLong(1));
            }
            return c;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir CategoriaAjuda", e);
        }
    }

    @Override
    public boolean atualizar(CategoriaAjuda c) {
        String sql = "UPDATE categoria_ajuda SET nome = ?, categoria_pai_id = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getNome());
            if (c.getCategoriaPai() == null) ps.setNull(2, Types.BIGINT);
            else ps.setLong(2, c.getCategoriaPai().getId());
            ps.setBoolean(3, c.isAtivo());
            ps.setLong(4, c.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar CategoriaAjuda", e);
        }
    }

    @Override
    public Optional<CategoriaAjuda> procurarPorId(Long id) {
        return procurarPorId(id, new HashSet<>());
    }

    private Optional<CategoriaAjuda> procurarPorId(Long id, Set<Long> visitadas) {
        String sql = "SELECT id, nome, categoria_pai_id, ativo FROM categoria_ajuda WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, visitadas)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar CategoriaAjuda por ID", e);
        }
    }

    @Override
    public List<CategoriaAjuda> listarTopoAtivas() {
        String sql = "SELECT id, nome, categoria_pai_id, ativo FROM categoria_ajuda WHERE categoria_pai_id IS NULL AND ativo = TRUE ORDER BY nome";
        List<CategoriaAjuda> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar categorias de topo", e);
        }
    }

    @Override
    public List<CategoriaAjuda> listarSubcategorias(Long categoriaPaiId) {
        String sql = "SELECT id, nome, categoria_pai_id, ativo FROM categoria_ajuda WHERE categoria_pai_id = ? AND ativo = TRUE ORDER BY nome";
        List<CategoriaAjuda> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categoriaPaiId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar subcategorias de ajuda", e);
        }
    }

    @Override
    public List<CategoriaAjuda> listarTodos() {
        String sql = "SELECT id, nome, categoria_pai_id, ativo FROM categoria_ajuda ORDER BY nome";
        List<CategoriaAjuda> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as CategoriaAjuda", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE categoria_ajuda SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar CategoriaAjuda", e);
        }
    }

    private CategoriaAjuda mapear(ResultSet rs) throws SQLException {
        return mapear(rs, new HashSet<>());
    }

    private CategoriaAjuda mapear(ResultSet rs, Set<Long> visitadas) throws SQLException {
        long id = rs.getLong("id");
        if (!visitadas.add(id)) {
            throw new DaoException("As categorias de ajuda contêm um ciclo a partir da categoria " + id + ".");
        }
        long paiId = rs.getLong("categoria_pai_id");
        CategoriaAjuda pai = null;
        if (!rs.wasNull()) {
            pai = procurarPorId(paiId, visitadas)
                    .orElseThrow(() -> new DaoException("Não foi encontrada a categoria de ajuda superior."));
        }
        return new CategoriaAjuda(
                id,
                rs.getString("nome"),
                pai,
                rs.getBoolean("ativo")
        );
    }
}
