package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;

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
        try (var conn = DatabaseConnection.getConnection(); var ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < codigos.size(); i++) ps.setString(i + 1, codigos.get(i));
            var mapa = new HashMap<String, String>();
            try (var rs = ps.executeQuery()) {
                while (rs.next()) {
                    String categoria = rs.getString("categoria");
                    if (categoria != null && !categoria.isBlank()) mapa.put(rs.getString("cae"), categoria.strip());
                }
            }
            return mapa;
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar a categoria do CAE.", e);
        }
    }
}
