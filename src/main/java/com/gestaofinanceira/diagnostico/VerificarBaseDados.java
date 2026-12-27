package com.gestaofinanceira.diagnostico;

import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.config.IntegracoesConfig.EstadoLocal;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.service.CatalogoNotificacoes;
import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;

import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Verifica em leitura a configuração usada pela aplicação. */
public final class VerificarBaseDados {
    private static final int TEMPO_LIMITE_SEGUNDOS = 8;

    private VerificarBaseDados() {
    }

    /** Verifica apenas o modelo guardado, sem produzir códigos ou contactar o servidor de e-mail. */
    public static String verificarModeloRecuperacao() {
        try {
            DatabaseConnection.inTransaction(RecuperacaoPasswordService::carregarTemplateGuardado);
            return "Modelo de recuperação válido.";
        } catch (IllegalArgumentException erro) {
            return "O modelo de recuperação precisa do marcador {codigo}.";
        } catch (IllegalStateException erro) {
            return "É necessário um único modelo de recuperação ativo.";
        } catch (DaoException erro) {
            return "Não foi possível consultar o modelo de recuperação no MySQL.";
        }
    }

    public static String verificarNotificacoes() {
        String convite;
        try {
            DatabaseConnection.inTransaction(() -> new CatalogoNotificacoes()
                    .exigirTemplateUnico(CatalogoNotificacoes.TIPO_CONVITE));
            convite = "Modelo de convite válido.";
        } catch (IllegalStateException erro) {
            convite = "É necessário um único modelo de convite ativo.";
        } catch (DaoException erro) {
            convite = "Não foi possível consultar o modelo de convite.";
        }
        String chave = RecuperacaoPasswordService.temSegredoConfigurado()
                ? "Chave HMAC configurada." : "Chave de recuperação em falta ou inválida (ambiente ou recuperacao.key).";
        return verificarModeloRecuperacao() + " " + chave + " " + convite;
    }

    public static void main(String[] args) {
        EstadoLocal local = IntegracoesConfig.verificar();
        System.out.println("Configuração local (sem envio ou consulta externa)");
        System.out.println("NIF configurado: " + (local.nifValido() ? "sim" : "não"));
        System.out.println("SMTP configurado: " + (local.smtpValido() ? "sim" : "não"));
        System.out.println("Destinatário de suporte configurado: " + (IntegracoesConfig.enderecoSuporte() != null ? "sim" : "não"));
        System.out.println("HMAC configurado: " + (RecuperacaoPasswordService.temSegredoConfigurado() ? "sim" : "não"));
        DriverManager.setLoginTimeout(TEMPO_LIMITE_SEGUNDOS);
        try (Connection ligacao = DatabaseConnection.getConnection()) {
            ligacao.setReadOnly(true);
            if (!ligacao.isValid(TEMPO_LIMITE_SEGUNDOS) || consultarNumero(ligacao, "SELECT 1") != 1) {
                throw new IllegalStateException("A ligação JDBC não respondeu à verificação.");
            }
            System.out.println("Ligação JDBC e SELECT 1 confirmados.");

            List<String> camposEmFalta = new ArrayList<>();
            verificarColuna(ligacao, "utilizador", "agregado_pessoal_id", camposEmFalta);
            verificarColuna(ligacao, "utilizador", "bloqueio_administrativo", camposEmFalta);
            verificarColuna(ligacao, "utilizador", "bloqueio_temporario_ate", camposEmFalta);
            verificarColuna(ligacao, "codigo_recuperacao", "tentativas_falhadas", camposEmFalta);
            if (camposEmFalta.isEmpty()) {
                System.out.println("Campos de contas e recuperação presentes.");
            } else {
                System.out.println("Campos em falta: " + String.join(", ", camposEmFalta));
            }

            verificarColuna(ligacao, "movimento", "nota", camposEmFalta);
            verificarColuna(ligacao, "aviso_utilizador", "id", camposEmFalta);
            verificarColuna(ligacao, "aviso_utilizador", "utilizador_id", camposEmFalta);
            verificarColuna(ligacao, "aviso_utilizador", "criado_em", camposEmFalta);
            verificarColuna(ligacao, "aviso_utilizador", "mensagem", camposEmFalta);
            if (camposEmFalta.stream().anyMatch(c -> c.equals("movimento.nota") || c.startsWith("aviso_utilizador."))) {
                System.out.println("Notas e avisos incompletos. Verifica database/PDA_D08_D10.sql antes de testar convites e movimentos.");
            } else {
                System.out.println("Campos de notas e avisos presentes.");
            }

            boolean adulto = existeCatalogo(ligacao, "SELECT COUNT(*) FROM tipo_utilizador WHERE designacao = ? AND ativo = TRUE", "Adulto");
            boolean gestor = existeCatalogo(ligacao, "SELECT COUNT(*) FROM papel_agregado WHERE designacao = ?", "Gestor");
            boolean ativa = existeCatalogo(ligacao, "SELECT COUNT(*) FROM estado_participacao WHERE designacao = ?", "Ativa");
            System.out.printf("Catálogos do registo: Adulto=%s, Gestor=%s, Ativa=%s%n", adulto, gestor, ativa);

            long rubricas = consultarNumero(ligacao, "SELECT COUNT(*) FROM rubrica WHERE ativo = TRUE");
            System.out.println("Rubricas ativas: " + rubricas);
            System.out.println(verificarNotificacoes());
            long administradores = consultarNumero(ligacao, "SELECT COUNT(*) FROM utilizador u "
                    + "JOIN tipo_utilizador t ON u.tipo_utilizador_id = t.id WHERE t.designacao = 'Administrador'");
            System.out.println(administradores == 0 ? "Primeiro administrador por criar." : "Administrador já registado.");
            if (rubricas == 0) {
                System.out.println("A base precisa de rubricas ativas para testar movimentos e linhas de orçamento.");
            }
            if (!camposEmFalta.isEmpty() || !adulto || !gestor || !ativa || rubricas == 0) {
                throw new IllegalStateException("A ligação abriu, mas a base ainda não está pronta para o percurso pessoal completo.");
            }
        } catch (SQLException erro) {
            // Evita imprimir mensagens do driver, que podem incluir dados da configuração local.
            System.err.println("Falha na verificação JDBC (SQLState " + erro.getSQLState()
                    + ", código " + erro.getErrorCode() + ").");
            System.err.println(mensagemLigacao(erro));
            System.exit(2);
        } catch (IllegalStateException erro) {
            System.err.println(erro.getMessage());
            System.exit(3);
        }
    }

    public static String mensagemLigacao(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof UnknownHostException) {
                return "Não foi possível resolver o endereço do MySQL. Confirma a VPN e o servidor em db.properties ou DB_URL.";
            }
            if (causa instanceof SQLException sql) {
                if (sql.getErrorCode() == 1045) return "O MySQL recusou as credenciais. Confirma a configuração local.";
                if (sql.getErrorCode() == 1049) return "A base de dados configurada não existe no servidor.";
            }
        }
        return "Não foi possível verificar o MySQL. Confirma o servidor ou a VPN e tenta novamente.";
    }

    private static void verificarColuna(Connection ligacao, String tabela, String coluna,
                                       List<String> camposEmFalta) throws SQLException {
        DatabaseMetaData dados = ligacao.getMetaData();
        try (ResultSet resultado = dados.getColumns(ligacao.getCatalog(), ligacao.getSchema(), tabela, coluna)) {
            while (resultado.next()) {
                if (tabela.equalsIgnoreCase(resultado.getString("TABLE_NAME"))
                        && coluna.equalsIgnoreCase(resultado.getString("COLUMN_NAME"))) {
                    return;
                }
            }
        }
        camposEmFalta.add(tabela + "." + coluna);
    }

    private static boolean existeCatalogo(Connection ligacao, String sql, String designacao) throws SQLException {
        try (PreparedStatement consulta = ligacao.prepareStatement(sql)) {
            consulta.setQueryTimeout(TEMPO_LIMITE_SEGUNDOS);
            consulta.setString(1, designacao);
            try (ResultSet resultado = consulta.executeQuery()) {
                return resultado.next() && resultado.getLong(1) > 0;
            }
        }
    }

    private static long consultarNumero(Connection ligacao, String sql) throws SQLException {
        try (PreparedStatement consulta = ligacao.prepareStatement(sql)) {
            consulta.setQueryTimeout(TEMPO_LIMITE_SEGUNDOS);
            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    throw new SQLException("A consulta de diagnóstico não devolveu resultado.");
                }
                return resultado.getLong(1);
            }
        }
    }
}
