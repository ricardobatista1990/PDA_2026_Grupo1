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
    public OrcamentoAnual inserir(OrcamentoAnual orcamento) {
        String sql = "INSERT INTO orcamento_anual (agregado_id, ano, data_confirmacao, data_fecho, ativo) VALUES (?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, orcamento.getAgregado().getId());
            instrucao.setInt(2, orcamento.getAno());
            if (orcamento.getDataConfirmacao() == null) {
                instrucao.setNull(3, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(3, Timestamp.valueOf(orcamento.getDataConfirmacao()));
            }
            if (orcamento.getDataFecho() == null) {
                instrucao.setNull(4, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(4, Timestamp.valueOf(orcamento.getDataFecho()));
            }
            instrucao.setBoolean(5, orcamento.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do orçamento.");
                }
                orcamento.setId(resultado.getLong(1));
            }
            return orcamento;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir OrcamentoAnual", e);
        }
    }

    @Override
    public boolean atualizar(OrcamentoAnual orcamento) {
        String sql = "UPDATE orcamento_anual SET data_confirmacao = ?, data_fecho = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            if (orcamento.getDataConfirmacao() == null) {
                instrucao.setNull(1, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(1, Timestamp.valueOf(orcamento.getDataConfirmacao()));
            }
            if (orcamento.getDataFecho() == null) {
                instrucao.setNull(2, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(2, Timestamp.valueOf(orcamento.getDataFecho()));
            }
            instrucao.setBoolean(3, orcamento.isAtivo());
            instrucao.setLong(4, orcamento.getId());
            return instrucao.executeUpdate() > 0;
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar OrcamentoAnual por ID", e);
        }
    }

    @Override
    public Optional<OrcamentoAnual> procurarPorAgregadoEAno(Long agregadoId, int ano) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE o.agregado_id = ? AND o.ano = ?")) {
            instrucao.setLong(1, agregadoId);
            instrucao.setInt(2, ano);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar OrcamentoAnual por agregado e ano", e);
        }
    }

    @Override
    public List<OrcamentoAnual> listarPorAgregado(Long agregadoId) {
        List<OrcamentoAnual> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     BASE_SELECT + "WHERE o.agregado_id = ? ORDER BY o.ano DESC")) {
            instrucao.setLong(1, agregadoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar OrcamentoAnual por agregado", e);
        }
    }

    @Override
    public List<OrcamentoAnual> listarTodos() {
        List<OrcamentoAnual> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "ORDER BY o.ano DESC");
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar OrcamentoAnual", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // A chave estrangeira apaga as linhas em cascata. Preservamos todos os objetivos, mesmo inativos.
        String sql = "DELETE FROM orcamento_anual WHERE id = ? AND ativo = TRUE "
                + "AND data_confirmacao IS NULL AND data_fecho IS NULL "
                + "AND NOT EXISTS (SELECT 1 FROM objetivo_poupanca WHERE orcamento_anual_id = ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            instrucao.setLong(2, id);
            return instrucao.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao apagar o rascunho de orçamento.", e);
        }
    }

    private OrcamentoAnual mapear(ResultSet resultado) throws SQLException {
        Agregado agregado = new Agregado(
                resultado.getLong("a_id"),
                resultado.getString("a_nome"),
                resultado.getTimestamp("a_data_criacao").toLocalDateTime(),
                resultado.getBoolean("a_ativo")
        );
        Timestamp dataConfirmacao = resultado.getTimestamp("data_confirmacao");
        Timestamp dataFecho = resultado.getTimestamp("data_fecho");
        return new OrcamentoAnual(
                resultado.getLong("id"),
                agregado,
                resultado.getInt("ano"),
                dataConfirmacao != null ? dataConfirmacao.toLocalDateTime() : null,
                dataFecho != null ? dataFecho.toLocalDateTime() : null,
                resultado.getBoolean("ativo")
        );
    }
}
