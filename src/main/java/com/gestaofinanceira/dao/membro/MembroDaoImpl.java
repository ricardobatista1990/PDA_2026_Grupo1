package com.gestaofinanceira.dao.membro;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MembroDaoImpl implements MembroDao {

    private static final String PARTICIPACAO_ABERTA = " AND data_saida IS NULL "
            + "AND estado_participacao_id IN (SELECT id FROM estado_participacao WHERE designacao IN (?, ?))";

    private final UtilizadorDao utilizadorDao = new UtilizadorDaoImpl();
    private final AgregadoDao agregadoDao = new AgregadoDaoImpl();
    private final PapelAgregadoDao papelDao = new PapelAgregadoDaoImpl();
    private final EstadoParticipacaoDao estadoDao = new EstadoParticipacaoDaoImpl();
    private final ConviteDao conviteDao = new ConviteDaoImpl();
    private final TipoTrabalhadorDao tipoTrabalhadorDao = new TipoTrabalhadorDaoImpl();

    @Override
    public Membro inserir(Membro membro) {
        String sql = "INSERT INTO membro (utilizador_id, agregado_id, papel_agregado_id, estado_participacao_id, " +
                     "convite_id, tipo_trabalhador_id, rendimento_mensal, data_entrada, data_saida) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, membro.getUtilizador().getId());
            instrucao.setLong(2, membro.getAgregado().getId());
            instrucao.setLong(3, membro.getPapelAgregado().getId());
            instrucao.setLong(4, membro.getEstadoParticipacao().getId());
            if (membro.getConvite() == null) {
                instrucao.setNull(5, Types.BIGINT);
            } else {
                instrucao.setLong(5, membro.getConvite().getId());
            }
            if (membro.getTipoTrabalhador() == null) {
                instrucao.setNull(6, Types.BIGINT);
            } else {
                instrucao.setLong(6, membro.getTipoTrabalhador().getId());
            }
            if (membro.getRendimentoMensal() == null) {
                instrucao.setNull(7, Types.DECIMAL);
            } else {
                instrucao.setBigDecimal(7, membro.getRendimentoMensal());
            }
            // O DATETIME do MySQL arredondaria uma entrada recente para o segundo seguinte.
            instrucao.setTimestamp(8, Timestamp.valueOf(membro.getDataEntrada().withNano(0)));
            if (membro.getDataSaida() == null) {
                instrucao.setNull(9, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(9, Timestamp.valueOf(membro.getDataSaida()));
            }

            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da participação.");
                }
                membro.setId(resultado.getLong(1));
            }
            return membro;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Membro", e);
        }
    }

    @Override
    public boolean atualizar(Membro membro) {
        String sql = "UPDATE membro SET papel_agregado_id = ?, estado_participacao_id = ?, tipo_trabalhador_id = ?, " +
                     "rendimento_mensal = ?, data_saida = ? WHERE id = ?" + PARTICIPACAO_ABERTA;
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, membro.getPapelAgregado().getId());
            instrucao.setLong(2, membro.getEstadoParticipacao().getId());
            if (membro.getTipoTrabalhador() == null) {
                instrucao.setNull(3, Types.BIGINT);
            } else {
                instrucao.setLong(3, membro.getTipoTrabalhador().getId());
            }
            if (membro.getRendimentoMensal() == null) {
                instrucao.setNull(4, Types.DECIMAL);
            } else {
                instrucao.setBigDecimal(4, membro.getRendimentoMensal());
            }
            if (membro.getDataSaida() == null) {
                instrucao.setNull(5, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(5, Timestamp.valueOf(membro.getDataSaida()));
            }
            instrucao.setLong(6, membro.getId());
            definirEstadosAbertos(instrucao, 7);
            return instrucao.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Membro", e);
        }
    }

    /** Grava uma transição sem substituir as preferências da participação. */
    public boolean guardarEstadoParticipacao(Membro membro) {
        String sql = "UPDATE membro SET estado_participacao_id = ?, data_saida = ? WHERE id = ?"
                + PARTICIPACAO_ABERTA;
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, membro.getEstadoParticipacao().getId());
            if (membro.getDataSaida() == null) {
                instrucao.setNull(2, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(2, Timestamp.valueOf(membro.getDataSaida()));
            }
            instrucao.setLong(3, membro.getId());
            definirEstadosAbertos(instrucao, 4);
            return instrucao.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao gravar o estado da participação.", e);
        }
    }

    private static void definirEstadosAbertos(PreparedStatement instrucao, int indice) throws SQLException {
        instrucao.setString(indice, EstadoParticipacao.DESIGNACAO_ATIVA);
        instrucao.setString(indice + 1, EstadoParticipacao.DESIGNACAO_PENDENTE);
    }

    @Override
    public Optional<Membro> procurarPorId(Long id) {
        String sql = "SELECT * FROM membro WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Membro por ID", e);
        }
    }

    @Override
    public List<Membro> listarPorAgregado(Long agregadoId) {
        String sql = "SELECT * FROM membro WHERE agregado_id = ? ORDER BY data_entrada";
        List<Membro> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, agregadoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                Referencias referencias = new Referencias();
                while (resultado.next()) lista.add(mapear(resultado, referencias));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Membros por Agregado", e);
        }
    }

    @Override
    public Map<Long, List<Membro>> listarPorAgregados(List<Agregado> agregados) {
        if (agregados.isEmpty()) return Map.of();
        // As referências só são partilhadas dentro desta leitura, incluindo a conta presente em vários grupos.
        Referencias referencias = new Referencias();
        Map<Long, List<Membro>> membros = new HashMap<>();
        String parametros = String.join(", ", Collections.nCopies(agregados.size(), "?"));
        String sql = "SELECT * FROM membro WHERE agregado_id IN (" + parametros + ") ORDER BY agregado_id, data_entrada";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            int indice = 1;
            for (Agregado agregado : agregados) {
                instrucao.setLong(indice++, agregado.getId());
                referencias.agregadoPorId.put(agregado.getId(), agregado);
                membros.put(agregado.getId(), new ArrayList<>());
            }
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    Membro membro = mapear(resultado, referencias);
                    membros.get(membro.getAgregado().getId()).add(membro);
                }
            }
            return membros;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar os membros dos agregados da conta", e);
        }
    }

    @Override
    public List<Membro> listarPorUtilizador(Long utilizadorId) {
        String sql = "SELECT * FROM membro WHERE utilizador_id = ? ORDER BY data_entrada DESC";
        List<Membro> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                Referencias referencias = new Referencias();
                while (resultado.next()) lista.add(mapear(resultado, referencias));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizadorId);
            instrucao.setLong(2, agregadoId);
            instrucao.setString(3, EstadoParticipacao.DESIGNACAO_ATIVA);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado, new Referencias())) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Membro ativo", e);
        }
    }

    @Override
    public List<Membro> listarTodos() {
        String sql = "SELECT * FROM membro ORDER BY id";
        List<Membro> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            Referencias referencias = new Referencias();
            while (resultado.next()) lista.add(mapear(resultado, referencias));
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, EstadoParticipacao.DESIGNACAO_REMOVIDO);
            instrucao.setLong(2, id);
            definirEstadosAbertos(instrucao, 3);
            instrucao.setString(5, EstadoParticipacao.DESIGNACAO_REMOVIDO);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao marcar Membro como removido", e);
        }
    }

    @Override
    public boolean responderProposta(Long membroId, Long novoEstadoId) {
        String sql = "UPDATE membro SET estado_participacao_id = ? WHERE id = ? AND data_saida IS NULL " +
                "AND estado_participacao_id = (SELECT id FROM estado_participacao WHERE designacao = ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, novoEstadoId);
            instrucao.setLong(2, membroId);
            instrucao.setString(3, EstadoParticipacao.DESIGNACAO_PENDENTE);
            return instrucao.executeUpdate() == 1;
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

    private Membro mapear(ResultSet resultado, Referencias referencias) throws SQLException {
        Utilizador utilizador = JdbcHelper.obterReferencia(
                resultado.getLong("utilizador_id"), referencias.utilizadorPorId, utilizadorDao, "Utilizador não encontrado");
        Agregado agregado = JdbcHelper.obterReferencia(
                resultado.getLong("agregado_id"), referencias.agregadoPorId, agregadoDao, "Agregado não encontrado");
        PapelAgregado papel = JdbcHelper.obterReferencia(
                resultado.getLong("papel_agregado_id"), referencias.papelPorId, papelDao, "PapelAgregado não encontrado");
        EstadoParticipacao estado = JdbcHelper.obterReferencia(
                resultado.getLong("estado_participacao_id"), referencias.estadoPorId, estadoDao, "EstadoParticipacao não encontrado");

        long conviteId = resultado.getLong("convite_id");
        Convite convite = null;
        if (!resultado.wasNull()) {
            convite = conviteDao.procurarPorId(conviteId).orElse(null);
        }

        long tipoTrabalhadorId = resultado.getLong("tipo_trabalhador_id");
        TipoTrabalhador tipoTrabalhador = null;
        if (!resultado.wasNull()) {
            tipoTrabalhador = referencias.tipos.get(tipoTrabalhadorId);
            if (tipoTrabalhador == null) {
                tipoTrabalhador = tipoTrabalhadorDao.procurarPorId(tipoTrabalhadorId).orElse(null);
                if (tipoTrabalhador != null) {
                    referencias.tipos.put(tipoTrabalhadorId, tipoTrabalhador);
                }
            }
        }

        Timestamp dataSaida = resultado.getTimestamp("data_saida");

        return new Membro(
                resultado.getLong("id"),
                utilizador,
                agregado,
                papel,
                estado,
                convite,
                tipoTrabalhador,
                resultado.getBigDecimal("rendimento_mensal"),
                resultado.getTimestamp("data_entrada").toLocalDateTime(),
                dataSaida != null ? dataSaida.toLocalDateTime() : null
        );
    }
}
