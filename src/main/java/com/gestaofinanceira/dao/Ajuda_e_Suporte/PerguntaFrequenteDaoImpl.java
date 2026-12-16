package com.gestaofinanceira.dao.Ajuda_e_Suporte;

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
    public PerguntaFrequente inserir(PerguntaFrequente p) {
        String sql = "INSERT INTO pergunta_frequente (categoria_ajuda_id, pergunta, resposta, ativo) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getCategoria().getId());
            ps.setString(2, p.getPergunta());
            ps.setString(3, p.getResposta());
            ps.setBoolean(4, p.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu a chave da nova pergunta frequente.");
                }
                p.setId(rs.getLong(1));
            }
            return p;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir PerguntaFrequente", e);
        }
    }

    @Override
    public boolean atualizar(PerguntaFrequente p) {
        String sql = "UPDATE pergunta_frequente SET categoria_ajuda_id = ?, pergunta = ?, resposta = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, p.getCategoria().getId());
            ps.setString(2, p.getPergunta());
            ps.setString(3, p.getResposta());
            ps.setBoolean(4, p.isAtivo());
            ps.setLong(5, p.getId());
            return ps.executeUpdate() > 0;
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar PerguntaFrequente por ID", e);
        }
    }

    @Override
    public List<PerguntaFrequente> listarPorCategoria(Long categoriaAjudaId) {
        String sql = "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo FROM pergunta_frequente WHERE categoria_ajuda_id = ? AND ativo = TRUE";
        List<PerguntaFrequente> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categoriaAjudaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, padrao);
            ps.setString(2, padrao);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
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
        var porId = new HashMap<Long, CategoriaAjuda>();
        for (CategoriaAjuda categoria : categorias) porId.put(categoria.getId(), categoria);
        String sql = "SELECT id, categoria_ajuda_id, pergunta, resposta, ativo FROM pergunta_frequente ORDER BY id";
        List<PerguntaFrequente> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                var categoria = porId.get(rs.getLong("categoria_ajuda_id"));
                if (categoria == null) throw new DaoException("CategoriaAjuda não encontrada");
                lista.add(mapear(rs, categoria));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar PerguntaFrequente", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE pergunta_frequente SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar PerguntaFrequente", e);
        }
    }

    private PerguntaFrequente mapear(ResultSet rs) throws SQLException {
        CategoriaAjuda cat = categoriaDao.procurarPorId(rs.getLong("categoria_ajuda_id"))
                .orElseThrow(() -> new DaoException("CategoriaAjuda não encontrada"));
        return mapear(rs, cat);
    }

    private PerguntaFrequente mapear(ResultSet rs, CategoriaAjuda cat) throws SQLException {
        return new PerguntaFrequente(
                rs.getLong("id"),
                cat,
                rs.getString("pergunta"),
                rs.getString("resposta"),
                rs.getBoolean("ativo")
        );
    }
}
