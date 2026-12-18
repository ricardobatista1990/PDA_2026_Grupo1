package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RubricaDaoImpl implements RubricaDao {

    private static final String BASE_SELECT =
            "SELECT r.id, r.nome, r.categoria, r.ativo, " +
            "tr.id AS tr_id, tr.designacao AS tr_designacao, tr.descricao AS tr_descricao " +
            "FROM rubrica r " +
            "INNER JOIN tipo_rubrica tr ON r.tipo_rubrica_id = tr.id ";

    @Override
    public Rubrica inserir(Rubrica r) {
        // Nota: A tabela SQL tem coluna NOT NULL 'categoria'; preenche-se com r.getCategoria() derivado do TipoRubrica (regra M06)
        String sql = "INSERT INTO rubrica (tipo_rubrica_id, nome, categoria, ativo) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, r.getTipoRubrica().getId());
            ps.setString(2, r.getNome());
            ps.setString(3, r.getCategoria());
            ps.setBoolean(4, r.isAtivo());
            ps.executeUpdate();
            r.setId(JdbcHelper.extrairIdGerado(ps));
            return r;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Rubrica", e);
        }
    }

    @Override
    public boolean atualizar(Rubrica r) {
        String sql = "UPDATE rubrica SET tipo_rubrica_id = ?, nome = ?, categoria = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, r.getTipoRubrica().getId());
            ps.setString(2, r.getNome());
            ps.setString(3, r.getCategoria());
            ps.setBoolean(4, r.isAtivo());
            ps.setLong(5, r.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Rubrica", e);
        }
    }

    /** Preserva a categoria original da BD quando o tipo não muda. */
    public boolean atualizarNomeEEstado(Rubrica rubrica) {
        String sql = "UPDATE rubrica SET nome = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, rubrica.getNome());
            ps.setBoolean(2, rubrica.isAtivo());
            ps.setLong(3, rubrica.getId());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao guardar o nome e o estado da rubrica.", e);
        }
    }

    @Override
    public Optional<Rubrica> procurarPorId(Long id) {
        return procurarPorId(id, BASE_SELECT + "WHERE r.id = ?");
    }

    /** Lê e bloqueia a rubrica na transação do serviço. */
    public Optional<Rubrica> procurarPorIdParaAlterar(Long id) {
        return procurarPorId(id, BASE_SELECT + "WHERE r.id = ? FOR UPDATE");
    }

    private Optional<Rubrica> procurarPorId(Long id, String sql) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Rubrica por ID", e);
        }
    }

    @Override
    public Optional<Rubrica> procurarPorNome(String nome) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE r.nome = ?")) {
            ps.setString(1, nome.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Rubrica por nome", e);
        }
    }

    @Override
    public List<Rubrica> listarTodos() {
        return executarLista(BASE_SELECT + "ORDER BY r.nome");
    }

    @Override
    public List<Rubrica> listarAtivas() {
        return executarLista(BASE_SELECT + "WHERE r.ativo = TRUE ORDER BY r.nome");
    }

    @Override
    public List<Rubrica> listarPorTipo(Long tipoRubricaId) {
        List<Rubrica> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE r.tipo_rubrica_id = ? AND r.ativo = TRUE ORDER BY r.nome")) {
            ps.setLong(1, tipoRubricaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Rubricas por tipo", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE rubrica SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Rubrica", e);
        }
    }

    private List<Rubrica> executarLista(String sql) {
        List<Rubrica> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Rubricas", e);
        }
    }

    private Rubrica mapear(ResultSet rs) throws SQLException {
        TipoRubrica tipo = new TipoRubrica(
                rs.getLong("tr_id"),
                rs.getString("tr_designacao"),
                rs.getString("tr_descricao")
        );
        return new Rubrica(
                rs.getLong("id"),
                rs.getString("nome"),
                tipo,
                rs.getBoolean("ativo"),
                rs.getString("categoria")
        );
    }

    public Optional<Rubrica> procurarPorCae(String cae) {
        String sql = BASE_SELECT + "JOIN cae_rubrica m ON m.rubrica_id = r.id "
                + "WHERE m.cae = ? AND r.ativo = TRUE AND tr.designacao IN ('Gasto','Despesa')";
        try (var conn = DatabaseConnection.getConnection(); var ps = conn.prepareStatement(sql)) {
            ps.setString(1, cae);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            // Instalações anteriores à migração continuam a usar o histórico.
            if ("42S02".equals(e.getSQLState())) return Optional.empty();
            throw new DaoException("Erro ao consultar a atividade da empresa.", e);
        }
    }
}
