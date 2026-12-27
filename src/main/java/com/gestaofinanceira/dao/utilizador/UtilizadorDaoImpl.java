package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UtilizadorDaoImpl implements UtilizadorDao {

    private static final String BASE_SELECT =
            "SELECT u.id, u.nome, u.email, u.nif, u.palavra_passe, u.data_registo, u.ultimo_login, " +
            "u.tentativas_falhadas, u.bloqueado, u.data_bloqueio, u.ativo, u.bloqueio_administrativo, u.bloqueio_temporario_ate, " +
            "tu.id AS tu_id, tu.designacao AS tu_designacao, tu.descricao AS tu_descricao, tu.ativo AS tu_ativo " +
            "FROM utilizador u " +
            "INNER JOIN tipo_utilizador tu ON u.tipo_utilizador_id = tu.id ";

    @Override
    public Utilizador inserir(Utilizador utilizador) {
        String sql = "INSERT INTO utilizador (tipo_utilizador_id, nome, email, nif, palavra_passe, data_registo, " +
                     "ultimo_login, tentativas_falhadas, bloqueado, data_bloqueio, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            instrucao.setLong(1, utilizador.getTipoUtilizador().getId());
            instrucao.setString(2, utilizador.getNome());
            instrucao.setString(3, utilizador.getEmail());
            if (utilizador.getNif() == null) {
                instrucao.setNull(4, Types.VARCHAR);
            } else {
                instrucao.setString(4, utilizador.getNif());
            }
            instrucao.setString(5, utilizador.getPalavraPasse());
            instrucao.setTimestamp(6, Timestamp.valueOf(utilizador.getDataRegisto()));
            if (utilizador.getUltimoLogin() == null) {
                instrucao.setNull(7, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(7, Timestamp.valueOf(utilizador.getUltimoLogin()));
            }
            instrucao.setInt(8, utilizador.getTentativasFalhadas());
            instrucao.setBoolean(9, utilizador.isBloqueado());
            if (utilizador.getDataBloqueio() == null) {
                instrucao.setNull(10, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(10, Timestamp.valueOf(utilizador.getDataBloqueio()));
            }
            instrucao.setBoolean(11, utilizador.isAtivo());

            instrucao.executeUpdate();
            try (ResultSet resultado = instrucao.getGeneratedKeys()) {
                if (!resultado.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da conta criada.");
                }
                utilizador.setId(resultado.getLong(1));
            }
            return utilizador;
        } catch (SQLException e) {
            throw erroDeGravacao("Erro ao inserir Utilizador", e);
        }
    }

    @Override
    public boolean atualizar(Utilizador utilizador) {
        // Uma edição iniciada antes da desativação não pode repor o estado anterior da conta.
        String sql = "UPDATE utilizador SET tipo_utilizador_id = ?, nome = ?, email = ?, nif = ?, palavra_passe = ?, " +
                     "ultimo_login = ?, tentativas_falhadas = ?, bloqueado = ?, data_bloqueio = ?, ativo = ? " +
                     "WHERE id = ? AND ativo = TRUE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, utilizador.getTipoUtilizador().getId());
            instrucao.setString(2, utilizador.getNome());
            instrucao.setString(3, utilizador.getEmail());
            if (utilizador.getNif() == null) {
                instrucao.setNull(4, Types.VARCHAR);
            } else {
                instrucao.setString(4, utilizador.getNif());
            }
            instrucao.setString(5, utilizador.getPalavraPasse());
            if (utilizador.getUltimoLogin() == null) {
                instrucao.setNull(6, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(6, Timestamp.valueOf(utilizador.getUltimoLogin()));
            }
            instrucao.setInt(7, utilizador.getTentativasFalhadas());
            instrucao.setBoolean(8, utilizador.isBloqueado());
            if (utilizador.getDataBloqueio() == null) {
                instrucao.setNull(9, Types.TIMESTAMP);
            } else {
                instrucao.setTimestamp(9, Timestamp.valueOf(utilizador.getDataBloqueio()));
            }
            instrucao.setBoolean(10, utilizador.isAtivo());
            instrucao.setLong(11, utilizador.getId());

            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw erroDeGravacao("Erro ao atualizar Utilizador", e);
        }
    }

    private static RuntimeException erroDeGravacao(String mensagem, SQLException erro) {
        // Nestas instruções, o e-mail é a única chave única fornecida ou alterada.
        if (erro.getErrorCode() == 1062 || "23505".equals(erro.getSQLState())) {
            return new IllegalArgumentException("Já existe uma conta registada com o e-mail indicado.", erro);
        }
        return new DaoException(mensagem, erro);
    }

    /** Guarda o novo hash e levanta apenas um bloqueio temporário identificado. */
    public boolean redefinirPalavraPasse(Long id, String hash) {
        String temporario = "bloqueio_administrativo = FALSE AND bloqueio_temporario_ate IS NOT NULL";
        String sql = "UPDATE utilizador SET palavra_passe = ?, tentativas_falhadas = 0, "
                + "data_bloqueio = CASE WHEN " + temporario + " THEN NULL ELSE data_bloqueio END, "
                + "bloqueado = CASE WHEN " + temporario + " THEN FALSE ELSE bloqueado END, "
                + "bloqueio_temporario_ate = NULL WHERE id = ? AND ativo = TRUE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, hash);
            instrucao.setLong(2, id);
            return instrucao.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao gravar a palavra-passe de recuperação.", e);
        }
    }

    /** Obtém a identidade atual pelo endereço e bloqueia a conta na transação do chamador. */
    public Optional<Long> bloquearPorEmail(String email) {
        String sql = "SELECT id FROM utilizador WHERE email = ? FOR UPDATE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setString(1, email);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(resultado.getLong("id")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar a conta de recuperação.", e);
        }
    }

    /** Bloqueia a conta até ao fim da transação do chamador. */
    public boolean bloquearParaAlterar(Long id) {
        String sql = "SELECT id FROM utilizador WHERE id = ? FOR UPDATE";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao bloquear a conta para alteração.", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorId(Long id) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE u.id = ?")) {
            instrucao.setLong(1, id);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Utilizador por ID", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorEmail(String email) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE u.email = ?")) {
            instrucao.setString(1, email.trim().toLowerCase());
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Utilizador por email", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorNif(String nif) {
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(BASE_SELECT + "WHERE u.nif = ?")) {
            instrucao.setString(1, nif.trim());
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Utilizador por NIF", e);
        }
    }

    public boolean existeContaDoTipo(Long tipoId) {
        String sql = "SELECT 1 FROM utilizador WHERE tipo_utilizador_id = ? LIMIT 1";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, tipoId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao verificar contas do tipo indicado.", e);
        }
    }

    @Override
    public List<Utilizador> listarTodos() {
        return executarLista(BASE_SELECT + "ORDER BY u.nome");
    }

    @Override
    public List<Utilizador> listarAtivos() {
        return executarLista(BASE_SELECT + "WHERE u.ativo = TRUE ORDER BY u.nome");
    }

    @Override
    public boolean eliminar(Long id) {
        // Eliminação lógica (RN-12)
        String sql = "UPDATE utilizador SET ativo = FALSE WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, id);
            return instrucao.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Utilizador", e);
        }
    }

    private List<Utilizador> executarLista(String sql) {
        List<Utilizador> lista = new ArrayList<>();
        try (Connection ligacao = DatabaseConnection.getConnection();
             PreparedStatement instrucao = ligacao.prepareStatement(sql);
             ResultSet resultado = instrucao.executeQuery()) {
            while (resultado.next()) lista.add(mapear(resultado));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Utilizadores", e);
        }
    }

    private Utilizador mapear(ResultSet resultado) throws SQLException {
        TipoUtilizador tipo = new TipoUtilizador(
                resultado.getLong("tu_id"),
                resultado.getString("tu_designacao"),
                resultado.getString("tu_descricao"),
                resultado.getBoolean("tu_ativo")
        );
        Timestamp ultLogin = resultado.getTimestamp("ultimo_login");
        Timestamp dtBloq = resultado.getTimestamp("data_bloqueio");
        LocalDateTime ultimoLogin = ultLogin != null ? ultLogin.toLocalDateTime() : null;
        LocalDateTime dataBloqueio = dtBloq != null ? dtBloq.toLocalDateTime() : null;

        return new Utilizador(
                resultado.getLong("id"),
                tipo,
                resultado.getString("nome"),
                resultado.getString("email"),
                resultado.getString("nif"),
                resultado.getString("palavra_passe"),
                resultado.getTimestamp("data_registo").toLocalDateTime(),
                ultimoLogin,
                resultado.getInt("tentativas_falhadas"),
                resultado.getBoolean("bloqueado"),
                dataBloqueio,
                resultado.getBoolean("ativo")
        );
    }

    @Override
    public Long procurarIdAgregadoPessoal(Long utilizadorId) {
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(
                "SELECT agregado_pessoal_id FROM utilizador WHERE id = ?")) {
            instrucao.setLong(1, utilizadorId);
            try (ResultSet resultado = instrucao.executeQuery()) {
                return resultado.next() ? resultado.getObject(1, Long.class) : null;
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao consultar a participação pessoal.", erro);
        }
    }

    @Override
    public Conta procurarParaAutenticar(String email) {
        return bloquearConta("email", email);
    }

    @Override
    public Conta procurarParaEditar(Long id) {
        return bloquearConta("id", id);
    }

    private Conta bloquearConta(String coluna, Object valor) {
        String sql = BASE_SELECT
                + ("id".equals(coluna) ? "WHERE u.id = ?" : "WHERE u.email = ?") + " FOR UPDATE";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setObject(1, valor);
            try (ResultSet resultado = instrucao.executeQuery()) {
                if (!resultado.next()) {
                    return null;
                }
                Timestamp ate = resultado.getTimestamp("bloqueio_temporario_ate");
                return new Conta(mapear(resultado),
                        resultado.getBoolean("bloqueio_administrativo"), ate == null ? null : ate.toLocalDateTime());
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao consultar a conta para autenticação.", erro);
        }
    }

    @Override
    public void guardarAutenticacao(Utilizador utilizador, LocalDateTime ate) {
        String sql = "UPDATE utilizador SET ultimo_login = ?, tentativas_falhadas = ?, bloqueado = ?, "
                + "data_bloqueio = ?, bloqueio_temporario_ate = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setTimestamp(1, timestamp(utilizador.getUltimoLogin()));
            instrucao.setInt(2, utilizador.getTentativasFalhadas());
            instrucao.setBoolean(3, utilizador.isBloqueado());
            instrucao.setTimestamp(4, timestamp(utilizador.getDataBloqueio()));
            instrucao.setTimestamp(5, timestamp(ate));
            instrucao.setLong(6, utilizador.getId());
            instrucao.executeUpdate();
        } catch (SQLException erro) {
            throw new DaoException("Erro ao atualizar o estado da autenticação.", erro);
        }
    }

    @Override
    public void guardarBloqueioAdministrativo(Utilizador conta, boolean bloquear) {
        String sql = "UPDATE utilizador SET bloqueio_administrativo = ?, bloqueado = ?, "
                + "data_bloqueio = ?, bloqueio_temporario_ate = NULL, tentativas_falhadas = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setBoolean(1, bloquear);
            instrucao.setBoolean(2, conta.isBloqueado());
            instrucao.setTimestamp(3, timestamp(conta.getDataBloqueio()));
            instrucao.setInt(4, conta.getTentativasFalhadas());
            instrucao.setLong(5, conta.getId());
            if (instrucao.executeUpdate() != 1) {
                throw new DaoException("A conta deixou de existir.");
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao gravar o bloqueio administrativo.", erro);
        }
    }

    private Timestamp timestamp(LocalDateTime valor) {
        return valor == null ? null : Timestamp.valueOf(valor);
    }

    @Override
    public void associarAgregadoPessoal(Utilizador utilizador, Agregado agregado) {
        String sql = "UPDATE utilizador SET agregado_pessoal_id = ? WHERE id = ?";
        try (Connection ligacao = DatabaseConnection.getConnection(); PreparedStatement instrucao = ligacao.prepareStatement(sql)) {
            instrucao.setLong(1, agregado.getId());
            instrucao.setLong(2, utilizador.getId());
            if (instrucao.executeUpdate() != 1) {
                throw new DaoException("Não foi possível associar o agregado pessoal à conta.");
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao associar o agregado pessoal à conta.", erro);
        }
    }
}
