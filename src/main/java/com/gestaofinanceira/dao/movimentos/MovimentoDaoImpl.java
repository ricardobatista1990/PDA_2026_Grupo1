package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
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
    public Movimento inserir(Movimento m) {
        String sql = "INSERT INTO movimento (utilizador_id, agregado_id, rubrica_id, fornecedor_id, despesa_recorrente_id, " +
                     "fecho_mensal_id, valor, data_documento, data_registo, descricao, nome_comercial, necessario, visivel, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, m.getUtilizador().getId());
            ps.setLong(2, m.getAgregado().getId());
            ps.setLong(3, m.getRubrica().getId());
            if (m.getFornecedor() == null) ps.setNull(4, Types.BIGINT); else ps.setLong(4, m.getFornecedor().getId());
            if (m.getDespesaRecorrente() == null) ps.setNull(5, Types.BIGINT); else ps.setLong(5, m.getDespesaRecorrente().getId());
            if (m.getFechoMensal() == null) ps.setNull(6, Types.BIGINT); else ps.setLong(6, m.getFechoMensal().getId());
            ps.setBigDecimal(7, m.getValor());
            ps.setDate(8, Date.valueOf(m.getDataDocumento()));
            ps.setTimestamp(9, Timestamp.valueOf(m.getDataRegisto()));
            ps.setString(10, m.getDescricao());
            if (m.getNomeComercial() == null) ps.setNull(11, Types.VARCHAR); else ps.setString(11, m.getNomeComercial());
            ps.setBoolean(12, m.getNecessario());
            ps.setBoolean(13, m.getVisivel());
            ps.setBoolean(14, m.getAtivo());

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do movimento.");
                }
                m.setId(rs.getLong(1));
            }
            return m;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Movimento", e);
        }
    }

    @Override
    public boolean atualizar(Movimento m) {
        String sql = "UPDATE movimento SET rubrica_id = ?, fornecedor_id = ?, despesa_recorrente_id = ?, fecho_mensal_id = ?, " +
                     "valor = ?, data_documento = ?, descricao = ?, nome_comercial = ?, necessario = ?, visivel = ?, ativo = ? " +
                     "WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, m.getRubrica().getId());
            if (m.getFornecedor() == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, m.getFornecedor().getId());
            if (m.getDespesaRecorrente() == null) ps.setNull(3, Types.BIGINT); else ps.setLong(3, m.getDespesaRecorrente().getId());
            if (m.getFechoMensal() == null) ps.setNull(4, Types.BIGINT); else ps.setLong(4, m.getFechoMensal().getId());
            ps.setBigDecimal(5, m.getValor());
            ps.setDate(6, Date.valueOf(m.getDataDocumento()));
            ps.setString(7, m.getDescricao());
            if (m.getNomeComercial() == null) ps.setNull(8, Types.VARCHAR); else ps.setString(8, m.getNomeComercial());
            ps.setBoolean(9, m.getNecessario());
            ps.setBoolean(10, m.getVisivel());
            ps.setBoolean(11, m.getAtivo());
            ps.setLong(12, m.getId());
            return ps.executeUpdate() > 0;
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Movimento por ID", e);
        }
    }

    @Override
    public List<Movimento> listarPorAgregado(Long agregadoId) {
        String sql = "SELECT * FROM movimento WHERE agregado_id = ? AND ativo = TRUE ORDER BY data_documento DESC, id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, agregadoId);
            try (ResultSet rs = ps.executeQuery()) {
                return lerLista(rs);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por agregado", e);
        }
    }

    @Override
    public List<Movimento> listarPorAgregadoEPeriodo(Long agregadoId, LocalDate inicio, LocalDate fim) {
        String sql = "SELECT * FROM movimento WHERE agregado_id = ? AND ativo = TRUE AND data_documento BETWEEN ? AND ? ORDER BY data_documento DESC, id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, agregadoId);
            ps.setDate(2, Date.valueOf(inicio));
            ps.setDate(3, Date.valueOf(fim));
            try (ResultSet rs = ps.executeQuery()) {
                return lerLista(rs);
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int indice = 1;
            ps.setLong(indice++, agregadoId);
            if (inicio != null) ps.setDate(indice++, Date.valueOf(inicio));
            if (fim != null) ps.setDate(indice++, Date.valueOf(fim));
            if (rubricaId != null) ps.setLong(indice++, rubricaId);
            if (fornecedorId != null) ps.setLong(indice++, fornecedorId);
            if (autorId != null) ps.setLong(indice++, autorId);
            if (necessario != null) ps.setBoolean(indice, necessario);
            try (ResultSet rs = ps.executeQuery()) {
                return lerLista(rs);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar o histórico de movimentos.", e);
        }
    }

    public List<Movimento> listarRecorrentesOcultosAte(Long agregadoId, LocalDate fim) {
        String sql = "SELECT * FROM movimento WHERE agregado_id = ? AND ativo = TRUE AND visivel = FALSE "
                + "AND despesa_recorrente_id IS NOT NULL AND data_documento <= ? ORDER BY data_documento, id";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, agregadoId);
            ps.setDate(2, Date.valueOf(fim));
            try (ResultSet rs = ps.executeQuery()) {
                return lerLista(rs);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar ocorrências recorrentes ocultas.", e);
        }
    }

    @Override
    public List<Movimento> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT * FROM movimento WHERE utilizador_id = ? AND ativo = TRUE ORDER BY data_documento DESC, id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            try (ResultSet rs = ps.executeQuery()) {
                return lerLista(rs);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por utilizador", e);
        }
    }

    @Override
    public List<Movimento> listarPorRubrica(Long rubricaId) {
        String sql = "SELECT * FROM movimento WHERE rubrica_id = ? AND ativo = TRUE ORDER BY data_documento DESC, id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, rubricaId);
            try (ResultSet rs = ps.executeQuery()) {
                return lerLista(rs);
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Movimentos por rubrica", e);
        }
    }

    @Override
    public List<Movimento> listarTodos() {
        String sql = "SELECT * FROM movimento ORDER BY data_documento DESC, id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return lerLista(rs);
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todos os Movimentos", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // Eliminação lógica (RN-12)
        String sql = "UPDATE movimento SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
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

    private List<Movimento> lerLista(ResultSet rs) throws SQLException {
        var referencias = new Referencias();
        List<Movimento> lista = new ArrayList<>();
        while (rs.next()) {
            // O catálogo inclui rubricas desativadas que ainda fazem parte do histórico.
            if (lista.isEmpty()) {
                for (var rubrica : rubricaDao.listarTodos()) referencias.rubricas.put(rubrica.getId(), rubrica);
            }
            // Dez anos de histórico podem ter 120 fechos. Lê o conjunto uma vez por agregado.
            long fechoId = rs.getLong("fecho_mensal_id");
            if (!rs.wasNull() && !referencias.fechos.containsKey(fechoId)) {
                for (var fecho : fechoMensalDao.listarPorAgregado(rs.getLong("agregado_id"))) {
                    referencias.fechos.put(fecho.getId(), fecho);
                }
            }
            lista.add(mapear(rs, referencias));
        }
        return lista;
    }

    private Movimento mapear(ResultSet rs, Referencias refs) throws SQLException {
        Utilizador utilizador = refs.utilizadores.computeIfAbsent(rs.getLong("utilizador_id"), id ->
                utilizadorDao.procurarPorId(id).orElseThrow(() -> new DaoException("Utilizador não encontrado")));
        Agregado agregado = refs.agregados.computeIfAbsent(rs.getLong("agregado_id"), id ->
                agregadoDao.procurarPorId(id).orElseThrow(() -> new DaoException("Agregado não encontrado")));
        Rubrica rubrica = refs.rubricas.computeIfAbsent(rs.getLong("rubrica_id"), id ->
                rubricaDao.procurarPorId(id).orElseThrow(() -> new DaoException("Rubrica não encontrada")));

        long fId = rs.getLong("fornecedor_id");
        Fornecedor fornecedor = rs.wasNull() ? null : refs.fornecedores.computeIfAbsent(fId, id ->
                fornecedorDao.procurarPorId(id).orElseThrow(() -> new DaoException("Fornecedor inexistente.")));

        long drId = rs.getLong("despesa_recorrente_id");
        DespesaRecorrente recorrente = rs.wasNull() ? null : refs.series.computeIfAbsent(drId, id ->
                recorrenteDao.procurarPorId(id).orElseThrow(() -> new DaoException("Série recorrente inexistente.")));

        long fmId = rs.getLong("fecho_mensal_id");
        FechoMensal fecho = rs.wasNull() ? null : refs.fechos.computeIfAbsent(fmId, id ->
                fechoMensalDao.procurarPorId(id).orElseThrow(() -> new DaoException("Fecho mensal inexistente.")));

        return new Movimento(
                rs.getLong("id"),
                utilizador,
                agregado,
                rubrica,
                fornecedor,
                recorrente,
                fecho,
                rs.getBigDecimal("valor"),
                rs.getDate("data_documento").toLocalDate(),
                rs.getTimestamp("data_registo").toLocalDateTime(),
                rs.getString("descricao"),
                rs.getString("nome_comercial"),
                rs.getBoolean("necessario"),
                rs.getBoolean("visivel"),
                rs.getBoolean("ativo")
        );
    }
}
