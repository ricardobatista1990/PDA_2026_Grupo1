package com.gestaofinanceira.dao.notificacao;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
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
    public TemplateNotificacao inserir(TemplateNotificacao templateNotificacao) {
        String sql = "INSERT INTO template_notificacao (tipo_notificacao_id, assunto, conteudo, ativo) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, templateNotificacao.getTipoNotificacao().getId());
            instrucao.setString(2, templateNotificacao.getAssunto());
            instrucao.setString(3, templateNotificacao.getConteudo());
            instrucao.setBoolean(4, templateNotificacao.isAtivo());
            instrucao.executeUpdate();
            templateNotificacao.setId(JdbcHelper.extrairIdGerado(instrucao));
            return templateNotificacao;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TemplateNotificacao", e);
        }
    }

    @Override
    public boolean atualizar(TemplateNotificacao templateNotificacao) {
        String sql = "UPDATE template_notificacao SET tipo_notificacao_id = ?, assunto = ?, conteudo = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, templateNotificacao.getTipoNotificacao().getId());
            instrucao.setString(2, templateNotificacao.getAssunto());
            instrucao.setString(3, templateNotificacao.getConteudo());
            instrucao.setBoolean(4, templateNotificacao.isAtivo());
            instrucao.setLong(5, templateNotificacao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TemplateNotificacao", e);
        }
    }

    @Override
    public Optional<TemplateNotificacao> procurarPorId(Long id) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE t.id = ?")) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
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
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     BASE_SELECT + "WHERE t.tipo_notificacao_id = ? AND t.ativo = TRUE")) {
            instrucao.setLong(1, tipoNotificacaoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TemplateNotificacao por tipo", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE template_notificacao SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar TemplateNotificacao", e);
        }
    }

    private List<TemplateNotificacao> executarLista(String sql) {
        List<TemplateNotificacao> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TemplateNotificacao", e);
        }
    }

    private TemplateNotificacao mapear(ResultSet resultado) throws SQLException {
        TipoNotificacao tipo = new TipoNotificacao(
                resultado.getLong("tn_id"),
                resultado.getString("tn_designacao"),
                resultado.getString("tn_descricao"),
                resultado.getBoolean("tn_ativo")
        );
        return new TemplateNotificacao(
                resultado.getLong("id"),
                tipo,
                resultado.getString("assunto"),
                resultado.getString("conteudo"),
                resultado.getBoolean("ativo")
        );
    }
}
