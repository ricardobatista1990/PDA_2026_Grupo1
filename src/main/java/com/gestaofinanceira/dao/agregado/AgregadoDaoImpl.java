package com.gestaofinanceira.dao.agregado;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AgregadoDaoImpl implements AgregadoDao {

    @Override
    public Agregado inserir(Agregado agregado) {
        String sql = "INSERT INTO agregado (nome, data_criacao, ativo) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, agregado.getNome());
            instrucao.setTimestamp(2, Timestamp.valueOf(agregado.getDataCriacao()));
            instrucao.setBoolean(3, agregado.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do agregado.");
                }
                agregado.setId(resultado.getLong(1));
            }
            return agregado;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Agregado", e);
        }
    }

    @Override
    public boolean atualizar(Agregado agregado) {
        String sql = "UPDATE agregado SET nome = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, agregado.getNome());
            instrucao.setBoolean(2, agregado.isAtivo());
            instrucao.setLong(3, agregado.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Agregado", e);
        }
    }

    @Override
    public Optional<Agregado> procurarPorId(Long id) {
        return procurarPorId(id, "SELECT id, nome, data_criacao, ativo FROM agregado WHERE id = ?");
    }

    /** Coordena o fecho com outras escritas do mesmo agregado dentro de uma transação. */
    public Optional<Agregado> procurarParaAlterar(Long id) {
        return procurarPorId(id, "SELECT id, nome, data_criacao, ativo FROM agregado WHERE id = ? FOR UPDATE");
    }

    private Optional<Agregado> procurarPorId(Long id, String sql) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Agregado por ID", e);
        }
    }

    /** Identifica um agregado pessoal pela associação explícita da conta. */
    public boolean isPessoal(Long agregadoId) {
        String sql = "SELECT 1 FROM utilizador WHERE agregado_pessoal_id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, agregadoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao identificar o agregado pessoal.", e);
        }
    }

    @Override
    public List<Agregado> listarTodos() {
        return executarLista("SELECT id, nome, data_criacao, ativo FROM agregado ORDER BY nome");
    }

    @Override
    public List<Agregado> listarAtivos() {
        return executarLista("SELECT id, nome, data_criacao, ativo FROM agregado WHERE ativo = TRUE ORDER BY nome");
    }

    @Override
    public List<Agregado> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT DISTINCT a.id, a.nome, a.data_criacao, a.ativo FROM agregado a " +
                     "INNER JOIN membro m ON m.agregado_id = a.id " +
                     "INNER JOIN estado_participacao ep ON ep.id = m.estado_participacao_id " +
                     "WHERE m.utilizador_id = ? AND a.ativo = TRUE " +
                     "AND LOWER(ep.designacao) = LOWER(?) AND m.data_saida IS NULL " +
                     "ORDER BY a.nome";
        List<Agregado> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            instrucao.setString(2, EstadoParticipacao.DESIGNACAO_ATIVA);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Agregados por Utilizador", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE agregado SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Agregado", e);
        }
    }

    private List<Agregado> executarLista(String sql) {
        List<Agregado> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Agregados", e);
        }
    }

    private Agregado mapear(ResultSet resultado) throws SQLException {
        return new Agregado(
                resultado.getLong("id"),
                resultado.getString("nome"),
                resultado.getTimestamp("data_criacao").toLocalDateTime(),
                resultado.getBoolean("ativo")
        );
    }
}
