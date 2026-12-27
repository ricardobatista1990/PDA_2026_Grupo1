package com.gestaofinanceira.dao.rubrica;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.JdbcHelper;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RubricaDaoImpl implements RubricaDao {

    private static final String BASE_SELECT =
            "SELECT r.id, r.nome, r.categoria, r.ativo, " +
            "tr.id AS tr_id, tr.designacao AS tr_designacao, tr.descricao AS tr_descricao " +
            "FROM rubrica r " +
            "INNER JOIN tipo_rubrica tr ON r.tipo_rubrica_id = tr.id ";

    @Override
    public Rubrica inserir(Rubrica rubrica) {
        // Nota: A tabela SQL tem coluna NOT NULL 'categoria'; preenche-se com r.getCategoria() derivado do TipoRubrica (regra M06)
        String sql = "INSERT INTO rubrica (tipo_rubrica_id, nome, categoria, ativo) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, rubrica.getTipoRubrica().getId());
            instrucao.setString(2, rubrica.getNome());
            instrucao.setString(3, rubrica.getCategoria());
            instrucao.setBoolean(4, rubrica.isAtivo());
            instrucao.executeUpdate();
            rubrica.setId(JdbcHelper.extrairIdGerado(instrucao));
            return rubrica;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir Rubrica", e);
        }
    }

    @Override
    public boolean atualizar(Rubrica rubrica) {
        String sql = "UPDATE rubrica SET tipo_rubrica_id = ?, nome = ?, categoria = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, rubrica.getTipoRubrica().getId());
            instrucao.setString(2, rubrica.getNome());
            instrucao.setString(3, rubrica.getCategoria());
            instrucao.setBoolean(4, rubrica.isAtivo());
            instrucao.setLong(5, rubrica.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar Rubrica", e);
        }
    }

    /** Preserva a categoria original da BD quando o tipo não muda. */
    public boolean atualizarNomeEEstado(Rubrica rubrica) {
        String sql = "UPDATE rubrica SET nome = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, rubrica.getNome());
            instrucao.setBoolean(2, rubrica.isAtivo());
            instrucao.setLong(3, rubrica.getId());
            return instrucao.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao guardar o nome e o estado da rubrica.", e);
        }
    }

    @Override
    public Optional<Rubrica> procurarPorId(Long id) {
        return procurarPorId(id, BASE_SELECT + "WHERE r.id = ?");
    }

    /** Lê e bloqueia a rubrica na transação do serviço. */
    public Optional<Rubrica> procurarPorIdParaAlterar(Long id) {
        return procurarPorId(id, BASE_SELECT + "WHERE r.id = ? FOR UPDATE");
    }

    private Optional<Rubrica> procurarPorId(Long id, String sql) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Rubrica por ID", e);
        }
    }

    @Override
    public Optional<Rubrica> procurarPorNome(String nome) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE r.nome = ?")) {
            instrucao.setString(1, nome.trim());
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Rubrica por nome", e);
        }
    }

    @Override
    public List<Rubrica> listarTodos() {
        return executarLista(BASE_SELECT + "ORDER BY r.nome");
    }

    @Override
    public List<Rubrica> listarAtivas() {
        return executarLista(BASE_SELECT + "WHERE r.ativo = TRUE ORDER BY r.nome");
    }

    @Override
    public List<Rubrica> listarPorTipo(Long tipoRubricaId) {
        List<Rubrica> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(
                     BASE_SELECT + "WHERE r.tipo_rubrica_id = ? AND r.ativo = TRUE ORDER BY r.nome")) {
            instrucao.setLong(1, tipoRubricaId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Rubricas por tipo", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE rubrica SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Rubrica", e);
        }
    }

    private List<Rubrica> executarLista(String sql) {
        List<Rubrica> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Rubricas", e);
        }
    }

    private Rubrica mapear(ResultSet resultado) throws SQLException {
        TipoRubrica tipo = new TipoRubrica(
                resultado.getLong("tr_id"),
                resultado.getString("tr_designacao"),
                resultado.getString("tr_descricao")
        );
        return new Rubrica(
                resultado.getLong("id"),
                resultado.getString("nome"),
                tipo,
                resultado.getBoolean("ativo"),
                resultado.getString("categoria")
        );
    }

    public Optional<Rubrica> procurarPorCae(String cae) {
        String sql = BASE_SELECT + "JOIN cae_rubrica m ON m.rubrica_id = r.id "
                + "WHERE m.cae = ? AND r.ativo = TRUE AND tr.designacao IN ('Gasto','Despesa')";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, cae);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            // Instalações anteriores à migração continuam a usar o histórico.
            if ("42S02".equals(e.getSQLState())) return Optional.empty();
            throw new DaoException("Erro ao consultar a atividade da empresa.", e);
        }
    }
}
