package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TipoRubricaDaoImpl implements TipoRubricaDao {

    @Override
    public TipoRubrica inserir(TipoRubrica tipoRubrica) {
        String sql = "INSERT INTO tipo_rubrica (designacao, descricao) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setString(1, designacaoParaSql(tipoRubrica.getDesignacao()));
            instrucao.setString(2, tipoRubrica.getDescricao());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (resultado.next()) tipoRubrica.setId(resultado.getLong(1));
            }
            return tipoRubrica;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir TipoRubrica", e);
        }
    }

    @Override
    public boolean atualizar(TipoRubrica tipoRubrica) {
        String sql = "UPDATE tipo_rubrica SET designacao = ?, descricao = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacaoParaSql(tipoRubrica.getDesignacao()));
            instrucao.setString(2, tipoRubrica.getDescricao());
            instrucao.setLong(3, tipoRubrica.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar TipoRubrica", e);
        }
    }

    @Override
    public Optional<TipoRubrica> procurarPorId(Long id) {
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoRubrica por ID", e);
        }
    }

    @Override
    public Optional<TipoRubrica> procurarPorDesignacao(String designacao) {
        // O SQL guarda 'Despesa' ou 'Rendimento', enquanto o modelo normaliza 'Despesa' -> 'Gasto'
        String termoSql = TipoRubrica.GASTO.equalsIgnoreCase(designacao) ? "Despesa" : designacao;
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica WHERE designacao = ? OR designacao = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, designacao);
            instrucao.setString(2, termoSql);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar TipoRubrica por designação", e);
        }
    }

    @Override
    public List<TipoRubrica> listarTodos() {
        String sql = "SELECT id, designacao, descricao FROM tipo_rubrica ORDER BY id";
        List<TipoRubrica> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar TipoRubrica", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM tipo_rubrica WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar TipoRubrica", e);
        }
    }

    /** Converte a designação canónica do modelo para a designação definida pelos INSERTs do SQL. */
    private static String designacaoParaSql(String designacao) {
        return TipoRubrica.GASTO.equalsIgnoreCase(designacao) ? "Despesa" : designacao;
    }

    private TipoRubrica mapear(ResultSet resultado) throws SQLException {
        return new TipoRubrica(
                resultado.getLong("id"),
                resultado.getString("designacao"),
                resultado.getString("descricao")
        );
    }
}
