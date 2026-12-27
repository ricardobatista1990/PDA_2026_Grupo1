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
    public DespesaRecorrente inserir(DespesaRecorrente despesaRecorrente) {
        String sql = "INSERT INTO despesa_recorrente (periodicidade_id, data_inicio, data_fim, ativa) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, despesaRecorrente.getPeriodicidade().getId());
            instrucao.setDate(2, Date.valueOf(despesaRecorrente.getDataInicio()));
            instrucao.setDate(3, Date.valueOf(despesaRecorrente.getDataFim()));
            instrucao.setBoolean(4, despesaRecorrente.getAtiva());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu a chave da nova entidade (registo da série).");
                }
                despesaRecorrente.setId(resultado.getLong(1));
            }
            return despesaRecorrente;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir DespesaRecorrente", e);
        }
    }

    @Override
    public boolean atualizar(DespesaRecorrente despesaRecorrente) {
        String sql = "UPDATE despesa_recorrente SET periodicidade_id = ?, data_inicio = ?, data_fim = ?, ativa = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, despesaRecorrente.getPeriodicidade().getId());
            instrucao.setDate(2, Date.valueOf(despesaRecorrente.getDataInicio()));
            instrucao.setDate(3, Date.valueOf(despesaRecorrente.getDataFim()));
            instrucao.setBoolean(4, despesaRecorrente.getAtiva());
            instrucao.setLong(5, despesaRecorrente.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar DespesaRecorrente", e);
        }
    }

    @Override
    public Optional<DespesaRecorrente> procurarPorId(Long id) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE dr.id = ?")) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar DespesaRecorrente", e);
        }
    }

    private List<DespesaRecorrente> executarLista(String sql) {
        List<DespesaRecorrente> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar DespesaRecorrente", e);
        }
    }

    private DespesaRecorrente mapear(ResultSet resultado) throws SQLException {
        Periodicidade periodicidade = new Periodicidade(
                resultado.getLong("p_id"),
                resultado.getString("p_designacao"),
                resultado.getString("p_descricao"),
                resultado.getLong("p_numero_dias")
        );
        return new DespesaRecorrente(
                resultado.getLong("id"),
                periodicidade,
                resultado.getDate("data_inicio").toLocalDate(),
                resultado.getDate("data_fim").toLocalDate(),
                resultado.getBoolean("ativa")
        );
    }
}
