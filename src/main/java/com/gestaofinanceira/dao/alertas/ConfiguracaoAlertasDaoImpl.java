package com.gestaofinanceira.dao.alertas;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConfiguracaoAlertasDaoImpl implements ConfiguracaoAlertasDao {

    private final MembroDao membroDao = new MembroDaoImpl();

    @Override
    public ConfiguracaoAlertas inserir(ConfiguracaoAlertas c) {
        String sql = "INSERT INTO configuracao_alertas (membro_id, limiar_aviso, limiar_excesso, ativo) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, c.getMembro().getId());
            ps.setInt(2, c.getLimiarAviso());
            ps.setInt(3, c.getLimiarExcesso());
            ps.setBoolean(4, c.isAtivo());
            if (ps.executeUpdate() != 1) {
                throw new DaoException("Não foi possível inserir a configuração de alertas.");
            }
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da configuração de alertas.");
                }
                c.setId(rs.getLong(1));
            }
            return c;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ConfiguracaoAlertas", e);
        }
    }

    @Override
    public boolean atualizar(ConfiguracaoAlertas c) {
        String sql = "UPDATE configuracao_alertas SET limiar_aviso = ?, limiar_excesso = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.getLimiarAviso());
            ps.setInt(2, c.getLimiarExcesso());
            ps.setBoolean(3, c.isAtivo());
            ps.setLong(4, c.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ConfiguracaoAlertas", e);
        }
    }

    @Override
    public Optional<ConfiguracaoAlertas> procurarPorId(Long id) {
        String sql = "SELECT id, membro_id, limiar_aviso, limiar_excesso, ativo FROM configuracao_alertas WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoAlertas por ID", e);
        }
    }

    @Override
    public Optional<ConfiguracaoAlertas> procurarPorMembro(Long membroId) {
        String sql = "SELECT id, membro_id, limiar_aviso, limiar_excesso, ativo FROM configuracao_alertas WHERE membro_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, membroId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoAlertas por Membro", e);
        }
    }

    @Override
    public List<ConfiguracaoAlertas> listarTodos() {
        String sql = "SELECT id, membro_id, limiar_aviso, limiar_excesso, ativo FROM configuracao_alertas ORDER BY id";
        List<ConfiguracaoAlertas> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ConfiguracaoAlertas", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE configuracao_alertas SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ConfiguracaoAlertas", e);
        }
    }

    private ConfiguracaoAlertas mapear(ResultSet rs) throws SQLException {
        Membro membro = membroDao.procurarPorId(rs.getLong("membro_id"))
                .orElseThrow(() -> new DaoException("Membro não encontrado"));
        return new ConfiguracaoAlertas(
                rs.getLong("id"),
                membro,
                rs.getInt("limiar_aviso"),
                rs.getInt("limiar_excesso"),
                rs.getBoolean("ativo")
        );
    }
}
