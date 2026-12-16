package com.gestaofinanceira.dao.convite;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConviteDaoImpl implements ConviteDao {

    private static final String BASE_SELECT =
            "SELECT c.id, c.agregado_id, c.email, c.data_envio, c.data_resposta, " +
            "tu.id AS tu_id, tu.designacao AS tu_designacao, tu.descricao AS tu_descricao, tu.ativo AS tu_ativo, " +
            "ec.id AS ec_id, ec.designacao AS ec_designacao, ec.descricao AS ec_descricao, ec.ativo AS ec_ativo " +
            "FROM convite c " +
            "INNER JOIN tipo_utilizador tu ON c.tipo_utilizador_id = tu.id " +
            "INNER JOIN estado_convite ec ON c.estado_convite_id = ec.id ";

    @Override
    public Convite inserir(Convite c) {
        String sql = "INSERT INTO convite (agregado_id, tipo_utilizador_id, estado_convite_id, email, data_envio, data_resposta) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, c.getAgregadoId());
            ps.setLong(2, c.getTipoUtilizadorId());
            ps.setLong(3, c.getEstado().getId());
            ps.setString(4, c.getEmail());
            ps.setTimestamp(5, Timestamp.valueOf(c.getDataEnvio()));
            if (c.getDataResposta() == null) ps.setNull(6, Types.TIMESTAMP);
            else ps.setTimestamp(6, Timestamp.valueOf(c.getDataResposta()));

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) c.setId(rs.getLong(1));
            }
            return c;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Convite", e);
        }
    }

    @Override
    public boolean atualizar(Convite c) {
        return atualizarEstado(c, false);
    }

    /** Só aplica a transição se outro processo ainda não tiver encerrado o convite. */
    public boolean atualizarPendente(Convite c) {
        return atualizarEstado(c, true);
    }

    private boolean atualizarEstado(Convite c, boolean apenasPendente) {
        String sql = "UPDATE convite SET estado_convite_id = ?, data_resposta = ? WHERE id = ?";
        if (apenasPendente) {
            sql += " AND estado_convite_id = (SELECT id FROM estado_convite WHERE designacao = ?)";
        }
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, c.getEstado().getId());
            if (c.getDataResposta() == null) ps.setNull(2, Types.TIMESTAMP);
            else ps.setTimestamp(2, Timestamp.valueOf(c.getDataResposta()));
            ps.setLong(3, c.getId());
            if (apenasPendente) {
                ps.setString(4, EstadoConvite.PENDENTE);
            }
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Convite", e);
        }
    }

    @Override
    public Optional<Convite> procurarPorId(Long id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE c.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Convite por ID", e);
        }
    }

    @Override
    public List<Convite> listarPorAgregado(Long agregadoId) {
        List<Convite> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE c.agregado_id = ? ORDER BY c.data_envio DESC")) {
            ps.setLong(1, agregadoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.trim().toLowerCase());
            ps.setString(2, EstadoConvite.PENDENTE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Convites pendentes por email", e);
        }
    }

    @Override
    public List<Convite> listarTodos() {
        List<Convite> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "ORDER BY c.data_envio DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, EstadoConvite.CANCELADO);
            ps.setLong(2, id);
            ps.setString(3, EstadoConvite.PENDENTE);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao cancelar Convite pendente", e);
        }
    }

    private Convite mapear(ResultSet rs) throws SQLException {
        TipoUtilizador tipo = new TipoUtilizador(
                rs.getLong("tu_id"),
                rs.getString("tu_designacao"),
                rs.getString("tu_descricao"),
                rs.getBoolean("tu_ativo")
        );
        EstadoConvite estado = new EstadoConvite(
                rs.getLong("ec_id"),
                rs.getString("ec_designacao"),
                rs.getString("ec_descricao"),
                rs.getBoolean("ec_ativo")
        );
        Timestamp dtResp = rs.getTimestamp("data_resposta");
        return new Convite(
                rs.getLong("id"),
                rs.getLong("agregado_id"),
                tipo,
                estado,
                rs.getString("email"),
                rs.getTimestamp("data_envio").toLocalDateTime(),
                dtResp != null ? dtResp.toLocalDateTime() : null
        );
    }
}
