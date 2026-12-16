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
    public Agregado inserir(Agregado a) {
        String sql = "INSERT INTO agregado (nome, data_criacao, ativo) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, a.getNome());
            ps.setTimestamp(2, Timestamp.valueOf(a.getDataCriacao()));
            ps.setBoolean(3, a.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do agregado.");
                }
                a.setId(rs.getLong(1));
            }
            return a;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Agregado", e);
        }
    }

    @Override
    public boolean atualizar(Agregado a) {
        String sql = "UPDATE agregado SET nome = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, a.getNome());
            ps.setBoolean(2, a.isAtivo());
            ps.setLong(3, a.getId());
            return ps.executeUpdate() > 0;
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Agregado por ID", e);
        }
    }

    /** Identifica um agregado pessoal pela associação explícita da conta. */
    public boolean isPessoal(Long agregadoId) {
        String sql = "SELECT 1 FROM utilizador WHERE agregado_pessoal_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, agregadoId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            ps.setString(2, EstadoParticipacao.DESIGNACAO_ATIVA);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Agregados por Utilizador", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE agregado SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Agregado", e);
        }
    }

    private List<Agregado> executarLista(String sql) {
        List<Agregado> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Agregados", e);
        }
    }

    private Agregado mapear(ResultSet rs) throws SQLException {
        return new Agregado(
                rs.getLong("id"),
                rs.getString("nome"),
                rs.getTimestamp("data_criacao").toLocalDateTime(),
                rs.getBoolean("ativo")
        );
    }
}
