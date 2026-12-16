package com.gestaofinanceira.dao.orcamento;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;

public class LinhaOrcamentoDaoImpl implements LinhaOrcamentoDao {

    private final OrcamentoAnualDao orcamentoDao = new OrcamentoAnualDaoImpl();
    private final RubricaDao rubricaDao = new RubricaDaoImpl();

    @Override
    public LinhaOrcamento inserir(LinhaOrcamento l) {
        String sql = "INSERT INTO linha_orcamento (orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, l.getOrcamentoAnual().getId());
            ps.setLong(2, l.getRubrica().getId());
            ps.setBigDecimal(3, l.getValorPrevisto());
            if (l.getPercentagemRendimento() == null) ps.setNull(4, Types.DECIMAL);
            else ps.setBigDecimal(4, l.getPercentagemRendimento());

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do linha de orçamento.");
                }
                l.setId(rs.getLong(1));
            }
            return l;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir LinhaOrcamento", e);
        }
    }

    @Override
    public boolean atualizar(LinhaOrcamento l) {
        String sql = "UPDATE linha_orcamento SET valor_previsto = ?, percentagem_rendimento = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, l.getValorPrevisto());
            if (l.getPercentagemRendimento() == null) ps.setNull(2, Types.DECIMAL);
            else ps.setBigDecimal(2, l.getPercentagemRendimento());
            ps.setLong(3, l.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar LinhaOrcamento", e);
        }
    }

    @Override
    public Optional<LinhaOrcamento> procurarPorId(Long id) {
        String sql = "SELECT id, orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento FROM linha_orcamento WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar LinhaOrcamento por ID", e);
        }
    }

    @Override
    public Optional<LinhaOrcamento> procurarPorOrcamentoERubrica(Long orcamentoAnualId, Long rubricaId) {
        String sql = "SELECT id, orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento FROM linha_orcamento " +
                     "WHERE orcamento_anual_id = ? AND rubrica_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orcamentoAnualId);
            ps.setLong(2, rubricaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar LinhaOrcamento por orçamento e rubrica", e);
        }
    }

    @Override
    public List<LinhaOrcamento> listarPorOrcamento(Long orcamentoAnualId) {
        String sql = "SELECT id, orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento FROM linha_orcamento WHERE orcamento_anual_id = ?";
        List<LinhaOrcamento> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orcamentoAnualId);
            try (ResultSet rs = ps.executeQuery()) {
                var referencias = new Referencias();
                while (rs.next()) {
                    // O catálogo inclui rubricas desativadas que ainda fazem parte do histórico.
                    if (lista.isEmpty()) {
                        for (var rubrica : rubricaDao.listarTodos()) referencias.rubricaPorId.put(rubrica.getId(), rubrica);
                    }
                    lista.add(mapear(rs, referencias));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar LinhaOrcamento por orçamento", e);
        }
    }

    @Override
    public List<LinhaOrcamento> listarTodos() {
        String sql = "SELECT id, orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento FROM linha_orcamento";
        List<LinhaOrcamento> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            var referencias = new Referencias();
            while (rs.next()) {
                // O catálogo inclui rubricas desativadas que ainda fazem parte do histórico.
                if (lista.isEmpty()) {
                    for (var rubrica : rubricaDao.listarTodos()) referencias.rubricaPorId.put(rubrica.getId(), rubrica);
                }
                lista.add(mapear(rs, referencias));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as LinhaOrcamento", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // Composição no DER (ON DELETE CASCADE) -> remoção física permitida
        String sql = "DELETE FROM linha_orcamento WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar LinhaOrcamento", e);
        }
    }

    // Estas referências só existem durante a leitura deste resultado.
    private static final class Referencias {
        final Map<Long, OrcamentoAnual> orcamentoPorId = new HashMap<>();
        final Map<Long, Rubrica> rubricaPorId = new HashMap<>();
    }

    private LinhaOrcamento mapear(ResultSet rs, Referencias referencias) throws SQLException {
        OrcamentoAnual orc = referencias.orcamentoPorId.computeIfAbsent(rs.getLong("orcamento_anual_id"),
                id -> orcamentoDao.procurarPorId(id).orElseThrow(() -> new DaoException("OrcamentoAnual não encontrado")));
        Rubrica rub = referencias.rubricaPorId.computeIfAbsent(rs.getLong("rubrica_id"),
                id -> rubricaDao.procurarPorId(id).orElseThrow(() -> new DaoException("Rubrica não encontrada")));
        return new LinhaOrcamento(
                rs.getLong("id"),
                orc,
                rub,
                rs.getBigDecimal("valor_previsto"),
                rs.getBigDecimal("percentagem_rendimento")
        );
    }
}
