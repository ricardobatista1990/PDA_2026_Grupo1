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
    public FechoMensal inserir(FechoMensal fechoMensal) {
        String sql = "INSERT INTO fecho_mensal (agregado_id, ano, mes, data_fecho, data_reabertura) VALUES (?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, fechoMensal.getAgregado().getId());
            instrucao.setInt(2, fechoMensal.getAno());
            instrucao.setInt(3, fechoMensal.getMes());
            instrucao.setTimestamp(4, Timestamp.valueOf(fechoMensal.getDataFecho().withNano(0)));
            if (fechoMensal.getDataReabertura() == null) {
                instrucao.setNull(5, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(5, Timestamp.valueOf(fechoMensal.getDataReabertura().withNano(0)));
            }
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do fecho.");
                }
                fechoMensal.setId(resultado.getLong(1));
            }
            return fechoMensal;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir FechoMensal", e);
        }
    }

    @Override
    public boolean atualizar(FechoMensal fechoMensal) {
        String sql = "UPDATE fecho_mensal SET data_fecho = ?, data_reabertura = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setTimestamp(1, Timestamp.valueOf(fechoMensal.getDataFecho().withNano(0)));
            if (fechoMensal.getDataReabertura() == null) {
                instrucao.setNull(2, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(2, Timestamp.valueOf(fechoMensal.getDataReabertura().withNano(0)));
            }
            instrucao.setLong(3, fechoMensal.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar FechoMensal", e);
        }
    }

    @Override
    public Optional<FechoMensal> procurarPorId(Long id) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE f.id = ?")) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar FechoMensal por ID", e);
        }
    }

    @Override
    public Optional<FechoMensal> procurarPorAgregadoAnoMes(Long agregadoId, int ano, int mes) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     BASE_SELECT + "WHERE f.agregado_id = ? AND f.ano = ? AND f.mes = ?")) {
            instrucao.setLong(1, agregadoId);
            instrucao.setInt(2, ano);
            instrucao.setInt(3, mes);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar FechoMensal por agregado, ano e mês", e);
        }
    }

    @Override
    public List<FechoMensal> listarPorAgregado(Long agregadoId) {
        List<FechoMensal> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     BASE_SELECT + "WHERE f.agregado_id = ? ORDER BY f.ano DESC, f.mes DESC")) {
            instrucao.setLong(1, agregadoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar FechoMensal por agregado", e);
        }
    }

    @Override
    public List<FechoMensal> listarTodos() {
        List<FechoMensal> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "ORDER BY f.ano DESC, f.mes DESC");
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao reabrir FechoMensal", e);
        }
    }

    private FechoMensal mapear(ResultSet resultado) throws SQLException {
        Agregado agregado = new Agregado(
                resultado.getLong("a_id"),
                resultado.getString("a_nome"),
                resultado.getTimestamp("a_data_criacao").toLocalDateTime(),
                resultado.getBoolean("a_ativo")
        );
        Timestamp dataReabertura = resultado.getTimestamp("data_reabertura");
        return new FechoMensal(
                resultado.getLong("id"),
                agregado,
                resultado.getInt("ano"),
                resultado.getInt("mes"),
                resultado.getTimestamp("data_fecho").toLocalDateTime(),
                dataReabertura != null ? dataReabertura.toLocalDateTime() : null
        );
    }
}
