package com.gestaofinanceira.dao.alertas;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConfiguracaoAlertasDaoImpl implements ConfiguracaoAlertasDao {

    private final MembroDao membroDao = new MembroDaoImpl();

    @Override
    public ConfiguracaoAlertas inserir(ConfiguracaoAlertas configuracao) {
        String sql = "INSERT INTO configuracao_alertas (membro_id, limiar_aviso, limiar_excesso, ativo) VALUES (?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, configuracao.getMembro().getId());
            instrucao.setInt(2, configuracao.getLimiarAviso());
            instrucao.setInt(3, configuracao.getLimiarExcesso());
            instrucao.setBoolean(4, configuracao.isAtivo());
            if (instrucao.executeUpdate() != 1) {
                throw new DaoException("Não foi possível inserir a configuração de alertas.");
            }
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da configuração de alertas.");
                }
                configuracao.setId(resultado.getLong(1));
            }
            return configuracao;
        } catch (SQLException e) {
            throw new DaoException("Erro ao inserir ConfiguracaoAlertas", e);
        }
    }

    @Override
    public boolean atualizar(ConfiguracaoAlertas configuracao) {
        String sql = "UPDATE configuracao_alertas SET limiar_aviso = ?, limiar_excesso = ?, ativo = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setInt(1, configuracao.getLimiarAviso());
            instrucao.setInt(2, configuracao.getLimiarExcesso());
            instrucao.setBoolean(3, configuracao.isAtivo());
            instrucao.setLong(4, configuracao.getId());
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao atualizar ConfiguracaoAlertas", e);
        }
    }

    @Override
    public Optional<ConfiguracaoAlertas> procurarPorId(Long id) {
        String sql = "SELECT id, membro_id, limiar_aviso, limiar_excesso, ativo FROM configuracao_alertas WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoAlertas por ID", e);
        }
    }

    @Override
    public Optional<ConfiguracaoAlertas> procurarPorMembro(Long membroId) {
        return lerConfiguracao(membroId, null);
    }

    /** Reutiliza o membro do painel. Os limiares são sempre lidos da base de dados. */
    public Optional<ConfiguracaoAlertas> lerParaPainel(Membro membro) {
        return lerConfiguracao(membro.getId(), membro);
    }

    private Optional<ConfiguracaoAlertas> lerConfiguracao(Long membroId, Membro membro) {
        String sql = "SELECT id, membro_id, limiar_aviso, limiar_excesso, ativo FROM configuracao_alertas WHERE membro_id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, membroId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                if (!resultado.next()) return Optional.empty();
                return Optional.of(membro == null ? mapear(resultado) : mapear(resultado, membro));
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar ConfiguracaoAlertas por Membro", e);
        }
    }

    @Override
    public List<ConfiguracaoAlertas> listarTodos() {
        String sql = "SELECT id, membro_id, limiar_aviso, limiar_excesso, ativo FROM configuracao_alertas ORDER BY id";
        List<ConfiguracaoAlertas> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar ConfiguracaoAlertas", e);
        }
    }

    @Override
    public boolean eliminar(Long id) {
        String sql = "UPDATE configuracao_alertas SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar ConfiguracaoAlertas", e);
        }
    }

    private ConfiguracaoAlertas mapear(ResultSet resultado) throws SQLException {
        Membro membro = membroDao.procurarPorId(resultado.getLong("membro_id"))
                .orElseThrow(() -> new DaoException("Membro não encontrado"));
        return mapear(resultado, membro);
    }

    private ConfiguracaoAlertas mapear(ResultSet resultado, Membro membro) throws SQLException {
        return new ConfiguracaoAlertas(
                resultado.getLong("id"),
                membro,
                resultado.getInt("limiar_aviso"),
                resultado.getInt("limiar_excesso"),
                resultado.getBoolean("ativo")
        );
    }
}
