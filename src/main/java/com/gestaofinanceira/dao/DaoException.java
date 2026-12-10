package com.gestaofinanceira.dao;

/**
 * Exceção não verificada (RuntimeException) para erros da camada de acesso a dados (JDBC/SQL).
 */
public class DaoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DaoException(String message) {
        super(message);
    }

    public DaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
