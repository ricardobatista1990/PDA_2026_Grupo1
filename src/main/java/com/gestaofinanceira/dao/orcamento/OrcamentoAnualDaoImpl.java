package com.gestaofinanceira.dao.orcamento;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrcamentoAnualDaoImpl implements OrcamentoAnualDao {

    private static final String BASE_SELECT =
            "SELECT o.id, o.ano, o.data_confirmacao, o.data_fecho, o.ativo, " +
            "a.id AS a_id, a.nome AS a_nome, a.data_criacao AS a_data_criacao, a.ativo AS a_ativo " +
            "FROM orcamento_anual o " +
            "INNER JOIN agregado a ON o.agregado_id = a.id ";

    @Override
    public OrcamentoAnual inserir(OrcamentoAnual o) {
        String sql = "INSERT INTO orcamento_anual (agregado_id, ano, data_confirmacao, data_fecho, ativo) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, o.getAgregado().getId());
            ps.setInt(2, o.getAno());
            if (o.getDataConfirmacao() == null) ps.setNull(3, Types.TIMESTAMP); else ps.setTimestamp(3, Timestamp.valueOf(o.getDataConfirmacao()));
            if (o.getDataFecho() == null) ps.setNull(4, Types.TIMESTAMP); else ps.setTimestamp(4, Timestamp.valueOf(o.getDataFecho()));
            ps.setBoolean(5, o.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do orçamento.");
                }
                o.setId(rs.getLong(1));
            }
            return o;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir OrcamentoAnual", e);
        }
    }

    @Override
    public boolean atualizar(OrcamentoAnual o) {
        String sql = "UPDATE orcamento_anual SET data_confirmacao = ?, data_fecho = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (o.getDataConfirmacao() == null) ps.setNull(1, Types.TIMESTAMP); else ps.setTimestamp(1, Timestamp.valueOf(o.getDataConfirmacao()));
            if (o.getDataFecho() == null) ps.setNull(2, Types.TIMESTAMP); else ps.setTimestamp(2, Timestamp.valueOf(o.getDataFecho()));
            ps.setBoolean(3, o.isAtivo());
            ps.setLong(4, o.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar OrcamentoAnual", e);
        }
    }

    @Override
    public Optional<OrcamentoAnual> procurarPorId(Long id) {
        return procurarPorId(id, BASE_SELECT + "WHERE o.id = ?");
    }

    @Override
    public Optional<OrcamentoAnual> procurarParaAlterar(Long id) {
        return procurarPorId(id, BASE_SELECT + "WHERE o.id = ? FOR UPDATE OF o");
    }

    private Optional<OrcamentoAnual> procurarPorId(Long id, String sql) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar OrcamentoAnual por ID", e);
        }
    }

    @Override
    public Optional<OrcamentoAnual> procurarPorAgregadoEAno(Long agregadoId, int ano) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE o.agregado_id = ? AND o.ano = ?")) {
            ps.setLong(1, agregadoId);
            ps.setInt(2, ano);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar OrcamentoAnual por agregado e ano", e);
        }
    }

    @Override
    public List<OrcamentoAnual> listarPorAgregado(Long agregadoId) {
        List<OrcamentoAnual> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE o.agregado_id = ? ORDER BY o.ano DESC")) {
            ps.setLong(1, agregadoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar OrcamentoAnual por agregado", e);
        }
    }

    @Override
    public List<OrcamentoAnual> listarTodos() {
        List<OrcamentoAnual> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "ORDER BY o.ano DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar OrcamentoAnual", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE orcamento_anual SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar OrcamentoAnual", e);
        }
    }

    private OrcamentoAnual mapear(ResultSet rs) throws SQLException {
        Agregado agregado = new Agregado(
                rs.getLong("a_id"),
                rs.getString("a_nome"),
                rs.getTimestamp("a_data_criacao").toLocalDateTime(),
                rs.getBoolean("a_ativo")
        );
        Timestamp dtConf = rs.getTimestamp("data_confirmacao");
        Timestamp dtFecho = rs.getTimestamp("data_fecho");
        return new OrcamentoAnual(
                rs.getLong("id"),
                agregado,
                rs.getInt("ano"),
                dtConf != null ? dtConf.toLocalDateTime() : null,
                dtFecho != null ? dtFecho.toLocalDateTime() : null,
                rs.getBoolean("ativo")
        );
    }
}
