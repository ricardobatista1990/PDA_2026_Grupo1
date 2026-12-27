package com.gestaofinanceira.dao.ajudaesuporte;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class CategoriaAjudaDaoImpl implements CategoriaAjudaDao {

    @Override
    public CategoriaAjuda inserir(CategoriaAjuda categoria) {
        String sql = "INSERT INTO categoria_ajuda (nome, categoria_pai_id, ativo) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, categoria.getNome());
            if (categoria.getCategoriaPai() == null) instrucao.setNull(2, Types.BIGINT);
            else instrucao.setLong(2, categoria.getCategoriaPai().getId());
            instrucao.setBoolean(3, categoria.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) categoria.setId(resultado.getLong(1));
            }
            return categoria;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir CategoriaAjuda", e);
        }
    }

    @Override
    public boolean atualizar(CategoriaAjuda categoria) {
        String sql = "UPDATE categoria_ajuda SET nome = ?, categoria_pai_id = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, categoria.getNome());
            if (categoria.getCategoriaPai() == null) instrucao.setNull(2, Types.BIGINT);
            else instrucao.setLong(2, categoria.getCategoriaPai().getId());
            instrucao.setBoolean(3, categoria.isAtivo());
            instrucao.setLong(4, categoria.getId());
            return instrucao.executeUpdate() > 0;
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, visitadas)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar CategoriaAjuda por ID", e);
        }
    }

    @Override
    public List<CategoriaAjuda> listarTopoAtivas() {
        String sql = "SELECT id, nome, categoria_pai_id, ativo FROM categoria_ajuda WHERE categoria_pai_id IS NULL AND ativo = TRUE ORDER BY nome";
        List<CategoriaAjuda> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar categorias de topo", e);
        }
    }

    @Override
    public List<CategoriaAjuda> listarSubcategorias(Long categoriaPaiId) {
        String sql = "SELECT id, nome, categoria_pai_id, ativo FROM categoria_ajuda WHERE categoria_pai_id = ? AND ativo = TRUE ORDER BY nome";
        List<CategoriaAjuda> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, categoriaPaiId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as CategoriaAjuda", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE categoria_ajuda SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar CategoriaAjuda", e);
        }
    }

    private CategoriaAjuda mapear(ResultSet resultado) throws SQLException {
        return mapear(resultado, new HashSet<>());
    }

    private CategoriaAjuda mapear(ResultSet resultado, Set<Long> visitadas) throws SQLException {
        long id = resultado.getLong("id");
        if (!visitadas.add(id)) {
            throw new DaoException("As categorias de ajuda contêm um ciclo a partir da categoria " + id + ".");
        }
        long paiId = resultado.getLong("categoria_pai_id");
        CategoriaAjuda pai = null;
        if (!resultado.wasNull()) {
            pai = procurarPorId(paiId, visitadas)
                    .orElseThrow(() -> new DaoException("Não foi encontrada a categoria de ajuda superior."));
        }
        return new CategoriaAjuda(
                id,
                resultado.getString("nome"),
                pai,
                resultado.getBoolean("ativo")
        );
    }
}
