package com.gestaofinanceira.dao.Objetivo_Poupanca;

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
    public ObjetivoPoupanca inserir(ObjetivoPoupanca o) {
        String sql = "INSERT INTO objetivo_poupanca (orcamento_anual_id, descricao, valor_alvo, prazo, ativo) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, o.getOrcamentoAnual().getId());
            ps.setString(2, o.getDescricao());
            ps.setBigDecimal(3, o.getValorAlvo());
            ps.setDate(4, Date.valueOf(o.getPrazo()));
            ps.setBoolean(5, o.isAtivo());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID do objetivo de poupança.");
                }
                o.setId(rs.getLong(1));
            }
            return o;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ObjetivoPoupanca", e);
        }
    }

    @Override
    public boolean atualizar(ObjetivoPoupanca o) {
        String sql = "UPDATE objetivo_poupanca SET orcamento_anual_id = ?, descricao = ?, valor_alvo = ?, prazo = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, o.getOrcamentoAnual().getId());
            ps.setString(2, o.getDescricao());
            ps.setBigDecimal(3, o.getValorAlvo());
            ps.setDate(4, Date.valueOf(o.getPrazo()));
            ps.setBoolean(5, o.isAtivo());
            ps.setLong(6, o.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ObjetivoPoupanca", e);
        }
    }

    @Override
    public Optional<ObjetivoPoupanca> procurarPorId(Long id) {
        String sql = "SELECT id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo FROM objetivo_poupanca WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ObjetivoPoupanca por ID", e);
        }
    }

    @Override
    public List<ObjetivoPoupanca> listarPorOrcamento(Long orcamentoAnualId) {
        String sql = "SELECT id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo FROM objetivo_poupanca WHERE orcamento_anual_id = ? ORDER BY prazo";
        List<ObjetivoPoupanca> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orcamentoAnualId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orcamentoAnualId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ObjetivoPoupanca", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE objetivo_poupanca SET ativo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ObjetivoPoupanca", e);
        }
    }

    private ObjetivoPoupanca mapear(ResultSet rs) throws SQLException {
        OrcamentoAnual orc = orcamentoDao.procurarPorId(rs.getLong("orcamento_anual_id"))
                .orElseThrow(() -> new DaoException("OrcamentoAnual não encontrado"));
        return new ObjetivoPoupanca(
                rs.getLong("id"),
                orc,
                rs.getString("descricao"),
                rs.getBigDecimal("valor_alvo"),
                rs.getDate("prazo").toLocalDate(),
                rs.getBoolean("ativo")
        );
    }
}
