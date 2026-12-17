package com.gestaofinanceira.dao;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Properties;

/**
 * Ponto único de criação de ligações JDBC e gestão de transações.
 *
 * <p>Configuração por ordem de precedência: propriedades JVM ({@code -Ddb.*}),
 * variáveis de ambiente ({@code DB_*}), {@code db.properties} no classpath
 * e, em execução local, {@code src/main/resources/db.properties}.
 * Não contém credenciais por omissão.</p>
 *
 * <p>Quando {@link #inTransaction(TransactionWork)} está ativo, todas as chamadas
 * a {@link #getConnection()} feitas pela mesma thread reutilizam a ligação da
 * transação. O {@code close()} dessas ligações partilhadas não fecha a ligação
 * física; esta é fechada pelo método que iniciou a transação.</p>
 */
public final class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/gestao_financeira?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8";

    public static boolean demonstracaoLocal() {
        return "1".equals(System.getenv("PDA_DEMO_LOCAL"));
    }

    private static final Properties FILE_PROPERTIES = demonstracaoLocal() ? new Properties() : carregarProperties();
    private static volatile Config config = configuracaoInicial();

    private static Config configuracaoInicial() {
        if (demonstracaoLocal()) {
            return new Config("jdbc:mysql://127.0.0.1:33467/gestao_financeira"
                    + "?sslMode=DISABLED&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                    "pda_demo", System.getenv("DB_PASSWORD"));
        }
        return new Config(resolver("db.url", "DB_URL", DEFAULT_URL),
                resolver("db.user", "DB_USER", null), resolver("db.password", "DB_PASSWORD", ""));
    }

    private static final ThreadLocal<TransactionContext> TRANSACTION_ATUAL = new ThreadLocal<>();

    public static boolean emTransacao() {
        return TRANSACTION_ATUAL.get() != null;
    }

    private DatabaseConnection() {
    }

    /** Substitui a configuração em memória (útil para testes e configuração no arranque). */
    public static void configure(String customUrl, String customUser, String customPassword) {
        if (customUrl == null || customUrl.isBlank()) {
            throw new IllegalArgumentException("A URL JDBC é obrigatória.");
        }
        if (customUser == null || customUser.isBlank()) {
            throw new IllegalArgumentException("O utilizador da base de dados é obrigatório.");
        }
        config = new Config(customUrl.trim(), customUser.trim(), customPassword == null ? "" : customPassword);
    }

    /**
     * Abre uma ligação JDBC. Dentro de uma transação devolve uma vista partilhada
     * da ligação transacional; fora de uma transação abre uma ligação independente.
     * O chamador deve continuar a usar try-with-resources.
     */
    public static Connection getConnection() throws SQLException {
        TransactionContext contexto = TRANSACTION_ATUAL.get();
        if (contexto != null) {
            return criarVistaPartilhada(contexto.connection());
        }
        return abrirLigacao(config);
    }

    /**
     * Executa várias operações DAO numa única transação.
     * Faz commit se o trabalho terminar com sucesso e rollback se ocorrer uma
     * exceção. Transações aninhadas reutilizam a transação exterior; qualquer
     * falha numa transação aninhada marca a transação completa para rollback.
     *
     * <p>Exemplo:</p>
     * <pre>{@code
     * DatabaseConnection.inTransaction(() -> {
     *     utilizadorDao.inserir(utilizador);
     *     agregadoDao.inserir(agregado);
     *     membroDao.inserir(membro);
     *     return null;
     * });
     * }</pre>
     */
    public static <T> T inTransaction(TransactionWork<T> trabalho) {
        Objects.requireNonNull(trabalho, "O trabalho da transação é obrigatório.");

        TransactionContext existente = TRANSACTION_ATUAL.get();
        if (existente != null) {
            try {
                return trabalho.execute();
            } catch (Exception | Error e) {
                existente.marcarRollback();
                throw propagar("Erro numa operação da transação", e);
            }
        }

        try (Connection connection = abrirLigacao(config)) {
            connection.setAutoCommit(false);
            TransactionContext contexto = new TransactionContext(connection);
            TRANSACTION_ATUAL.set(contexto);
            try {
                T resultado = trabalho.execute();
                if (contexto.isRollbackOnly()) {
                    throw new DaoException("A transação foi marcada para rollback devido a uma falha numa operação aninhada.");
                }
                connection.commit();
                return resultado;
            } catch (Exception | Error e) {
                rollback(connection, e);
                throw propagar("A transação foi revertida", e);
            } finally {
                TRANSACTION_ATUAL.remove();
            }
        } catch (SQLException e) {
            throw new DaoException("Erro ao gerir a transação JDBC", e);
        }
    }

    @FunctionalInterface
    public interface TransactionWork<T> {
        T execute() throws Exception;
    }

    private static Connection abrirLigacao(Config atual) throws SQLException {
        if (atual.user() == null || atual.user().isBlank()) {
            throw new SQLException("Credenciais MySQL não configuradas. Define DB_USER/db.user e DB_PASSWORD/db.password fora do repositório.");
        }
        return DriverManager.getConnection(atual.url(), atual.user(), atual.password());
    }

    private static Connection criarVistaPartilhada(Connection connection) {
        return (Connection) Proxy.newProxyInstance(
                DatabaseConnection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName()) && method.getParameterCount() == 0) {
                        // A ligação física pertence ao inTransaction exterior.
                        return null;
                    }
                    try {
                        return method.invoke(connection, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }
        );
    }

    private static void rollback(Connection connection, Throwable causa) {
        try {
            connection.rollback();
        } catch (SQLException erroRollback) {
            causa.addSuppressed(erroRollback);
        }
    }

    private static RuntimeException propagar(String mensagem, Throwable erro) {
        if (erro instanceof RuntimeException runtime) {
            return runtime;
        }
        if (erro instanceof Error fatal) {
            throw fatal;
        }
        return new DaoException(mensagem, erro);
    }

    private static Properties carregarProperties() {
        Properties properties = new Properties();
        try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) {
                properties.load(in);
                return properties;
            }
            Path ficheiroLocal = Path.of("src", "main", "resources", "db.properties");
            if (Files.isRegularFile(ficheiroLocal)) {
                try (InputStream ficheiro = Files.newInputStream(ficheiroLocal)) {
                    properties.load(ficheiro);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError("Não foi possível ler db.properties: " + e.getMessage());
        }
        return properties;
    }

    private static String resolver(String propriedade, String variavelAmbiente, String valorPadrao) {
        String valor = System.getProperty(propriedade);
        if (valor == null || valor.isBlank()) valor = System.getenv(variavelAmbiente);
        if (valor == null || valor.isBlank()) valor = FILE_PROPERTIES.getProperty(propriedade);
        if (valor == null || valor.isBlank()) valor = valorPadrao;
        return valor;
    }

    private record Config(String url, String user, String password) {
        private Config {
            Objects.requireNonNull(url, "url");
            Objects.requireNonNull(password, "password");
        }
    }

    private static final class TransactionContext {
        private final Connection connection;
        private boolean rollbackOnly;

        private TransactionContext(Connection connection) {
            this.connection = connection;
        }

        private Connection connection() {
            return connection;
        }

        private void marcarRollback() {
            rollbackOnly = true;
        }

        private boolean isRollbackOnly() {
            return rollbackOnly;
        }
    }
}
