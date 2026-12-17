package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.DaoException;
import java.sql.SQLException;

public final class NotaMovimentoDao {
    public String ler(long movimento) {
        try (var c = DatabaseConnection.getConnection();
             var ps = c.prepareStatement("SELECT COALESCE(nota, '') FROM movimento WHERE id = ?")) {
            ps.setLong(1, movimento);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "";
            }
        } catch (SQLException e) {
            if ("42S22".equals(e.getSQLState())) return "";
            throw new DaoException("Erro ao consultar a nota.", e);
        }
    }

    // A alteração do movimento e da nota partilham a transação.
    public void guardar(long movimento, String texto) throws SQLException {
        String sql = "UPDATE movimento SET nota = ? WHERE id = ?";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setString(1, texto.isBlank() ? null : texto.strip());
            ps.setLong(2, movimento);
            ps.executeUpdate();
        } catch (SQLException e) {
            if ("42S22".equals(e.getSQLState())) throw new IllegalStateException("Falta instalar PDA_D08_D10.sql para guardar notas.");
            throw e;
        }
    }
}
