package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDao;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDao;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.convite.ConviteDao;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDao;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;

public class MembroDaoImpl implements MembroDao {

    private static final String PARTICIPACAO_ABERTA = " AND data_saida IS NULL "
            + "AND estado_participacao_id IN (SELECT id FROM estado_participacao WHERE designacao IN (?, ?))";

    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();
    private final AgregadoDao agregadoDao = new AgregadoDaoImpl();
    private final PapelAgregadoDao papelDao = new PapelAgregadoDaoImpl();
    private final EstadoParticipacaoDao estadoDao = new EstadoParticipacaoDaoImpl();
    private final ConviteDao conviteDao = new ConviteDaoImpl();
    private final TipoTrabalhadorDao tipoTrabDao = new TipoTrabalhadorDaoImpl();

    @Override
    public Membro inserir(Membro m) {
        String sql = "INSERT INTO membro (utilizador_id, agregado_id, papel_agregado_id, estado_participacao_id, " +
                     "convite_id, tipo_trabalhador_id, rendimento_mensal, data_entrada, data_saida) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, m.getUtilizador().getId());
            ps.setLong(2, m.getAgregado().getId());
            ps.setLong(3, m.getPapelAgregado().getId());
            ps.setLong(4, m.getEstadoParticipacao().getId());
            if (m.getConvite() == null) ps.setNull(5, Types.BIGINT); else ps.setLong(5, m.getConvite().getId());
            if (m.getTipoTrabalhador() == null) ps.setNull(6, Types.BIGINT); else ps.setLong(6, m.getTipoTrabalhador().getId());
            if (m.getRendimentoMensal() == null) ps.setNull(7, Types.DECIMAL); else ps.setBigDecimal(7, m.getRendimentoMensal());
            // O DATETIME do MySQL arredondaria uma entrada recente para o segundo seguinte.
            ps.setTimestamp(8, Timestamp.valueOf(m.getDataEntrada().withNano(0)));
            if (m.getDataSaida() == null) ps.setNull(9, Types.TIMESTAMP); else ps.setTimestamp(9, Timestamp.valueOf(m.getDataSaida()));

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da participação.");
                }
                m.setId(rs.getLong(1));
            }
            return m;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Membro", e);
        }
    }

    @Override
    public boolean atualizar(Membro m) {
        String sql = "UPDATE membro SET papel_agregado_id = ?, estado_participacao_id = ?, tipo_trabalhador_id = ?, " +
                     "rendimento_mensal = ?, data_saida = ? WHERE id = ?" + PARTICIPACAO_ABERTA;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, m.getPapelAgregado().getId());
            ps.setLong(2, m.getEstadoParticipacao().getId());
            if (m.getTipoTrabalhador() == null) ps.setNull(3, Types.BIGINT); else ps.setLong(3, m.getTipoTrabalhador().getId());
            if (m.getRendimentoMensal() == null) ps.setNull(4, Types.DECIMAL); else ps.setBigDecimal(4, m.getRendimentoMensal());
            if (m.getDataSaida() == null) ps.setNull(5, Types.TIMESTAMP); else ps.setTimestamp(5, Timestamp.valueOf(m.getDataSaida()));
            ps.setLong(6, m.getId());
            definirEstadosAbertos(ps, 7);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Membro", e);
        }
    }

    /** Grava uma transição sem substituir as preferências da participação. */
    public boolean guardarEstadoParticipacao(Membro membro) {
        String sql = "UPDATE membro SET estado_participacao_id = ?, data_saida = ? WHERE id = ?"
                + PARTICIPACAO_ABERTA;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, membro.getEstadoParticipacao().getId());
            if (membro.getDataSaida() == null) {
                ps.setNull(2, Types.TIMESTAMP);
            } else {
                ps.setTimestamp(2, Timestamp.valueOf(membro.getDataSaida()));
            }
            ps.setLong(3, membro.getId());
            definirEstadosAbertos(ps, 4);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao gravar o estado da participação.", e);
        }
    }

    private static void definirEstadosAbertos(PreparedStatement ps, int indice) throws SQLException {
        ps.setString(indice, EstadoParticipacao.DESIGNACAO_ATIVA);
        ps.setString(indice + 1, EstadoParticipacao.DESIGNACAO_PENDENTE);
    }

    @Override
    public Optional<Membro> procurarPorId(Long id) {
        String sql = "SELECT * FROM membro WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Membro por ID", e);
        }
    }

    @Override
    public List<Membro> listarPorAgregado(Long agregadoId) {
        String sql = "SELECT * FROM membro WHERE agregado_id = ? ORDER BY data_entrada";
        List<Membro> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, agregadoId);
            try (ResultSet rs = ps.executeQuery()) {
                var referencias = new Referencias();
                while (rs.next()) lista.add(mapear(rs, referencias));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Membros por Agregado", e);
        }
    }

    @Override
    public List<Membro> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT * FROM membro WHERE utilizador_id = ? ORDER BY data_entrada DESC";
        List<Membro> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            try (ResultSet rs = ps.executeQuery()) {
                var referencias = new Referencias();
                while (rs.next()) lista.add(mapear(rs, referencias));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Membros por Utilizador", e);
        }
    }

    @Override
    public Optional<Membro> procurarAtivoPorUtilizadorEAgregado(Long utilizadorId, Long agregadoId) {
        String sql = "SELECT m.* FROM membro m " +
                "JOIN estado_participacao e ON e.id = m.estado_participacao_id " +
                "WHERE m.utilizador_id = ? AND m.agregado_id = ? AND m.data_saida IS NULL AND e.designacao = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilizadorId);
            ps.setLong(2, agregadoId);
            ps.setString(3, EstadoParticipacao.DESIGNACAO_ATIVA);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Membro ativo", e);
        }
    }

    @Override
    public List<Membro> listarTodos() {
        String sql = "SELECT * FROM membro ORDER BY id";
        List<Membro> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            var referencias = new Referencias();
            while (rs.next()) lista.add(mapear(rs, referencias));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar todos os Membros", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // A tabela membro não tem coluna ativo. Preserva-se o histórico através do estado Removido.
        String sql = "UPDATE membro SET estado_participacao_id = " +
                "(SELECT id FROM estado_participacao WHERE designacao = ?), " +
                "data_saida = CURRENT_TIMESTAMP " +
                "WHERE id = ?" + PARTICIPACAO_ABERTA + " "
                + "AND EXISTS (SELECT 1 FROM estado_participacao WHERE designacao = ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, EstadoParticipacao.DESIGNACAO_REMOVIDO);
            ps.setLong(2, id);
            definirEstadosAbertos(ps, 3);
            ps.setString(5, EstadoParticipacao.DESIGNACAO_REMOVIDO);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao marcar Membro como removido", e);
        }
    }

    @Override
    public boolean responderProposta(Long membroId, Long novoEstadoId) {
        String sql = "UPDATE membro SET estado_participacao_id = ? WHERE id = ? AND data_saida IS NULL " +
                "AND estado_participacao_id = (SELECT id FROM estado_participacao WHERE designacao = ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, novoEstadoId);
            ps.setLong(2, membroId);
            ps.setString(3, EstadoParticipacao.DESIGNACAO_PENDENTE);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao guardar a resposta à proposta", e);
        }
    }

    // Estas referências só existem durante a leitura deste resultado.
    private static final class Referencias {
        final Map<Long, Utilizador> utilizadorPorId = new HashMap<>();
        final Map<Long, Agregado> agregadoPorId = new HashMap<>();
        final Map<Long, PapelAgregado> papelPorId = new HashMap<>();
        final Map<Long, EstadoParticipacao> estadoPorId = new HashMap<>();
        final Map<Long, TipoTrabalhador> tipos = new HashMap<>();
    }

    private Membro mapear(ResultSet rs, Referencias referencias) throws SQLException {
        Utilizador utilizador = referencias.utilizadorPorId.computeIfAbsent(rs.getLong("utilizador_id"),
                id -> utilizadorDao.procurarPorId(id).orElseThrow(() -> new DaoException("Utilizador não encontrado")));
        Agregado agregado = referencias.agregadoPorId.computeIfAbsent(rs.getLong("agregado_id"),
                id -> agregadoDao.procurarPorId(id).orElseThrow(() -> new DaoException("Agregado não encontrado")));
        PapelAgregado papel = referencias.papelPorId.computeIfAbsent(rs.getLong("papel_agregado_id"),
                id -> papelDao.procurarPorId(id).orElseThrow(() -> new DaoException("PapelAgregado não encontrado")));
        EstadoParticipacao estado = referencias.estadoPorId.computeIfAbsent(rs.getLong("estado_participacao_id"),
                id -> estadoDao.procurarPorId(id).orElseThrow(() -> new DaoException("EstadoParticipacao não encontrado")));

        long convId = rs.getLong("convite_id");
        Convite convite = rs.wasNull() ? null : conviteDao.procurarPorId(convId).orElse(null);

        long ttId = rs.getLong("tipo_trabalhador_id");
        TipoTrabalhador tipoTrab = rs.wasNull() ? null : referencias.tipos.computeIfAbsent(ttId,
                id -> tipoTrabDao.procurarPorId(id).orElse(null));

        Timestamp dtSaida = rs.getTimestamp("data_saida");

        return new Membro(
                rs.getLong("id"),
                utilizador,
                agregado,
                papel,
                estado,
                convite,
                tipoTrab,
                rs.getBigDecimal("rendimento_mensal"),
                rs.getTimestamp("data_entrada").toLocalDateTime(),
                dtSaida != null ? dtSaida.toLocalDateTime() : null
        );
    }
}
