package com.gestaofinanceira.dao.ajudaesuporte;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda;
import com.gestaofinanceira.model.ajudaesuporte.PerguntaFrequente;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

public class PerguntaFrequenteDaoImpl implements PerguntaFrequenteDao {

    private final CategoriaAjudaDao categoriaDao = new CategoriaAjudaDaoImpl();

    @Override
    public PerguntaFrequente inserir(PerguntaFrequente perguntaFrequente) {
        String sql = "INSERT INTO pergunta_frequente (categoria_ajuda_id, pergunta, resposta, ativo) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, perguntaFrequente.getCategoria().getId());
            instrucao.setString(2, perguntaFrequente.getPergunta());
            instrucao.setString(3, perguntaFrequente.getResposta());
            instrucao.setBoolean(4, perguntaFrequente.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu a chave da nova pergunta frequente.");
                }
                perguntaFrequente.setId(resultado.getLong(1));
            }
            return perguntaFrequente;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir PerguntaFrequente", e);
        }
    }

    @Override
    public boolean atualizar(PerguntaFrequente perguntaFrequente) {
        String sql = "UPDATE pergunta_frequente SET categoria_ajuda_id = ?, pergunta = ?, resposta = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, perguntaFrequente.getCategoria().getId());
            instrucao.setString(2, perguntaFrequente.getPergunta());
            instrucao.setString(3, perguntaFrequente.getResposta());
            instrucao.setBoolean(4, perguntaFrequente.isAtivo());
            instrucao.setLong(5, perguntaFrequente.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar PerguntaFrequente", e);
        }
    }

    @Override
    public Optional<PerguntaFrequente> procurarPorId(Long id) {
        return procurarPorId(id, "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo "
                + "FROM pergunta_frequente WHERE id = ?");
    }

    /** Lê e bloqueia a FAQ durante a alteração. */
    public Optional<PerguntaFrequente> procurarParaAlterar(Long id) {
        return procurarPorId(id, "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo "
                + "FROM pergunta_frequente WHERE id = ? FOR UPDATE");
    }

    private Optional<PerguntaFrequente> procurarPorId(Long id, String sql) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar PerguntaFrequente por ID", e);
        }
    }

    @Override
    public List<PerguntaFrequente> listarPorCategoria(Long categoriaAjudaId) {
        String sql = "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo FROM pergunta_frequente WHERE categoria_ajuda_id = ? AND ativo = TRUE";
        List<PerguntaFrequente> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, categoriaAjudaId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar PerguntaFrequente por categoria", e);
        }
    }

    @Override
    public List<PerguntaFrequente> pesquisarPorTexto(String termo) {
        String sql = "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo FROM pergunta_frequente " +
                     "WHERE ativo = TRUE AND (pergunta LIKE ? OR resposta LIKE ?)";
        List<PerguntaFrequente> lista = new ArrayList<>();
        String padrao = "%" + termo.trim() + "%";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, padrao);
            instrucao.setString(2, padrao);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao pesquisar PerguntaFrequente por texto", e);
        }
    }

    @Override
    public List<PerguntaFrequente> listarTodos() {
        return listarComCategorias(categoriaDao.listarTodos());
    }

    /** Reutiliza o catálogo da própria consulta em vez de procurar a categoria de cada pergunta. */
    public List<PerguntaFrequente> listarComCategorias(List<CategoriaAjuda> categorias) {
        HashMap<Long, CategoriaAjuda> porId = new HashMap<Long, CategoriaAjuda>();
        for (CategoriaAjuda categoria : categorias) porId.put(categoria.getId(), categoria);
        String sql = "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo FROM pergunta_frequente ORDER BY id";
        List<PerguntaFrequente> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) {
                CategoriaAjuda categoria = porId.get(resultado.getLong("categoria_ajuda_id"));
                if (categoria == null) throw new DaoException("CategoriaAjuda não encontrada");
                lista.add(mapear(resultado, categoria));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar PerguntaFrequente", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE pergunta_frequente SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar PerguntaFrequente", e);
        }
    }

    private PerguntaFrequente mapear(ResultSet resultado) throws SQLException {
        CategoriaAjuda categoria = categoriaDao.procurarPorId(resultado.getLong("categoria_ajuda_id"))
                .orElseThrow(() -> new DaoException("CategoriaAjuda não encontrada"));
        return mapear(resultado, categoria);
    }

    private PerguntaFrequente mapear(ResultSet resultado, CategoriaAjuda categoria) throws SQLException {
        return new PerguntaFrequente(
                resultado.getLong("id"),
                categoria,
                resultado.getString("pergunta"),
                resultado.getString("resposta"),
                resultado.getBoolean("ativo")
        );
    }
}
