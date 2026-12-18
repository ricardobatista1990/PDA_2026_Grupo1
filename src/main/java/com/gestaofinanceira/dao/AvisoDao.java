package com.gestaofinanceira.dao;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class AvisoDao {
    public record Aviso(long id, LocalDateTime data, String mensagem) {}

    public void guardar(long utilizador, String mensagem) {
        String sql = "INSERT INTO aviso_utilizador (utilizador_id, mensagem) VALUES (?, ?)";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setLong(1, utilizador);
            ps.setString(2, mensagem);
            ps.executeUpdate();
        } catch (SQLException e) {
            if ("42S02".equals(e.getSQLState())) throw new IllegalStateException("Instala PDA_D08_D10.sql antes de guardar avisos.");
            throw new DaoException("Não foi possível guardar o aviso.", e);
        }
    }

    public record Pagina(List<Aviso> avisos, boolean temMais) {}
    private static final int TAMANHO = 25;

    public Pagina listar(long utilizador, Long antesDe) {
        return consultar(utilizador, antesDe, TAMANHO, true);
    }

    public List<Aviso> recentes(long utilizador) {
        return consultar(utilizador, null, 3, false).avisos();
    }

    private Pagina consultar(long utilizador, Long antesDe, int limite, boolean paginar) {
        String sql = "SELECT id, criado_em, mensagem FROM aviso_utilizador WHERE utilizador_id = ?";
        if (antesDe != null) sql += " AND id < ?";
        // Um registo extra permite saber se ainda há outra página sem contar o histórico inteiro.
        sql += " ORDER BY id DESC LIMIT " + (paginar ? limite + 1 : limite);
        var avisos = new ArrayList<Aviso>();
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setLong(1, utilizador);
            if (antesDe != null) ps.setLong(2, antesDe);
            try (var rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (avisos.size() == limite) return new Pagina(avisos, true);
                    avisos.add(new Aviso(rs.getLong("id"), rs.getTimestamp("criado_em").toLocalDateTime(),
                            rs.getString("mensagem")));
                }
            }
            return new Pagina(avisos, false);
        } catch (SQLException e) {
            if ("42S02".equals(e.getSQLState())) throw new IllegalStateException("Falta instalar PDA_D08_D10.sql para consultar o histórico.");
            throw new DaoException("Erro ao consultar os avisos.", e);
        }
    }
}
