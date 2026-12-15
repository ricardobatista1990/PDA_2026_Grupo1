package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Periodicidade;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DespesaRecorrenteDaoImpl implements DespesaRecorrenteDao {

    private static final String BASE_SELECT =
            "SELECT dr.id, dr.data_inicio, dr.data_fim, dr.ativa, " +
            "p.id AS p_id, p.designacao AS p_designacao, p.descricao AS p_descricao, p.numero_dias AS p_numero_dias " +
            "FROM despesa_recorrente dr " +
            "INNER JOIN periodicidade p ON dr.periodicidade_id = p.id ";

    @Override
    public DespesaRecorrente inserir(DespesaRecorrente dr) {
        String sql = "INSERT INTO despesa_recorrente (periodicidade_id, data_inicio, data_fim, ativa) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, dr.getPeriodicidade().getId());
            ps.setDate(2, Date.valueOf(dr.getDataInicio()));
            ps.setDate(3, Date.valueOf(dr.getDataFim()));
            ps.setBoolean(4, dr.getAtiva());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu a chave da nova entidade (registo da série).");
                }
                dr.setId(rs.getLong(1));
            }
            return dr;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir DespesaRecorrente", e);
        }
    }

    @Override
    public boolean atualizar(DespesaRecorrente dr) {
        String sql = "UPDATE despesa_recorrente SET periodicidade_id = ?, data_inicio = ?, data_fim = ?, ativa = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, dr.getPeriodicidade().getId());
            ps.setDate(2, Date.valueOf(dr.getDataInicio()));
            ps.setDate(3, Date.valueOf(dr.getDataFim()));
            ps.setBoolean(4, dr.getAtiva());
            ps.setLong(5, dr.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar DespesaRecorrente", e);
        }
    }

    @Override
    public Optional<DespesaRecorrente> procurarPorId(Long id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE dr.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DespesaRecorrente por ID", e);
        }
    }

    @Override
    public List<DespesaRecorrente> listarTodos() {
        return executarLista(BASE_SELECT + "ORDER BY dr.data_inicio DESC");
    }

    @Override
    public List<DespesaRecorrente> listarAtivas() {
        return executarLista(BASE_SELECT + "WHERE dr.ativa = TRUE ORDER BY dr.data_inicio DESC");
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE despesa_recorrente SET ativa = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar DespesaRecorrente", e);
        }
    }

    private List<DespesaRecorrente> executarLista(String sql) {
        List<DespesaRecorrente> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar DespesaRecorrente", e);
        }
    }

    private DespesaRecorrente mapear(ResultSet rs) throws SQLException {
        Periodicidade p = new Periodicidade(
                rs.getLong("p_id"),
                rs.getString("p_designacao"),
                rs.getString("p_descricao"),
                rs.getLong("p_numero_dias")
        );
        return new DespesaRecorrente(
                rs.getLong("id"),
                p,
                rs.getDate("data_inicio").toLocalDate(),
                rs.getDate("data_fim").toLocalDate(),
                rs.getBoolean("ativa")
        );
    }
}
