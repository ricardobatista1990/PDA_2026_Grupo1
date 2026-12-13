package com.gestaofinanceira.dao.notificacao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TemplateNotificacaoDaoImpl implements TemplateNotificacaoDao {

    private static final String BASE_SELECT =
            "SELECT t.id, t.assunto, t.conteudo, t.ativo, " +
            "tn.id AS tn_id, tn.designacao AS tn_designacao, tn.descricao AS tn_descricao, tn.ativo AS tn_ativo " +
            "FROM template_notificacao t " +
            "INNER JOIN tipo_notificacao tn ON t.tipo_notificacao_id = tn.id ";

    @Override
    public TemplateNotificacao inserir(TemplateNotificacao t) {
        String sql = "INSERT INTO template_notificacao (tipo_notificacao_id, assunto, conteudo, ativo) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, t.getTipoNotificacao().getId());
            ps.setString(2, t.getAssunto());
            ps.setString(3, t.getConteudo());
            ps.setBoolean(4, t.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) t.setId(rs.getLong(1));
            }
            return t;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TemplateNotificacao", e);
        }
    }

    @Override
    public boolean atualizar(TemplateNotificacao t) {
        String sql = "UPDATE template_notificacao SET tipo_notificacao_id = ?, assunto = ?, conteudo = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, t.getTipoNotificacao().getId());
            ps.setString(2, t.getAssunto());
            ps.setString(3, t.getConteudo());
            ps.setBoolean(4, t.isAtivo());
            ps.setLong(5, t.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TemplateNotificacao", e);
        }
    }

    @Override
    public Optional<TemplateNotificacao> procurarPorId(Long id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE t.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TemplateNotificacao por ID", e);
        }
    }

    @Override
    public List<TemplateNotificacao> listarTodos() {
        return executarLista(BASE_SELECT + "ORDER BY t.id");
    }

    @Override
    public List<TemplateNotificacao> listarAtivos() {
        return executarLista(BASE_SELECT + "WHERE t.ativo = TRUE ORDER BY t.id");
    }

    @Override
    public List<TemplateNotificacao> listarPorTipo(Long tipoNotificacaoId) {
        List<TemplateNotificacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE t.tipo_notificacao_id = ? AND t.ativo = TRUE")) {
            ps.setLong(1, tipoNotificacaoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TemplateNotificacao por tipo", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE template_notificacao SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar TemplateNotificacao", e);
        }
    }

    private List<TemplateNotificacao> executarLista(String sql) {
        List<TemplateNotificacao> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TemplateNotificacao", e);
        }
    }

    private TemplateNotificacao mapear(ResultSet rs) throws SQLException {
        TipoNotificacao tipo = new TipoNotificacao(
                rs.getLong("tn_id"),
                rs.getString("tn_designacao"),
                rs.getString("tn_descricao"),
                rs.getBoolean("tn_ativo")
        );
        return new TemplateNotificacao(
                rs.getLong("id"),
                tipo,
                rs.getString("assunto"),
                rs.getString("conteudo"),
                rs.getBoolean("ativo")
        );
    }
}
