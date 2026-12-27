package com.gestaofinanceira.dao.convite;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConviteDaoImpl implements ConviteDao {

    private static final String CAMPOS =
            "SELECT c.id, c.agregado_id, c.email, c.data_envio, c.data_resposta, " +
            "tu.id AS tu_id, tu.designacao AS tu_designacao, tu.descricao AS tu_descricao, tu.ativo AS tu_ativo, " +
            "ec.id AS ec_id, ec.designacao AS ec_designacao, ec.descricao AS ec_descricao, ec.ativo AS ec_ativo ";
    private static final String TABELAS =
            "FROM convite c " +
            "INNER JOIN tipo_utilizador tu ON c.tipo_utilizador_id = tu.id " +
            "INNER JOIN estado_convite ec ON c.estado_convite_id = ec.id ";
    private static final String BASE_SELECT = CAMPOS + TABELAS;

    @Override
    public Convite inserir(Convite convite) {
        String sql = "INSERT INTO convite (agregado_id, tipo_utilizador_id, estado_convite_id, email, data_envio, data_resposta) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, convite.getAgregadoId());
            instrucao.setLong(2, convite.getTipoUtilizadorId());
            instrucao.setLong(3, convite.getEstado().getId());
            instrucao.setString(4, convite.getEmail());
            instrucao.setTimestamp(5, Timestamp.valueOf(convite.getDataEnvio()));
            if (convite.getDataResposta() == null) instrucao.setNull(6, Types.TIMESTAMP);
            else instrucao.setTimestamp(6, Timestamp.valueOf(convite.getDataResposta()));

            instrucao.executeUpdate();
            convite.setId(JdbcHelper.extrairIdGerado(instrucao));
            return convite;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Convite", e);
        }
    }

    @Override
    public boolean atualizar(Convite convite) {
        return atualizarEstado(convite, false);
    }

    /** Só aplica a transição se outro processo ainda não tiver encerrado o convite. */
    public boolean atualizarPendente(Convite convite) {
        return atualizarEstado(convite, true);
    }

    private boolean atualizarEstado(Convite convite, boolean apenasPendente) {
        String sql = "UPDATE convite SET estado_convite_id = ?, data_resposta = ? WHERE id = ?";
        if (apenasPendente) {
            sql += " AND estado_convite_id = (SELECT id FROM estado_convite WHERE designacao = ?)";
        }
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, convite.getEstado().getId());
            if (convite.getDataResposta() == null) instrucao.setNull(2, Types.TIMESTAMP);
            else instrucao.setTimestamp(2, Timestamp.valueOf(convite.getDataResposta()));
            instrucao.setLong(3, convite.getId());
            if (apenasPendente) {
                instrucao.setString(4, EstadoConvite.PENDENTE);
            }
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Convite", e);
        }
    }

    @Override
    public Optional<Convite> procurarPorId(Long id) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE c.id = ?")) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Convite por ID", e);
        }
    }

    @Override
    public List<Convite> listarPorAgregado(Long agregadoId) {
        List<Convite> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     BASE_SELECT + "WHERE c.agregado_id = ? ORDER BY c.data_envio DESC")) {
            instrucao.setLong(1, agregadoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Convites por Agregado", e);
        }
    }

    @Override
    public List<Convite> listarPendentesPorEmail(String email) {
        List<Convite> lista = new ArrayList<>();
        String sql = BASE_SELECT + "WHERE c.email = ? AND ec.designacao = ? ORDER BY c.data_envio DESC";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, email.trim().toLowerCase());
            instrucao.setString(2, EstadoConvite.PENDENTE);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Convites pendentes por email", e);
        }
    }

    public record Entrada(Convite convite, String agregado, String nome, Long utilizadorId, boolean temProposta) {}

    /**
     * Uma linha por convite, mesmo com vários anos de orçamento. O serviço valida o gestor
     * antes de pedir dados de um agregado. Sem agregado, apenas a própria conta é visível.
     * Os aceites seguem Membro.aguardaPropostaOrcamento e a disponibilidade das propostas.
     */
    public List<Entrada> listarEntradas(Utilizador conta, Long agregadoGerido) {
        String sql = CAMPOS + """
                , a.nome AS grupo, u.nome AS pessoa, m.utilizador_id,
                  EXISTS (SELECT 1 FROM orcamento_anual o WHERE o.agregado_id = c.agregado_id
                          AND o.ativo = TRUE AND o.data_confirmacao IS NOT NULL AND o.data_fecho IS NULL) AS disponivel
                """ + TABELAS + """
                JOIN agregado a ON a.id = c.agregado_id
                LEFT JOIN membro m ON m.convite_id = c.id AND m.agregado_id = c.agregado_id
                LEFT JOIN utilizador u ON u.id = m.utilizador_id AND u.tipo_utilizador_id = c.tipo_utilizador_id
                LEFT JOIN papel_agregado p ON p.id = m.papel_agregado_id
                LEFT JOIN estado_participacao ep ON ep.id = m.estado_participacao_id
                WHERE a.ativo = TRUE AND (
                    (ec.designacao = ? AND ((c.email = ? AND c.tipo_utilizador_id = ?) OR c.agregado_id = ?))
                    OR (ec.designacao = ? AND tu.designacao = ? AND p.designacao = ? AND ep.designacao = ?
                        AND m.data_saida IS NULL AND u.ativo = TRUE AND u.bloqueado = FALSE AND tu.ativo = TRUE
                        AND (m.utilizador_id = ? OR c.agregado_id = ?))
                ) ORDER BY c.data_envio DESC, c.id DESC
                """;
        List<Entrada> entradas = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, EstadoConvite.PENDENTE);
            instrucao.setString(2, conta.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
            instrucao.setLong(3, conta.getTipoUtilizadorId());
            instrucao.setObject(4, agregadoGerido, Types.BIGINT);
            instrucao.setString(5, EstadoConvite.ACEITE);
            instrucao.setString(6, TipoUtilizador.DESIGNACAO_ADULTO);
            instrucao.setString(7, PapelAgregado.MEMBRO);
            instrucao.setString(8, EstadoParticipacao.DESIGNACAO_PENDENTE);
            instrucao.setLong(9, conta.getId());
            instrucao.setObject(10, agregadoGerido, Types.BIGINT);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    entradas.add(new Entrada(mapear(resultado), resultado.getString("grupo"),
                            resultado.getString("pessoa"), resultado.getObject("utilizador_id", Long.class),
                            resultado.getBoolean("disponivel")));
                }
            }
            return entradas;
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar convites e entradas pendentes", e);
        }
    }

    @Override
    public List<Convite> listarTodos() {
        List<Convite> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "ORDER BY c.data_envio DESC");
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Convites", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        // O SQL não possui convite.ativo; cancelar preserva o histórico e respeita os estados do domínio.
        String sql = "UPDATE convite SET estado_convite_id = " +
                "(SELECT id FROM estado_convite WHERE designacao = ?), " +
                "data_resposta = COALESCE(data_resposta, CURRENT_TIMESTAMP) " +
                "WHERE id = ? AND estado_convite_id = " +
                "(SELECT id FROM estado_convite WHERE designacao = ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, EstadoConvite.CANCELADO);
            instrucao.setLong(2, id);
            instrucao.setString(3, EstadoConvite.PENDENTE);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao cancelar Convite pendente", e);
        }
    }

    private Convite mapear(ResultSet resultado) throws SQLException {
        TipoUtilizador tipo = new TipoUtilizador(
                resultado.getLong("tu_id"),
                resultado.getString("tu_designacao"),
                resultado.getString("tu_descricao"),
                resultado.getBoolean("tu_ativo")
        );
        EstadoConvite estado = new EstadoConvite(
                resultado.getLong("ec_id"),
                resultado.getString("ec_designacao"),
                resultado.getString("ec_descricao"),
                resultado.getBoolean("ec_ativo")
        );
        Timestamp dataResposta = resultado.getTimestamp("data_resposta");
        return new Convite(
                resultado.getLong("id"),
                resultado.getLong("agregado_id"),
                tipo,
                estado,
                resultado.getString("email"),
                resultado.getTimestamp("data_envio").toLocalDateTime(),
                dataResposta != null ? dataResposta.toLocalDateTime() : null
        );
    }
}
