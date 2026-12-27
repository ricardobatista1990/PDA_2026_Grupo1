package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.service.GestaoContasService;

import java.io.Console;
import java.sql.Connection;
import java.util.Arrays;

/** Preparação manual da instalação. Não é uma opção do registo público. */
public final class CriarAdministrador {
    private CriarAdministrador() {}

    public static void main(String[] args) {
        Console terminal = System.console();
        if (terminal == null || args.length != 0) {
            System.err.println("Usa um terminal interativo, sem dados nos argumentos.");
            System.exit(2);
            return;
        }
        try {
            criar(terminal);
        } catch (IllegalArgumentException | IllegalStateException erro) {
            System.err.println(erro.getMessage());
            System.exit(1);
        } catch (Exception erro) {
            System.err.println("Não foi possível preparar o administrador. Confirma a base e os catálogos.");
            System.exit(1);
        }
    }

    private static void criar(Console terminal) throws java.sql.SQLException {
        String base;
        try (Connection ligacao = DatabaseConnection.getConnection()) {
            base = ligacao.getCatalog();
        }
        if (base == null || base.isBlank()) throw new IllegalStateException("Base de dados não identificada.");
        terminal.printf("Criação do primeiro administrador em %s. Apenas para o responsável pela instalação.%n", base);
        if (!base.equals(terminal.readLine("Escreve o nome da base para continuar ou Enter para cancelar: "))) {
            terminal.printf("Operação cancelada.%n");
            return;
        }
        GestaoContasService gestao = GestaoContasService.paraMySql(new ContaController().autenticacao());
        String nome = terminal.readLine("Nome: ");
        String email = terminal.readLine("E-mail: ");
        String nif = terminal.readLine("NIF (opcional): ");
        if (nif == null) return;
        char[] senha = terminal.readPassword("Palavra-passe: ");
        if (senha == null) return;
        char[] repetir = null;
        try {
            repetir = terminal.readPassword("Repetir palavra-passe: ");
            if (!Arrays.equals(senha, repetir)) throw new IllegalArgumentException("As palavras-passe não coincidem.");
            gestao.criarPrimeiroAdministradorPersistido(nome, email, nif.isBlank() ? null : nif.trim(), new String(senha));
            terminal.printf("Administrador criado. Podes entrar na aplicação.%n");
        } finally {
            Arrays.fill(senha, ' ');
            if (repetir != null) Arrays.fill(repetir, ' ');
        }
    }
}
