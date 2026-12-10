package com.gestaofinanceira.dao;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Properties;

/**
 * Ponto único de criação de ligações JDBC.
 *
 * <p>Configuração por ordem de precedência: propriedades JVM ({@code -Ddb.*}),
 * variáveis de ambiente ({@code DB_*}) e {@code db.properties} no classpath.
 * O utilizador não tem um valor por omissão: a aplicação falha explicitamente
 * quando a configuração de acesso não foi fornecida.</p>
 */
public final class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/gestao_financeira?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8";

    private static final Properties FILE_PROPERTIES = carregarProperties();
    private static volatile Config config = new Config(
            resolver("db.url", "DB_URL", DEFAULT_URL),
            resolver("db.user", "DB_USER", null),
            resolver("db.password", "DB_PASSWORD", "")
    );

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

    /** Abre uma nova ligação; o chamador é responsável por a fechar (try-with-resources). */
    public static Connection getConnection() throws SQLException {
        Config atual = config;
        if (atual.user() == null || atual.user().isBlank()) {
            throw new SQLException("Credenciais MySQL não configuradas. Define DB_USER ou db.user em db.properties.");
        }
        return DriverManager.getConnection(atual.url(), atual.user(), atual.password());
    }

    private static Properties carregarProperties() {
        Properties properties = new Properties();
        try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError("Não foi possível ler db.properties: " + e.getMessage());
        }
        return properties;
    }

    private static String resolver(String propriedade, String variavelAmbiente, String valorPadrao) {
        String valor = System.getProperty(propriedade);
        if (valor == null || valor.isBlank()) valor = System.getenv(variavelAmbiente);
        if (valor == null) valor = FILE_PROPERTIES.getProperty(propriedade);
        if (valor == null) valor = valorPadrao;
        return valor;
    }

    private record Config(String url, String user, String password) {
        private Config {
            Objects.requireNonNull(url, "url");
            Objects.requireNonNull(password, "password");
        }
    }
}
