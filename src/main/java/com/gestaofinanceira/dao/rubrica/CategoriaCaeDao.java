package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CategoriaCaeDao {
    public Map<String, String> procurar(List<String> codigos) {
        if (codigos.isEmpty()) return Map.of();
        String parametros = String.join(",", Collections.nCopies(codigos.size(), "?"));
        String sql = "SELECT cae, categoria FROM cae_categoria WHERE cae IN (" + parametros + ")";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            for (int i = 0; i < codigos.size(); i++) instrucao.setString(i + 1, codigos.get(i));
            HashMap<String, String> mapa = new HashMap<String, String>();
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) {
                    String categoria = resultado.getString("categoria");
                    if (categoria != null && !categoria.isBlank()) mapa.put(resultado.getString("cae"), categoria.strip());
                }
            }
            return mapa;
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar a categoria do CAE.", e);
        }
    }
}
