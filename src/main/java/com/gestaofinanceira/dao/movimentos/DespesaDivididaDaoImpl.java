package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.dao.utilizador.UtilizadorDao;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.EstadoDespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class DespesaDivididaDaoImpl implements DespesaDivididaDao {

    private final MovimentoDao movimentoDao = new MovimentoDaoImpl();
    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();
    private final EstadoDespesaDivididaDao estadoDao = new EstadoDespesaDivididaDaoImpl();

    @Override
    public DespesaDividida inserir(DespesaDividida parcela) {
        String sql = "INSERT INTO despesa_dividida (movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, parcela.getMovimento().getId());
            instrucao.setLong(2, parcela.getUtilizador().getId());
            instrucao.setLong(3, parcela.getEstadoDespesaDividida().getId());
            instrucao.setBigDecimal(4, parcela.getPercentagem());
            instrucao.setBigDecimal(5, parcela.getValor());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da parcela.");
                }
                parcela.setId(resultado.getLong(1));
            }
            return parcela;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir DespesaDividida", e);
        }
    }

    @Override
    public boolean atualizar(DespesaDividida parcela) {
        String sql = "UPDATE despesa_dividida SET estado_despesa_dividida_id = ?, percentagem = ?, valor = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, parcela.getEstadoDespesaDividida().getId());
            instrucao.setBigDecimal(2, parcela.getPercentagem());
            instrucao.setBigDecimal(3, parcela.getValor());
            instrucao.setLong(4, parcela.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar DespesaDividida", e);
        }
    }

    @Override
    public Optional<DespesaDividida> procurarPorId(Long id) {
        String sql = "SELECT id, movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor FROM despesa_dividida WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DespesaDividida por ID", e);
        }
    }

    @Override
    public boolean existePorMovimento(Long movimentoId) {
        String sql = "SELECT 1 FROM despesa_dividida WHERE movimento_id = ? LIMIT 1";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, movimentoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao verificar se o movimento já foi dividido", e);
        }
    }

    @Override
    public List<DespesaDividida> listarPorMovimento(Long movimentoId) {
        String sql = "SELECT id, movimento_id, utilizador_id, estado_despesa_dividida_id, percentagem, valor FROM despesa_dividida WHERE movimento_id = ?";
        List<DespesaDividida> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, movimentoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                Referencias referencias = new Referencias();
                while (resultado.next()) lista.add(mapear(resultado, referencias));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            instrucao.setLong(2, agregadoId);
            instrucao.setString(3, estado);
            try (ResultSet resultado = instrucao.executeQuery()) {
                Referencias referencias = new Referencias();
                while (resultado.next()) {
                    parcelas.add(mapear(resultado, referencias));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                Referencias referencias = new Referencias();
                while (resultado.next()) lista.add(mapear(resultado, referencias));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            Referencias referencias = new Referencias();
            while (resultado.next()) lista.add(mapear(resultado, referencias));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as DespesaDividida", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // Composição no DER (ON DELETE CASCADE) -> remoção física permitida
        String sql = "DELETE FROM despesa_dividida WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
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

    private DespesaDividida mapear(ResultSet resultado, Referencias referencias) throws SQLException {
        Movimento movimento = JdbcHelper.obterReferencia(
                resultado.getLong("movimento_id"), referencias.movimentoPorId, movimentoDao, "Movimento não encontrado");
        Utilizador utilizador = JdbcHelper.obterReferencia(
                resultado.getLong("utilizador_id"), referencias.utilizadorPorId, utilizadorDao, "Utilizador não encontrado");
        EstadoDespesaDividida estado = JdbcHelper.obterReferencia(
                resultado.getLong("estado_despesa_dividida_id"), referencias.estadoPorId, estadoDao, "EstadoDespesaDividida não encontrado");
        return new DespesaDividida(
                resultado.getLong("id"),
                movimento,
                utilizador,
                estado,
                resultado.getBigDecimal("percentagem"),
                resultado.getBigDecimal("valor")
        );
    }
}
