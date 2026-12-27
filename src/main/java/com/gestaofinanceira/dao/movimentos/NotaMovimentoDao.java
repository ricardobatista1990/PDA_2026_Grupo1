package com.gestaofinanceira.dao.movimentos;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class NotaMovimentoDao {
    public String ler(long movimento) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     "SELECT COALESCE(nota, '') FROM movimento WHERE id = ?")) {
            instrucao.setLong(1, movimento);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? resultado.getString(1) : "";
            }
        } catch (SQLException e) {
            if ("42S22".equals(e.getSQLState())) return "";
            throw new DaoException("Erro ao consultar a nota.", e);
        }
    }

    // A alteração do movimento e da nota partilham a transação.
    public void guardar(long movimento, String texto) throws SQLException {
        String sql = "UPDATE movimento SET nota = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, texto.isBlank() ? null : texto.strip());
            instrucao.setLong(2, movimento);
            instrucao.executeUpdate();
        } catch (SQLException e) {
            if ("42S22".equals(e.getSQLState())) throw new IllegalStateException("Falta instalar PDA_D08_D10.sql para guardar notas.");
            throw e;
        }
    }
}
