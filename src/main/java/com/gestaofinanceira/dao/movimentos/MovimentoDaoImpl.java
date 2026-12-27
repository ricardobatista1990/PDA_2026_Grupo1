package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.dao.agregado.AgregadoDao;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDao;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.fornecedor.FornecedorDao;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDao;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MovimentoDaoImpl implements MovimentoDao {

    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();
    private final AgregadoDao agregadoDao = new AgregadoDaoImpl();
    private final RubricaDao rubricaDao = new RubricaDaoImpl();
    private final FornecedorDao fornecedorDao = new FornecedorDaoImpl();
    private final DespesaRecorrenteDao recorrenteDao = new DespesaRecorrenteDaoImpl();
    private final FechoMensalDao fechoMensalDao = new FechoMensalDaoImpl();

    @Override
    public Movimento inserir(Movimento movimento) {
        String sql = "INSERT INTO movimento (utilizador_id, agregado_id, rubrica_id, fornecedor_id, despesa_recorrente_id, " +
                     "fecho_mensal_id, valor, data_documento, data_registo, descricao, nome_comercial, necessario, visivel, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, movimento.getUtilizador().getId());
            instrucao.setLong(2, movimento.getAgregado().getId());
            instrucao.setLong(3, movimento.getRubrica().getId());
            if (movimento.getFornecedor() == null) {
                instrucao.setNull(4, Types.BIGINT);
            } else {
                instrucao.setLong(4, movimento.getFornecedor().getId());
            }
            if (movimento.getDespesaRecorrente() == null) {
                instrucao.setNull(5, Types.BIGINT);
            } else {
                instrucao.setLong(5, movimento.getDespesaRecorrente().getId());
            }
            if (movimento.getFechoMensal() == null) {
                instrucao.setNull(6, Types.BIGINT);
            } else {
                instrucao.setLong(6, movimento.getFechoMensal().getId());
            }
            instrucao.setBigDecimal(7, movimento.getValor());
            instrucao.setDate(8, Date.valueOf(movimento.getDataDocumento()));
            instrucao.setTimestamp(9, Timestamp.valueOf(movimento.getDataRegisto()));
            instrucao.setString(10, movimento.getDescricao());
            if (movimento.getNomeComercial() == null) {
                instrucao.setNull(11, Types.VARCHAR);
            } else {
                instrucao.setString(11, movimento.getNomeComercial());
            }
            instrucao.setBoolean(12, movimento.getNecessario());
            instrucao.setBoolean(13, movimento.getVisivel());
            instrucao.setBoolean(14, movimento.getAtivo());

            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do movimento.");
                }
                movimento.setId(resultado.getLong(1));
            }
            return movimento;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Movimento", e);
        }
    }

    @Override
    public boolean atualizar(Movimento movimento) {
        String sql = "UPDATE movimento SET rubrica_id = ?, fornecedor_id = ?, despesa_recorrente_id = ?, fecho_mensal_id = ?, " +
                     "valor = ?, data_documento = ?, descricao = ?, nome_comercial = ?, necessario = ?, visivel = ?, ativo = ? " +
                     "WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, movimento.getRubrica().getId());
            if (movimento.getFornecedor() == null) {
                instrucao.setNull(2, Types.BIGINT);
            } else {
                instrucao.setLong(2, movimento.getFornecedor().getId());
            }
            if (movimento.getDespesaRecorrente() == null) {
                instrucao.setNull(3, Types.BIGINT);
            } else {
                instrucao.setLong(3, movimento.getDespesaRecorrente().getId());
            }
            if (movimento.getFechoMensal() == null) {
                instrucao.setNull(4, Types.BIGINT);
            } else {
                instrucao.setLong(4, movimento.getFechoMensal().getId());
            }
            instrucao.setBigDecimal(5, movimento.getValor());
            instrucao.setDate(6, Date.valueOf(movimento.getDataDocumento()));
            instrucao.setString(7, movimento.getDescricao());
            if (movimento.getNomeComercial() == null) {
                instrucao.setNull(8, Types.VARCHAR);
            } else {
                instrucao.setString(8, movimento.getNomeComercial());
            }
            instrucao.setBoolean(9, movimento.getNecessario());
            instrucao.setBoolean(10, movimento.getVisivel());
            instrucao.setBoolean(11, movimento.getAtivo());
            instrucao.setLong(12, movimento.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Movimento", e);
        }
    }

    @Override
    public Optional<Movimento> procurarPorId(Long id) {
        return procurarPorId(id, "SELECT * FROM movimento WHERE id = ?");
    }

    @Override
    public Optional<Movimento> procurarParaAlterar(Long id) {
        return procurarPorId(id, "SELECT * FROM movimento WHERE id = ? FOR UPDATE");
    }

    private Optional<Movimento> procurarPorId(Long id, String sql) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Movimento por ID", e);
        }
    }

    @Override
    public List<Movimento> listarPorAgregado(Long agregadoId) {
        String sql = "SELECT * FROM movimento WHERE agregado_id = ? AND ativo = TRUE ORDER BY data_documento DESC, id DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, agregadoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por agregado", e);
        }
    }

    @Override
    public List<Movimento> listarPorAgregadoEPeriodo(Long agregadoId, LocalDate inicio, LocalDate fim) {
        String sql = "SELECT * FROM movimento WHERE agregado_id = ? AND ativo = TRUE AND data_documento BETWEEN ? AND ? ORDER BY data_documento DESC, id DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, agregadoId);
            instrucao.setDate(2, Date.valueOf(inicio));
            instrucao.setDate(3, Date.valueOf(fim));
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por período", e);
        }
    }

    /** Restringe a leitura antes de carregar as entidades de cada movimento. */
    public List<Movimento> listarParaHistorico(Long agregadoId, LocalDate inicio, LocalDate fim,
                                               Long rubricaId, Long fornecedorId, Long autorId, Boolean necessario) {
        String sql = "SELECT * FROM movimento WHERE agregado_id = ? AND ativo = TRUE AND visivel = TRUE";
        if (inicio != null) sql += " AND data_documento >= ?";
        if (fim != null) sql += " AND data_documento <= ?";
        if (rubricaId != null) sql += " AND rubrica_id = ?";
        if (fornecedorId != null) sql += " AND fornecedor_id = ?";
        if (autorId != null) sql += " AND utilizador_id = ?";
        if (necessario != null) sql += " AND necessario = ?";
        sql += " ORDER BY data_documento DESC, id DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            int indice = 1;
            instrucao.setLong(indice++, agregadoId);
            if (inicio != null) instrucao.setDate(indice++, Date.valueOf(inicio));
            if (fim != null) instrucao.setDate(indice++, Date.valueOf(fim));
            if (rubricaId != null) instrucao.setLong(indice++, rubricaId);
            if (fornecedorId != null) instrucao.setLong(indice++, fornecedorId);
            if (autorId != null) instrucao.setLong(indice++, autorId);
            if (necessario != null) instrucao.setBoolean(indice, necessario);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar o histórico de movimentos.", e);
        }
    }

    public List<Movimento> listarRecorrentesOcultosAte(Long agregadoId, LocalDate fim) {
        // A data protege também ocorrências antigas sem ligação direta ao fecho mensal.
        String sql = """
                SELECT m.* FROM movimento m
                WHERE m.agregado_id = ? AND m.ativo = TRUE AND m.visivel = FALSE
                  AND m.despesa_recorrente_id IS NOT NULL AND m.data_documento <= ?
                  AND NOT EXISTS (
                      SELECT 1 FROM fecho_mensal f
                      WHERE f.agregado_id = m.agregado_id AND f.data_reabertura IS NULL
                        AND f.ano = YEAR(m.data_documento) AND f.mes = MONTH(m.data_documento)
                  )
                ORDER BY m.data_documento, m.id
                """;
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, agregadoId);
            instrucao.setDate(2, Date.valueOf(fim));
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar ocorrências recorrentes ocultas.", e);
        }
    }

    @Override
    public List<Movimento> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT * FROM movimento WHERE utilizador_id = ? AND ativo = TRUE ORDER BY data_documento DESC, id DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por utilizador", e);
        }
    }

    @Override
    public List<Movimento> listarPorRubrica(Long rubricaId) {
        String sql = "SELECT * FROM movimento WHERE rubrica_id = ? AND ativo = TRUE ORDER BY data_documento DESC, id DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, rubricaId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return lerLista(resultado);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por rubrica", e);
        }
    }

    @Override
    public List<Movimento> listarTodos() {
        String sql = "SELECT * FROM movimento ORDER BY data_documento DESC, id DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            return lerLista(resultado);
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todos os Movimentos", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // Eliminação lógica (RN-12)
        String sql = "UPDATE movimento SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Movimento", e);
        }
    }

    /** Cada lista tem as suas referências. Não se partilham objetos entre consultas ou sessões. */
    private static final class Referencias {
        final Map<Long, Utilizador> utilizadores = new HashMap<>();
        final Map<Long, Agregado> agregados = new HashMap<>();
        final Map<Long, Rubrica> rubricas = new HashMap<>();
        final Map<Long, Fornecedor> fornecedores = new HashMap<>();
        final Map<Long, DespesaRecorrente> series = new HashMap<>();
        final Map<Long, FechoMensal> fechos = new HashMap<>();
    }

    private List<Movimento> lerLista(ResultSet resultado) throws SQLException {
        Referencias referencias = new Referencias();
        List<Movimento> lista = new ArrayList<>();
        while (resultado.next()) {
            // O catálogo inclui rubricas desativadas que ainda fazem parte do histórico.
            if (lista.isEmpty()) {
                for (Rubrica rubrica : rubricaDao.listarTodos()) {
                    referencias.rubricas.put(rubrica.getId(), rubrica);
                }
            }
            // Dez anos de histórico podem ter 120 fechos. Lê o conjunto uma vez por agregado.
            long fechoId = resultado.getLong("fecho_mensal_id");
            if (!resultado.wasNull() && !referencias.fechos.containsKey(fechoId)) {
                for (FechoMensal fecho : fechoMensalDao.listarPorAgregado(resultado.getLong("agregado_id"))) {
                    referencias.fechos.put(fecho.getId(), fecho);
                }
            }
            lista.add(mapear(resultado, referencias));
        }
        return lista;
    }

    private Movimento mapear(ResultSet resultado, Referencias referencias) throws SQLException {
        Utilizador utilizador = JdbcHelper.obterReferencia(
                resultado.getLong("utilizador_id"), referencias.utilizadores, utilizadorDao, "Utilizador não encontrado");
        Agregado agregado = JdbcHelper.obterReferencia(
                resultado.getLong("agregado_id"), referencias.agregados, agregadoDao, "Agregado não encontrado");
        Rubrica rubrica = JdbcHelper.obterReferencia(
                resultado.getLong("rubrica_id"), referencias.rubricas, rubricaDao, "Rubrica não encontrada");

        long fornecedorId = resultado.getLong("fornecedor_id");
        Fornecedor fornecedor = null;
        if (!resultado.wasNull()) {
            fornecedor = JdbcHelper.obterReferencia(
                    fornecedorId, referencias.fornecedores, fornecedorDao, "Fornecedor inexistente.");
        }

        long despesaRecorrenteId = resultado.getLong("despesa_recorrente_id");
        DespesaRecorrente recorrente = null;
        if (!resultado.wasNull()) {
            recorrente = JdbcHelper.obterReferencia(
                    despesaRecorrenteId, referencias.series, recorrenteDao, "Série recorrente inexistente.");
        }

        long fechoMensalId = resultado.getLong("fecho_mensal_id");
        FechoMensal fecho = null;
        if (!resultado.wasNull()) {
            fecho = JdbcHelper.obterReferencia(
                    fechoMensalId, referencias.fechos, fechoMensalDao, "Fecho mensal inexistente.");
        }

        return new Movimento(
                resultado.getLong("id"),
                utilizador,
                agregado,
                rubrica,
                fornecedor,
                recorrente,
                fecho,
                resultado.getBigDecimal("valor"),
                resultado.getDate("data_documento").toLocalDate(),
                resultado.getTimestamp("data_registo").toLocalDateTime(),
                resultado.getString("descricao"),
                resultado.getString("nome_comercial"),
                resultado.getBoolean("necessario"),
                resultado.getBoolean("visivel"),
                resultado.getBoolean("ativo")
        );
    }
}
