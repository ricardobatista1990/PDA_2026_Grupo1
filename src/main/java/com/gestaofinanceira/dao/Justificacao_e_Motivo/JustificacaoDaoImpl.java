package com.gestaofinanceira.dao.Justificacao_e_Motivo;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.movimentos.MovimentoDao;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;
import com.gestaofinanceira.model.movimentos.Movimento;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JustificacaoDaoImpl implements JustificacaoDao {

    private final MovimentoDao movimentoDao = new MovimentoDaoImpl();
    private final MotivoJustificacaoDao motivoDao = new MotivoJustificacaoDaoImpl();

    @Override
    public Justificacao inserir(Justificacao j) {
        String sql = "INSERT INTO justificacao (movimento_id, motivo_justificacao_id, nota, data) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, j.getMovimento().getId());
            ps.setLong(2, j.getMotivoJustificacao().getId());
            if (j.getNota() == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, j.getNota());
            ps.setTimestamp(4, Timestamp.valueOf(j.getData()));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu a chave da nova entidade (justificação).");
                }
                j.setId(rs.getLong(1));
            }
            return j;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Justificacao", e);
        }
    }

    @Override
    public boolean atualizar(Justificacao j) {
        String sql = "UPDATE justificacao SET motivo_justificacao_id = ?, nota = ?, data = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, j.getMotivoJustificacao().getId());
            if (j.getNota() == null) ps.setNull(2, Types.VARCHAR); else ps.setString(2, j.getNota());
            ps.setTimestamp(3, Timestamp.valueOf(j.getData()));
            ps.setLong(4, j.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Justificacao", e);
        }
    }

    @Override
    public Optional<Justificacao> procurarPorId(Long id) {
        String sql = "SELECT id, movimento_id, motivo_justificacao_id, nota, data FROM justificacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Justificacao por ID", e);
        }
    }

    @Override
    public List<Justificacao> listarPorMovimento(Long movimentoId) {
        String sql = "SELECT id, movimento_id, motivo_justificacao_id, nota, data FROM justificacao WHERE movimento_id = ? ORDER BY data DESC";
        List<Justificacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movimentoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Justificacoes por movimento", e);
        }
    }

    @Override
    public List<Justificacao> listarTodos() {
        String sql = "SELECT id, movimento_id, motivo_justificacao_id, nota, data FROM justificacao ORDER BY data DESC";
        List<Justificacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as Justificacoes", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM justificacao WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar Justificacao", e);
        }
    }

    private Justificacao mapear(ResultSet rs) throws SQLException {
        Movimento mov = movimentoDao.procurarPorId(rs.getLong("movimento_id"))
                .orElseThrow(() -> new DaoException("Movimento não encontrado"));
        MotivoJustificacao motivo = motivoDao.procurarPorId(rs.getLong("motivo_justificacao_id"))
                .orElseThrow(() -> new DaoException("MotivoJustificacao não encontrado"));
        return new Justificacao(
                rs.getLong("id"),
                mov,
                motivo,
                rs.getString("nota"),
                rs.getTimestamp("data").toLocalDateTime()
        );
    }
}
