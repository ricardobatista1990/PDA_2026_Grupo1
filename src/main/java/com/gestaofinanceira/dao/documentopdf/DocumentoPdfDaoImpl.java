package com.gestaofinanceira.dao.documentopdf;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.movimentos.MovimentoDao;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import com.gestaofinanceira.model.movimentos.Movimento;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DocumentoPdfDaoImpl implements DocumentoPdfDao {

    private final MovimentoDao movimentoDao = new MovimentoDaoImpl();

    @Override
    public DocumentoPdf inserir(DocumentoPdf d) {
        String sql = "INSERT INTO documento_pdf (movimento_id, nome_ficheiro, caminho) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, d.getMovimento().getId());
            ps.setString(2, d.getNomeFicheiro());
            ps.setString(3, d.getCaminho());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do documento PDF.");
                }
                d.setId(rs.getLong(1));
            }
            return d;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir DocumentoPdf", e);
        }
    }

    @Override
    public boolean atualizar(DocumentoPdf d) {
        String sql = "UPDATE documento_pdf SET nome_ficheiro = ?, caminho = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, d.getNomeFicheiro());
            ps.setString(2, d.getCaminho());
            ps.setLong(3, d.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar DocumentoPdf", e);
        }
    }

    @Override
    public Optional<DocumentoPdf> procurarPorId(Long id) {
        String sql = "SELECT id, movimento_id, nome_ficheiro, caminho FROM documento_pdf WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DocumentoPdf por ID", e);
        }
    }

    @Override
    public Optional<DocumentoPdf> procurarPorMovimento(Long movimentoId) {
        String sql = "SELECT id, movimento_id, nome_ficheiro, caminho FROM documento_pdf WHERE movimento_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, movimentoId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DocumentoPdf por movimento", e);
        }
    }

    @Override
    public List<DocumentoPdf> listarTodos() {
        String sql = "SELECT id, movimento_id, nome_ficheiro, caminho FROM documento_pdf ORDER BY id DESC";
        List<DocumentoPdf> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar DocumentoPdf", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM documento_pdf WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar DocumentoPdf", e);
        }
    }

    private DocumentoPdf mapear(ResultSet rs) throws SQLException {
        Movimento mov = movimentoDao.procurarPorId(rs.getLong("movimento_id"))
                .orElseThrow(() -> new DaoException("Movimento não encontrado"));
        return new DocumentoPdf(
                rs.getLong("id"),
                mov,
                rs.getString("nome_ficheiro"),
                rs.getString("caminho")
        );
    }

    @Override
    public void guardarConteudo(Long id, byte[] pdf) {
        String sql = "INSERT INTO documento_pdf_conteudo (documento_pdf_id, conteudo) VALUES (?, ?)";
        try (var conn = DatabaseConnection.getConnection(); var ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setBytes(2, pdf);
            ps.executeUpdate();
        } catch (SQLException e) {
            if ("42S02".equals(e.getSQLState())) {
                throw new IllegalStateException("Falta instalar PDA_CAE_PDF.sql. Podes retirar o anexo e guardar só os dados.", e);
            }
            throw new DaoException("Não foi possível guardar o PDF.", e);
        }
    }

    @Override
    public Optional<byte[]> consultarConteudo(Long id) {
        String sql = "SELECT conteudo FROM documento_pdf_conteudo WHERE documento_pdf_id = ?";
        try (var conn = DatabaseConnection.getConnection(); var ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getBytes(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Não foi possível carregar o PDF.", e);
        }
    }
}
