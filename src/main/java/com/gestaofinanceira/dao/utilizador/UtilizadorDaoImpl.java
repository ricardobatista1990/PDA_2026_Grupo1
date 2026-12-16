package com.gestaofinanceira.dao.utilizador;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.agregado.Agregado;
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
    public Utilizador inserir(Utilizador u) {
        String sql = "INSERT INTO utilizador (tipo_utilizador_id, nome, email, nif, palavra_passe, data_registo, " +
                     "ultimo_login, tentativas_falhadas, bloqueado, data_bloqueio, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, u.getTipoUtilizador().getId());
            ps.setString(2, u.getNome());
            ps.setString(3, u.getEmail());
            if (u.getNif() == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, u.getNif());
            ps.setString(5, u.getPalavraPasse());
            ps.setTimestamp(6, Timestamp.valueOf(u.getDataRegisto()));
            if (u.getUltimoLogin() == null) ps.setNull(7, Types.TIMESTAMP); else ps.setTimestamp(7, Timestamp.valueOf(u.getUltimoLogin()));
            ps.setInt(8, u.getTentativasFalhadas());
            ps.setBoolean(9, u.isBloqueado());
            if (u.getDataBloqueio() == null) ps.setNull(10, Types.TIMESTAMP); else ps.setTimestamp(10, Timestamp.valueOf(u.getDataBloqueio()));
            ps.setBoolean(11, u.isAtivo());

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new DaoException("O MySQL não devolveu o ID da conta criada.");
                }
                u.setId(rs.getLong(1));
            }
            return u;
        } catch (SQLException e) {
            throw erroDeGravacao("Erro ao inserir Utilizador", e);
        }
    }

    @Override
    public boolean atualizar(Utilizador u) {
        String sql = "UPDATE utilizador SET tipo_utilizador_id = ?, nome = ?, email = ?, nif = ?, palavra_passe = ?, " +
                     "ultimo_login = ?, tentativas_falhadas = ?, bloqueado = ?, data_bloqueio = ?, ativo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, u.getTipoUtilizador().getId());
            ps.setString(2, u.getNome());
            ps.setString(3, u.getEmail());
            if (u.getNif() == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, u.getNif());
            ps.setString(5, u.getPalavraPasse());
            if (u.getUltimoLogin() == null) ps.setNull(6, Types.TIMESTAMP); else ps.setTimestamp(6, Timestamp.valueOf(u.getUltimoLogin()));
            ps.setInt(7, u.getTentativasFalhadas());
            ps.setBoolean(8, u.isBloqueado());
            if (u.getDataBloqueio() == null) ps.setNull(9, Types.TIMESTAMP); else ps.setTimestamp(9, Timestamp.valueOf(u.getDataBloqueio()));
            ps.setBoolean(10, u.isAtivo());
            ps.setLong(11, u.getId());

            return ps.executeUpdate() > 0;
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, hash);
            ps.setLong(2, id);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DaoException("Erro ao gravar a palavra-passe de recuperação.", e);
        }
    }

    /** Obtém a identidade atual pelo endereço e bloqueia a conta na transação do chamador. */
    public Optional<Long> bloquearPorEmail(String email) {
        String sql = "SELECT id FROM utilizador WHERE email = ? FOR UPDATE";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getLong("id")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao consultar a conta de recuperação.", e);
        }
    }

    /** Bloqueia a conta até ao fim da transação do chamador. */
    public boolean bloquearParaAlterar(Long id) {
        String sql = "SELECT id FROM utilizador WHERE id = ? FOR UPDATE";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao bloquear a conta para alteração.", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorId(Long id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE u.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Utilizador por ID", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorEmail(String email) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE u.email = ?")) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Utilizador por email", e);
        }
    }

    @Override
    public Optional<Utilizador> procurarPorNif(String nif) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(BASE_SELECT + "WHERE u.nif = ?")) {
            ps.setString(1, nif.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao procurar Utilizador por NIF", e);
        }
    }

    public boolean existeContaDoTipo(Long tipoId) {
        String sql = "SELECT 1 FROM utilizador WHERE tipo_utilizador_id = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, tipoId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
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
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DaoException("Erro ao desativar Utilizador", e);
        }
    }

    private List<Utilizador> executarLista(String sql) {
        List<Utilizador> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        } catch (SQLException e) {
            throw new DaoException("Erro ao listar Utilizadores", e);
        }
    }

    private Utilizador mapear(ResultSet rs) throws SQLException {
        TipoUtilizador tipo = new TipoUtilizador(
                rs.getLong("tu_id"),
                rs.getString("tu_designacao"),
                rs.getString("tu_descricao"),
                rs.getBoolean("tu_ativo")
        );
        Timestamp ultLogin = rs.getTimestamp("ultimo_login");
        Timestamp dtBloq = rs.getTimestamp("data_bloqueio");
        LocalDateTime ultimoLogin = ultLogin != null ? ultLogin.toLocalDateTime() : null;
        LocalDateTime dataBloqueio = dtBloq != null ? dtBloq.toLocalDateTime() : null;

        return new Utilizador(
                rs.getLong("id"),
                tipo,
                rs.getString("nome"),
                rs.getString("email"),
                rs.getString("nif"),
                rs.getString("palavra_passe"),
                rs.getTimestamp("data_registo").toLocalDateTime(),
                ultimoLogin,
                rs.getInt("tentativas_falhadas"),
                rs.getBoolean("bloqueado"),
                dataBloqueio,
                rs.getBoolean("ativo")
        );
    }

    @Override
    public Long procurarIdAgregadoPessoal(Long utilizadorId) {
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(
                "SELECT agregado_pessoal_id FROM utilizador WHERE id = ?")) {
            stmt.setLong(1, utilizadorId);
            try (var rs = stmt.executeQuery()) {
                return rs.next() ? rs.getObject(1, Long.class) : null;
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
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setObject(1, valor);
            try (var rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                var ate = rs.getTimestamp("bloqueio_temporario_ate");
                return new Conta(mapear(rs),
                        rs.getBoolean("bloqueio_administrativo"), ate == null ? null : ate.toLocalDateTime());
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao consultar a conta para autenticação.", erro);
        }
    }

    @Override
    public void guardarAutenticacao(Utilizador utilizador, LocalDateTime ate) {
        String sql = "UPDATE utilizador SET ultimo_login = ?, tentativas_falhadas = ?, bloqueado = ?, "
                + "data_bloqueio = ?, bloqueio_temporario_ate = ? WHERE id = ?";
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setTimestamp(1, timestamp(utilizador.getUltimoLogin()));
            stmt.setInt(2, utilizador.getTentativasFalhadas());
            stmt.setBoolean(3, utilizador.isBloqueado());
            stmt.setTimestamp(4, timestamp(utilizador.getDataBloqueio()));
            stmt.setTimestamp(5, timestamp(ate));
            stmt.setLong(6, utilizador.getId());
            stmt.executeUpdate();
        } catch (SQLException erro) {
            throw new DaoException("Erro ao atualizar o estado da autenticação.", erro);
        }
    }

    @Override
    public void guardarBloqueioAdministrativo(Utilizador conta, boolean bloquear) {
        String sql = "UPDATE utilizador SET bloqueio_administrativo = ?, bloqueado = ?, "
                + "data_bloqueio = ?, bloqueio_temporario_ate = NULL, tentativas_falhadas = ? WHERE id = ?";
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setBoolean(1, bloquear);
            stmt.setBoolean(2, conta.isBloqueado());
            stmt.setTimestamp(3, timestamp(conta.getDataBloqueio()));
            stmt.setInt(4, conta.getTentativasFalhadas());
            stmt.setLong(5, conta.getId());
            if (stmt.executeUpdate() != 1) {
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
        try (var conn = DatabaseConnection.getConnection(); var stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, agregado.getId());
            stmt.setLong(2, utilizador.getId());
            if (stmt.executeUpdate() != 1) {
                throw new DaoException("Não foi possível associar o agregado pessoal à conta.");
            }
        } catch (SQLException erro) {
            throw new DaoException("Erro ao associar o agregado pessoal à conta.", erro);
        }
    }
}
