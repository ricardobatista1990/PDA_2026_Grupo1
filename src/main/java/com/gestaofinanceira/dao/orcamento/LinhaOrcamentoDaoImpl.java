package com.gestaofinanceira.dao.orcamento;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.sql.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LinhaOrcamentoDaoImpl implements LinhaOrcamentoDao {

    private static final String BASE_SELECT =
            "SELECT id, orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento FROM linha_orcamento";
    private static final String POR_ORCAMENTO = BASE_SELECT + " WHERE orcamento_anual_id = ?";

    private final OrcamentoAnualDao orcamentoDao = new OrcamentoAnualDaoImpl();
    private final RubricaDao rubricaDao = new RubricaDaoImpl();

    @Override
    public LinhaOrcamento inserir(LinhaOrcamento linhaOrcamento) {
        String sql = "INSERT INTO linha_orcamento (orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, linhaOrcamento.getOrcamentoAnual().getId());
            instrucao.setLong(2, linhaOrcamento.getRubrica().getId());
            instrucao.setBigDecimal(3, linhaOrcamento.getValorPrevisto());
            if (linhaOrcamento.getPercentagemRendimento() == null) instrucao.setNull(4, Types.DECIMAL);
            else instrucao.setBigDecimal(4, linhaOrcamento.getPercentagemRendimento());

            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do linha de orçamento.");
                }
                linhaOrcamento.setId(resultado.getLong(1));
            }
            return linhaOrcamento;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir LinhaOrcamento", e);
        }
    }

    @Override
    public boolean atualizar(LinhaOrcamento linhaOrcamento) {
        String sql = "UPDATE linha_orcamento SET valor_previsto = ?, percentagem_rendimento = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setBigDecimal(1, linhaOrcamento.getValorPrevisto());
            if (linhaOrcamento.getPercentagemRendimento() == null) instrucao.setNull(2, Types.DECIMAL);
            else instrucao.setBigDecimal(2, linhaOrcamento.getPercentagemRendimento());
            instrucao.setLong(3, linhaOrcamento.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar LinhaOrcamento", e);
        }
    }

    @Override
    public Optional<LinhaOrcamento> procurarPorId(Long id) {
        String sql = BASE_SELECT + " WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar LinhaOrcamento por ID", e);
        }
    }

    @Override
    public Optional<LinhaOrcamento> procurarPorOrcamentoERubrica(Long orcamentoAnualId, Long rubricaId) {
        String sql = POR_ORCAMENTO + " AND rubrica_id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, orcamentoAnualId);
            instrucao.setLong(2, rubricaId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar LinhaOrcamento por orçamento e rubrica", e);
        }
    }

    @Override
    public List<LinhaOrcamento> listarPorOrcamento(Long orcamentoAnualId) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(POR_ORCAMENTO)) {
            instrucao.setLong(1, orcamentoAnualId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar LinhaOrcamento por orçamento", e);
        }
    }

    @Override
    public Map<Long, List<LinhaOrcamento>> listarPorOrcamentos(List<OrcamentoAnual> orcamentos, List<Rubrica> rubricas) {
        if (orcamentos.isEmpty()) return Map.of();
        Map<Long, List<LinhaOrcamento>> porOrcamento = new HashMap<>();
        Referencias referencias = new Referencias();
        referencias.incluirRubricas(rubricas);
        String sql = POR_ORCAMENTO;
        if (orcamentos.size() > 1) {
            String parametros = String.join(", ", Collections.nCopies(orcamentos.size(), "?"));
            // Mantém a ordem da chave única das linhas dentro de cada orçamento.
            sql = BASE_SELECT + " WHERE orcamento_anual_id IN (" + parametros + ")"
                    + " ORDER BY orcamento_anual_id, rubrica_id";
        }
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            int indice = 1;
            for (OrcamentoAnual orcamento : orcamentos) {
                instrucao.setLong(indice++, orcamento.getId());
                referencias.orcamentoPorId.put(orcamento.getId(), orcamento);
                porOrcamento.put(orcamento.getId(), new ArrayList<>());
            }
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    LinhaOrcamento linha = mapear(resultado, referencias);
                    porOrcamento.get(linha.getOrcamentoAnual().getId()).add(linha);
                }
            }
            return porOrcamento;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar linhas dos orçamentos", e);
        }
    }

    @Override
    public List<LinhaOrcamento> listarTodos() {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT);
             ResultSet resultado = instrucao.executeQuery()) {
            return lerLista(resultado);
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todas as LinhaOrcamento", e);
        }
    }

    private List<LinhaOrcamento> lerLista(ResultSet resultado) throws SQLException {
        ArrayList<LinhaOrcamento> lista = new ArrayList<LinhaOrcamento>();
        Referencias referencias = new Referencias();
        // Inclui rubricas desativadas que ainda fazem parte do histórico.
        referencias.incluirRubricas(rubricaDao.listarTodos());
        while (resultado.next()) lista.add(mapear(resultado, referencias));
        return lista;
    }

    @Override
    public boolean eliminar(Long id) {
        // Composição no DER (ON DELETE CASCADE) -> remoção física permitida
        String sql = "DELETE FROM linha_orcamento WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar LinhaOrcamento", e);
        }
    }

    // Estas referências só existem durante a leitura deste resultado.
    private static final class Referencias {
        final Map<Long, OrcamentoAnual> orcamentoPorId = new HashMap<>();
        final Map<Long, Rubrica> rubricaPorId = new HashMap<>();

        void incluirRubricas(List<Rubrica> rubricas) {
            for (Rubrica rubrica : rubricas) {
                rubricaPorId.put(rubrica.getId(), rubrica);
            }
        }
    }

    private LinhaOrcamento mapear(ResultSet resultado, Referencias referencias) throws SQLException {
        OrcamentoAnual orcamento = JdbcHelper.obterReferencia(
                resultado.getLong("orcamento_anual_id"), referencias.orcamentoPorId, orcamentoDao, "OrcamentoAnual não encontrado");
        Rubrica rubrica = JdbcHelper.obterReferencia(
                resultado.getLong("rubrica_id"), referencias.rubricaPorId, rubricaDao, "Rubrica não encontrada");
        return new LinhaOrcamento(
                resultado.getLong("id"),
                orcamento,
                rubrica,
                resultado.getBigDecimal("valor_previsto"),
                resultado.getBigDecimal("percentagem_rendimento")
        );
    }
}
