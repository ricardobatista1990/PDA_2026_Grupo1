package com.gestaofinanceira.dao.objetivopoupanca;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDao;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ObjetivoPoupancaDaoImpl implements ObjetivoPoupancaDao {

    private final OrcamentoAnualDao orcamentoDao = new OrcamentoAnualDaoImpl();

    @Override
    public ObjetivoPoupanca inserir(ObjetivoPoupanca objetivo) {
        String sql = "INSERT INTO objetivo_poupanca (orcamento_anual_id, descricao, valor_alvo, prazo, ativo) VALUES (?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, objetivo.getOrcamentoAnual().getId());
            instrucao.setString(2, objetivo.getDescricao());
            instrucao.setBigDecimal(3, objetivo.getValorAlvo());
            instrucao.setDate(4, Date.valueOf(objetivo.getPrazo()));
            instrucao.setBoolean(5, objetivo.isAtivo());
            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do objetivo de poupança.");
                }
                objetivo.setId(resultado.getLong(1));
            }
            return objetivo;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ObjetivoPoupanca", e);
        }
    }

    @Override
    public boolean atualizar(ObjetivoPoupanca objetivo) {
        String sql = "UPDATE objetivo_poupanca SET orcamento_anual_id = ?, descricao = ?, valor_alvo = ?, prazo = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, objetivo.getOrcamentoAnual().getId());
            instrucao.setString(2, objetivo.getDescricao());
            instrucao.setBigDecimal(3, objetivo.getValorAlvo());
            instrucao.setDate(4, Date.valueOf(objetivo.getPrazo()));
            instrucao.setBoolean(5, objetivo.isAtivo());
            instrucao.setLong(6, objetivo.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ObjetivoPoupanca", e);
        }
    }

    @Override
    public Optional<ObjetivoPoupanca> procurarPorId(Long id) {
        String sql = "SELECT id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo FROM objetivo_poupanca WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ObjetivoPoupanca por ID", e);
        }
    }

    @Override
    public List<ObjetivoPoupanca> listarPorOrcamento(Long orcamentoAnualId) {
        String sql = "SELECT id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo FROM objetivo_poupanca WHERE orcamento_anual_id = ? ORDER BY prazo";
        List<ObjetivoPoupanca> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, orcamentoAnualId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ObjetivoPoupanca por orçamento", e);
        }
    }

    @Override
    public List<ObjetivoPoupanca> listarAtivosPorOrcamento(Long orcamentoAnualId) {
        String sql = "SELECT id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo FROM objetivo_poupanca WHERE orcamento_anual_id = ? AND ativo = TRUE ORDER BY prazo";
        List<ObjetivoPoupanca> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, orcamentoAnualId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                while (resultado.next()) lista.add(mapear(resultado));
            }
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ObjetivoPoupanca ativos", e);
        }
    }

    @Override
    public List<ObjetivoPoupanca> listarTodos() {
        String sql = "SELECT id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo FROM objetivo_poupanca ORDER BY prazo";
        List<ObjetivoPoupanca> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ObjetivoPoupanca", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE objetivo_poupanca SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ObjetivoPoupanca", e);
        }
    }

    private ObjetivoPoupanca mapear(ResultSet resultado) throws SQLException {
        OrcamentoAnual orcamento = orcamentoDao.procurarPorId(resultado.getLong("orcamento_anual_id"))
                .orElseThrow(() -> new DaoException("OrcamentoAnual não encontrado"));
        return new ObjetivoPoupanca(
                resultado.getLong("id"),
                orcamento,
                resultado.getString("descricao"),
                resultado.getBigDecimal("valor_alvo"),
                resultado.getDate("prazo").toLocalDate(),
                resultado.getBoolean("ativo")
        );
    }
}
