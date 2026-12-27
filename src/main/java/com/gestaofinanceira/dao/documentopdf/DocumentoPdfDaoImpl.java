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
    public DocumentoPdf inserir(DocumentoPdf documentoPdf) {
        String sql = "INSERT INTO documento_pdf (movimento_id, nome_ficheiro, caminho) VALUES (?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, documentoPdf.getMovimento().getId());
            instrucao.setString(2, documentoPdf.getNomeFicheiro());
            instrucao.setString(3, documentoPdf.getCaminho());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do documento PDF.");
                }
                documentoPdf.setId(resultado.getLong(1));
            }
            return documentoPdf;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir DocumentoPdf", e);
        }
    }

    @Override
    public boolean atualizar(DocumentoPdf documentoPdf) {
        String sql = "UPDATE documento_pdf SET nome_ficheiro = ?, caminho = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, documentoPdf.getNomeFicheiro());
            instrucao.setString(2, documentoPdf.getCaminho());
            instrucao.setLong(3, documentoPdf.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar DocumentoPdf", e);
        }
    }

    @Override
    public Optional<DocumentoPdf> procurarPorId(Long id) {
        String sql = "SELECT id, movimento_id, nome_ficheiro, caminho FROM documento_pdf WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DocumentoPdf por ID", e);
        }
    }

    @Override
    public Optional<DocumentoPdf> procurarPorMovimento(Long movimentoId) {
        String sql = "SELECT id, movimento_id, nome_ficheiro, caminho FROM documento_pdf WHERE movimento_id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, movimentoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar DocumentoPdf por movimento", e);
        }
    }

    @Override
    public List<DocumentoPdf> listarTodos() {
        String sql = "SELECT id, movimento_id, nome_ficheiro, caminho FROM documento_pdf ORDER BY id DESC";
        List<DocumentoPdf> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar DocumentoPdf", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "DELETE FROM documento_pdf WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao eliminar DocumentoPdf", e);
        }
    }

    private DocumentoPdf mapear(ResultSet resultado) throws SQLException {
        Movimento movimento = movimentoDao.procurarPorId(resultado.getLong("movimento_id"))
                .orElseThrow(() -> new DaoException("Movimento não encontrado"));
        return new DocumentoPdf(
                resultado.getLong("id"),
                movimento,
                resultado.getString("nome_ficheiro"),
                resultado.getString("caminho")
        );
    }

    @Override
    public void guardarConteudo(Long id, byte[] pdf) {
        String sql = "INSERT INTO documento_pdf_conteudo (documento_pdf_id, conteudo) VALUES (?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            instrucao.setBytes(2, pdf);
            instrucao.executeUpdate();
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
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(resultado.getBytes(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Não foi possível carregar o PDF.", e);
        }
    }
}
