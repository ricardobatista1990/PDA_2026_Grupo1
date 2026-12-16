package com.gestaofinanceira.dao.fechomensal;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FechoMensalDaoImpl implements FechoMensalDao {

    private static final String BASE_SELECT =
            "SELECT f.id, f.ano, f.mes, f.data_fecho, f.data_reabertura, " +
            "a.id AS a_id, a.nome AS a_nome, a.data_criacao AS a_data_criacao, a.ativo AS a_ativo " +
            "FROM fecho_mensal f " +
            "INNER JOIN agregado a ON f.agregado_id = a.id ";

    // DATETIME guarda segundos inteiros. Evita arredondar o fecho para o segundo seguinte.
    @Override
    public FechoMensal inserir(FechoMensal f) {
        String sql = "INSERT INTO fecho_mensal (agregado_id, ano, mes, data_fecho, data_reabertura) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, f.getAgregado().getId());
            ps.setInt(2, f.getAno());
            ps.setInt(3, f.getMes());
            ps.setTimestamp(4, Timestamp.valueOf(f.getDataFecho().withNano(0)));
            if (f.getDataReabertura() == null) ps.setNull(5, Types.TIMESTAMP); else ps.setTimestamp(5, Timestamp.valueOf(f.getDataReabertura().withNano(0)));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do fecho.");
                }
                f.setId(rs.getLong(1));
            }
            return f;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir FechoMensal", e);
        }
    }

    @Override
    public boolean atualizar(FechoMensal f) {
        String sql = "UPDATE fecho_mensal SET data_fecho = ?, data_reabertura = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(f.getDataFecho().withNano(0)));
            if (f.getDataReabertura() == null) ps.setNull(2, Types.TIMESTAMP); else ps.setTimestamp(2, Timestamp.valueOf(f.getDataReabertura().withNano(0)));
            ps.setLong(3, f.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar FechoMensal", e);
        }
    }

    @Override
    public Optional<FechoMensal> procurarPorId(Long id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE f.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar FechoMensal por ID", e);
        }
    }

    @Override
    public Optional<FechoMensal> procurarPorAgregadoAnoMes(Long agregadoId, int ano, int mes) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE f.agregado_id = ? AND f.ano = ? AND f.mes = ?")) {
            ps.setLong(1, agregadoId);
            ps.setInt(2, ano);
            ps.setInt(3, mes);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar FechoMensal por agregado, ano e mês", e);
        }
    }

    @Override
    public List<FechoMensal> listarPorAgregado(Long agregadoId) {
        List<FechoMensal> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE f.agregado_id = ? ORDER BY f.ano DESC, f.mes DESC")) {
            ps.setLong(1, agregadoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar FechoMensal por agregado", e);
        }
    }

    @Override
    public List<FechoMensal> listarTodos() {
        List<FechoMensal> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "ORDER BY f.ano DESC, f.mes DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar FechoMensal", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        throw new UnsupportedOperationException(
                "Um fecho mensal é um registo de auditoria e não pode ser eliminado. Use reabrir(id).");
    }

    @Override
    public boolean reabrir(Long id) {
        String sql = "UPDATE fecho_mensal SET data_reabertura = CURRENT_TIMESTAMP " +
                "WHERE id = ? AND data_reabertura IS NULL";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao reabrir FechoMensal", e);
        }
    }

    private FechoMensal mapear(ResultSet rs) throws SQLException {
        Agregado agregado = new Agregado(
                rs.getLong("a_id"),
                rs.getString("a_nome"),
                rs.getTimestamp("a_data_criacao").toLocalDateTime(),
                rs.getBoolean("a_ativo")
        );
        Timestamp dtReab = rs.getTimestamp("data_reabertura");
        return new FechoMensal(
                rs.getLong("id"),
                agregado,
                rs.getInt("ano"),
                rs.getInt("mes"),
                rs.getTimestamp("data_fecho").toLocalDateTime(),
                dtReab != null ? dtReab.toLocalDateTime() : null
        );
    }
}
