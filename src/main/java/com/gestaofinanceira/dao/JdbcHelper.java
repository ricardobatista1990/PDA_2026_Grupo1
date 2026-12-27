package com.gestaofinanceira.dao;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Utilitários internos para mapeamento seguro de tipos JDBC e geração de chaves.
 */
public final class JdbcHelper {

    private JdbcHelper() {
    }

    /**
     * Várias linhas da mesma consulta podem apontar para o mesmo objeto.
     * Por exemplo, dez movimentos da mesma pessoa precisam de uma só leitura do utilizador.
     * O mapa pertence à consulta e deixa de ser usado quando termina a leitura da lista.
     */
    public static <T extends EntidadeIdentificavel> T obterReferencia(
            long id, Map<Long, T> jaLidos, GenericDao<T> dao, String mensagemSeFaltar) {
        T entidade = jaLidos.get(id);
        if (entidade == null) {
            entidade = dao.procurarPorId(id).orElseThrow(() -> new DaoException(mensagemSeFaltar));
            jaLidos.put(id, entidade);
        }
        return entidade;
    }

    public static Long extrairIdGerado(PreparedStatement instrucao) throws SQLException {
        try (ResultSet resultado = instrucao.getGeneratedKeys()) {
            if (resultado.next()) {
                long id = resultado.getLong(1);
                if (!resultado.wasNull() && id > 0) return id;
            }
            throw new DaoException("Não foi possível obter o ID gerado pelo AUTO_INCREMENT.");
        }
    }

    static Long getNullableLong(ResultSet resultado, String coluna) throws SQLException {
        long valor = resultado.getLong(coluna);
        return resultado.wasNull() ? null : valor;
    }

    static void setNullableLong(PreparedStatement instrucao, int indice, Long valor) throws SQLException {
        if (valor == null) {
            instrucao.setNull(indice, Types.BIGINT);
        } else {
            instrucao.setLong(indice, valor);
        }
    }

    static void setNullableString(PreparedStatement instrucao, int indice, String valor) throws SQLException {
        if (valor == null) {
            instrucao.setNull(indice, Types.VARCHAR);
        } else {
            instrucao.setString(indice, valor);
        }
    }

    static LocalDateTime toLocalDateTime(Timestamp instante) {
        return instante != null ? instante.toLocalDateTime() : null;
    }

    static Timestamp toTimestamp(LocalDateTime dataHora) {
        return dataHora != null ? Timestamp.valueOf(dataHora) : null;
    }

    static LocalDate toLocalDate(Date data) {
        return data != null ? data.toLocalDate() : null;
    }

    static Date toDate(LocalDate data) {
        return data != null ? Date.valueOf(data) : null;
    }
}
