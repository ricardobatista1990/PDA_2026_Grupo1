package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoRubricaDaoImpl implements TipoRubricaDao {

    @Override
    public TipoRubrica inserir(TipoRubrica t) {
        String sql = "INSERT INTO tipo_rubrica (designacao, descricao) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, designacaoParaSql(t.getDesignacao()));
            ps.setString(2, t.getDescricao());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) t.setId(rs.getLong(1));
            }
            return t;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoRubrica", e);
        }
    }

    @Override
    public boolean atualizar(TipoRubrica t) {
        String sql = "UPDATE tipo_rubrica SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacaoParaSql(t.getDesignacao()));
            ps.setString(2, t.getDescricao());
            ps.setLong(3, t.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoRubrica", e);
        }
    }

    @Override
    public Optional<TipoRubrica> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoRubrica por ID", e);
        }
    }

    @Override
    public Optional<TipoRubrica> procurarPorDesignacao(String designacao) {
        // O SQL guarda 'Despesa' ou 'Rendimento', enquanto o modelo normaliza 'Despesa' -> 'Gasto'
        String termoSql = TipoRubrica.GASTO.equalsIgnoreCase(designacao) ? "Despesa" : designacao;
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica WHERE designacao = ? OR designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, designacao);
            ps.setString(2, termoSql);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoRubrica por designação", e);
        }
    }

    @Override
    public List<TipoRubrica> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica ORDER BY id";
        List<TipoRubrica> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoRubrica", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM tipo_rubrica WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar TipoRubrica", e);
        }
    }

    /** Converte a designação canónica do modelo para a designação definida pelos INSERTs do SQL. */
    private static String designacaoParaSql(String designacao) {
        return TipoRubrica.GASTO.equalsIgnoreCase(designacao) ? "Despesa" : designacao;
    }

    private TipoRubrica mapear(ResultSet rs) throws SQLException {
        return new TipoRubrica(
                rs.getLong("id"),
                rs.getString("designacao"),
                rs.getString("descricao")
        );
    }
}
