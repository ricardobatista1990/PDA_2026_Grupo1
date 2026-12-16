package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.utilizador.UtilizadorDao;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.EstadoDespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;

public class DespesaDivididaDaoImpl implements DespesaDivididaDao {

    private final MovimentoDao movimentoDao = new MovimentoDaoImpl();
    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();
    private final EstadoDespesaDivididaDao estadoDao = new EstadoDespesaDivididaDaoImpl();

    @Override
    public DespesaDividida inserir(DespesaDividida d) {
        String sql = "INSERT INTO despesa_dividida (movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, d.getMovimento().getId());
            ps.setLong(2, d.getUtilizador().getId());
            ps.setLong(3, d.getEstadoDespesaDividida().getId());
            ps.setBigDecimal(4, d.getPercentagem());
            ps.setBigDecimal(5, d.getValor());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da parcela.");
                }
                d.setId(rs.getLong(1));
            }
            return d;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir DespesaDividida", e);
        }
    }

    @Override
    public boolean atualizar(DespesaDividida d) {
        String sql = "UPDATE despesa_dividida SET estado_despesa_dividida_id = ?, percentagem = ?, valor = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, d.getEstadoDespesaDividida().getId());
            ps.setBigDecimal(2, d.getPercentagem());
            ps.setBigDecimal(3, d.getValor());
            ps.setLong(4, d.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar DespesaDividida", e);
        }
    }

    @Override
    public Optional<DespesaDividida> procurarPorId(Long id) {
        String sql = "SELECT id, movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor FROM despesa_dividida WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DespesaDividida por ID", e);
        }
    }

    @Override
    public boolean existePorMovimento(Long movimentoId) {
        String sql = "SELECT 1 FROM despesa_dividida WHERE movimento_id = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movimentoId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao verificar se o movimento já foi dividido", e);
        }
    }

    @Override
    public List<DespesaDividida> listarPorMovimento(Long movimentoId) {
        String sql = "SELECT id, movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor FROM despesa_dividida WHERE movimento_id = ?";
        List<DespesaDividida> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movimentoId);
            try (ResultSet rs = ps.executeQuery()) {
                var referencias = new Referencias();
                while (rs.next()) lista.add(mapear(rs, referencias));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar DespesaDividida por movimento", e);
        }
    }

    public List<DespesaDividida> listarPendentes(Long utilizadorId, Long agregadoId, String estado) {
        String sql = "SELECT d.id, d.movimento_id, d.utilizador_id, d.estado_despesa_dividida_id, d.percentagem, d.valor "
                + "FROM despesa_dividida d JOIN movimento m ON m.id = d.movimento_id "
                + "JOIN estado_despesa_dividida e ON e.id = d.estado_despesa_dividida_id "
                + "WHERE d.utilizador_id = ? AND m.agregado_id = ? AND e.designacao = ? "
                + "AND m.ativo = TRUE AND m.visivel = TRUE ORDER BY m.data_documento DESC, d.id DESC";
        List<DespesaDividida> parcelas = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            ps.setLong(2, agregadoId);
            ps.setString(3, estado);
            try (ResultSet rs = ps.executeQuery()) {
                var referencias = new Referencias();
                while (rs.next()) {
                    parcelas.add(mapear(rs, referencias));
                }
            }
            return parcelas;
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar as parcelas pendentes.", e);
        }
    }

    @Override
    public List<DespesaDividida> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT id, movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor FROM despesa_dividida WHERE utilizador_id = ?";
        List<DespesaDividida> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            try (ResultSet rs = ps.executeQuery()) {
                var referencias = new Referencias();
                while (rs.next()) lista.add(mapear(rs, referencias));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar DespesaDividida por utilizador", e);
        }
    }

    @Override
    public List<DespesaDividida> listarTodos() {
        String sql = "SELECT id, movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor FROM despesa_dividida";
        List<DespesaDividida> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            var referencias = new Referencias();
            while (rs.next()) lista.add(mapear(rs, referencias));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as DespesaDividida", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // Composição no DER (ON DELETE CASCADE) -> remoção física permitida
        String sql = "DELETE FROM despesa_dividida WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar DespesaDividida", e);
        }
    }

    // Estas referências só existem durante a leitura deste resultado.
    private static final class Referencias {
        final Map<Long, Movimento> movimentoPorId = new HashMap<>();
        final Map<Long, Utilizador> utilizadorPorId = new HashMap<>();
        final Map<Long, EstadoDespesaDividida> estadoPorId = new HashMap<>();
    }

    private DespesaDividida mapear(ResultSet rs, Referencias referencias) throws SQLException {
        Movimento mov = referencias.movimentoPorId.computeIfAbsent(rs.getLong("movimento_id"),
                id -> movimentoDao.procurarPorId(id).orElseThrow(() -> new DaoException("Movimento não encontrado")));
        Utilizador ut = referencias.utilizadorPorId.computeIfAbsent(rs.getLong("utilizador_id"),
                id -> utilizadorDao.procurarPorId(id).orElseThrow(() -> new DaoException("Utilizador não encontrado")));
        EstadoDespesaDividida est = referencias.estadoPorId.computeIfAbsent(rs.getLong("estado_despesa_dividida_id"),
                id -> estadoDao.procurarPorId(id).orElseThrow(() -> new DaoException("EstadoDespesaDividida não encontrado")));
        return new DespesaDividida(
                rs.getLong("id"),
                mov,
                ut,
                est,
                rs.getBigDecimal("percentagem"),
                rs.getBigDecimal("valor")
        );
    }
}
