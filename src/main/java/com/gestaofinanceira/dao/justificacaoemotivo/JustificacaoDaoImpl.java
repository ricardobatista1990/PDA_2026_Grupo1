package com.gestaofinanceira.dao.justificacaoemotivo;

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
    public Justificacao inserir(Justificacao justificacao) {
        String sql = "INSERT INTO justificacao (movimento_id, motivo_justificacao_id, nota, data) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, justificacao.getMovimento().getId());
            instrucao.setLong(2, justificacao.getMotivoJustificacao().getId());
            if (justificacao.getNota() == null) {
                instrucao.setNull(3, Types.VARCHAR);
            } else {
                instrucao.setString(3, justificacao.getNota());
            }
            instrucao.setTimestamp(4, Timestamp.valueOf(justificacao.getData()));
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu a chave da nova entidade (justificação).");
                }
                justificacao.setId(resultado.getLong(1));
            }
            return justificacao;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Justificacao", e);
        }
    }

    @Override
    public boolean atualizar(Justificacao justificacao) {
        String sql = "UPDATE justificacao SET motivo_justificacao_id = ?, nota = ?, data = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, justificacao.getMotivoJustificacao().getId());
            if (justificacao.getNota() == null) {
                instrucao.setNull(2, Types.VARCHAR);
            } else {
                instrucao.setString(2, justificacao.getNota());
            }
            instrucao.setTimestamp(3, Timestamp.valueOf(justificacao.getData()));
            instrucao.setLong(4, justificacao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Justificacao", e);
        }
    }

    @Override
    public Optional<Justificacao> procurarPorId(Long id) {
        String sql = "SELECT id, movimento_id, motivo_justificacao_id, nota, data FROM justificacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Justificacao por ID", e);
        }
    }

    @Override
    public List<Justificacao> listarPorMovimento(Long movimentoId) {
        String sql = "SELECT id, movimento_id, motivo_justificacao_id, nota, data FROM justificacao WHERE movimento_id = ? ORDER BY data DESC";
        List<Justificacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, movimentoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as Justificacoes", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM justificacao WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar Justificacao", e);
        }
    }

    private Justificacao mapear(ResultSet resultado) throws SQLException {
        Movimento movimento = movimentoDao.procurarPorId(resultado.getLong("movimento_id"))
                .orElseThrow(() -> new DaoException("Movimento não encontrado"));
        MotivoJustificacao motivo = motivoDao.procurarPorId(resultado.getLong("motivo_justificacao_id"))
                .orElseThrow(() -> new DaoException("MotivoJustificacao não encontrado"));
        return new Justificacao(
                resultado.getLong("id"),
                movimento,
                motivo,
                resultado.getString("nota"),
                resultado.getTimestamp("data").toLocalDateTime()
        );
    }
}
