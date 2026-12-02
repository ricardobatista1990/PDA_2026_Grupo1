package com.gestaofinanceira.model.integracao;

import java.util.Objects;
import com.gestaofinanceira.model.integracao.MetodoAutenticacao;
import com.gestaofinanceira.model.integracao.MetodoEncriptacao;
import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Configuração do servidor SMTP usado para enviar e-mails (convites,
 * recuperação de palavra-passe, alertas). Tabela: configuracao_servico_email.
 */
public class ConfiguracaoServicoEmail extends ConfiguracaoBase {

    // Tamanhos das colunas VARCHAR / limites do CHECK
    public static final int MAX_SERVIDOR = 255;
    public static final int MAX_UTILIZADOR = 255;
    public static final int MAX_PALAVRA_PASSE = 255;
    public static final int PORTA_MIN = 1;
    public static final int PORTA_MAX = 65535;

    private String servidor;
    private int porta;
    private MetodoAutenticacao metodoAutenticacao;
    private MetodoEncriptacao metodoEncriptacao;
    private String utilizador;
    private String palavraPasse;

    /** Formulário vazio, já com valores sensatos (STARTTLS, porta 587). */
    public ConfiguracaoServicoEmail() {
        super();
        this.metodoAutenticacao = MetodoAutenticacao.LOGIN;
        this.metodoEncriptacao = MetodoEncriptacao.STARTTLS;
        this.porta = metodoEncriptacao.getPortaPadrao();
    }

    /** Nova configuração com dados já preenchidos (ainda sem id). */
    public ConfiguracaoServicoEmail(String servidor, int porta, MetodoAutenticacao metodoAutenticacao,
                                    MetodoEncriptacao metodoEncriptacao, String utilizador,
                                    String palavraPasse) {
        super();
        setServidor(servidor);
        this.porta = porta;
        this.metodoAutenticacao = metodoAutenticacao;
        this.metodoEncriptacao = metodoEncriptacao;
        setUtilizador(utilizador);
        setPalavraPasse(palavraPasse);
    }

    /** Configuração lida da BD (SELECT). */
    public ConfiguracaoServicoEmail(Integer id, String servidor, int porta,
                                    MetodoAutenticacao metodoAutenticacao,
                                    MetodoEncriptacao metodoEncriptacao, String utilizador,
                                    String palavraPasse, boolean ativo) {
        super(id, ativo);
        setServidor(servidor);
        this.porta = porta;
        this.metodoAutenticacao = metodoAutenticacao;
        this.metodoEncriptacao = metodoEncriptacao;
        setUtilizador(utilizador);
        setPalavraPasse(palavraPasse);
    }

    public String getServidor() {
        return servidor;
    }

    public void setServidor(String servidor) {
        this.servidor = limpar(servidor);
    }

    public int getPorta() {
        return porta;
    }

    public void setPorta(int porta) {
        this.porta = porta;
    }

    public MetodoAutenticacao getMetodoAutenticacao() {
        return metodoAutenticacao;
    }

    public void setMetodoAutenticacao(MetodoAutenticacao metodoAutenticacao) {
        this.metodoAutenticacao = metodoAutenticacao;
    }

    public MetodoEncriptacao getMetodoEncriptacao() {
        return metodoEncriptacao;
    }

    public void setMetodoEncriptacao(MetodoEncriptacao metodoEncriptacao) {
        this.metodoEncriptacao = metodoEncriptacao;
    }

    public String getUtilizador() {
        return utilizador;
    }

    public void setUtilizador(String utilizador) {
        this.utilizador = limpar(utilizador);
    }

    public String getPalavraPasse() {
        return palavraPasse;
    }

    /** Não faz trim: espaços podem fazer parte da palavra-passe. */
    public void setPalavraPasse(String palavraPasse) {
        this.palavraPasse = palavraPasse;
    }

    /** Ajusta a porta à sugerida pelo método de encriptação atual (para o formulário). */
    public void usarPortaPadrao() {
        if (metodoEncriptacao != null) {
            this.porta = metodoEncriptacao.getPortaPadrao();
        }
    }

    @Override
    public void validar() throws ValidacaoException {
        validarTexto("servidor", servidor, MAX_SERVIDOR, true);
        if (porta < PORTA_MIN || porta > PORTA_MAX) {
            throw new ValidacaoException("porta",
                    "A porta tem de estar entre " + PORTA_MIN + " e " + PORTA_MAX + ".");
        }
        if (metodoAutenticacao == null) {
            throw new ValidacaoException("metodoAutenticacao", "Escolha um método de autenticação.");
        }
        if (metodoEncriptacao == null) {
            throw new ValidacaoException("metodoEncriptacao", "Escolha um método de encriptação.");
        }
        validarTexto("utilizador", utilizador, MAX_UTILIZADOR, true);
        validarTexto("palavraPasse", palavraPasse, MAX_PALAVRA_PASSE, true);
    }

    /** Cópia independente (strings imutáveis, enums e primitivos): shallow copy basta. */
    @Override
    public ConfiguracaoServicoEmail clone() {
        try {
            return (ConfiguracaoServicoEmail) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e); // não acontece: a classe é Cloneable
        }
    }

    /**
     * Com id nos dois objetos, compara pelo id: a tabela não tem UNIQUE, por isso pode haver
     * vários registos para o mesmo servidor/conta (eliminação lógica, RN-12).
     * Sem id nos dois (ainda não guardados), compara servidor, porta e utilizador, mas só
     * se servidor e utilizador estiverem preenchidos: dois objetos vazios não são iguais.
     * Um com id e outro sem id: diferentes.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ConfiguracaoServicoEmail)) {
            return false;
        }
        ConfiguracaoServicoEmail outra = (ConfiguracaoServicoEmail) obj;
        if (getId() != null && outra.getId() != null) {
            return getId().equals(outra.getId());
        }
        if (getId() == null && outra.getId() == null) {
            return servidor != null && !servidor.isEmpty()
                    && utilizador != null && !utilizador.isEmpty()
                    && servidor.equalsIgnoreCase(outra.servidor)
                    && porta == outra.porta
                    && utilizador.equals(outra.utilizador);
        }
        return false;
    }

    @Override
    public int hashCode() {
        if (getId() != null) {
            return Objects.hash(getId());
        }
        return Objects.hash(servidor == null ? null : servidor.toLowerCase(), porta, utilizador);
    }

    /** Não inclui a palavra-passe. */
    @Override
    public String toString() {
        return "ConfiguracaoServicoEmail{id=" + getId() + ", servidor=" + servidor + ", porta=" + porta
                + ", autenticacao=" + metodoAutenticacao + ", encriptacao=" + metodoEncriptacao
                + ", utilizador=" + utilizador + ", ativo=" + isAtivo() + "}";
    }
}